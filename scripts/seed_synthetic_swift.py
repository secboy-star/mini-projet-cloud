"""Seed the local Swift fixture and write the matching PNG to stdout."""

import struct
import sys
import zlib
from urllib.request import Request, urlopen

def png(red, green, blue):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    header = struct.pack(">2I5B", 1, 1, 8, 2, 0, 0, 0)
    pixels = zlib.compress(bytes((0, red, green, blue)))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", pixels) + chunk(b"IEND", b"")


def main():
    references = [png(255, 0, 0), png(0, 0, 255)]
    container = "http://127.0.0.1:8092/v1/AUTH_synthetic/references"
    for index, image in enumerate(references, start=11):
        key = f"00000000-0000-4000-8000-0000000000{index}"
        request = Request(f"{container}/{key}", data=image, method="PUT",
                          headers={"X-Auth-Token": "synthetic-token", "Content-Type": "image/png"})
        with urlopen(request, timeout=5) as response:
            if response.status != 201:
                raise RuntimeError("Synthetic Swift refused the reference image")
    sys.stdout.buffer.write(references[1])

if __name__ == "__main__":
    main()
