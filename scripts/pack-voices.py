#!/usr/bin/env python3
"""Seal the contributed voices into one encrypted file (patches/ffi-voice-pack.patch opens it).

    pack-voices.py <voices folder> <signing certificate, DER> <output file>

The two key shares come from PHONON_PACK_A and PHONON_PACK_B, the same values the native library is
built with. Needs the "cryptography" package. Prints how many voices it sealed, never their names.
"""
import hashlib
import json
import os
import pathlib
import struct
import sys

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

MAGIC = b"PHONVPK1"
LATENTS = 512 * 125 * 4


def latents(path):
    data = path.read_bytes()
    size = struct.unpack("<Q", data[:8])[0]
    tensor = json.loads(data[8 : 8 + size])["speaker_wavs"]
    if tensor["dtype"] != "F32" or tensor["shape"] != [1, 512, 125]:
        raise SystemExit("a contributed file is not a Phonon voice")
    start, end = tensor["data_offsets"]
    values = data[8 + size + start : 8 + size + end]
    assert len(values) == LATENTS
    return values


def main():
    folder, certificate, output = map(pathlib.Path, sys.argv[1:])
    files = sorted(folder.glob("*.safetensors"))
    assert files, "no voices to seal"
    plain = struct.pack("<I", len(files))
    for file in files:
        name = file.stem.encode("utf-8")
        plain += struct.pack("<I", len(name)) + name + latents(file)
    a, b = (bytes.fromhex(os.environ[f"PHONON_PACK_{share}"]) for share in "AB")
    mixed = bytes(x ^ y for x, y in zip(a, b, strict=True))
    key = hashlib.sha256(mixed + hashlib.sha256(certificate.read_bytes()).digest()).digest()
    nonce = os.urandom(12)
    output.write_bytes(MAGIC + nonce + AESGCM(key).encrypt(nonce, plain, MAGIC))
    print(f"sealed {len(files)} voices")


if __name__ == "__main__":
    main()
