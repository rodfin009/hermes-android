# PRoot ARM64 binary for APK embedding

Date verified: 2026-12-26. Source: official Termux package repository
(packages.termux.dev, termux-main, stable, binary-aarch64).

## Packages downloaded

| Package | Version | .deb SHA-256 |
|---|---|---|
| proot | 5.1.107.105 | da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439 |
| libtalloc | 2.6.0 | 9e1a28ccd53d96cf3f45ee51275f006f642cada4ee551dc38a1a96d4978d753d |
| libandroid-shmem | 0.7 | 0da3a24d558b93c92bcf8d611e0826a99ff96e396b148e6cdf33b47c47c57ff6 |

URLs:
- https://packages.termux.dev/apt/termux-main/pool/main/p/proot/proot_5.1.107.105_aarch64.deb
- https://packages.termux.dev/apt/termux-main/pool/main/libt/libtalloc/libtalloc_2.6.0_aarch64.deb
- https://packages.termux.dev/apt/termux-main/pool/main/liba/libandroid-shmem/libandroid-shmem_0.7_aarch64.deb

proot .deb SHA-256 matches the repository Packages index. proot depends on
libtalloc and libandroid-shmem (per Packages index).

## Files placed in app/src/main/jniLibs/arm64-v8a/

| File | Origin in .deb | Size | SHA-256 (after patchelf) |
|---|---|---|---|
| libproot.so | usr/bin/proot | 324K | d8acfa7eb29e6c9b886b3d86da843ec8e548b6d6c86104ee2d2853560f709e9d |
| libproot-loader.so | usr/libexec/proot/loader | 18K | 1da54355333cca3fb6ee10e3b82a24df24fb230c99241ce83809bf9e240609b5 |
| libtalloc.so | usr/lib/libtalloc.so.2.6.0 | 68K | 42b73d1b5bb1399c3b51a23d649afecce95faf31dd5f533216b464f4db2e3a92 |
| libandroid-shmem.so | usr/lib/libandroid-shmem.so | 15K | 428f148ee25677823bc01d0e49c49934fa9189dd34034d1b96ad73b6da08b5a5 |

loader32 (32-bit ARM) intentionally omitted: arm64-only build.

## Verification (file / readelf -d)

- All four: `ELF 64-bit LSB, ARM aarch64`.
- libproot.so: dynamically linked, interpreter /system/bin/linker64,
  NEEDED libtalloc.so, libandroid-shmem.so, libc.so.
- libproot-loader.so: statically linked executable (no NEEDED).
- libtalloc.so: NEEDED libc.so, SONAME libtalloc.so.
- libandroid-shmem.so: NEEDED liblog.so, libc.so (system libs).

## Modifications made with patchelf 0.19.3

Termux builds hardcode RUNPATH=/data/data/com.termux/files/usr/lib and the
loader path /data/data/com.termux/files/usr/libexec/proot/loader. To run from
the app's nativeLibraryDir:
- RUNPATH set to `$ORIGIN` on libproot.so, libtalloc.so, libandroid-shmem.so.
- DT_NEEDED `libtalloc.so.2` replaced with `libtalloc.so` in libproot.so, and
  libtalloc SONAME set to `libtalloc.so` (jniLibs only packages lib*.so names).
- Loader path must be overridden at runtime via env `PROOT_LOADER=<nativeLibraryDir>/libproot-loader.so`.
- Set env `PROOT_TMP_DIR` to an app-writable tmp dir (default is Termux tmp).
- APK must use legacy packaging (extractNativeLibs / useLegacyPackaging=true)
  so the .so files are extracted to nativeLibraryDir and executable.
  targetSdk 28 also permits executing from app data if needed.

## License / GPL obligations

- PRoot: GPL-2.0 (copyright file in .deb symlinks to LICENSES/GPL-2.0.txt;
  binary strings: "licensed under GPL v2 or later"). Termux fork source:
  https://github.com/termux/proot
- libtalloc: GPL-3.0 (LICENSES/GPL-3.0.txt in .deb).
- libandroid-shmem: see its copyright file in the .deb (Termux, permissive-style
  notice, 1529 bytes).
- Distribution obligation: ship license texts in the app (e.g. assets/licenses)
  and provide corresponding source (link to termux/proot at matching version
  and Samba talloc source) to anyone receiving the APK.

## Not yet verified

- Actual execution on device (REDMI Note 15): proot --version, entering an
  Ubuntu rootfs, seccomp behavior. Binaries are stripped; no on-device run yet.
