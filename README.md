# Phonon for Android

A system text-to-speech engine for Android built on **Phonon**, Gradium's neural voices that
run **offline**, on the phone itself. Once installed it shows up as a system TTS engine and works
with **TalkBack** and every app that speaks through Android's text-to-speech API.

- The `phonon-40m-multilingual` model and 107 voices of the catalog are **bundled in the APK**:
  nothing to download for Portuguese, English, Spanish, French and German.
- Fourteen more Portuguese (Brazil) voices, contributed by volunteers for this app only (see Licenses).
- Extra languages, downloaded from the app when wanted (about 100 MB each): Arabic, Dutch, Finnish,
  Hindi, Italian, Japanese, Korean, Norwegian, Polish and Swedish, each with its own Gradium model
  and voices. They are kept in this repository's `language-packs` release, and the app takes only
  files whose SHA-256 it pins (`scripts/verify-language-packs.py` checked each one against Gradium's
  on Hugging Face). Once downloaded they speak offline, on the lock screen too.
- Extra voices: add your own Phonon voice files (`.safetensors`), listening before you add them,
  and rename them, change their language or delete them. A voice made for another version of the
  model is taken too. Voice files and NVDA dictionaries can also be opened from a file manager or
  shared from another app.
- A speech dictionary, as in NVDA: say how a word should be read, with the same entry types as
  NVDA's, and import or export NVDA dictionary files (.dic).
- Punctuation and symbols read at NVDA's levels: none, some (the default), most or all. Numbers,
  amounts, e-mail addresses and links are left for the runtime, which reads them in context, with
  the symbols inside them named in each language. The symbol names of the five bundled languages
  were written for this app; the others come from Unicode CLDR (`scripts/generate-symbol-names.py`).
- Dates and times read in full in every language: 27/12/2026 as "27 de dezembro de 2026", 12:00 as
  "12 horas", and 12:02 as "12 e 2" or, if chosen, "12 horas e 2 minutos".
- Short phrases said again, as a screen reader often does, play at once from memory.
- Number processing, as other synthesizers offer it: digits can be read one by one, in pairs or
  in groups of three or four, and numbers can be written out in words in the voice's language, for when
  the model reads them wrong (for the downloaded languages, with Android's own ICU rules).
- The main screen holds only each language's default voice and a button to test it, the downloaded
  languages after the bundled ones. Managing voices, Extra languages, Settings and About are under
  More options.
- Speaks on the lock screen after a restart, before the first unlock.
- Letters, digits and symbols read on their own are spoken by name. Pauses can be shorter or longer.
- Languages: Portuguese (Brazil), English (UK, US and character voices), Spanish (Spain and
  Mexico), French and German, plus the ten extra languages above.
- The system and TalkBack speech rate and pitch work (through Sonic).
  Speed, pitch and volume can also be forced to a chosen value, whatever the system or the screen
  reader asks for.
- Emoji are read aloud by name in all fifteen languages.
- When it opens, the app looks for a new version on GitHub and offers to download and install it.
  Apart from that, it goes online only to download the extra languages you choose: speech is always
  made on the phone.
- While in use, the engine runs as a foreground service, so Android does not hold it to the slow
  processor cores with the screen locked. From Android 13 on this shows no notification. An option
  turns off battery optimization, for phones that still limit the engine.
- Changes in the app apply from the next utterance. The engine runs in its own process, so
  restarting it does not close the app.
- Speech stops instantly when interrupted, leading silence is trimmed, and each language has a
  selectable default voice.
- The interface follows the phone's language, in all fifteen languages Phonon speaks.
- When no app uses the engine any more (for example after choosing another engine), the model is
  unloaded to give its memory back.
- Needs Android 7 or later on a 64-bit ARM processor. The APK carries two builds of the native
  library, an optimized one (ARMv8.2, nearly every phone since 2019) and a compatible one, and
  picks one automatically.

## Install

1. Open this repository's **Releases** page on the phone and download the latest `.apk`.
2. Open the file and allow installing from unknown sources if Android asks.
3. Open the **Phonon** app once: on first use it prepares the model, which takes a few seconds.
4. In **Settings > Accessibility > Text-to-speech output** (the path varies by manufacturer),
   choose **Phonon** as the preferred engine. The app's settings have a button that opens that screen.

## How it is built

Everything runs in GitHub Actions (`.github/workflows/build.yml`):

1. Checks out Gradium's runtime, [gradium-ai/xn-ptts](https://github.com/gradium-ai/xn-ptts),
   at a pinned commit, and applies any patches in `patches/`.
2. Downloads the model and voice pack, kept as an asset of this repository's `model-pack`
   release (it is too large for git).
3. Seals the contributed voices, when it has them, into one encrypted file that only the native
   library of that same build opens, in memory and in an app signed with the same certificate.
   Then checks that the voices speak. The app ships the full-precision weights, as the computer
   versions do.
4. Builds `libptts_ffi.so` for arm64 with Rust and the Android NDK, in both variants.
5. Builds and signs the APK with Gradle.

Every push to `main` produces a dev APK as a workflow artifact. Running the workflow by hand with a
version number builds that version's APK, also as an artifact. Once it has been tested on a phone,
that same APK is published with `gh release create`, using `release-notes/<tag>.md` as its
description.

Signing uses the `KEYSTORE_B64`, `KEYSTORE_PASSWORD` and `KEY_ALIAS` secrets. Without them the
APK is signed with a throwaway key, and updates no longer install over the previous version.

## Licenses

- This app's code: MIT.
- Phonon runtime (gradium-ai/xn-ptts): MIT or Apache 2.0.
- **Models `gradium/phonon-40m-multilingual` and the `gradium/phonon-40m-<language>` ones of the
  extra languages: CC BY-NC 4.0, non-commercial use only.** This app may not be sold or used
  commercially while it uses those models.
- Voices `gradium/phonon-voices`: Apache 2.0.
- **The contributed Portuguese voices: all rights reserved, for use in this app only**
  (`licenses/CONTRIBUTED-VOICES.txt`). The MIT license above does not cover them. They are kept in
  a private repository and bundled only in official builds; a build from a fork has the other
  voices but not these.
- Sonic (Bill Cox), used for speed and pitch: Apache 2.0.
- Emoji and symbol names from [Unicode CLDR](https://cldr.unicode.org/)
  (`scripts/generate-emoji-tables.py`, `scripts/generate-symbol-names.py`), and number words and
  dates from ICU: Unicode License v3.

Full texts are in `licenses/`. Phonon is made by Gradium and builds on Kyutai's Pocket TTS and
Mimi. This is an independent project, not affiliated with Gradium. The voice-to-language list comes
from Andre Louis's Phonon add-on for NVDA, whose language packs are the ones re-hosted here
unchanged. The pause control, opening files from other apps, repeated phrases from memory and
dates read in full follow ideas from his [Phonon for Android](https://github.com/OnjLouis/phononAndroid) (MIT).
