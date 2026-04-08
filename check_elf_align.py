import os
import struct
import sys

base = os.path.join(
    os.path.dirname(__file__),
    "app",
    "build",
    "intermediates",
    "merged_native_libs",
    "release",
    "mergeReleaseNativeLibs",
    "out",
    "lib",
    "arm64-v8a",
)

def load_aligns(path: str) -> list[int]:
    with open(path, "rb") as f:
        hdr = f.read(64)
        phoff = struct.unpack_from("<Q", hdr, 32)[0]
        phentsize, pnum = struct.unpack_from("<HH", hdr, 54)
        aligns: list[int] = []
        for i in range(pnum):
            f.seek(phoff + i * phentsize)
            raw = f.read(phentsize)
            p_type = struct.unpack_from("<I", raw, 0)[0]
            if p_type == 1:
                aligns.append(struct.unpack_from("<Q", raw, 48)[0])
    return aligns


def main() -> int:
    ok_all = True
    for name in ("libwg.so", "libwg-quick.so", "libwg-go.so"):
        p = os.path.join(base, name)
        if not os.path.isfile(p):
            print(f"{name}: MISSING ({p})")
            ok_all = False
            continue
        aligns = load_aligns(p)
        m = min(aligns) if aligns else 0
        ok = bool(aligns) and all(a >= 16384 for a in aligns)
        ok_all = ok_all and ok
        print(f"{name}: PT_LOAD min p_align={m} -> {'16K_OK' if ok else 'NOT_16K'}")
    return 0 if ok_all else 1


if __name__ == "__main__":
    sys.exit(main())
