# Double Linux workspace — ARM64

This directory owns the rootless Linux runtime work for Double. The target is a Linux userland running locally on the Android phone, not a PC/server and not a fake terminal backed by Android's /system/bin/sh.

## Runtime choice

The first implementation target is **Alpine Linux ARM64 inside PRoot**:

- PRoot is built for aarch64-linux-android with the Android NDK and runs as the app UID.
- Alpine provides a small Linux userland with apk package management.
- The root filesystem and user files live only inside Double's private app storage.
- Setup, start, stop and removal must be explicit user actions.
- No root, bootloader unlock, Termux dependency, Accessibility permission or PC/server is assumed.

PRoot is userspace syscall/path translation, not a virtual machine or kernel isolation. It cannot provide real kernel root, kernel modules, systemd, Docker-in-Docker, real mount namespaces or unrestricted cgroups. PRoot incurs syscall overhead, especially during package installs and builds. These constraints are part of the product contract, not hidden caveats.

## Reproducible PRoot build

.github/workflows/double-linux-runtime.yml fetches the pinned source revision of berilevi/proot-static, cross-compiles the static ARM64 binary and loaders with NDK 28.2.13676358, checks the ELF machine and static linkage, and uploads the binaries together with the GPL-2.0 license and provenance.

Pinned source revision: 6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60e.

The build artifact is **not yet an installable Linux environment** and is not yet bundled into the Android APK. It must pass a real Android/HyperOS ptrace smoke test before it can be treated as supported. The next integration stage is to package the runtime with its corresponding source/license notices, provision a checksum-verified Alpine ARM64 rootfs, then run /bin/busybox, /bin/sh, uname -m, and apk --version on the target phone.

## Release gates

1. **Passed in CI:** static ARM64 PRoot and loader compile reproducibly.
2. **Passed in CI:** Alpine ARM64 rootfs checksum is verified before APK packaging; the APK's embedded copy is checked again.
3. **Implemented, not device-tested:** rootfs is extracted into a staging directory and atomically installed in app-private storage.
4. **Implemented, not device-tested:** shell commands are launched through PRoot, not Android's host shell.
5. **Implemented, not device-tested:** stop waits for process termination and escalates if required.
6. **Implemented, not device-tested:** explicit removal deletes the rootfs and workspace; no background daemon is started.
7. **Pending:** Xiaomi 17T Pro / HyperOS ptrace compatibility, shell launch and thermal impact are tested.

Until these gates pass, Linux Workspace remains **in development**.
