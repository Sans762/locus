package ai.doubleassistant.linux

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class LinuxCommandResult(
    val exitCode: Int,
    val output: String,
)

class LinuxWorkspaceRuntime(context: Context) {
    private val appContext = context.applicationContext
    private val linuxDirectory = File(appContext.filesDir, "linux")
    private val rootfs = File(linuxDirectory, "alpine-rootfs")
    private val workspace = File(linuxDirectory, "workspace")
    private val nativeDirectory = File(appContext.applicationInfo.nativeLibraryDir)
    private val proot = File(nativeDirectory, "libdouble_proot.so")
    private val loader = File(nativeDirectory, "libdouble_loader.so")
    private val activeProcess = AtomicReference<Process?>(null)
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun isInstalled(): Boolean =
        File(rootfs, "etc/alpine-release").isFile &&
            File(rootfs, "bin/sh").exists() &&
            File(rootfs, "lib/ld-musl-aarch64.so.1").exists()

    suspend fun installBundledAlpine() = withContext(Dispatchers.IO) {
        check(Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }) {
            "Double Linux runtime currently supports ARM64 devices only"
        }
        check(proot.isFile && loader.isFile) {
            "The ARM64 PRoot runtime is missing from this APK"
        }

        val archiveName = "alpine-minirootfs-3.25.0-aarch64.tar.gz"
        val archive = File(appContext.cacheDir, archiveName)
        appContext.assets.open("linux/$archiveName").use { input ->
            archive.outputStream().use { output -> input.copyTo(output) }
        }

        val expectedHash = appContext.assets.open("linux/$archiveName.sha256")
            .bufferedReader()
            .use { it.readLine().trim().split(Regex("\\s+")).first() }
        require(expectedHash.matches(Regex("[0-9a-fA-F]{64}"))) {
            "Bundled Alpine checksum is invalid"
        }
        val actualHash = sha256(archive)
        check(actualHash.equals(expectedHash, ignoreCase = true)) {
            archive.delete()
            "Alpine rootfs checksum verification failed"
        }

        linuxDirectory.mkdirs()
        val staging = File(linuxDirectory, "rootfs-staging-${UUID.randomUUID()}")
        check(staging.mkdirs()) { "Could not create Linux rootfs staging directory" }
        try {
            val extractor = ProcessBuilder(
                "/system/bin/toybox", "tar", "-xzf", archive.absolutePath, "-C", staging.absolutePath,
            ).redirectErrorStream(true).start()
            val extractLog = extractor.inputStream.bufferedReader().use { it.readText() }
            val exitCode = extractor.waitFor()
            check(exitCode == 0) { "Alpine extraction failed ($exitCode): $extractLog" }
            check(File(staging, "etc/alpine-release").isFile) { "Alpine release marker is missing" }
            check(File(staging, "bin/sh").exists()) { "Alpine shell is missing" }
            check(File(staging, "lib/ld-musl-aarch64.so.1").exists()) { "Alpine ARM64 linker is missing" }

            val previous = File(linuxDirectory, "rootfs-previous")
            if (previous.exists()) check(previous.deleteRecursively()) { "Could not clear previous rootfs backup" }
            if (rootfs.exists()) {
                check(rootfs.renameTo(previous)) { "Could not move existing Linux rootfs" }
            }
            if (!staging.renameTo(rootfs)) {
                if (previous.exists()) previous.renameTo(rootfs)
                error("Could not atomically install Alpine rootfs")
            }
            previous.deleteRecursively()
            workspace.mkdirs()
            File(rootfs, "workspace").mkdirs()
        } catch (error: Exception) {
            staging.deleteRecursively()
            throw error
        } finally {
            archive.delete()
        }
    }

    suspend fun runCommand(
        command: String,
        onOutput: suspend (String) -> Unit = {},
    ): LinuxCommandResult = withContext(Dispatchers.IO) {
        require(command.isNotBlank()) { "Linux command cannot be blank" }
        require(command.length <= 16_384) { "Linux command is too long" }
        check(isInstalled()) { "Install the Alpine Linux workspace first" }
        check(proot.isFile && loader.isFile) { "PRoot runtime is not available" }
        check(activeProcess.get() == null) { "A Linux command is already running" }
        workspace.mkdirs()
        File(rootfs, "workspace").mkdirs()
        updateResolverConfig()
        val temporary = File(appContext.cacheDir, "double-proot-tmp")
        temporary.mkdirs()

        val process = ProcessBuilder(
            proot.absolutePath,
            "--kill-on-exit",
            "--link2symlink",
            "--sysvipc",
            "-0",
            "-r", rootfs.absolutePath,
            "-w", "/workspace",
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "${workspace.absolutePath}:/workspace",
            "/bin/sh", "-lc", command,
        ).directory(workspace)
            .redirectErrorStream(true)
            .apply {
                environment()["PROOT_LOADER"] = loader.absolutePath
                environment()["PROOT_TMP_DIR"] = temporary.absolutePath
                environment()["HOME"] = "/root"
                environment()["PATH"] = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
                environment()["TERM"] = "xterm-256color"
                environment()["LANG"] = "C.UTF-8"
            }
            .start()

        check(activeProcess.compareAndSet(null, process)) {
            process.destroyForcibly()
            "A Linux command is already running"
        }
        _isRunning.value = true
        val output = StringBuilder()
        try {
            process.inputStream.bufferedReader().use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (output.length < 65_536) output.append(line).append('\n')
                    withContext(Dispatchers.Main.immediate) { onOutput(line) }
                }
            }
            val exitCode = process.waitFor()
            LinuxCommandResult(exitCode, output.toString())
        } finally {
            if (process.isAlive) process.destroyForcibly()
            activeProcess.compareAndSet(process, null)
            _isRunning.value = false
        }
    }

    fun stop() {
        activeProcess.get()?.destroy()
    }

    suspend fun stopAndWait() = withContext(Dispatchers.IO) {
        activeProcess.get()?.let { process ->
            process.destroy()
            if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly()
            process.waitFor(2, TimeUnit.SECONDS)
        }
    }

    suspend fun removeWorkspace() = withContext(Dispatchers.IO) {
        stopAndWait()
        if (linuxDirectory.exists()) {
            check(linuxDirectory.deleteRecursively()) { "Could not remove Linux workspace files" }
        }
    }

    @Suppress("MissingPermission")
    private fun updateResolverConfig() {
        val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivity.activeNetwork ?: return
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return
        val servers = connectivity.getLinkProperties(network)?.dnsServers.orEmpty()
        if (servers.isEmpty()) return
        val resolver = File(rootfs, "etc/resolv.conf")
        if (java.nio.file.Files.isSymbolicLink(resolver.toPath())) resolver.delete()
        resolver.writeText(servers.joinToString(separator = "\n") { "nameserver ${it.hostAddress}" } + "\n")
    }
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
