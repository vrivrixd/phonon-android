#!/usr/bin/env python3
"""Check on the build machine that the runtime speaks, through the same C calls the app makes.

    check-synthesis.py <libptts_ffi.so> <model folder> [<voice pack> <certificate> <voices.json>]

With a pack, every contributed voice must open and speak, and the pack must stay shut for another
certificate. The audio is measured and dropped. Contributed voices are counted, never named.
"""
import array
import ctypes as C
import json
import math
import sys

FRAME = C.CFUNCTYPE(C.c_bool, C.POINTER(C.c_float), C.c_size_t, C.c_void_p)


class Result(C.Structure):
    _fields_ = [("frames", C.c_uint32), ("samples", C.c_size_t), ("ttfa", C.c_double), ("total", C.c_double)]


lib = C.CDLL(sys.argv[1])
lib.ptts_new.restype = C.c_void_p
lib.ptts_new.argtypes = [C.c_char_p, C.c_uint32, C.c_char_p]
lib.ptts_last_error.restype = C.c_char_p
lib.ptts_last_error.argtypes = [C.c_void_p]
lib.ptts_speak.restype = C.c_bool
lib.ptts_speak.argtypes = [C.c_void_p, C.c_char_p, FRAME, C.c_void_p, C.POINTER(Result)]
for name in ("ptts_set_voice", "ptts_set_language"):
    getattr(lib, name).restype = C.c_bool
    getattr(lib, name).argtypes = [C.c_void_p, C.c_char_p]
lib.ptts_add_voice_pack.restype = C.c_bool
lib.ptts_add_voice_pack.argtypes = [C.c_void_p, C.c_char_p, C.c_size_t, C.c_char_p, C.c_size_t]

TEXT = {
    "pt": "Olá! Este é um teste rápido do motor de voz.",
    "en": "Hello, this is a quick test of the speech engine.",
    "es": "Hola, esta es una prueba rápida del motor de voz.",
    "fr": "Bonjour, ceci est un test rapide du moteur vocal.",
    "de": "Hallo, das ist ein kurzer Test der Sprachausgabe.",
}

handle = lib.ptts_new(sys.argv[2].encode(), 0, b"pt")
if not handle:
    sys.exit(f"the model does not load: {lib.ptts_last_error(None).decode()}")


def speaks(voice, lang):
    """Whether `voice` makes a plausible amount of audible speech."""
    samples = array.array("f")

    @FRAME
    def sink(pcm, n, _):
        samples.extend(pcm[:n])
        return True

    ok = (
        lib.ptts_set_language(handle, lang.encode())
        and lib.ptts_set_voice(handle, voice.encode())
        and lib.ptts_speak(handle, TEXT[lang].encode(), sink, None, C.byref(Result()))
    )
    seconds = len(samples) / 24000
    level = math.sqrt(sum(x * x for x in samples) / max(1, len(samples)))
    return bool(ok) and 1 < seconds < 15 and 0.005 < level < 0.7


failed = [v for v, lang in [("Davi", "pt"), ("Rafaela", "pt"), ("Freya", "en"), ("Reuben", "en"), ("Tilly", "en"),
                            ("Sterling", "en"), ("Marlowe", "en"), ("Brooklyn", "en")] if not speaks(v, lang)]
if failed:
    sys.exit(f"these voices do not speak: {failed}")
print("the catalog voices speak")

if len(sys.argv) > 3:
    pack, certificate = (open(p, "rb").read() for p in sys.argv[3:5])
    if lib.ptts_add_voice_pack(handle, pack, len(pack), b"another app", 11):
        sys.exit("the voice pack opened for another certificate")
    if not lib.ptts_add_voice_pack(handle, pack, len(pack), certificate, len(certificate)):
        sys.exit(f"the voice pack does not open: {lib.ptts_last_error(handle).decode()}")
    names = [v["name"] for v in json.load(open(sys.argv[5], encoding="utf-8"))]
    good = sum(speaks(name, "pt") for name in names)
    if good != len(names):
        sys.exit(f"only {good} of {len(names)} contributed voices speak")
    print(f"all {good} contributed voices speak, and the pack stays shut for another certificate")
