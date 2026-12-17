# MDAuto v6 — Universal Termux Bootstrap Packaging Notes

Source: user's Termux universal zip
`~/workspace/browser_downloads/sess-2403366835/browser-download-20261214T012906.381106654Z-0-termux-app_v0.118.3_github-debug_universal.zip`
(entries `resources/lib/<abi>/libtermux-bootstrap.so` + `libtermux.so`).

Method: for each ABI, opened the appended bootstrap zip inside
`libtermux-bootstrap.so` (ELF stub prefix + zip; Python `zipfile` concat-offset
handling), rewrote every entry binary-safe replacing all occurrences of
`com.termux` → `com.mdauto` (both 10 bytes, same-length, so no offsets/sizes
shift), preserving entry order, names, timestamps, permissions
(`external_attr`), and per-entry compression type. No entry name contained
`com.termux`. Verified after writing: entry count and every entry's
uncompressed size identical to source, `testzip()` clean, `unzip -t` clean,
0 remaining `com.termux`, `com.mdauto` count = patched count (0 pre-existing).

## Results per ABI

| ABI | Source `libtermux-bootstrap.so` (bytes) | ELF prefix to first PK | Entries | Uncompressed total | Patched occurrences (entries touched) | Remaining `com.termux` | Final `com.mdauto` | Output asset | Output size (bytes) |
|---|---|---|---|---|---|---|---|---|---|
| arm64-v8a | 29,392,992 | 1,328 | 3,490 | 70,758,704 | 9,554 (632) | 0 | 9,554 | `assets/bootstrap-arm64-v8a.zip` | 29,329,806 |
| armeabi-v7a | 26,517,580 | 996 | 3,490 | 57,780,084 | 9,554 (632) | 0 | 9,554 | `assets/bootstrap-armeabi-v7a.zip` | 26,414,009 |
| x86_64 | 29,476,832 | 1,384 | 3,491 | 72,268,359 | 9,557 (631) | 0 | 9,557 | `assets/bootstrap-x86_64.zip` | 29,440,066 |
| x86 | 28,649,312 | 1,004 | 3,490 | 68,928,074 | 9,554 (631) | 0 | 9,554 | `assets/bootstrap-x86.zip` | 28,581,937 |

Total of the 4 new bootstrap assets: **113,765,818 bytes (~108.5 MiB)**.
Shipping all 4 in one universal APK adds ~84 MB of assets vs. arm64-only;
consider per-ABI split APKs if size matters (parent's call).

Note: 193 occurrences of `com/termux` per ABI were intentionally left
unchanged — inspection shows they are `github.com/termux/...` URLs and similar
upstream references, not package paths.

## SHA256

Bootstrap assets:
- `bootstrap-arm64-v8a.zip` — `92904f57eb46c6738fc45ba253e7589b7119d0a93095d902ed6b57d8fee6367b`
- `bootstrap-armeabi-v7a.zip` — `6fe8634b927ab2ffa1fbfc4b044b0663627fcf8156f1755ca40bc906c9586aa9`
- `bootstrap-x86_64.zip` — `61dfca8992ee6443f5074083359a3ff6ff0db892d2b0c9200bf04dbfbd660275`
- `bootstrap-x86.zip` — `6e71f53ae05bea2c64a529a2828c67e651a430be2b75a742ba913688597a7fd7`
- `bootstrap-aarch64.zip` (pre-existing, kept) — `29a2e56adb8a87c3c5a814abe60c1f030b235e66a5c5a1ec58eedc312698038a`

Source `libtermux-bootstrap.so` (for provenance):
- arm64-v8a — `ad4564384a3d7fe8ec89a77bd5666715fa8f3737ea41db9cb7f9b9b9eb438d1b`
- armeabi-v7a — `3a686c4ee98a6347b18ded5f8570e3f3be5c5ac8feeb87de5e57fa3838bc1e5c`
- x86_64 — `edc099cee3c8f28ddf20a60d454bf1d45b759b294bea646997714a113a2e8b63`
- x86 — `f0e4161a3d2c3ad1ad27a613493da49057b30806d47fc7bed98560e16d22002f`

## libtermux.so per ABI (`lib/<abi>/libtermux.so`)

| ABI | Size (bytes) | SHA256 | `file` / `readelf -h` |
|---|---|---|---|
| arm64-v8a | 9,008 | `41fad4b73caa033dc4b3de113f743efbd0039af6889ae7dd40ecb739fef17242` | ELF64, ARM aarch64 |
| armeabi-v7a | 6,492 | `607234182c01aa9a9cdf77680d2fd5759a156f15988be863f38d1ebae724ba1a` | ELF32, ARM EABI5 |
| x86_64 | 9,248 | `8e4f2e01baeef71a84e742f6bdfcda7062a9212c544cd05af7713b86f6041363` | ELF64, x86-64 |
| x86 | 8,576 | `6b6636754538e630c61d8625d2bab4e64b887f9b812c1c538507b15c537bbe12` | ELF32, Intel 80386 |

All four are stripped, dynamically linked shared objects; arch matches the
directory name in every case. The arm64-v8a copy is byte-identical to the one
already shipped in v5 (same SHA256).

## Duplicate arm64 asset — action for parent integration

`assets/bootstrap-aarch64.zip` (29,336,972 bytes, pre-existing) was **kept**
per instructions, but it is a pure duplicate: entry-for-entry content is
byte-identical to the new `bootstrap-arm64-v8a.zip` (3,490 entries, same names
in same order, 0 entries differ, same 9,554 `com.mdauto` / 0 `com.termux`);
only zip container bytes differ (new one is 7,166 bytes smaller).

**Recommendation: remove `bootstrap-aarch64.zip` from the build** (point the
arm64 code path at `bootstrap-arm64-v8a.zip`, selected by `Build.SUPPORTED_ABIS`
alongside the other three) to avoid shipping the arm64 bootstrap twice
(~29.3 MB wasted asset bytes). Keeping both would make assets total
143,102,790 bytes instead of 113,765,818.

## Not done here (parent integrates)

- No Java/manifest/`build.sh` changes: runtime ABI selection of
  `bootstrap-<abi>.zip`, packaging `lib/<abi>/libtermux.so` for all 4 ABIs,
  and dropping the duplicate `bootstrap-aarch64.zip` are left to the parent.
- No on-device install test of the new ABIs (only arm64 was previously
  exercised via the identical-content aarch64 asset).
