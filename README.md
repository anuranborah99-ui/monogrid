# Monogrid

Native Android drum machine and groovebox. Plain Java, no libraries, one custom view, every sound calculated on the phone.

- Eight tracks, up to 64 steps, eight patterns, song chain. Rolls, notes, length, chance, timing and tone per step.
- Any track can swap its kit sound for one of 12 live instruments: hard kick, break slicer, acid, mono, poly, FM, organ, string, bell, voice, drone, chip. 60 presets, chords and arpeggios.
- Play screen: in-key keyboard, drum pads, recording into the pattern, 16 live effects, morphing between two stored mixes.
- Density, Motion, Colour and Space over the whole piece. 13 worlds to start from, plus random new ones.
- Eight full-screen visuals, 12 lessons for beginners, a tour, and an explanation for every control.
- Exports WAV, stems and MIDI to Music/Monogrid. Reads beats saved by every earlier version.

## Install
Open `Monogrid-2.0.apk` on the phone. It installs over earlier versions. If Samsung blocks it: Settings, Security and privacy, Auto Blocker, off.

## Build
See the top of `build.sh`. Updates must be signed with the same key. Raise versionCode in `AndroidManifest.xml` each time.

## Credits
Ideas, not code, from FM-1 community firmwares: Felucca, SLOOP, Skiff, JIANT FM, FMini-1, OberVave, X0X, LOAF BREAKER, CoralFlower, h1, AMB-1, FRASIL, Mutable Dreams, Guru-600.
The hand picture is adapted from Lucide (ISC licence).
