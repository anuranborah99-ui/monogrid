# Monogrid

Native Android groovebox, synthesiser and small studio. Plain Java, no libraries, one custom view, every sound calculated on the phone.

- **Song**: a grid of tracks and scenes, and a timeline. "Next scene" writes a build, drop, break or fill from a scene; "Arrange for me" lays out a whole song. Curves for any control.
- **Track**: one page per player with its notes, its sound and something to play it on. Each part grows to the full page; the track row, the scene and what is heard stay the same everywhere.
- **Guide**: the question mark on every page explains it on the open song, one thing at a time. Beside Add track is always the next good step.
- **Notes**: drum grid and piano roll that only offers notes in key, with loudness, length, chance, repeats, timing and slides per note, automation lanes, and tools that write or vary a part.
- **Play**: keys, chord pads, Flow, drum pads and 16 live effects, all recordable. Hum a tune or beatbox and a song is built around it.
- **Sound**: wavetable synth with three oscillators, 14 warps, 9-voice unison, two filters (16 types), three envelopes, four drawable LFOs, a 16-wire matrix, four macros and eight effects in any order. 194 factory sounds, drum kits with their own editor.
- **Mix**: strips, master, and a balance stage where tracks are dragged closer or further away.
- 22 styles, ten lessons, an explanation for every control, five visuals.
- Exports 24-bit WAV, one file per track, and MIDI to Music/Monogrid. Opens beats saved by every earlier version.

`DESIGN.md` describes how the parts fit together.

## Install
Open `Monogrid-3.2.apk` on the phone. It installs over earlier versions. If Samsung blocks it: Settings, Security and privacy, Auto Blocker, off.
The microphone is used only for humming. The recording is analysed on the phone and not saved. The app has no internet permission.

## Build
See the top of `build.sh`. Updates must be signed with the same key. Raise versionCode in `AndroidManifest.xml` each time.

## Credits
Ideas, not code, from FM-1 community firmwares: Felucca, SLOOP, Skiff, JIANT FM, FMini-1, OberVave, X0X, LOAF BREAKER, CoralFlower, h1, AMB-1, FRASIL, Mutable Dreams, Guru-600.
The hand picture is adapted from Lucide (ISC licence).
