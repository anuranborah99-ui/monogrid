# Monogrid 3: how it fits together

A groovebox, synth and small studio for one phone (Galaxy S25, 360 x 780 dp). All sound is calculated: no samples, no libraries, no network.
Somebody with no music knowledge must get great music out of it; a professional must not hit a ceiling. Calm Google-app look, never cartoonish.

## Rules for all code
- Java 8 language level with NO lambdas, method references, streams, String.join, List.of, `var`. (The dexer cannot convert them.) Anonymous classes are fine.
- One package `app.monogrid`, package-private classes, no libraries. Audio classes must not touch `android.*`.
- Audio thread: no allocation, no locks, no I/O, no boxing in any method that runs per block. Sample rate 48000 (`Synth.SR`), block 64 frames.
- Style: short, plain comments that say what a thing is for; compact code; no banner comments beyond `// ---- name ----`; no em-dashes in any text.
- User-visible words are plain English, sentence case, no abbreviations ("Resonance", not "Reso").
- Never copy code from GPL projects (Vital, Surge). Write from the maths.
- `Params.java` and `Project.java` are the contract. Do not edit them; if something is missing, say so in your report.

## Classes
| Class | What |
|---|---|
| Params | every track control, flat list, units and names |
| Project | tracks, clips, notes, lanes, scenes, chords, timeline, saving |
| Migrate | reads beats of versions 1 and 2 |
| Wavetables | band-limited tables, built once in the background |
| SynthTrack | one synth instrument: voices, filters, envelopes, LFOs, matrix |
| FxRack | the eight effects of one track |
| Drums | library of synthesised drum sounds and kits |
| DrumTrack | plays the eight pads of one drum track |
| MasterBus | shared echo and reverb, tone, glue, width, loudness |
| Punch | live performance effects on the finished mix |
| Theory | scales, chords, chord naming, voice leading, refit |
| Maker | writes clips: drums, bass, chords, melody, arp, texture; varies them |
| Styles | whole starting projects by genre |
| Arranger | scene variations and full song structures |
| Patches | factory sounds, including the vintage gear |
| Engine | clock, clips, song, automation, mixing |

## Interfaces between audio classes (n is always 64; arrays may be longer)
```java
final class Wavetables {
    static final String[] NAMES;      // at least 40, index stored in patches, so append only
    static final String[] GROUPS;     // same length: "Basic", "Analog", "Digital", "Vocal", "Keys", "Harmonic", "Chip", "Noise"...
    static int find(String name);     // index, or 0
    static void prepare();            // builds everything, called once off the audio thread; until done voices use a plain saw
    static float[] frame(int table, float position); // 256 points for drawing, any thread, may allocate
}
final class SynthTrack {
    SynthTrack(long seed)
    void on(int offset, double pitch, float vel, int id, boolean slide, float y) // pitch in MIDI semitones incl. microtuning; vel 0..1; id names the note for off(); y 0..1 finger slide
    void off(int offset, int id)
    void slide(int id, float y)       // finger moved while held (Mod.SLIDE)
    void release()                    // let every note go
    void kill()                       // silence at once, click-free
    /** p: this block's control values (automation already applied). Overwrites l and r. Returns false when silent (arrays are then zero). */
    boolean render(Project.Track t, float[] p, float[] l, float[] r, double bpm, double beat)
    /** Applies matrix wires that point at effect controls to p in place. Called for drum tracks too. */
    void effectMods(Project.Track t, float[] p, double bpm, double beat)
    volatile int cap;                 // most unison voices per oscillator, lowered by the engine under load; default 9
    float lfo(int i)                  // last LFO value 0..1, for the screen
}
final class FxRack {
    /** Runs the switched-on effects in t.order on l and r in place. input: whether anything came in. Returns true while tails sound. */
    boolean run(int[] order, float[] p, float[] l, float[] r, double bpm, double beat, boolean input)
    void clear()
}
final class Drums {
    static final String[] NAMES;      // every sound, append only: "808 kick"...
    static final String[] PICTURES;   // same length, an existing key of Icons.ART ("KICK", "SNARE", "CLAP", "HAT", "OPEN HAT", "RIDE", "TOM", "RIM", "BELL"...)
    static final String[] KITS, KIT_ABOUT;
    static final int[][] KIT;         // eight sounds per kit
    static float[] get(int sound)     // finished mono sound or null if not rendered yet; safe on the audio thread
    static void need(int sound)       // renders and caches if missing; call off the audio thread
    static void load(Project.Track t, int kit) // sets all pad controls, t.patch = kit name, calls nothing slow
    static boolean cuts(int struck, int ringing) // closed hat silences open hat
}
final class DrumTrack {
    void on(int offset, int pad, float vel, int bend)
    void kill()
    boolean render(float[] p, float[] l, float[] r, float[] room) // overwrites l, r; adds pad sends to room
    final float[] peak                // per pad, written here, decayed by the screen
}
final class MasterBus {
    /** echo and room are the mono send busses. Everything ends up in l and r. m: Project.master with curves applied. */
    void run(float[] m, float[] l, float[] r, float[] echo, float[] room, double bpm, int n)
}
final class Punch {
    static final String[] NAMES; static final int COUNT = 16;
    volatile int live;                // bit per effect
    volatile float x, y;              // 0..1, position on the touch pad, used by the effects that sweep
    void run(float[] l, float[] r, int n, double bpm, double beat, boolean playing)
}
```
`beat` is the song position in quarter notes, as a double, at the first frame of the block. It keeps running when only live playing happens.

Loudness: one synth note at velocity 0.8, V_LEVEL 0.7 peaks near 0.35 to 0.5; a drum pad at level 0.75 near 0.7. Every factory patch is matched by RMS.

## Interfaces of the music classes
```java
final class Theory {
    static final int[][] SCALES;      // 0 chromatic, 1 minor, 2 phrygian, 3 dorian, 4 major, 5 minor pentatonic, then more (harmonic minor, mixolydian, lydian, major pentatonic, blues, locrian, hungarian, whole tone...)
    static final String[] SCALE_NAMES, SCALE_MOODS; // moods in plain words: "Dark", "Happy"
    static final int[][] CHORDS;      // semitones from the root: 0 major, 1 minor, then sus2, sus4, power, dim, aug, maj7, min7, dom7, maj9, min9, add9, min add9, 6, min6, min11, m7b5 ...
    static final String[] CHORD_NAMES;
    static final String[] KEYS;
    static Project.Chord diatonic(int degree, int size, int key, int scale, int steps) // size 3 triad, 4 seventh, 5 ninth
    static String name(Project.Chord c)            // "Am7"
    static int snap(int midi, int key, int scale)
    static int degreeNote(int degree, int key, int scale, int octave)
    static int[] voice(Project.Chord c, int[] previous, int centre, int voices) // smooth voice leading, MIDI notes
    static void refit(Project.Clip clip, Project.Chord[] was, Project.Chord[] now, int key, int scale) // moves notes with the chords
}
final class Maker {
    /** All 0..1. */
    static final class Feel { float energy = .5f, density = .5f, adventure = .3f; }
    static Project.Chord[] progression(Random r, int style, int key, int scale, float adventure)
    static Project.Clip make(Random r, Project p, int track, int scene, int style, Feel f)
    static Project.Clip vary(Random r, Project p, int track, int scene, float amount) // copy, never the original; recognisable
    static Project.Clip fill(Random r, Project p, int track, int scene)               // same clip with a fill at its end
    static Project.Clip acid(Random r, Project p, int scene, float density, float slides, float accents, float octaves, int steps)
    static Project.Clip euclid(Project.Clip c, int pad, int hits, int steps, int shift)
    static Project.Clip mangle(Random r, Project.Clip c, float amount)                // drill, ratchets, reorder: the Aphex button
}
final class Styles {
    static final String[] NAMES, ABOUT, PICTURES; static final int[] COLOURS;
    static Project make(int style, long seed)      // finished, playable: tracks, sounds, mix, 4 scenes with clips and chords, and a song timeline
    static Project surprise(long seed)
}
final class Arranger {
    static final String[] MOVES;                   // "Build", "Drop", "Break", "Strip back", "Lift", "Fill"
    static void scene(Random r, Project p, int from, int to, int move)
    static final String[] FORMS;                   // "Short", "Club", "Song", "Slow burn"
    static void song(Random r, Project p, int form) // writes blocks, marks and curves from the scenes in use
}
```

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

## Building
`. ~/env.sh` sets ANDROID_JAR. Classes depend on each other, so while working compile only what you need into your own directory:
`javac -nowarn --release 8 -Xlint:-options -cp $ANDROID_JAR -d /tmp/yourname <files>`. Stubs of missing classes may live in your own /tmp directory, never in src. Tests run on the desktop JVM with $ANDROID_JAR on the classpath (gives org.json). Do not commit. The old version is in ~/v2src for reference.

## The screens
`StudioView` is the one Android view. It draws the frame (top bar, transport, navigation), one of five pages and a stack of bottom sheets, and routes touches. Pages and sheets extend `Screen` and draw themselves from scratch every frame through `Ui` in dp coordinates. Read Screen.java, Ui.java, Look.java, StudioView.java, Sheets.java, Recorder.java, Session.java before writing one.
- Pages: `SongScreen` (Scenes / Timeline), `NotesScreen`, `PlayScreen`, `SoundScreen`, `MixScreen`. A page gets about 360 x 560 dp in portrait and about 700 x 280 dp in landscape (navigation rail left, top bar and transport share one row), larger on tablets and foldables; small phones give 320 x 420. Every layout must work in all of these; scroll when space runs out.
- `v.track`, `v.scene` are the shared selection; `v.track()`, `v.clip()`, `v.project()`, `v.s` (Session), `v.s.engine`.
- Before a change: `v.s.snapshot()` once per gesture. After it: `v.s.touched()`. Big or surprising changes end with `v.sayUndo("...")`.
- Track controls are drawn with `v.knob`, `v.slider`, `v.fader`, `v.field`, `v.toggle`: dragging, fine drag, double-tap reset, long-press explanation, automation recording and modulation rings come for free.
- Slow work (Patches.surprise, Hum.listen, Styles.make is fast enough) goes to `v.s.work.execute`, result back with `v.post`.
- Sheets: `v.open(new XxxSheet())`; lists: `v.choose(...)`; text input: `v.host.ask(...)`.

### Look and feel (the owner's words: modern Material like Google's own apps, never cartoonish, nothing oversized)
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
