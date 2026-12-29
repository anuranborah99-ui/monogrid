# Monogrid 4: how it fits together

A groovebox, synth and small studio for any Android screen. All sound is calculated or recorded by its owner: no samples included, no libraries, no network.
Somebody with no music knowledge must get great music out of it; a professional must not hit a ceiling. Calm Google-app look, never cartoonish.

## Rules for all code
- Java 8 language level with NO lambdas, method references, streams, String.join, List.of, `var`. (The dexer cannot convert them.) Anonymous classes are fine.
- One package `app.monogrid`, package-private classes, no libraries. Audio classes must not touch `android.*`.
- Audio thread: no allocation, no locks, no I/O, no boxing in any method that runs per block. Sample rate 48000 (`Synth.SR`), block 64 frames.
- Style: short, plain comments that say what a thing is for; compact code; no banner comments beyond `// ---- name ----`; no em-dashes in any text.
- User-visible words are plain English, sentence case, no abbreviations ("Resonance", not "Reso").
- Never copy code from GPL projects (Vital, Surge). Write from the maths.
- `Params.java` and `Project.java` are the contract.

## Classes
- `Params`: every track control, flat list, units and names
- `Project`: tracks, clips, notes, lanes, scenes, chords, timeline, saving
- `Migrate`: reads beats of versions 1 and 2
- `Wavetables`: band-limited tables, built once in the background
- `SynthTrack`: one synth instrument: voices, filters, envelopes, LFOs, matrix
- `FxRack`: the eight effects of one track
- `Drums`: library of synthesised drum sounds and kits
- `DrumTrack`: plays the eight pads of one drum track
- `StepsPart`: large steps for one drum on the Track page
- `ChopSheet`: cuts a recording into slices for the pads. `Take.set` marks slices that silence each other
- `MasterBus`: shared echo and reverb, tone, glue, width, loudness
- `Punch`: live performance effects on the finished mix
- `Theory`: scales, chords, chord naming, voice leading, refit
- `Maker`: writes clips: drums, bass, chords, melody, arp, texture; varies them
- `Styles`: whole starting projects by genre
- `Arranger`: scene variations and full song structures
- `Patches`: factory sounds, including the vintage gear
- `Engine`: clock, clips, song, automation, mixing

## Audio conventions
A block is 64 frames. `render` and `run` overwrite or change the left and right arrays they are given and report whether anything still sounds. Notes carry an id, so every key press ends its own note.

`beat` is the song position in quarter notes, as a double, at the first frame of the block. It keeps running when only live playing happens.

Loudness: one synth note at velocity 0.8, V_LEVEL 0.7 peaks near 0.35 to 0.5; a drum pad at level 0.75 near 0.7. Every factory patch is matched by RMS.

## Music classes
- `Theory` knows scales, chords, chord names, voice leading and how to move notes when chords change (`refit`).
- `Maker` writes a clip for one track and scene, and varies, fills or mangles an existing one. It returns a copy, never the original.
- `Styles.make(style, seed)` gives a finished project: tracks, sounds, mix, four scenes and a timeline.
- `Arranger.scene` derives a scene from another (build, drop, break, strip back, lift, fill). `Arranger.song` lays scenes out as a whole song.

## Factory sounds (Patches)
`Patches.NAMES`, `ABOUT`, `CATEGORY`, `static void load(Project.Track t, int i)`, `static int find(String name)`, `static int[] forRole(int role)`.
Styles refer to sounds by these names with `Patches.find`:
- Bass: Mini Bass, Mini Growl, Pedal Bass, Acid Saw, Acid Square, Acid Scream, One-Oh-One Bass, Odyssey Funk, Semi-Modular Grind, Chorus Sub Bass, Solid FM Bass, Slap FM Bass, Reese, Wide Reese, Neuro Growl, Wobble, Talking Bass, Hoover Bass, 808 Sub, Clean Sub, Donk, Rubber Bass, Synthwave Bass, Picked Bass, Upright Bass, Rumble, Drill Bass
- Keys: Tine Piano, Reed Piano, Clav, FM Piano, House Piano, House Organ, Jazz Organ, Gospel Organ, Rock Organ, Grand Piano, Toy Piano, Harpsichord, Melted Piano
- Pads: Chorus Pad, Eight-Voice Strings, String Machine, Vangelis Brass, Choir, Tape Flutes, Tape Strings, Fantasia, Wave Glass, Aurora, Ambient Works, Deep Drone, Dark Cloud, Shimmer Pad, Warm Pad, Breath Pad
- Leads: Mini Lead, Sync Lead, Supersaw, Trance Lead, Hoover, Pulse Lead, Sine Whistle, Theremin, Acid Lead, Screamer, Glide Lead, G-Funk Lead, Phonk Cowbell, Vocal Lead
- Plucks: Super Pluck, Trance Pluck, Dub Stab, House Stab, Rave Stab, Orchestra Hit, Koto, Harp, Nylon Guitar, Steel Guitar, Sitar, Pizzicato, Glass Pluck, Wave Pluck, Kalimba, Toy Pluck
- Brass and winds: Jump Brass, Eight-Voice Brass, Five-Voice Brass, Soft Brass, Trumpet, Saxophone, Flute, Violin, Cello
- Bells: Tubular Bells, FM Bell, Crystal, Gong, Steel Drum, Glockenspiel, Marimba, Vibraphone, Music Box, Celesta
- Chip: Pulse Chip, Chip Arp, Triangle Bass, SID Sync, SID Pad, Chip Lead
- Textures: Riser, Downer, Laser, Wind, Vinyl Dust, Radio, Swarm, Machine Room, Rain, Siren, Impact, Tape Hiss

Drum kits (Drums.KITS), in this order: 808, 909, 606, 707, Linn, Simmons, CR-78, Techno, Dubstep, Industrial, Synthwave, Trap, Hardcore, Lo-fi, Glitch, Break slices, Chip, World, Garage, Ambient. (The first five kits of version 2 live on as Techno, Dubstep, Industrial, Synthwave, Trap with the same eight sounds in the same order.)

Styles, in this order: Techno, Dubstep, Industrial, Synthwave, Trap, Acid, House, Deep house, Trance, Drum and bass, Jungle, Braindance, Ambient, Hardcore, Garage, Electro, Lo-fi, Chiptune, Cinematic, Phonk, Amapiano, Psytrance.

## Building and testing
`build.sh` compiles, dexes, aligns and signs with stock Debian tools. The engine tests run on a desktop JVM with `android.jar` on the classpath. The screen tests run the whole app in Robolectric.

## The screens
`StudioView` is the one Android view. It draws the frame (top bar, transport, navigation), the open page and a stack of bottom sheets, and routes touches. Pages and sheets extend `Screen` and draw themselves from scratch every frame through `Ui` in dp coordinates. Start with `Screen`, `Ui`, `Look` and `StudioView`.
- Pages: `SongScreen` (Scenes / Timeline), `NotesScreen`, `PlayScreen`, `SoundScreen`, `MixScreen`. A page gets about 360 x 560 dp in portrait and about 700 x 280 dp in landscape (navigation rail left, top bar and transport share one row), larger on tablets and foldables; small phones give 320 x 420. Every layout must work in all of these; scroll when space runs out.
- `v.track`, `v.scene` are the shared selection; `v.track()`, `v.clip()`, `v.project()`, `v.s` (Session), `v.s.engine`.
- Before a change: `v.s.snapshot()` once per gesture. After it: `v.s.touched()`. Big or surprising changes end with `v.sayUndo("...")`.
- Track controls are drawn with `v.knob`, `v.slider`, `v.fader`, `v.field`, `v.toggle`: dragging, fine drag, double-tap reset, long-press explanation, automation recording and modulation rings come for free.
- A hummed note may carry `Note.curve`, the way its pitch moves around the key, spread evenly over its length. `Engine` hands it to the voice; swing leaves such notes alone. `HumTest` covers it.
- Slow work (Patches.surprise, Hum.listen, Styles.make is fast enough) goes to `v.s.work.execute`, result back with `v.post`.
- Sheets: `v.open(new XxxSheet())`; lists: `v.choose(...)`; text input: `v.host.ask(...)`.

### Look and feel (modern Material like Google's own apps, never cartoonish, nothing oversized)
- Sizes: page margin 16, gaps 8 (2 to 4 inside a group), buttons 32 to 40 high, chips 32, list rows 48 to 58, icons 18 to 22, knob radius 17 to 22, corner radius 12 for cards, 8 for small boxes. Text through the Ui styles only.
- One FILLED element per page at most (the shell's play button already is one). Selected = `k.second`/`k.onSecond`. Colour means track identity or state, never decoration. Separate with surface levels (`k.low`, `k.container`, `k.high`, `k.highest`), not lines or shadows.
- Works in dark and light. No emoji, mascots, faces, gradients for show, or exclamation marks.
- Every icon-only control must be obvious or have a label. Sentence case.
- A person without music knowledge must understand the first level; depth sits one tap below (sheets, expanders), nothing is hidden behind unexplained gestures. Say gestures in small faint hint text where they matter.

## 3.1: one flow
Three places: Song, Track, Mix. `TrackScreen` joins small versions of NotesScreen, SoundScreen's macros and PlayScreen (`little` = draw only the core). Notes, Sound and Play remain pages (`StudioView.part`) that grow out of the Track page; `StudioView.back()` steps out again. The shell draws the track row for all of them. `IdeasSheet` holds everything generative; `IdeasSheet.next` picks the suggested step. Choosing a scene also launches it, and Play on the Song page starts whichever view is open.

## 3.2: no Ideas sheet, everything explained
`IdeasSheet` is gone. Its actions stand where they belong: the clip panel in Song, a row on the Track page (`SongScreen.ideas`), dice in the sound header, Export in the timeline tools. `NextStep` is the suggestion beside Add track. `SongScreen.append` puts a whole scene at the end of the timeline.
`Tour` is an overlay drawn over the page: pages mark places with `Ui.spot(name, box)` while they draw, `Tour.steps()` has the texts per page, built from the open song. The lit place stays usable; when the page changes, the tour follows. Pref `toured`. Words: track, clip, scene, block (a clip placed on the timeline), section. Never "part" for a clip.

## 4.0: recordings, connections, every screen
**Recordings.** `Samples` holds recordings in memory for the engine, `Library` keeps them as files in `samples/`, `Tape` records the app itself (faster than real time, or live), `Mic` records outside sound, `RecordSheets` has the pages. A recording has a number of its own; drum pads and synth oscillators refer to that number. `Session.prepare` loads what a song needs before the engine plays it.

**Connections.** `MidiLink` owns every device in both directions: notes, learned knobs, channels, clock. `MidiParser` turns bytes into messages, one parser per device. `MidiClock` turns incoming ticks into a tempo and a small correction (`Engine.follow`). `MidiDoor` is the MIDI device other apps see. The audio thread books outgoing events in `Engine.Outbox` with their exact frame; a sender thread adds the time at which that frame is heard and passes them on.

**Files.** `AudioFile` reads and writes sound through the phone's own codecs, `MidiFile` reads MIDI, `SongFile` reads and writes `.monogrid`, a zip with the song and its recordings. `Imports` receives files from the picker and from other apps. Everything from outside is untrusted: sizes, counts, numbers and names are limited before use.

**Background.** `Background` is a media playback service. It runs only while something plays or a MIDI connection needs it, and only when switched on.

**Screen sizes.** A page asks how much room it has, never which device it is on. Check new pages with `SizesTest` (text that collides or is cut, touch boxes that are too small) and `DeepTest` (every sheet, large text).

## 4.1: Synth and colour
Four places: Song, Track, Synth, Mix. Synth is `SoundScreen` with a track that is not a drum kit (`StudioView.synth()`); it hides drum tracks from the track row. A drum kit's sounds use the same page but belong to Track. `StudioView.openSynth` finds the right track.
Track colours are Material roles made in `Look`: `track` with `onTrack`, `trackBox` with `onTrackBox`, and `tint` for a row, card or empty box. They are chosen by lightness as the eye sees it (OKLCH), so all twelve look equally bright. `LookTest` checks the contrast of every pair.

Colours come from `Look.theme` (six themes, Graphite first) or `Look.set` (grown from the wallpaper or the song). A theme is one row of numbers: hue and strength of its surfaces, of its accent, and strength of the tracks. The lightness steps are shared, so a new theme only needs a row, a name and a line about it.

## 4.2: feedback
`Feedback` writes the text of a report, builds links to the forms in `.github/ISSUE_TEMPLATE`, and keeps the last crash in `noBackupFilesDir`: kinds of errors and places in the code, never messages, because those can hold names. The field names in the links are the ids in the forms; `FeedbackTest` checks that they match. Troubleshooting is the help topic "trouble" and `docs/TROUBLESHOOTING.md`; change both together.

## 4.5: one thing at a time, and sounds from outside
**Views.** Track, notes, play and sound are views of one place; the switch at the top of `StudioView` (`S_VIEW`) moves between them. Tools that are not needed all the time fold away (`ideas()`, the finer rows of `PlayScreen`). `TrackScreen.desk` decides when a window has room for several views at once; `MixScreen` and `SongScreen` ask for more room in the same way. Low windows have their own arrangement.

**Tutorials.** `StudioView.tips()` is the one switch for the tour and all hints.

**Start anywhere.** `Engine.startBar` is where the timeline starts. The marker in the ruler moves it, and a pause leaves it where the song stopped.

**Import.** `Pack` copies what was chosen into the cache and lists it, `PackSheet` lets a person hear and keep things. `Vital` reads the JSON of a preset and translates it into a `SynthTrack` patch: tables, warps, filters, envelopes, LFOs, effects and wires. Constants in `Vital.K` were tuned by comparing renders. What cannot be translated is named in `Sound.left`. An imported table is a recording with `Take.wave` cycles of 2048 samples, so saving, sharing and cleaning up work as for any recording. Names inside a pack are never used as paths, and every size and count has a limit. `ImportTest` includes broken and hostile files.
