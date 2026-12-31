#!/usr/bin/env python3
"""Check the extra language packs before they are published in this repository's
"language-packs" release, and print the table the app pins them with (LanguagePacks.kt).

The packs are the ones OnjLouis/phononNVDA publishes (release language-packs-v1): each holds a
Gradium phonon-40m model for one language, its default voice, catalog voices renamed for display,
and the licenses. This script downloads each pack, checks every file in it against Gradium's own
files on Hugging Face (the model repository's hashes, and gradium/phonon-voices for the voices),
and refuses a pack holding anything else. Nothing is changed: what passes is uploaded as it is.

    python scripts/verify-language-packs.py OUT_DIR
"""
import hashlib
import json
import pathlib
import sys
import urllib.request
import zipfile

SOURCE = "https://github.com/OnjLouis/phononNVDA/releases/download/language-packs-v1"
HF = "https://huggingface.co/api/models/gradium"

# Code, Android locale of its voices, Hugging Face model.
PACKS = [
    ("ar", "ar", "phonon-40m-ar"),
    ("fi", "fi-FI", "phonon-40m-fi"),
    ("hi", "hi-IN", "phonon-40m-hi"),
    ("it", "it-IT", "phonon-40m-it"),
    ("ja", "ja-JP", "phonon-40m-ja"),
    ("ko", "ko-KR", "phonon-40m-ko"),
    ("nl", "nl-NL", "phonon-40m-nl"),
    ("no", "nb-NO", "phonon-40m-no"),
    ("pl", "pl-PL", "phonon-40m-pl"),
    ("sv", "sv-SE", "phonon-40m-sv"),
]
MODEL_FILES = ["config.json", "tokenizer.json", "model.safetensors", "default-voice.safetensors"]
LICENSES = ["NOTICE.txt", "LICENSE-model.txt", "LICENSE-voices.txt"]


def get_json(url):
    with urllib.request.urlopen(url) as r:
        return json.load(r)


def git_blob(data):
    return hashlib.sha1(b"blob %d\0" % len(data) + data).hexdigest()


def matches(data, sibling):
    lfs = sibling.get("lfs")
    if lfs:
        return hashlib.sha256(data).hexdigest() == lfs["sha256"]
    return git_blob(data) == sibling["blobId"]


def main():
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    catalog = {
        s["lfs"]["sha256"]: s["rfilename"]
        for s in get_json(f"{HF}/phonon-voices?blobs=true")["siblings"]
        if s["rfilename"].startswith("voices/") and s.get("lfs")
    }
    table = []
    for code, tag, repo in PACKS:
        name = f"phonon-{code}.zip"
        path = out / name
        if not path.exists():
            urllib.request.urlretrieve(f"{SOURCE}/{name}", path)
        model = {s["rfilename"]: s for s in get_json(f"{HF}/{repo}?blobs=true")["siblings"]}
        voices = []
        with zipfile.ZipFile(path) as z:
            for info in z.infolist():
                n = info.filename
                if n.endswith("/"):
                    continue
                data = z.read(info)
                if n in MODEL_FILES:
                    if not matches(data, model[n]):
                        sys.exit(f"{name}: {n} differs from {repo}")
                elif n.startswith("voices/") and n.endswith(".safetensors") and n.count("/") == 1:
                    source = catalog.get(hashlib.sha256(data).hexdigest())
                    if source is None:
                        sys.exit(f"{name}: {n} is not a gradium/phonon-voices voice")
                    voices.append(n[len("voices/"):-len(".safetensors")])
                elif n not in LICENSES:
                    sys.exit(f"{name}: unexpected file {n}")
            missing = [m for m in MODEL_FILES + LICENSES if m not in z.namelist()]
            if missing or not voices:
                sys.exit(f"{name}: missing {missing or 'voices'}")
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        table.append({"code": code, "locale": tag, "sha256": digest, "size": path.stat().st_size, "voices": voices})
        print(f"{name}: ok, {len(voices)} voices", file=sys.stderr)
    sys.stdout.reconfigure(encoding="utf-8")
    print(json.dumps(table, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
