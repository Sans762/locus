$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$cmake = Join-Path $root "tools\cmake331\cmake\data\bin\cmake.exe"
$ninja = Join-Path $root "tools\python\bin\ninja.exe"
$sdk = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "D:\Android\Sdk" }
$ndkRoot = Join-Path $sdk "ndk"
$ndk = Get-ChildItem $ndkRoot -Directory | Sort-Object Name -Descending | Select-Object -First 1
if (!(Test-Path $cmake) -or !(Test-Path $ninja)) { throw "Run scripts\setup-native-tools.ps1 first." }
if (!$ndk) { throw "Android NDK is missing." }
$toolchain = Join-Path $ndk.FullName "build\cmake\android.toolchain.cmake"
if (!(Test-Path $toolchain)) { throw "Android NDK CMake toolchain is missing." }
$build = Join-Path $root "build-native-arm64"
$cmakeArgs = @(
    "-S", (Join-Path $root "native\llm"),
    "-B", $build,
    "-G", "Ninja",
    "-DCMAKE_MAKE_PROGRAM=$ninja",
    "-DCMAKE_TOOLCHAIN_FILE=$toolchain",
    "-DANDROID_ABI=arm64-v8a",
    "-DANDROID_PLATFORM=android-29",
    "-DANDROID_STL=c++_static",
    "-DCMAKE_BUILD_TYPE=Release",
    "-DGGML_NATIVE=OFF",
    "-DGGML_OPENMP=OFF",
    "-DGGML_VULKAN=OFF",
    "-DGGML_LLAMAFILE=OFF",
    "-DGGML_CPU_KLEIDIAI=OFF",
    "-DLLAMA_BUILD_TESTS=OFF",
    "-DLLAMA_BUILD_EXAMPLES=OFF",
    "-DLLAMA_BUILD_SERVER=OFF",
    "-DLLAMA_BUILD_TOOLS=OFF",
    "-DLLAMA_BUILD_COMMON=OFF"
)
& $cmake @cmakeArgs
if ($LASTEXITCODE -ne 0) { throw "Native CMake configure failed." }
& $cmake --build $build --target doublellm --parallel 4
if ($LASTEXITCODE -ne 0) { throw "Native engine build failed." }
$library = Join-Path $build "libdoublellm.so"
if (!(Test-Path $library)) {
    $candidate = Get-ChildItem $build -Recurse -Filter "libdoublellm.so" | Select-Object -First 1
    if ($candidate) { $library = $candidate.FullName }
}
if (!(Test-Path $library)) { throw "libdoublellm.so was not produced." }
$destination = Join-Path $root "app\src\main\jniLibs\arm64-v8a\libdoublellm.so"
New-Item -ItemType Directory -Force (Split-Path $destination -Parent) | Out-Null
$strip = Join-Path $ndk.FullName "toolchains\llvm\prebuilt\windows-x86_64\bin\llvm-strip.exe"
$stripped = Join-Path $build "libdoublellm-stripped.so"
& $strip --strip-unneeded -o $stripped $library
if ($LASTEXITCODE -ne 0) { throw "Native symbol stripping failed." }
Copy-Item $stripped $destination -Force
Get-FileHash $destination -Algorithm SHA256

