# Monogrid

A step-grid drum machine for Android phones, with a pixel dungeon guide called Tick who teaches music from zero.
Works offline, asks for no permissions, has no ads or accounts.

## Install

1. Open `Monogrid-1.1.apk` on the phone and allow installs when asked.
2. If Samsung's Auto Blocker stops it: Settings > Security and privacy > Auto Blocker, turn it off, install, turn it back on.

Later versions install over this one and keep your beats.

## New to music?

Tap **?** then **QUESTS**. Twelve short lessons take you from a single kick to a finished, exported song.
**TOUR** shows where everything is. **EXPLAIN** describes any control you tap, without changing anything.

## The screen

| Part | What it does |
|---|---|
| Grid | Eight sounds by 16 steps. Tap a picture to select that sound, hold it to mute. |
| Keys | Tap to add or remove a hit, drag across to paint, drag up or down for level, hold for more. |
| Hold a step | Level, roll, note, chance and timing. |
| 1 / + / + / + | Pages of 16 steps, up to 64. |
| SOUND | Volume, pitch, decay, pan, filter, drive, delay and reverb per sound. |
| FX | Swing, filter, drive, duck (sidechain), delay and room for the whole mix. |
| LIVE | Hold pads for repeats, reverse, tape stop, crush, echo out, filter sweeps and fills. Tap tempo and Evolve are here too. |
| SONG | Patterns A to H, copy and paste, song order, export. |
| GEN | New beat, new tune, even spread, humanise, nudge, scale. |
| Waveform | Tap it for full-screen visuals: shapes (each sound drawn on a rhythm clock; tap a sound to see it alone), dungeon, orbit, highway, ripple, scope. |

Turn the phone sideways to tap steps straight on the grid.

## Export

WAV (48 kHz, 16-bit stereo), stems (one WAV per sound) or MIDI, saved to Music/Monogrid and shareable.

## Building

`build.sh` lists what it needs. Every sound is synthesised in `Synth.java`; there are no samples. Sign updates with the
same key or they will not install over the old app. Font: Departure Mono, SIL Open Font License.
