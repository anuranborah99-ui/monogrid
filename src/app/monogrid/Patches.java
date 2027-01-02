package app.monogrid;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Factory sounds. Each one is a line of text: "Name|About|recipe". A recipe is a list of parts, split by semicolons:
 * <pre>
 * A B C      oscillator: wave@position, then o octave, s semitone, f cents, *2.76 ratio, l level, u unison, d detune, b blend, w width,
 *            p pan, r random phase, or a warp with its amount (sync.4 fm.3 ...)
 * sub noise  sub: shape, o octave, l level. noise: l level, c colour -1 to 1, t length in ms
 * F G        filters one and two: type, c cutoff in Hz, r resonance, d drive, e envelope in octaves, k key follow, m mix. "side" puts them side by side
 * E1 E2 E3   envelopes: attack, hold, decay in ms, sustain 0 to 1, release in ms
 * L1 to L4   LFO: shape, r speed in Hz or t cycle in steps, f fade in ms, note or once. draw: joins its points, step: holds them
 * squeeze    puts the compressor in front of the drive
 * V          mono or legato, g glide in ms, v voice limit, z analog drift, y velocity, tr transpose
 * drive ...  effects by name: type first, then the letters listed in LETTERS. Equaliser and gain in decibels
 * {@literal @}l1        wires from a source: e1 to e3, l1 to l4, vel, key, rnd, slide
 * 1 to 4     macro: name, where it rests, then its wires
 * out pre    loudness trim in decibels behind and before the effects, found by measuring
 * </pre>
 * The sound is as written while macros rest and velocity is 80. Amounts of wires are in octaves for filters and speeds, semitones for
 * pitch, cents for fine tuning, decibels for the equaliser, and plain 0 to 1 for the rest.
 */
final class Patches {
    static final String[] CATEGORIES = {"Bass", "Keys", "Pads", "Leads", "Plucks", "Brass and winds", "Strings", "Bells", "Chip", "Textures"};
    private static final int BASS = 0, KEYS = 1, PADS = 2, LEADS = 3, PLUCKS = 4, WINDS = 5, STRINGS = 6, BELLS = 7, CHIP = 8, TEXTURES = 9;

    // ---- the sounds, one block for each category ----

    private static final String[] BASS_SOUNDS = {
        "Mini Bass|In the style of a 1970 Minimoog|"
            + "A saw; B saw o1 f7 l.6; C pw@.15 o-1 l.48; F lad24 c420 r.12 d.3 e2.6 k.35; E1 2 0 600 .75 120; E2 1 0 350 .12 120; V mono g30; "
            + "drive warm a.25; eq c30; @vel F.c1; 1 Brightness .4 F.c3; 2 Punch .4 F.e2.5 E2.d.1; 3 Dirt .3 drive.a.6 F.d.3; "
            + "4 Glide .2 glide.35; out-6.0",
        "Mini Growl|A Minimoog pushed hard, with the filter snarling on every note|"
            + "A saw l.8; B saw f-9 l.7; C saw o-1 f5 l.45; F lad24 c300 r.42 d.62 e3.4 k.4; E1 2 0 900 .8 110; E2 6 0 520 .25 160; V mono g45; "
            + "drive tube a.45 t.1; eq c30 h2; @vel F.c1.4 F.d.2; 1 Brightness .35 F.c3; 2 Growl .45 F.r.5 F.d.4; 3 Dirt .45 drive.a.6; "
            + "4 Detune .3 A.f12 B.f-14; out-4.7",
        "Pedal Bass|In the style of 1976 Taurus bass pedals|"
            + "A asaw@.2 l.8; B asaw@.2 f8 l.8; F lad24 c500 r.08 d.35 e1 k.2; E1 8 0 1500 .85 420; E2 12 0 900 .4 400; V mono g60 z.25; "
            + "drive warm a.2; eq l2; verb room s.4 m.03; @vel F.c.6; 1 Brightness .4 F.c2.6; 2 Beating .35 A.f-8 B.f8; 3 Drive .2 drive.a.6; "
            + "4 Tail .3 E1.r.3; out-10.9",
        "Acid Saw|In the style of a 1982 TB-303 on its saw wave|"
            + "A asaw@.15 l.85; F acid c480 r.8 d.2 e2.6 k0; E1 3 0 3000 0 12; E2 2 0 420 0 420; V legato g60 y.4; drive warm a.3; eq c35; "
            + "echo 1/8. f.35 t-.3 m.05; @vel F.e1.2; 1 Cutoff .35 F.c3; 2 Squelch .55 F.r.4 F.e2.4; 3 Decay .4 E2.d.45; 4 Dirt .25 drive.a.7; "
            + "out-.8",
        "Acid Square|In the style of a 1982 TB-303 on its square wave|"
            + "A Acid_square@.35 l.85; F acid c420 r.84 d.15 e2.9 k0; E1 3 0 3000 0 12; E2 2 0 650 0 650; V legato g60 y.4; drive warm a.18; "
            + "eq c35; echo 1/8. f.35 t-.3 m.06; @vel F.e1.2; 1 Cutoff .35 F.c3; 2 Squelch .55 F.r.36 F.e2.4; 3 Decay .5 E2.d.45; "
            + "4 Dirt .15 drive.a.8; out-1.1",
        "Acid Scream|A TB-303 with the resonance up and a fuzz pedal behind it|"
            + "A asaw@.1 l.9; F acid c560 r.9 d.5 e3 k.1; E1 3 0 3000 0 14; E2 2 0 900 0 900; V legato g60 y.35; drive hard a.62 t.1; "
            + "eq c45 m-2 f600 h-2; echo 1/8. f.4 t-.2 m.08; @vel F.e1.4; 1 Cutoff .35 F.c2.6; 2 Squelch .6 F.r.3 F.e2; 3 Decay .55 E2.d.45; "
            + "4 Fuzz .5 drive.a.6 drive.t.3; out-2.1",
        "One-Oh-One Bass|In the style of a 1982 SH-101|"
            + "A saw l.62; B pw@.2 l.66; sub sq o-1 l.42; F low24 c590 r.32 d.12 e2.7 k.4; E1 2 0 420 .35 60; E2 2 0 300 .08 80; L1 tri r.7; "
            + "V mono g18; eq c32; @l1 B.x.16; @vel F.c.8; 1 Brightness .4 F.c3; 2 Snap .4 F.e2.6 F.r.2; 3 Pulse_width .3 B.x.5; "
            + "4 Sub .5 sub.l.6; out-.4",
        "Odyssey Funk|In the style of a 1972 ARP Odyssey|"
            + "A saw sync.26 l.72; B pw@.35 l.55; F lad12 c620 r.45 d.35 e2.6 k.4; G high12 c70 r.1; E1 2 0 380 .45 70; E2 3 0 240 .1 90; "
            + "V mono g40; drive warm a.25; phaser r.35 d.6 f.35 c700 m.18; @e2 A.a.22; @vel F.c1.2; 1 Brightness .4 F.c2.8; "
            + "2 Quack .4 F.r.35 F.e2; 3 Sync .3 A.a.45; 4 Phaser .4 phaser.m.45; out-4.3",
        "Semi-Modular Grind|In the style of a 1978 MS-20, one filter screaming into the next|"
            + "A saw l.8; B pw@.55 o-1 l.6; F high12 c65 r.45 k.3; G scream c830 r.72 d.45 e2.4 k.4; E1 2 0 700 .7 90; E2 4 0 420 .3 120; "
            + "V mono g25; drive hard a.25; @vel G.c1; @e2 F.c.8; 1 Brightness .4 G.c2.6; 2 Scream .5 G.r.45 G.d.35; 3 Low_cut .2 F.c2.2; "
            + "4 Dirt .25 drive.a.65; out-9.3",
        "Chorus Sub Bass|In the style of a 1984 Juno-106, sub and chorus|"
            + "A saw l.55; B pw@.1 l.55; sub sq o-1 l.52; F low24 c780 r.12 e1.3 k.4; E1 4 0 900 .8 160; E2 3 0 500 .25 200; L1 tri r.6; "
            + "V mono g20; chorus one r.5 d.45 m.5; eq c30; @l1 B.x.22; @vel F.c.7; 1 Brightness .4 F.c3; 2 Chorus .6 chorus.d.5 chorus.m.35; "
            + "3 Sub .5 sub.l.6; 4 Pluck .3 F.e3 E1.s-.5; out-4.5",
        "Solid FM Bass|In the style of a 1986 four-operator FM bass, the house favourite|"
            + "A sin fm.33 l.85; B sin l0; C sin o1 self.45 l.28; E1 1 0 520 .55 70; E2 1 0 330 .15 90; V mono; drive warm a.2; "
            + "@e2 A.a.32 C.l.3; @vel A.a.14; 1 Brightness .4 A.a.35; 2 Click .4 C.l.5; 3 Length .4 E1.s.7 E1.d.3; 4 Warmth .2 drive.a.6; "
            + "out-5.2",
        "Slap FM Bass|In the style of a 1983 DX7 slap bass|"
            + "A sin fm.24 l.8; B sin *3 fm.1 l.12; C sin *1 l0; noise l.20 c.4 t14; E1 1 0 700 .25 60; E2 0 0 240 .05 90; E3 0 0 55 0 40; "
            + "V mono; comp punch a.35; eq m2 f1600 h2; @e2 A.a.42; @e3 B.l.4; @vel A.a.22 B.l.3; 1 Brightness .4 A.a.32 eq.h5; "
            + "2 Slap .5 B.l.5 noise.l.3; 3 Length .3 E1.s.7 E1.d.25; 4 Chorus 0 chorus.m.5; chorus one r.7 d.3 m0; out-3.0",
        "Reese|Two detuned saws rolling against each other over a clean sub|"
            + "A saw f-9 l.72; B saw f9 l.72; sub sine o0 l.42; F low24 c780 r.1 d.15 k.3; E1 8 0 900 .95 160; L1 drift r.35; V mono g50 z.3; "
            + "drive warm a.25; eq c30; @l1 F.c.7; @vel F.c.7; 1 Movement .4 F.c2.6 L1.r2; 2 Detune .4 A.f-22 B.f22; 3 Dirt .25 drive.a.65; "
            + "4 Sub .5 sub.l.6; out-7.9",
        "Wide Reese|A stereo drum and bass Reese with notches sliding through it|"
            + "A saw u3 d.42 w.9 l.72; B Reese@.3 l.55; sub sine o0 l.5; F low24 c1100 r.08 k.3; G notch c600 r.05 k.2; E1 8 0 900 .95 180; "
            + "L1 sine r.22; L2 drift r.5; V mono g55 z.3; drive tube a.35; chorus wide r.35 d.5 m.5; comp multi a.25; @l1 B.x.28; @l2 G.c1.2; "
            + "@vel F.c.5; 1 Movement .4 G.c2.4 F.c2 L1.r2.5; 2 Detune .45 A.d.4; 3 Dirt .35 drive.a.6; 4 Width .5 chorus.m.6 A.w.4; out-5.0",
        "Neuro Growl|Modern drum and bass growl: FM, notches and heavy compression|"
            + "A Neuro@.3 fm.3 l.8; B sin l0; sub sine o0 l.45; F band c640 r.28 d.3 k.1 m.75; G notch c1400 r.1 k.1; E1 3 0 900 .95 90; "
            + "L1 draw:0,.8,.35,1,.5,.9,.2 t8; L2 sine r.33; V mono g40; drive tube a.4; phaser r.3 d.6 f.3 c900 m.25; comp multi a.55; eq c32; "
            + "@l1 F.c1.6 A.x.35 A.a.16; @l2 G.c1.3; @vel F.c.6; 1 Movement .4 F.c3 A.x.5; 2 Growl .45 A.a.45; 3 Speed .4 L1.r6; "
            + "4 Dirt .4 drive.a.5; out-3.8",
        "Wobble|The dubstep wobble, locked to the beat|"
            + "A saw l.75; B sqr f8 l.55; C saw o1 f-8 l.35; sub sine o0 l.48; F lad24 c220 r.35 d.35 k.2; E1 3 0 900 1 60; L1 sine t4; "
            + "V mono g30; drive tube a.45; comp multi a.35; eq c30; @l1 F.c2.3; @vel F.c.5; 1 Depth .5 F.c2.2; 2 Wobble_speed .5 L1.r8; "
            + "3 Dirt .4 drive.a.55; 4 Bite .35 F.r.5 comp.a.5; out-5.3",
        "Talking Bass|A bass that says yah and yoh with a vowel filter|"
            + "A saw l.8; B pw@.5 f6 l.6; sub sine o0 l.45; F vow c330 r.6 d.35 k0; G low12 c5500 k.1; E1 5 0 900 .95 80; "
            + "L1 draw:0,.15,.6,1,.8,.4,.1 t8; V mono g40; drive tube a.35; comp multi a.3; @l1 F.c2.6; @vel F.c.6; 1 Vowel .3 F.c3.4; "
            + "2 Speed .4 L1.r6; 3 Throat .55 F.r.5; 4 Dirt .35 drive.a.6; out-3.4",
        "Hoover Bass|The rave hoover an octave down, in the style of a 1985 Alpha Juno|"
            + "A Rave_hoover@.3 u3 d.4 l.7; B pw@.3 o1 l.4; C saw l.5; F low24 c2300 r.05 k.3; E1 4 0 900 .9 150; E2 0 0 260 0 100; L1 tri r5.2; "
            + "V mono g70; chorus two r.55 d.7 m.5; drive warm a.25; eq c35; @l1 A.x.3 B.x.3; @e2 pitch4; @vel F.c.6; 1 Brightness .4 F.c2.4; "
            + "2 Detune .4 A.d.45; 3 Dive .35 E2.d.4; 4 Dirt .25 drive.a.6; out-5.4",
        "808 Sub|In the style of a long, tuned TR-808 kick|"
            + "A sin l.95; B sin fm0 *2 l0; E1 1 0 2600 0 180; E2 0 0 55 0 40; V legato g80 y.4; drive warm a.44 t-.1; @e2 pitch16; "
            + "@vel drive.a.1; 1 Brightness .3 drive.a.6 drive.t.5; 2 Click .4 E2.d.28; 3 Length .5 E1.d.35; 4 Harmonics 0 B.l.62; out-7.5",
        "Clean Sub|A plain, solid sub that stays out of the way|"
            + "A tri l.85; F low12 c260 r0 e.6 k.6; E1 5 0 900 .95 90; E2 2 0 180 .2 90; V mono g25 z.02 y.35; eq c26; @vel F.c.4; "
            + "1 Brightness .3 F.c2.6; 2 Warmth 0 B.l.5; B saw l0; 3 Punch .2 F.e2.5; 4 Length .5 E1.r.35; out-6.2",
        "Donk|The bouncy northern bass: a short hollow FM knock|"
            + "A sin fm.2 l.85; B sin o1 l0; C sin *3 l.1; E1 0 0 330 0 60; E2 0 0 120 0 60; E3 0 0 38 0 30; V mono; drive hard a.25; "
            + "comp punch a.3; @e2 A.a.5; @e3 pitch10 C.l.45; @vel A.a.16; 1 Brightness .4 A.a.5; 2 Knock .5 C.l.5; 3 Length .35 E1.d.3; "
            + "4 Space .15 verb.m.2; verb room s.35 m.03; out-1.6",
        "Rubber Bass|Round and elastic, bending into every note|"
            + "A Sine_to_square@.42 l.75; B sin fm0 l.42; C sin *2 l0; F lad24 c530 r.52 d.25 e2.7 k.5; E1 6 0 520 .5 90; E2 16 0 260 .1 100; "
            + "E3 0 0 110 0 60; V mono g70 z.15; @e3 pitch-3; @e2 B.a.28; @vel F.c1; 1 Brightness .4 F.c2.8; 2 Stretch .45 E3.d.35 glide.2; "
            + "3 Bounce .4 F.r.4 F.e1.5; 4 Width 0 chorus.m.5; chorus one r.6 d.35 m0; out-4.7",
        "Synthwave Bass|Tight eighties octave bass with chorus|"
            + "A saw u2 d.22 w.5 l.72; B pw@.12 l.5; sub sq o-1 l.35; F lad24 c670 r.16 d.2 e2.6 k.4; E1 2 0 420 .55 90; E2 2 0 260 .15 110; "
            + "V mono; chorus two r.5 d.4 m.35; drive warm a.2; verb plate s.3 m.04; eq c32; @vel F.c1; 1 Brightness .4 F.c3; "
            + "2 Pluck .4 F.e2.4 E1.s-.4; 3 Width .4 chorus.m.5 A.w.5; 4 Drive .2 drive.a.6; out-2.0",
        "Picked Bass|An electric bass guitar played with a pick|"
            + "A Plucked_string@.72 l.85; B Plucked_string@.9 o1 l.0; noise l.42 c.35 t9; F low12 c1500 r.12 e1.6 k.4; E1 1 0 3200 0 70; "
            + "E2 1 0 600 .1 90; E3 0 0 160 0 60; V mono z.06; drive tube a.25; comp smooth a.4; eq l1 m2 f900; @e3 B.l.45; "
            + "@vel F.c1.2 noise.l.2; 1 Brightness .4 F.c2.6 A.x.2; 2 Pick .4 noise.l.35 B.l.35; 3 Amp .3 drive.a.6; 4 Damping .3 E1.d-.35; "
            + "out-4.5",
        "Upright Bass|A plucked double bass in a small room|"
            + "A Plucked_string@.25 l.85; B sin l.4; noise l.45 c-.55 t22; F low12 c870 r.1 e1.3 k.5; E1 7 0 1500 0 110; E2 4 0 260 .1 110; "
            + "E3 0 0 70 0 60; V mono g25 z.1; eq l2 m3 f320 h-3; verb room s.4 t-.2 m.07; @e3 pitch-.6; @vel F.c1.3; 1 Brightness .4 F.c2.6; "
            + "2 Finger .4 noise.l.45; 3 Length .5 E1.d.3; 4 Room .3 verb.m.22; out-7.6",
        "Rumble|The rolling low cloud under a techno kick|"
            + "A sin f-6 l.8; B sin f8 l.55; noise l.34 c-.93; F low24 c150 r.05 k.5; E1 60 0 900 .9 260; L1 draw:.15,.35,.7,1,.9,.6 t4; "
            + "V mono g40 y.3 z.4; drive warm a.5; verb room s.45 t-.7 m.2; eq c28 h-6; @l1 lev.35; 1 Brightness .3 F.c2.2; "
            + "2 Pump_speed .5 L1.r7; 3 Grit .4 drive.a.5; 4 Space .4 verb.m.35 verb.s.3; out-6.3",
        "Drill Bass|A sliding drill 808 with a hard front|"
            + "A sin l.95; B tri o1 l.14; E1 1 0 2200 .25 120; E2 0 0 70 0 40; V legato g130 y.35; drive hard a.5 t-.05; comp punch a.25; "
            + "eq c28; @e2 pitch19 B.l.3; @vel drive.a.12; 1 Brightness .3 drive.a.5 drive.t.4; 2 Slide .5 glide.35; 3 Knock .4 B.l.4 E2.d.2; "
            + "4 Length .5 E1.d.3 E1.s.4; out-5.7",
        "Log Drum|The amapiano log drum: a wooden knock that growls as it falls|"
            + "A sin fm.27 l.9; B sin l0; C sin o1 self.3 l.12; E1 1 0 750 0 110; E2 0 0 210 0 100; E3 0 0 60 0 40; V mono g45; "
            + "drive tube a.4 t-.1; comp punch a.35; @e3 pitch9 C.l.45; @e2 A.a.34; @vel A.a.2; 1 Brightness .4 A.a.34; "
            + "2 Knock .45 C.l.4 E3.d.15; 3 Length .4 E1.d.3; 4 Growl .35 drive.a.5; out-3.0",
        "Distorted 808|A phonk 808 clipped until it buzzes|"
            + "A sin l.95; B sin o1 l.2; E1 1 0 2400 0 120; E2 0 0 60 0 40; V legato g70 y.3; drive hard a.72 t.15; eq l2 h-3 c30; "
            + "comp smooth a.3; @e2 pitch22; @vel drive.a.08; 1 Brightness .4 drive.t.9 eq.h8; 2 Fuzz .5 drive.a.35; 3 Length .5 E1.d.3; "
            + "4 Knock .4 E2.d.25; out-6.3",
        "Tear-Out Bass|Heavy dubstep tear: ripped waves over a sub|"
            + "A Tear_out@.35 u2 d.2 w.5 l.8; B Monster@.3 l.5; sub sine o0 l.5; F scream c900 r.4 d.25 k.15; E1 2 0 900 1 60; "
            + "L1 draw:.1,1,.4,.75,.2,.6 t4; L2 step:0,.6,.3,1,.15,.8,.5,.35 t16; V mono g25; drive hard a.4; comp multi a.55; eq c32 m-2 f420; "
            + "@l1 F.c1.8 A.x.35; @l2 B.x.5; @vel F.c.4; 1 Movement .4 F.c2.2 A.x.3; 2 Speed .5 L1.r8; 3 Bite .4 F.r.4 F.d.35; "
            + "4 Dirt .4 drive.a.45; out-6.3",
        "Yoi Bass|A rubbery vowel growl that opens on every note|"
            + "A Talking@.1 l.8; B Growl@.2 l.5; sub sine o0 l.48; F low24 c2600 r.1 k.2; E1 3 0 900 .95 80; L1 draw:0,.2,.75,1,.7,.3 t4 note; "
            + "V mono g60; drive tube a.35; comp multi a.45; phaser r.4 d.4 f.3 c1100 m.15; @l1 A.x.55 B.x.4 F.c.9; @vel F.c.5; "
            + "1 Movement .3 A.x.35 F.c2; 2 Speed .4 L1.r7; 3 Dirt .35 drive.a.55; 4 Sub .5 sub.l.6; out-4.3",
        "Metal Growl|Ring modulation and FM, like machinery being torn|"
            + "A FM_metal@.25 ring.45 l.8; B saw *2 l0; C saw l.4; sub sine o0 l.5; F band c900 r.15 d.35 k.2 m.7; E1 2 0 900 .95 70; L1 tri t8; "
            + "L2 drift r3; V mono g30; drive fold a.22; comp multi a.5; eq c32 h-2; @l1 F.c1.3 A.x.25; @l2 A.a.2; @vel F.c.5; "
            + "1 Movement .4 F.c2.2 A.x.4; 2 Metal .45 A.a.5; 3 Speed .4 L1.r6; 4 Fold .3 drive.a.4; out-5.6",
        "Garage Organ Bass|The hollow organ bass of UK garage and bassline|"
            + "A sin fm0 l.75; B sin *2 l.48; C sin *3 l.38; noise l.14 c.3 t8; E1 1 0 420 .4 60; E2 0 0 140 0 60; V mono; drive warm a.25; "
            + "eq c30; verb room s.3 m.03; @e2 C.l.3 B.l.2; @vel C.l.2; 1 Brightness .4 C.l.5 drive.t.4; 2 Knock .4 E2.d.25; 3 Length .4 E1.s.6; "
            + "4 Warp 0 A.a.4; out-2.2",
        "Fretless Bass|A singing fretless with a slide into the note|"
            + "A Plucked_string@.35 l.75; B Double_reed@.1 l.3; C sin l.35; F low12 c1060 r.22 e1 k.5; E1 14 0 2600 .3 140; E2 25 0 700 .3 160; "
            + "E3 0 0 130 0 80; L1 sine r5 f600 note; V mono g90 z.15; chorus one r.45 d.35 m.3; comp smooth a.35; verb room s.4 m.05; "
            + "@l1 pitch.12; @e3 pitch-1.2; @vel F.c1; 1 Brightness .4 F.c2.4; 2 Vibrato .35 L1.f-.5; 3 Slide .4 E3.d.3; 4 Chorus .5 chorus.m.4; "
            + "out-4.9",
        "Slap Bass|Thumb and pop on a funk bass guitar|"
            + "A Plucked_string@.88 l.85; noise l.53 c.55 t7; B Clav@.6 o1 l0; F low12 c2200 r.18 e2.4 k.4; E1 0 0 1500 0 60; E2 0 0 130 .08 70; "
            + "E3 0 0 90 0 40; V mono z.05; squeeze; comp punch a.55; eq l3 m-4 f550 h4; @e3 B.l.55; @vel F.c1.3 noise.l.25; drive warm a.18; "
            + "1 Brightness .4 F.c2.2 eq.h6; 2 Pop .4 B.l.45 noise.l.3; 3 Length .4 E1.d.3; 4 Chorus 0 chorus.m.45; chorus one r.7 d.3 m0; "
            + "out.5",
        "Electro Bass|Robotic square bass for electro and breakdance beats|"
            + "A apw@.1 sync0 l.75; B sqr o1 f-6 l.4; F lad24 c450 r.55 d.25 e3 k.5; E1 1 0 260 .3 50; E2 1 0 170 0 60; V mono; drive warm a.25; "
            + "eq c32; echo 1/16 f.2 t-.3 m.05; @vel F.c1; 1 Brightness .4 F.c2.8; 2 Zap .5 F.r.4 F.e2.6; 3 Length .35 E1.s.7 E2.d.2; "
            + "4 Sync 0 A.a.4; out.2",
        "Psy Bass|The clicking sixteenth-note bass of psytrance|"
            + "A saw l.88; F lad24 c420 r.12 d.3 e4.2 k.5; E1 0 0 210 .15 22; E2 0 0 95 0 30; E3 0 0 14 0 20; V mono y.2 z0; drive warm a.2; "
            + "comp punch a.25; eq c34 l1; @e3 pitch12; @vel F.c.6; 1 Brightness .4 F.c2.4; 2 Click .45 F.e3.5; 3 Length .35 E1.d.25 E1.s.4; "
            + "4 Dirt .2 drive.a.6; out-1.3",
        "Foghorn Bass|A huge blaring horn for jump-up drum and bass|"
            + "A saw l.75; B pw@.6 f10 l.65; sub sine o0 l.45; F low24 c550 r.45 d.4 e2.3 k.2; E1 25 0 900 1 140; E2 110 0 700 .55 200; "
            + "E3 0 0 180 0 80; V mono g110; drive tube a.5; comp multi a.35; verb room s.5 m.06; eq c32; @e3 pitch-2; @vel F.c.6; "
            + "1 Brightness .4 F.c2.4; 2 Blare .45 F.r.35 F.e1.6; 3 Scoop .4 E3.d.35; 4 Dirt .4 drive.a.5; out-5.3",
        "Squelch Sub|A deep sub with a wet blip on top|"
            + "A sin l.85; B Resonance@.25 l.55; F lad12 c1100 r.3 e1.5 k.5; E1 3 0 900 .8 90; E2 1 0 260 0 90; V mono g50; drive warm a.2; "
            + "phaser r.2 d.5 f.4 c500 m.12; @e2 B.x.5; @vel B.x.2; 1 Brightness .4 B.x.5 F.c3; 2 Blip .45 B.l.55; 3 Blip_length .4 E2.d.4; "
            + "4 Drive .2 drive.a.6; out-6.7",
    };

    private static final String[] KEY_SOUNDS = {
        "Tine Piano|In the style of a 1973 Rhodes Mark I|"
            + "A Tine_piano@.22 l.82; B sin *7 l0; C sin *1 l.32; noise l.17 c-.2 t12; F low12 c3800 r0 e.8 k.4; E1 1 0 3800 0 220; "
            + "E2 0 0 700 .1 200; E3 0 0 130 0 90; L1 sine r4.6; V y.7 z.12; drive tube a.14; chorus one r.45 d.25 m.16; verb room s.45 m.07; "
            + "eq l1 h1; @l1 A.p.25 C.p.25; @e2 A.x.28; @e3 B.l.24; @vel A.x.55 B.l.25; @key E1.d-.12; 1 Brightness .35 A.x.65 F.c3 eq.h9; "
            + "2 Bark .3 drive.a.5; 3 Tremolo_speed .5 L1.r1.5; 4 Chorus .35 chorus.m.45; out-5.7",
        "Reed Piano|In the style of a 1968 Wurlitzer 200A|"
            + "A Reed_piano@.3 l.82; B sqr l.14; noise l.20 c-.1 t9; F low12 c3000 r.05 e.8 k.5; E1 1 0 2200 0 120; E2 0 0 420 .15 120; "
            + "L1 sine r5.5; V y.75 z.12; drive tube a.3 t.05; verb room s.4 m.06; eq l-1 m2 f900; @l1 lev.06; @e2 A.x.3; @vel A.x.6 F.c1; "
            + "@key E1.d-.12; 1 Brightness .35 A.x.65 F.c3 eq.h6; 2 Bark .4 drive.a.55; 3 Tremolo_speed .5 L1.r1.4; 4 Room .3 verb.m.2; out-4.2",
        "Clav|In the style of a 1971 Clavinet D6|"
            + "A Clav@.5 l.8; B pw@.86 l.4; F band c1500 r.12 d.2 e1.8 k.55 m.7; G high12 c160 r.1 k.2; E1 0 0 900 0 35; E2 0 0 180 .1 60; "
            + "V y.7 z.05; drive tube a.25; phaser r.4 d.6 f.4 c900 m0; comp punch a.35; eq h2; @vel F.c1.3 A.x.4; @key E1.d-.1; "
            + "1 Brightness .4 F.c2 A.x.35; 2 Wah .4 F.e3 F.r.25; 3 Damper .3 E1.d-.3; 4 Phaser 0 phaser.m.5; out.6",
        "FM Piano|In the style of the 1983 DX7 electric piano|"
            + "A sin fm.17 l.8; B sin fm0 l.38; C sin *14 l0; E1 1 0 3400 0 240; E2 0 0 900 .12 220; E3 0 0 260 0 160; L1 sine r5.2; "
            + "V y.65 z.03; chorus one r.55 d.35 m.4; eq m-1 f500 h2; verb plate s.4 m.09; @e2 A.a.16; @e3 B.a.2; @vel A.a.18 B.a.18; "
            + "@key E1.d-.12; @l1 lev.03; 1 Brightness .4 A.a.36 B.a.12 eq.h6; 2 Tine .45 B.a.26; 3 Chorus .5 chorus.m.45; 4 Space .3 verb.m.25; "
            + "out-6.4",
        "House Piano|In the style of the 1988 Korg M1 piano|"
            + "A Grand_piano@.72 l.8; B Grand_piano@.9 o1 l.35; noise l.28 c.1 t10; F low12 c6500 r0 k.3; E1 0 0 1500 .0 110; E2 0 0 260 .2 120; "
            + "V y.55 z.03; eq l-3 m3 f1800 h4 c110; squeeze; comp punch a.45; verb plate s.35 m.08; @e2 A.x.2; @vel A.x.35 F.c1; @key E1.d-.1; "
            + "drive warm a.18; 1 Brightness .45 F.c2.2 eq.h6 A.x.25; 2 Punch .45 comp.a.6; 3 Length .5 E1.d.25 E1.r.2; 4 Space .3 verb.m.25; "
            + "out-1.8",
        "House Organ|In the style of the 1988 Korg M1 organ, the garage and house classic|"
            + "A sin fm.1 l.72; B sin *2 l.5; C sin *3 l.42; noise l.22 c.2 t10; E1 1 0 500 .62 70; E2 0 0 110 0 60; V y.4 z.02; "
            + "drive warm a.15; verb room s.35 m.06; eq c50; @e2 A.a.24 C.l.25; @vel C.l.2; 1 Brightness .4 C.l.4 A.a.2; "
            + "2 Click .4 noise.l.35 E2.d.15; 3 Length .5 E1.s.5; 4 Space .3 verb.m.25; out-4.8",
        "Jazz Organ|In the style of a Hammond B-3, first three drawbars and percussion|"
            + "A Organ_drawbars@0 o-1 l.8; B sin *3 l0; noise l.22 c.4 t7; E1 2 0 100 1 40; E2 0 0 280 0 80; L1 sine r6.7; V v10 y.3 z.02; "
            + "drive tube a.3 t-.1; chorus one r6.7 d.07 m.45; verb room s.45 m.06; @e2 B.l.52; @l1 lev.025 A.p.12; 1 Brightness .25 A.x.55; "
            + "2 Rotary_speed .85 L1.r3.2 chorus.r3.2; 3 Percussion .5 E2.d.25 B.l.35; 4 Growl .35 drive.a.6; out-7.5",
        "Gospel Organ|A full Hammond with the speaker spinning fast|"
            + "A Organ_drawbars@.8 o-1 l.78; B sin *5 l.22; noise l.18 c.4 t7; E1 3 0 100 1 60; L1 sine r6.9; L2 sine r5.8; V v10 y.3 z.02; "
            + "drive tube a.42; chorus one r6.9 d.1 m.5; eq l2 h2; verb hall s.35 m.08; @l1 lev.04 A.p.2; @l2 A.f3; 1 Brightness .5 A.x.6 eq.h6; "
            + "2 Rotary_speed .9 L1.r3.2 chorus.r3.2; 3 Growl .4 drive.a.55; 4 Church .35 verb.m.25 verb.s.3; out-5.1",
        "Rock Organ|A Hammond through a cranked amplifier|"
            + "A Organ_drawbars@.45 o-1 l.85; B sqr o1 l.2; noise l.20 c.4 t6; E1 2 0 100 1 40; L1 sine r6.4; V v8 y.35 z.03; "
            + "drive hard a.6 t.1; chorus one r6.4 d.08 m.45; eq l-2 m3 f1300 h-1 c70; verb room s.45 m.06; @l1 lev.03 A.p.15; "
            + "1 Brightness .45 A.x.5 drive.t.7; 2 Rotary_speed .8 L1.r3.2 chorus.r3.2; 3 Distortion .55 drive.a.5; 4 Phaser 0 phaser.m.5; "
            + "phaser r.3 d.6 f.4 c900 m0; out-7.5",
        "Grand Piano|A concert grand, soft or bright with your touch|"
            + "A Grand_piano@.42 u2 d.1 w.5 l.82; B sin l.22; noise l.34 c-.35 t16; F low12 c4600 r0 e1 k.5; E1 1 0 5600 0 260; "
            + "E2 0 0 900 .15 300; E3 0 0 110 0 90; C Grand_piano@.95 o1 l0; V v12 y.75 z.02; eq l1 h1; verb hall s.3 m.08; @e2 A.x.22; "
            + "@e3 C.l.28; @vel A.x.75 F.c1.6; @key E1.d-.22; 1 Brightness .4 A.x.7 F.c3; 2 Hammer .4 noise.l.3 C.l.3; 3 Damping .3 E1.d-.3; "
            + "4 Hall .35 verb.m.25 verb.s.3; out-5.0",
        "Toy Piano|Little steel rods struck by plastic hammers|"
            + "A sin l.75; B sin *4.05 l.0; C sin *10.7 l0; noise l.34 c.3 t7; E1 0 0 900 0 150; E2 0 0 240 0 120; E3 0 0 45 0 40; "
            + "V y.6 z.35 tr12; drive warm a.15; verb room s.3 m.07; eq c200; @e2 B.l.42; @e3 C.l.4; @vel B.l.35; 1 Brightness .4 B.l.35 eq.h6; "
            + "2 Hammer .45 C.l.35 noise.l.3; 3 Length .5 E1.d.25; 4 Out_of_tune .3 z.7 B.f60 C.f-80 A.f8; out-.2",
        "Harpsichord|Two choirs of plucked brass strings|"
            + "A Harpsichord@.3 l.7; B Harpsichord@.7 o1 l.45; noise l.28 c.6 t5; G comb c261.63 r.72 k1 m.3; E1 0 0 2400 0 60; V y.12 z0; "
            + "eq l-2 h2 c90; verb room s.5 m.1; @key E1.d-.15; 1 Brightness .4 A.x.4 eq.h7; 2 Octave .5 B.l.6; 3 Quill .4 noise.l.6; "
            + "4 Room .35 verb.m.25 verb.s.3; out-8.8",
        "Melted Piano|A piano left in the sun: tape wobble and a soft blur|"
            + "A Grand_piano@.3 u2 d.18 w.6 l.82; B Tine_piano@.2 l.3; noise l.13 c-.4; F low12 c1500 r.05 e.8 k.4; E1 6 0 2600 0 400; "
            + "E2 0 0 500 .2 300; L1 drift r.9; L2 sine r5.2; V y.55 z.4; drive warm a.25; chorus one r.35 d.5 m.3; "
            + "echo 1/8. f.4 t-.4 tape m.13; verb hall s.45 t-.3 m.16; @l1 pitch.07; @l2 pitch.03; @vel A.x.3 F.c1; @key E1.d-.1; "
            + "1 Brightness .4 F.c2.4; 2 Wobble .35 L1.r3 chorus.d.4; 3 Dust .4 noise.l.35; 4 Space .4 verb.m.3 echo.m.2; out-3.6",
        "Electric Grand|In the style of a 1978 Yamaha CP-80 stage grand|"
            + "A Grand_piano@.8 u2 d.16 w.7 l.66; B Clav@.45 l.55; F low12 c5200 r.08 e.8 k.4; E1 0 0 3200 0 160; E2 0 0 500 .1 160; "
            + "V v10 y.65 z.05; chorus two r.5 d.35 m.38; eq l-4 m5 f1500 h2 c70; comp smooth a.35; verb plate s.4 m.09; @vel A.x.5 F.c1.2; "
            + "@key E1.d-.15; @e2 A.x.2; drive warm a.18; 1 Brightness .4 F.c2 A.x.3; 2 Pickup .4 B.l.5; 3 Chorus .5 chorus.m.45; "
            + "4 Space .3 verb.m.25; pre1.0; out-5.9",
        "Toy Keyboard|In the style of a 1979 Casio VL-1|"
            + "A Four-bit_waves@.12 l.75; B sqr o1 l.22; F dig c3600 r.42 k.4 m.8; E1 4 0 600 .5 120; L1 sine r6 f250 note; V y.2 z0; "
            + "eq l-3 c130 h-2; verb room s.25 m.05; @l1 pitch.12; drive warm a.18; 1 Brightness .4 F.c2 eq.h6; 2 Crunch .4 F.r.4; "
            + "3 Vibrato .4 L1.f-.5; 4 Length .4 E1.s.5 E1.r.25; out-2.2",
        "Church Organ|Pipes in a large stone church|"
            + "A Pipe_organ@.62 u2 d.08 w.7 l.72; B Pipe_organ@.35 o-1 l.4; noise l.11 c.1; E1 45 0 100 1 320; V v12 y.25 z.08; eq c40; "
            + "verb hall s.68 p25 m.26; @key A.x-.1; 1 Brightness .5 A.x.5 eq.h6; 2 Pedals .45 B.l.55; 3 Church .5 verb.m.35 verb.s.25; "
            + "4 Air .4 noise.l.3; out-9.8",
        "Combo Organ|In the style of a sixties Vox and Farfisa transistor organ|"
            + "A sqr l.55; B saw o1 l.45; C tri *3 l.3; F low12 c4200 r.05 k.3; E1 3 0 100 1 45; L1 sine r6.6; V v10 y.25 z.03; drive tube a.25; "
            + "eq l-3 m3 f1700 c110; verb plate s.3 m.07; @l1 pitch.16; 1 Brightness .45 F.c2.2 B.l.25; 2 Reeds .5 A.l.35; 3 Vibrato .5 L1.r1; "
            + "4 Dirt .3 drive.a.6; out-3.8",
        "Accordion|Two reeds slightly apart, pushed by the bellows|"
            + "A Double_reed@.35 f-7 l.68; B Double_reed@.45 f8 l.6; C Reed_piano@.6 o1 l.3; noise l.1 c.3; F low12 c4500 r.05 k.2; "
            + "E1 55 0 300 .92 110; L1 sine r.35; V v8 y.4 z.05; eq m2 f1500 c120; verb room s.45 m.08; @l1 lev.03; @vel F.c.8; drive warm a.18; "
            + "1 Brightness .45 F.c2 A.x.3; 2 Musette .4 A.f-12 B.f12; 3 Octave .4 C.l.5; 4 Room .3 verb.m.25; out-4.0",
        "Harmonium|A small pump organ breathing in a wooden room|"
            + "A Clarinet@.55 l.62; B Double_reed@.15 o-1 l.5; C Clarinet@.3 o1 f5 l.38; noise l.16 c-.1; F low12 c2600 r0 k.3; "
            + "E1 140 0 300 .9 260; L1 drift r1.2; L2 sine r.4; V v8 y.35 z.25; eq m2 f700 h-3; verb room s.55 t-.2 m.12; @l1 lev.05; "
            + "@l2 F.c.25; @vel F.c.8; 1 Brightness .4 F.c2.2; 2 Bellows .4 noise.l.35; 3 Octaves .5 B.l.4 C.l.35; 4 Room .4 verb.m.25; out-3.6",
        "Ballad Keys|FM bells over a soft piano, the late eighties slow song|"
            + "A sin fm.14 l.62; B sin *14 l0; C Grand_piano@.5 l.62; F low12 c5200 r0 k.3; E1 1 0 4200 0 380; E2 0 0 1100 .1 300; "
            + "E3 0 0 300 0 200; V v10 y.6 z.04; chorus two r.4 d.4 m.35; echo 1/4 f.3 t-.3 m.07; verb hall s.5 m.15; @e2 A.a.17; @e3 A.a.06; "
            + "@vel A.a.14 C.x.3; @key E1.d-.12; 1 Brightness .4 A.a.2 F.c1.8 C.x.3; 2 Piano .5 C.l.6; 3 Chorus .45 chorus.m.45; "
            + "4 Space .4 verb.m.28; out-5.1",
        "Lo-fi Keys|A sleepy electric piano off a worn cassette|"
            + "A Tine_piano@.12 l.8; B tri l.35; noise l.12 c-.1; F lad12 c1250 r.08 d.2 e.6 k.4; G high12 c110; E1 3 0 1900 .12 260; "
            + "E2 0 0 420 .2 240; L1 drift r1.1; L2 sine r4.2; V y.5 z.4; drive bits a.28 m.5; echo 1/8. f.3 t-.5 tape m.1; "
            + "verb room s.5 t-.4 m.1; @l1 pitch.09; @l2 lev.05; @vel F.c1.2 A.x.3; 1 Brightness .4 F.c2.4; 2 Wow .4 L1.r3 L2.r2; "
            + "3 Crackle .35 noise.l.35; 4 Crunch .35 drive.a.4 drive.m.6; out-7.0",
        "Future Keys|Glassy chord stabs with a gentle swell of width|"
            + "A FM_soft@.3 u3 d.22 l.72; B sin o1 l.35; C Glass@.3 l.3; F low12 c4200 r.08 e1.6 k.4; E1 2 0 1300 .25 300; E2 0 0 420 .15 260; "
            + "L1 sine t4; V y.5 z.06; chorus wide r.4 d.6 m.5; comp smooth a.35; verb plate s.5 p20 m.16; echo 1/8. f.3 m.07; @e2 A.x.2; "
            + "@l1 F.c.35; @vel A.x.25 F.c1; drive warm a.18; 1 Brightness .4 F.c2.8 A.x.45; 2 Width .5 chorus.m.6 A.d.25; "
            + "3 Length .4 E1.s.6 E1.r.2; 4 Space .4 verb.m.3; out-3.2",
    };

    private static final String[] PAD_SOUNDS = {
        "Chorus Pad|In the style of a 1982 Juno-60 with its famous chorus|"
            + "A saw l.6 r0; B pw@.05 l.6 r0; sub sq o-1 l.36; F low24 c1500 r.12 e.8 k.45; G high12 c80; E1 420 0 1200 .85 900; "
            + "E2 700 0 1600 .5 900; L1 tri r.6; V v8 z.2 y.3; drive warm a.12; chorus one r.5 d.5 m.5; verb hall s.4 m.1; @l1 B.x.3; "
            + "@vel F.c.6; 1 Brightness .4 F.c2.8; 2 Chorus .6 chorus.d.5 chorus.r1.5; 3 Swell .5 E1.a.35 E1.r.3; 4 Space .35 verb.m.3; out-5.0",
        "PWM Pad|In the style of a 1981 Polysix, one pulse always breathing|"
            + "A pw@.35 l.72; B pw@.2 o1 f6 l.4; F lad24 c1300 r.18 e1 k.5; E1 300 0 900 .9 800; E2 500 0 1400 .5 800; L1 tri r.38; "
            + "L2 sine r.27; V v6 z.25 y.3; chorus ens r.45 d.6 m.5; verb hall s.45 m.1; @l1 A.x.3; @l2 B.x.2; @vel F.c.6; "
            + "1 Brightness .4 F.c2.6; 2 Breathing .5 L1.r2.5 L2.r2.5; 3 Octave .5 B.l.55; 4 Space .35 verb.m.3; out-6.7",
        "Swelling Brass|In the style of a 1977 Yamaha CS-80, a slow swell|"
            + "A saw f-6 l.7; B saw f7 l.7; C pw@.3 l.3; F low12 c480 r.16 d.15 e3 k.4; G high12 c90; E1 180 0 1500 .9 1400; "
            + "E2 650 0 2600 .55 1600; E3 0 0 320 0 200; L1 sine r5.1 f1600 note; L2 tri r.4; V v8 z.3 y.4; chorus one r.35 d.4 m.25; "
            + "echo 1/4 f.35 t-.3 m.09; verb hall s.72 p30 m.27; @e3 pitch-.7; @l1 pitch.1; @l2 C.x.25; @vel F.c1 F.e1.5; "
            + "1 Brightness .4 F.c2.2 F.e1.2; 2 Swell .55 E2.a.3 E1.a.2; 3 Vibrato .35 L1.f-.4; 4 Space .5 verb.m.3 echo.m.12; out-9.0",
        "Choir|A mixed choir singing ah|"
            + "A Choir@.05 u3 d.24 w.9 l.75; B Choir@.12 o-1 u2 d.3 l.45; noise l.16 c.05; F vow c800 r.16 k0 m.45; G low12 c5200 k.2; "
            + "E1 230 0 600 .92 650; L1 sine r5.1 f900 note; L2 drift r.6; V v8 z.35 y.4; chorus ens r.35 d.45 m.32; verb hall s.62 p20 m.24; "
            + "@l1 pitch.07; @l2 A.x.05; @vel G.c1; 1 Vowel .25 A.x.55 F.c-1.6; 2 Air .4 noise.l.3 eq.h6; eq h1; 3 Swell .4 E1.a.35; "
            + "4 Space .5 verb.m.3 verb.s.2; out-8.0",
        "Tape Flutes|In the style of the Mellotron flutes of 1963|"
            + "A Flute@.3 l.8; B Flute@.55 f6 l.3; noise l.24 c.0; F low12 c2600 r0 k.4; G high12 c190; E1 45 0 400 .86 130; L1 sine r.75; "
            + "L2 drift r7; V v8 z.45 y.25; drive warm a.25; eq m2 f900 h-6; verb room s.55 t-.3 m.12; @l1 pitch.06; @l2 pitch.055 lev.05; "
            + "1 Brightness .4 F.c2.2 A.x.4; 2 Tape_wobble .4 L1.r2 L2.r1.5 chorus.m.5; chorus one r.9 d.3 m.1; 3 Hiss .4 noise.l.35; "
            + "4 Hall .35 verb.m.3; out-4.8",
        "Tape Strings|In the style of the Mellotron three violins|"
            + "A Strings@.55 u2 d.17 w.4 l.72; B Strings@.35 o-1 f-5 l.36; noise l.22 c.1; F low12 c3000 r.05 k.3; G high12 c210 r.1; "
            + "E1 80 0 500 .85 160; L1 sine r.8; L2 drift r6.5; V v8 z.5 y.25; drive tube a.32; eq m3 f1500 h-7; verb room s.5 t-.3 m.11; "
            + "@l1 pitch.07; @l2 pitch.06 lev.05; 1 Brightness .4 F.c2.2; 2 Tape_wobble .4 L1.r2 L2.r1.5 chorus.m.5; chorus one r.9 d.3 m.1; "
            + "3 Hiss .35 noise.l.35; 4 Hall .35 verb.m.3; out-5.4",
        "Fantasia|In the style of the 1987 Roland D-50: a bell attack over a soft pad|"
            + "A sin fm0 l.55; B sin *3.5 l0; C saw u3 d.32 l.52; F low24 c1500 r.12 k.4; E1 4 0 1500 .72 900; E2 0 0 1500 0 900; "
            + "E3 900 0 2000 .8 900; V v8 z.1 y.45; chorus two r.4 d.5 m.42; echo 1/8. f.35 m.1; verb hall s.55 m.19; @e2 A.a.36 A.l.3; "
            + "@e3 C.l.2 F.c.8; @vel A.a.16; 1 Brightness .4 F.c2.2 A.a.2; 2 Bell .5 A.l.5; 3 Pad .5 C.l.5; 4 Space .45 verb.m.3 echo.m.12; "
            + "out-7.0",
        "Wave Glass|In the style of a 1981 PPG Wave, stepping through its tables|"
            + "A Wave_sweep@.15 l.72; B Eight-bit_waves@.3 f8 l.42; F lad24 c3200 r.1 e1.2 k.4; E1 60 0 1600 .75 900; E2 20 0 2600 .3 900; "
            + "L1 step:0,.12,.25,.4,.55,.7,.85,1,.8,.62,.48,.35,.22,.1,.05,0 r.22 note; L2 sine r.17; V v8 z.1 y.4; chorus wide r.3 d.5 m.45; "
            + "echo 1/8. f.4 m.13; verb hall s.5 m.15; @l1 A.x.6; @l2 B.x.2; @vel F.c.8; 1 Scan .3 A.x.4 B.x.5; 2 Speed .4 L1.r3.5; "
            + "3 Brightness .5 F.c2.4; 4 Space .4 verb.m.3 echo.m.15; out-5.3",
        "Aurora|Slow coloured light: harmonics drifting in and out|"
            + "A Harmonic_steps@.15 u3 d.18 l.55; B Octaves_only@.35 u2 d.25 l.6; C Choir@.4 o1 l.28; F low12 c2600 r.1 k.3; "
            + "E1 1100 0 1500 .9 2200; L1 sine r.07; L2 sine r.11; L3 drift r.25; V v6 z.2 y.35; chorus ens r.25 d.6 m.4; "
            + "echo 1/4. f.5 t-.2 m.16; verb shim s.55 m.2; @l1 A.x.12; @l2 B.x.25; @l3 F.c.8 C.x.3; @vel F.c.6; 1 Movement .35 A.x.4 L1.r2; "
            + "2 Brightness .5 F.c2.4; 3 Voices .4 C.l.5; 4 Sky .45 verb.m.3 verb.s.3; out-7.3",
        "Bedroom Tape|Soft, slightly sour and drifting, like an early nineties bedroom tape|"
            + "A Sine_to_saw@.32 f-4 l.7; B tri f8 l.6; C FM_soft@.06 o1 f-7 l.24; F lad12 c1150 r.15 d.1 e.6 k.4; E1 320 0 1200 .82 1500; "
            + "E2 900 0 2500 .5 1500; L1 drift r.35; L2 sine r.13; V v8 z1 y.4; drive warm a.18; chorus one r.25 d.55 m.35; "
            + "echo 1/8. f.45 t-.4 tape m.12; verb hall s.62 t-.3 m.21; @l1 pitch.04; @l2 F.c.6 A.x.08; @vel F.c.8; 1 Movement .4 L1.r3 F.c2; "
            + "2 Sourness .4 A.f-14 B.f14; 3 Bells .35 C.l.5; 4 Space .5 verb.m.3 echo.m.15; out-6.7",
        "Deep Drone|One note is enough: a slow, heavy, shifting floor|"
            + "A Reese@.2 o-1 l.62 r0; B Throat@.3 l.5 r0; C sin o-1 l.5 r0; noise l.12 c-.75; F lad24 c420 r.25 d.3 k.08; "
            + "E1 1500 0 1500 1 2800; L1 sine r.05; L2 drift r.2; V v4 z.5 y.25; drive tube a.25; phaser r.06 d.6 f.4 c500 m.25; "
            + "verb hall s.8 t-.5 m.24; @l1 F.c.9 A.x.3; @l2 B.x.35; @vel F.c.5; 1 Movement .4 F.c2.2 B.x.3 L1.r2; 2 Overtones .5 B.l.5; "
            + "3 Weight .5 C.l.45; 4 Cave .5 verb.m.3; out-5.4",
        "Dark Cloud|Low, uneasy and slowly turning|"
            + "A Dust_cloud@.3 u2 d.25 l.6; B saw o-1 u3 d.45 l.55; noise l.24 c-.5; F low24 c620 r.2 k.35; G notch c900 r.02; "
            + "E1 900 0 1500 .92 2000; L1 sine r.09; L2 drift r.3; V v6 z.5 y.35; drive tube a.22; chorus ens r.2 d.6 m.35; "
            + "verb hall s.75 t-.45 m.26; @l1 G.c1.4 A.x.25; @l2 F.c.7; @vel F.c.6; 1 Movement .4 F.c2.4 L1.r2.5; 2 Unease .35 A.f-20 B.f16; "
            + "3 Wind .4 noise.l.4; 4 Distance .5 verb.m.3; out-4.6",
        "Shimmer Pad|A soft pad whose echo climbs an octave with every turn|"
            + "A Warm_octaves@.4 u3 d.22 l.65; B sin o1 l.4; F low12 c2400 r.05 k.3; E1 600 0 1000 .88 1700; L1 sine r.15; V v6 z.15 y.35; "
            + "chorus ens r.3 d.5 m.4; verb shim s.6 t.1 m.3; @l1 A.x.22; @vel F.c.7; 1 Brightness .4 F.c2.4 A.x.4; "
            + "2 Shimmer .5 verb.m.35 verb.s.3; 3 Swell .5 E1.a.35; 4 Glass .4 B.l.5; out-6.6",
        "Warm Pad|Round analog comfort that sits under anything|"
            + "A saw f-6 l.66; B saw f7 l.66; C tri o-1 l.4; F lad24 c820 r.1 d.15 e.7 k.45; E1 380 0 1200 .88 850; E2 600 0 1800 .5 900; "
            + "L1 sine r.2; V v8 z.3 y.35; drive warm a.15; chorus two r.35 d.45 m.35; verb hall s.45 t-.2 m.12; @l1 F.c.25; @vel F.c.8; "
            + "1 Brightness .4 F.c2.6; 2 Thickness .4 A.f-12 B.f12 C.l.35; 3 Swell .5 E1.a.35 E1.r.25; 4 Space .35 verb.m.3; out-7.1",
        "Breath Pad|Air and voice, blown rather than struck|"
            + "A Flute@.35 u3 d.25 l.6; B Choir@.85 l.45; noise l.4 c.1; F low12 c2800 r.08 k.35; G high12 c170 k.3; E1 450 0 800 .9 1000; "
            + "L1 drift r.7; L2 sine r4.8 f1200 note; V v6 z.25 y.45; chorus ens r.35 d.4 m.35; verb hall s.6 m.23; @l1 noise.l.1 F.c.4; "
            + "@l2 lev.03; @vel F.c1; 1 Brightness .4 F.c2.2 A.x.3; 2 Breath .5 noise.l.45; 3 Voice .5 B.l.5; 4 Space .45 verb.m.3; out-4.7",
        "Vector Pad|In the style of a 1986 Prophet VS, circling between four waves|"
            + "A Eight-bit_waves@.2 l.68 r0; B Hollow@.4 f7 l.5 r0; C Bell_partials@.3 l.28 r0; F low24 c3000 r.15 e.7 k.4; "
            + "E1 280 0 1200 .88 1100; E2 500 0 2200 .5 1000; L1 sine r.24; L2 tri r.16; V v8 z.15 y.35; chorus two r.4 d.45 m.45; "
            + "verb hall s.5 m.15; @l1 A.l.22 B.l-.22; @l2 C.l.2 A.x.25; @vel F.c.7; 1 Movement .4 L1.r3 L2.r3 A.x.3; 2 Brightness .5 F.c2.4; "
            + "3 Bells .4 C.l.45; 4 Space .4 verb.m.3; out-10.2",
        "Sampler Choir|In the style of the 1979 Fairlight breathy choir|"
            + "A Choir@.3 l.72; B Choir@.55 o1 l.25; noise l.28 c.3; F dig c4300 r.32 k.1 m.7; G low24 c4200 k.1; E1 90 0 700 .8 420; "
            + "L1 sine r5.4 f500 note; V v8 z.15 y.35; chorus one r.35 d.35 m.3; verb plate s.55 m.16; @l1 pitch.08; @vel G.c.8; "
            + "1 Brightness .45 G.c2 A.x.25; 2 Crunch .4 F.r.35 F.c-1.5; 3 Breath .5 noise.l.35; 4 Space .4 verb.m.3; out-5.6",
        "Wave Sequence|In the style of a 1990 Wavestation, tables chasing the beat|"
            + "A Random_spectra@.1 l.7; B Eight-bit_waves@.5 o1 l.3; C saw u3 d.28 l.36; F low24 c3400 r.12 k.3; E1 120 0 900 .9 800; "
            + "L1 step:0,.35,.1,.7,.25,.9,.5,.15,.8,.4,1,.2,.6,.05,.75,.3 t16; L2 step:1,.3,.7,.2,.9,.4,.6,.15 t8; V v6 z.08 y.35; "
            + "chorus wide r.35 d.5 m.45; echo 1/8. f.4 m.14; verb hall s.5 m.14; @l1 A.x.7; @l2 F.c1.1 B.l.2; @vel F.c.6; "
            + "1 Brightness .45 F.c2.2; 2 Sequence .5 A.l.5 C.l-.3; 3 Sequence_speed .5 L1.r6 L2.r6; 4 Space .4 verb.m.3 echo.m.15; out-5.8",
        "Slow Bloom|Opens like a flower over several seconds|"
            + "A Sine_to_saw@.1 u3 d.22 l.7; B Fifths@.2 o-1 l.4; F low12 c1300 r.18 k.35; E1 700 0 1500 .92 2200; E3 4200 0 6000 .6 2500; "
            + "L1 sine r.12; V v6 z.2 y.35; chorus ens r.3 d.5 m.4; echo 1/4 f.45 t-.2 m.12; verb hall s.68 m.22; @e3 A.x.5 F.c1.6 B.x.4; "
            + "@l1 F.c.3; @vel F.c.6; 1 Brightness .4 F.c2.2 A.x.25; 2 Bloom_time .5 E3.a-.3; 3 Fifths .4 B.l.5; 4 Space .45 verb.m.3; out-8.7",
        "Tidal Pad|Waves rolling in from both sides|"
            + "A saw u3 d.3 l.5; B Hollow@.3 l.5; noise l.34 c-.05; F low24 c900 r.22 k.3; G phs c700 r.35 m.5; E1 800 0 1200 .92 1800; "
            + "L1 sine r.13; L2 tri r.09; L3 sine r.17; V v6 z.2 y.35; chorus wide r.2 d.7 m.5; verb hall s.65 m.21; @l1 F.c1.1; @l2 G.c1.5; "
            + "@l3 noise.l.14 B.p.5; @vel F.c.5; 1 Movement .4 F.c2.2 L1.r2.5 L2.r2; 2 Surf .45 noise.l.45; 3 Phase .5 G.m.7; "
            + "4 Space .45 verb.m.3; out-1.7",
        "Polaroid|A faded photograph: warm, wavering and a little out of focus|"
            + "A saw f-3 l.62; B sqr f7 l.42; C Tine_piano@.1 o1 l.24; noise l.13 c.05; F lad12 c950 r.12 d.2 e.8 k.4; G high12 c120; "
            + "E1 180 0 1500 .8 1100; E2 150 0 1200 .4 1000; L1 sine r.85; L2 drift r1.4; V v8 z.6 y.4; drive warm a.3; "
            + "chorus one r.7 d.45 m.45; echo 1/8. f.4 t-.5 tape m.1; verb hall s.5 t-.4 m.15; @l1 pitch.07; @l2 pitch.04; @vel F.c.8; "
            + "1 Brightness .4 F.c2.4; 2 Wear .4 L1.r1.5 L2.r2 chorus.d.4; 3 Dust .4 noise.l.35; 4 Space .4 verb.m.3; out-5.0",
        "Vocoder Pad|Robot voices holding a chord|"
            + "A Robot@.2 l.7; B saw u2 d.25 l.5; noise l.2 c.5; F vow c600 r.45 k0 m.62; G low12 c6500; E1 90 0 500 .92 350; L1 drift r1.6; "
            + "L2 step:.2,.8,.4,1,.1,.6 t8; V v8 z.1 y.35; comp multi a.3; chorus two r.5 d.4 m.4; verb plate s.45 m.12; @l1 F.c1.3; @l2 A.x.4; "
            + "@vel G.c.6; 1 Vowel .4 F.c2.8 A.x.3; 2 Speech .5 L1.r3 L2.r5; 3 Consonants .4 noise.l.4; 4 Space .35 verb.m.3; out-5.7",
        "Pumping Pad|A wide pad that ducks on every beat by itself|"
            + "A saw u5 d.42 l.62; B sqr o-1 l.32; F low24 c1700 r.12 k.35; G high12 c130; E1 60 0 900 .95 500; "
            + "L1 draw:0,.25,.6,.85,.95,1,1,1 t4; V v6 z.15 y.3; drive warm a.12; chorus wide r.35 d.5 m.4; verb hall s.5 m.14; @l1 lev.55 F.c1; "
            + "@vel F.c.6; 1 Brightness .4 F.c2.4; 2 Pump_speed .5 L1.r8; 3 Detune .45 A.d.4; 4 Space .4 verb.m.3; out-7.8",
    };

    private static final String[] LEAD_SOUNDS = {
        "Mini Lead|In the style of a 1970 Minimoog solo sound|"
            + "A saw l.72; B saw f6 l.66; C sqr o-1 l.4; F lad24 c1500 r.2 d.35 e1.4 k.6; E1 4 0 700 .85 130; E2 5 0 500 .45 200; "
            + "L1 sine r5.6 f700 note; V legato g70 z.2; drive warm a.22; echo 1/8. f.35 t-.3 m.11; verb room s.45 m.07; @l1 pitch.16; "
            + "@vel F.c1; 1 Brightness .4 F.c2.4; 2 Vibrato .4 L1.f-.5; 3 Glide .35 glide.4; 4 Echo .35 echo.m.3 verb.m.15; out-8.6",
        "Sync Lead|In the style of a 1978 Prophet-5 with its oscillators locked|"
            + "A saw sync.18 l.82; B saw f5 l.4; F lad24 c3400 r.15 d.25 e1 k.5; E1 3 0 700 .85 150; E2 4 0 900 .25 260; L1 sine r5.4 f800 note; "
            + "V mono g45 z.15; drive tube a.25; echo 1/8. f.35 m.11; verb plate s.4 m.08; @e2 A.a.5; @l1 pitch.12; @vel A.a.12; "
            + "1 Sync .3 A.a.6; 2 Sweep_time .45 E2.d.4; 3 Brightness .5 F.c2.2; 4 Echo .35 echo.m.3; out-6.5",
        "Supersaw|In the style of a 1996 Roland JP-8000, seven saws at once|"
            + "A saw u7 d.47 b.8 w.9 l.8; B saw o1 u3 d.35 l.35; sub saw o-1 l.22; F low12 c9000 r.05 k.4; G high12 c150 k.7; E1 5 0 900 .9 260; "
            + "V v6 z.1 y.4; chorus wide r.4 d.3 m.25; echo 1/8. f.35 m.08; verb hall s.5 p20 m.16; eq h2; @vel F.c.7; drive warm a.18; "
            + "1 Brightness .6 F.c4; 2 Detune .45 A.d.45 B.d.3; 3 Octave .45 B.l.5; 4 Space .4 verb.m.3 echo.m.12; out-6.5",
        "Trance Lead|A soaring late nineties lead with bounce and delay|"
            + "A saw u7 d.4 b.75 l.72; B saw o1 u3 d.3 l.5; C pw@.3 l.35; F low12 c5200 r.2 e1.2 k.5; G high12 c240 k.7; E1 4 0 700 .82 320; "
            + "E2 2 0 450 .4 300; V mono g35 z.08 y.4; comp smooth a.3; echo 1/8. f.48 m.21; verb hall s.58 p25 m.19; eq h2; @vel F.c.9; "
            + "1 Brightness .5 F.c3; 2 Detune .4 A.d.5 B.d.3; 3 Gate 0 gate.m1; gate 1/16 trance l.55 s.15 m0; 4 Echo .45 echo.m.3 verb.m.2; "
            + "out-4.6",
        "Hoover|In the style of the 1985 Alpha Juno-2 patch that became rave|"
            + "A Rave_hoover@.35 u3 d.42 l.7; B pw@.45 o1 l.5; C saw o-1 l.5; F low24 c6500 r.05 k.3; G high12 c120; E1 8 0 900 .95 260; "
            + "E2 0 0 420 0 200; L1 tri r5.8; V mono g110 z.15 y.25; chorus two r.8 d.9 m.5; drive warm a.2; verb plate s.45 m.12; eq h2; "
            + "@l1 A.x.32 B.x.35; @e2 pitch7; @vel F.c.5; 1 Brightness .55 F.c3; 2 Dive .4 E2.d.35; 3 Detune .45 A.d.45; 4 Space .35 verb.m.3; "
            + "out-7.1",
        "Pulse Lead|A narrow pulse with slow width movement|"
            + "A apw@.5 l.8; B pw@.3 f8 l.5; F lad24 c3000 r.2 d.2 e1 k.6; E1 4 0 700 .85 120; E2 2 0 400 .4 200; L1 sine r5.5 f600 note; "
            + "L2 tri r.8; V mono g50 z.15; chorus one r.45 d.35 m.3; echo 1/8. f.4 m.13; verb plate s.4 m.08; @l1 pitch.14; @l2 A.x.18 B.x.2; "
            + "@vel F.c1; 1 Brightness .45 F.c2.4; 2 Width .5 A.x.5; 3 Vibrato .4 L1.f-.5; 4 Echo .4 echo.m.3; out-7.5",
        "Sine Whistle|A pure, sliding whistle|"
            + "A sin l.85; B sin o1 l.14; noise l.12 c.35; E1 12 0 400 .92 160; E3 0 0 90 0 60; L1 sine r5.8 f450 note; V legato g85 z.12 y.35; "
            + "echo 1/8. f.4 t-.2 m.16; verb plate s.5 m.13; @l1 pitch.2; @e3 pitch-1; 1 Brightness .3 B.l.5; 2 Vibrato .5 L1.f-.55; "
            + "3 Glide .4 glide.4; 4 Space .4 verb.m.3 echo.m.15; out-8.9",
        "Theremin|In the style of the 1920 instrument played without touching it|"
            + "A Sine_to_saw@.24 l.82 r0; B tri l.28 r0; F low12 c1900 r.12 k.5; E1 110 0 300 .95 260; L1 sine r6.1 f250 note; L2 drift r2.2; "
            + "V legato g190 z.25 y.5; drive tube a.18; echo 1/4 f.25 t-.3 m.07; verb hall s.55 m.18; @l1 pitch.28 lev.05; @l2 pitch.04; "
            + "@vel F.c1; 1 Brightness .35 A.x.35 F.c1.5; 2 Shake .5 L1.r.9; 3 Glide .5 glide.35; 4 Space .45 verb.m.3; out-6.9",
        "Acid Lead|A TB-303 line moved up into the melody, with echo|"
            + "A asaw@.1 l.85; B sqr l.25; F acid c800 r.78 d.35 e2.4 k.3; E1 3 0 3000 .3 25; E2 2 0 480 .05 400; V legato g60 y.4; "
            + "drive tube a.42; echo 1/8. f.48 t-.1 m.2; verb room s.5 m.08; eq c120; @vel F.e1.4; 1 Cutoff .4 F.c2.6; 2 Squelch .5 F.r.32 F.e2; "
            + "3 Decay .4 E2.d.45; 4 Echo .45 echo.m.3; out5.7",
        "Screamer|A ripping, howling lead for big rooms|"
            + "A Screech@.3 l.75; B saw sync.35 u3 d.3 l.6; F scream c1700 r.6 d.45 e1.2 k.6; G high12 c200 k.6; E1 3 0 800 .95 130; "
            + "E2 6 0 500 .5 180; L1 sine r6.2 f500 note; V mono g65 y.3; drive hard a.4; comp multi a.35; echo 1/8. f.35 m.12; "
            + "verb plate s.45 m.1; eq h-3; @l1 pitch.2 F.c.3; @e2 B.a.2; @vel F.c.8; 1 Brightness .4 F.c2.2 A.x.3; 2 Scream .5 F.r.4 F.d.35; "
            + "3 Vibrato .4 L1.f-.5; 4 Dirt .4 drive.a.5; out-6.0",
        "Glide Lead|Smooth and singing, sliding from note to note|"
            + "A tri l.75; B saw f5 l.42; C sin o1 l.2; F lad24 c1300 r.25 d.2 e.8 k.7; E1 15 0 500 .9 200; E2 20 0 600 .5 200; "
            + "L1 sine r5.2 f700 note; V legato g140 z.2; chorus one r.4 d.35 m.28; echo 1/8. f.4 m.14; verb hall s.45 m.12; @l1 pitch.15; "
            + "@vel F.c1; 1 Brightness .4 F.c2.4; 2 Glide .45 glide.35; 3 Vibrato .4 L1.f-.5; 4 Space .4 verb.m.3 echo.m.12; out-7.4",
        "G-Funk Lead|The high, whining West Coast portamento lead|"
            + "A sin l.7 r0; B saw l.34 r0; F lad24 c2600 r.12 k.7; E1 10 0 500 .95 110; L1 sine r5.4 f350 note; V legato g95 z.06 tr12 y.3; "
            + "drive warm a.15; chorus one r.4 d.2 m.15; echo 1/8. f.3 t-.2 m.09; verb room s.45 m.07; @l1 pitch.22; @vel F.c.6; "
            + "1 Brightness .4 F.c2 B.l.4; 2 Glide .45 glide.35; 3 Vibrato .5 L1.f-.55; 4 Echo .35 echo.m.3; out-6.3",
        "Phonk Cowbell|Tuned TR-808 cowbell, distorted the Memphis way|"
            + "A sqr l.72; B sqr *1.5 l.6; F band c1500 r.14 d.2 e1 k.75; G high12 c380 k.8; E1 0 0 420 0 90; E2 0 0 60 .15 60; "
            + "V v4 z.0 y.35 tr12; drive hard a.45 t.05; eq m4 f1500 h-3; verb room s.35 m.06; echo 1/8 f.25 m.05; @e2 lev.2; @vel F.c.7; "
            + "1 Brightness .4 F.c1.8; 2 Distortion .5 drive.a.5; 3 Length .4 E1.d.3; 4 Space .3 verb.m.3; out.7",
        "Vocal Lead|A synthetic voice moving between ooh and aah|"
            + "A Vowels_a_e_i_o_u@.0 l.6; B saw u2 d.15 l.5; noise l.12 c.3; F vow c420 r.45 d.1 k0 m.85; E1 35 0 400 .92 180; "
            + "E2 60 0 500 .6 200; L1 sine r5.5 f500 note; L2 sine r.4; V legato g90 z.15; chorus two r.45 d.3 m.28; echo 1/8. f.4 m.13; "
            + "verb plate s.5 m.13; @l1 pitch.2; @l2 F.c.5; @e2 F.c.9; @vel F.c.6; 1 Vowel .35 F.c2.8; 2 Breath .4 noise.l.35; "
            + "3 Vibrato .4 L1.f-.5; 4 Space .4 verb.m.3 echo.m.12; out-2.9",
        "Future Chords|Huge detuned chords that breathe with the beat|"
            + "A saw u7 d.4 b.75 l.78; B saw o1 u5 d.4 l.42; sub saw o-1 l.34; F low24 c2600 r.1 d.1 k.3; G high12 c110; E1 6 0 900 .95 220; "
            + "L1 sine t2; V v6 z.1 y.35; comp multi a.35; chorus wide r.4 d.4 m.4; verb hall s.5 m.14; @l1 F.c1.5 lev.1; @vel F.c.8; "
            + "1 Brightness .4 F.c2.8; 2 Wobble_speed .5 L1.r7; 3 Detune .45 A.d.4; 4 Space .35 verb.m.3; out-7.6",
        "Hyperpop Lead|Sugar-bright, squeezed and slightly broken|"
            + "A saw u5 d.35 l.7; B Sync_square@.3 o1 l.45; C sqr l.35; F low24 c7500 r.15 k.4; G high12 c230 k.7; E1 2 0 500 .85 90; "
            + "E3 0 0 45 0 40; V mono g28 y.25 z0; drive hard a.42 t.15; comp multi a.55; chorus wide r.6 d.4 m.4; echo 1/16. f.25 m.07; "
            + "verb plate s.35 m.09; @e3 pitch5 B.x.3; @vel F.c.6; 1 Brightness .5 F.c2.4 B.x.3; 2 Crush .4 drive.a.45; 3 Chirp .4 E3.d.25; "
            + "4 Space .35 verb.m.3; out-4.9",
        "Hardstyle Lead|A distorted, euphoric festival lead|"
            + "A saw u7 d.36 b.85 l.75; B sqr o1 u3 d.3 l.5; C saw *3 l.25; F scream c3200 r.35 d.3 e.8 k.6; G high24 c260 k.8; "
            + "E1 3 0 700 .9 180; E2 2 0 300 .4 200; E3 0 0 50 0 40; V mono g30 y.25; drive hard a.5; comp punch a.35; echo 1/8. f.42 m.15; "
            + "verb hall s.55 p25 m.17; @e3 pitch4; @vel F.c.6; 1 Brightness .45 F.c2.2; 2 Scream .45 F.r.4 F.d.3; 3 Detune .4 A.d.4; "
            + "4 Space .4 verb.m.3 echo.m.12; out-5.2",
        "Talkbox Lead|A synth through a plastic tube and a mouth|"
            + "A pw@.4 l.8; B saw f4 l.45; F vow c700 r.68 d.3 k0; G low24 c4200 k.2; E1 12 0 400 .95 90; E2 40 0 350 .4 150; "
            + "L1 sine r5.6 f500 note; L2 drift r2.4; V legato g75 z.1; drive tube a.35; comp smooth a.4; echo 1/8 f.25 m.07; "
            + "verb room s.4 m.06; @e2 F.c1.4; @l1 pitch.18; @l2 F.c.7; @vel F.c.9; 1 Mouth .35 F.c3; 2 Tube .5 F.r.35; 3 Vibrato .4 L1.f-.5; "
            + "4 Dirt .35 drive.a.5; out-4.2",
        "Big Room Lead|Three notes of this fill a stadium|"
            + "A saw u5 d.3 l.7; B Rave_hoover@.15 o-1 l.5; C sqr o1 l.4; F low24 c3600 r.18 d.2 e1.6 k.5; G high12 c180 k.6; "
            + "E1 1 0 420 .55 160; E2 1 0 260 .3 180; E3 0 0 40 0 40; V mono y.3 g20; drive tube a.35; comp punch a.35; verb gate s.45 m.18; "
            + "echo 1/8. f.3 m.08; @e3 pitch7; @vel F.c.8; 1 Brightness .45 F.c2.6; 2 Punch .4 F.e2 E1.s-.4; 3 Width .45 A.d.4; "
            + "4 Space .4 verb.m.3; out-2.0",
        "Power Guitar|An overdriven electric guitar with a long sustain|"
            + "A Plucked_string@.75 l.8; B Plucked_string@.6 f3 l.5; noise l.28 c.4 t8; F low12 c2800 r.15 e.6 k.3; G high12 c140; "
            + "E1 2 0 6000 .5 120; E2 0 0 700 .2 200; L1 sine r5.5 f900 note; V legato g50 z.1 y.25; drive hard a.74 t-.05; "
            + "eq l2 m4 f900 h-9 c85; echo 1/8. f.35 t-.2 m.1; verb plate s.4 m.09; @l1 pitch.2; @vel F.c.8; 1 Brightness .45 drive.t.8 eq.h6; "
            + "2 Drive .55 drive.a.4; 3 Vibrato .4 L1.f-.5; 4 Echo .4 echo.m.3; out-8.8",
        "Future Chop|A cut-up voice, bent into a hook|"
            + "A Vowels_a_e_i_o_u@.1 u2 d.15 l.72; B Choir@.2 o1 l.35; noise l.16 c.45 t60; F vow c900 r.4 k0 m.7; G high12 c220 k.5; "
            + "E1 4 0 520 .45 140; E2 0 0 300 .2 150; E3 0 0 90 0 60; V mono g55 z.05 y.35; comp multi a.35; chorus wide r.5 d.4 m.4; "
            + "echo 1/8. f.35 m.13; verb plate s.5 m.14; @e3 pitch-3; @e2 A.x.4 F.c1; @vel F.c.7; 1 Vowel .3 A.x.5 F.c2; 2 Chop 0 gate.m1; "
            + "gate 1/16 gallop l.6 s.1 m0; 3 Bend .4 E3.d.3; 4 Space .4 verb.m.3 echo.m.15; out-.1",
        "Ribbon Lead|In the style of a CS-80 played through its ribbon|"
            + "A saw l.68 r0; B pw@.3 f5 l.52 r0; C sin l.3 r0; F low12 c1300 r.25 d.15 e1.8 k.55; G high12 c150 r.15 k.4; E1 60 0 900 .9 420; "
            + "E2 160 0 1200 .5 500; L1 sine r5.3 f450 note; L2 tri r.5; V legato g130 z.3; chorus one r.35 d.35 m.28; echo 1/4 f.35 t-.2 m.1; "
            + "verb hall s.65 p25 m.21; @l1 pitch.17 F.c.25; @l2 B.x.25; @vel F.c1.2; 1 Brightness .4 F.c2.4; 2 Vibrato .45 L1.f-.55; "
            + "3 Glide .45 glide.4; 4 Space .45 verb.m.3; out-8.7",
    };

    private static final String[] PLUCK_SOUNDS = {
        "Super Pluck|Short supersaw chords with a snapping filter|"
            + "A saw u7 d.36 b.8 l.8; B saw o1 u3 d.3 l.3; F low24 c520 r.15 e3.8 k.4; G high12 c130; E1 1 0 520 0 160; E2 0 0 300 0 160; "
            + "V v6 z.08 y.45; squeeze; comp punch a.3; echo 1/8. f.35 m.1; verb plate s.45 m.13; @vel F.e1.6; drive warm a.18; "
            + "1 Brightness .4 F.c2.6; 2 Length .4 E2.d.25 E1.d.25; 3 Detune .45 A.d.4; 4 Space .4 verb.m.3 echo.m.12; out1.0",
        "Trance Pluck|Gliding sixteenths in a wash of echo|"
            + "A saw u3 d.15 l.72; B sqr o1 l.4; F lad24 c480 r.3 e4 k.5; G high12 c200 k.6; E1 1 0 380 0 200; E2 0 0 210 0 200; V v6 z.05 y.45; "
            + "chorus wide r.4 d.4 m.35; echo 1/8. f.5 m.2; verb hall s.5 m.14; @vel F.e1.5; drive warm a.18; 1 Brightness .4 F.c2.6; "
            + "2 Length .35 E2.d.25 E1.d.25; 3 Snap .4 F.r.35 F.e1.5; 4 Echo .45 echo.m.3 verb.m.2; pre10.0; out-.2",
        "Dub Stab|A minor-key chord thrown into tape echo|"
            + "A saw f-5 l.65; B saw f6 l.6; C sqr o-1 l.35; noise l.14 c-.1 t90; F band c720 r.12 d.2 e1.4 k.35 m.8; E1 3 0 420 0 220; "
            + "E2 2 0 300 0 220; L1 drift r.25; V v8 z.25 y.5; drive tube a.25; phaser r.12 d.6 f.35 c700 m.2; echo 1/8. f.62 t-.45 tape m.27; "
            + "verb hall s.55 t-.4 m.2; eq c110; @l1 F.c.7; @vel F.c1; 1 Brightness .4 F.c2.2; 2 Length .35 E1.d.3 E2.d.2; "
            + "3 Echo .5 echo.m.25 echo.f.25; 4 Room .45 verb.m.3; pre1.9; out1.8",
        "House Stab|Bright, clipped chord hits for a piano house groove|"
            + "A saw u2 d.25 l.62; B pw@.25 o1 l.42; C Organ_drawbars@.3 o-1 l.4; F low24 c1300 r.15 e2 k.4; E1 1 0 330 .1 70; E2 0 0 180 .1 80; "
            + "V v8 z.1 y.45; drive warm a.2; chorus one r.5 d.4 m.35; squeeze; comp punch a.35; verb plate s.35 m.09; eq c100; @vel F.c1.2; "
            + "1 Brightness .4 F.c2.6; 2 Length .35 E1.d.3 E1.s.5; 3 Punch .45 comp.a.5 F.e1.4; 4 Space .3 verb.m.3; pre10.0; out-2.4",
        "Rave Stab|An early nineties sampled rave chord: fifths, grit and room|"
            + "A saw u3 d.38 l.7; B saw s7 l.52; C Rave_hoover@.4 o-1 l.5; F dig c6500 r.28 k.2 m.7; G low12 c3800 r.1 e1.3 k.3; "
            + "E1 1 0 480 .12 90; E2 0 0 320 .1 90; V v6 z.08 y.35; drive hard a.35; verb room s.55 m.13; eq l1 h2 c80; @vel G.c1; "
            + "1 Brightness .45 G.c2.4; 2 Fifth .5 B.l.6; 3 Grit .4 F.r.35 drive.a.4; 4 Room .4 verb.m.3; out-1.0",
        "Orchestra Hit|In the style of the 1980 Fairlight orchestra stab|"
            + "A Strings@.7 u5 d.28 f5 l.66; B Brass@.6 o-1 u2 d.3 l.62; C Strings@.8 o1 u2 d.35 l.42; noise l.42 c-.1 t70; "
            + "F dig c7000 r.3 k.1 m.55; G low12 c4200 e1.2 k.2; E1 4 60 620 0 160; E2 0 0 300 0 160; E3 0 0 55 0 50; V v6 z.2 y.35; "
            + "drive tube a.22; comp punch a.3; verb hall s.4 m.13; eq l2; @e3 pitch-1; @vel G.c1; 1 Brightness .45 G.c2.2; "
            + "2 Crunch .35 F.r.4 F.c-1.5; 3 Length .4 E1.d.3; 4 Hall .4 verb.m.3 verb.s.3; out-1.1",
        "Koto|A Japanese zither, plucked near the bridge|"
            + "A Plucked_string@.85 l.5; noise l.77 c.35 t8; G comb c261.63 r.83 k1 m.85; F high12 c140 k.5; E1 0 0 2000 0 260; "
            + "E2 0 0 180 0 120; E3 0 0 70 0 60; V z0 y.5; eq m3 f1800 h2; verb room s.5 m.1; @e3 pitch.45; @e2 A.l.3; @vel noise.l.2 A.x.15; "
            + "drive warm a.18; 1 Brightness .4 eq.h9 A.x.2; 2 Bend .35 E3.d.4; 3 Ring .5 G.r.2 E1.d.2; 4 Space .35 verb.m.3; out-6.6",
        "Harp|A concert harp with a soft finger|"
            + "A Plucked_string@.3 l.72; B sin l.35; noise l.34 c-.3 t9; G comb c261.63 r.86 k1 m.5; E1 1 0 2800 0 900; E2 0 0 350 .1 200; "
            + "F low12 c3400 r0 e.6 k.5; V v12 z0 y.6; eq h1; verb hall s.5 m.16; @vel F.c1.4 A.x.3; @key E1.d-.15; "
            + "1 Brightness .4 F.c2.2 A.x.3; 2 Finger .4 noise.l.35; 3 Ring .5 E1.d.2 E1.r.15; 4 Hall .4 verb.m.3; out-9.9",
        "Nylon Guitar|A classical guitar played with the fingertips|"
            + "A Plucked_string@.45 l.34; noise l.59 c-.35 t11; F low12 c3000 r.05 e1.1 k.4; G comb c261.63 r.84 k1 m.5; E1 1 0 2200 0 140; "
            + "E2 0 0 260 .08 160; V z0 y.65; eq l1 m3 f240 h-2 c70; verb room s.45 m.09; @e2 A.l.42; @vel F.c1.5 A.x.25; @key E1.d-.12; "
            + "drive warm a.18; 1 Brightness .4 F.c2.2 A.x.35; 2 Finger .4 noise.l.4; 3 Damping .3 G.r-.35 E1.d-.2; 4 Room .35 verb.m.3; "
            + "out-5.2",
        "Steel Guitar|A bright steel-string acoustic|"
            + "A Plucked_string@.78 l.3; B Plucked_string@.9 o1 l.12; noise l.62 c.35 t6; F low12 c5200 r0 e1 k.3; G comb c261.63 r.89 k1 m.52; "
            + "E1 0 0 3200 0 160; E2 0 0 300 .1 160; V z0 y.6; eq l-1 m2 f200 h3 c80; chorus wide r.3 d.3 m.2; verb room s.45 m.09; "
            + "@e2 A.l.46 B.l.2; @vel F.c1.2 A.x.15; @key E1.d-.12; drive warm a.18; 1 Brightness .45 F.c1.8 eq.h7; 2 Pick .4 noise.l.4 B.l.4; "
            + "3 Damping .25 G.r-.4 E1.d-.25; 4 Room .35 verb.m.3; out-5.2",
        "Sitar|Buzzing bridge and ringing sympathetic strings|"
            + "A Clav@.75 l.6; B Resonance@.4 l.4; noise l.50 c.4 t7; G comb c261.63 r.93 d.5 k1 m.75; F band c1900 r.05 k.4 m.45; "
            + "E1 0 0 3400 0 500; E2 0 0 900 0 400; E3 0 0 150 0 100; V z0 y.45; eq m3 f2600 h2 c110; verb room s.55 m.13; @e2 B.x.45; "
            + "@e3 pitch.35; @vel B.x.2; 1 Brightness .4 F.c1.6 B.x.3; 2 Buzz .5 B.l.55; 3 Bend .35 E3.d.4; "
            + "4 Drone_strings .45 G.r.15 verb.m.25; out-3.5",
        "Glass Pluck|A struck wine glass, tuned|"
            + "A Glass@.35 l.7; B sin *2.76 l0; C sin *5.4 l0; E1 1 0 1300 0 600; E2 0 0 380 0 250; E3 0 0 120 0 90; V z.05 y.55; "
            + "chorus wide r.3 d.4 m.3; echo 1/8. f.42 m.16; verb plate s.55 m.18; eq c180; @e2 B.l.36 A.x.25; @e3 C.l.32; @vel A.x.3; "
            + "drive warm a.18; 1 Brightness .4 A.x.45 C.l.25; 2 Strike .45 B.l.4; 3 Ring .5 E1.d.3; 4 Space .45 verb.m.3 echo.m.15; out.4",
        "Wave Pluck|A plucked wavetable that scans back as it fades|"
            + "A Wave_sweep@.1 u3 d.2 l.75; B Sync_sine@.05 l.4; F lad24 c1100 r.15 e2.4 k.5; E1 1 0 800 0 280; E2 0 0 480 0 260; V v6 z.05 y.5; "
            + "echo 1/8. f.42 m.15; verb plate s.45 m.12; @e2 A.x.6 B.x.35; @vel A.x.25; drive warm a.18; 1 Brightness .4 F.c2.6; "
            + "2 Scan .5 A.x.5; 3 Length .4 E1.d.25 E2.d.25; 4 Space .4 verb.m.3 echo.m.15; out4.3",
        "Kalimba|A thumb piano on a wooden box|"
            + "A sin l.8; B sin *6.3 l0; C sin *3 l.05; noise l.56 c-.45 t10; E1 0 0 1100 0 420; E2 0 0 90 0 70; E3 0 0 35 0 30; V z.06 y.55; "
            + "eq l1 m2 f400; verb room s.45 m.1; @e2 B.l.3; @e3 C.l.4; @vel B.l.25; @key E1.d-.12; 1 Brightness .4 C.l.4 eq.h6; "
            + "2 Thumb .45 noise.l.35 B.l.2; 3 Length .45 E1.d.25; 4 Space .35 verb.m.3; out-6.1",
        "Toy Pluck|A tiny plastic music toy|"
            + "A Four-bit_triangle@.2 l.75; B sqr o1 l.24; F low12 c3600 r.1 e.8 k.4; E1 0 0 380 0 120; E2 0 0 70 .1 60; V z.05 y.35 tr12; "
            + "G dig c9000 r.3 m.6; drive warm a.18; echo 1/8 f.3 m.08; verb room s.3 m.07; eq c220; @e2 B.l.35; 1 Brightness .4 F.c2 B.l.3; "
            + "2 Crunch .3 G.r.4 G.c-1.5; 3 Length .4 E1.d.3; 4 Echo .35 echo.m.3; pre3.8; out-1.1",
        "Banjo|Bright strings over a drum skin|"
            + "A Plucked_string@.9 l.55; noise l.77 c.1 t9; F band c1400 r.05 k.35 m.5; G comb c261.63 r.72 k1 m.8; E1 0 0 1100 0 90; V z0 y.5; "
            + "eq m4 f1100 h2 c160; verb room s.35 m.06; @vel noise.l.2 F.c.8; drive warm a.18; 1 Brightness .4 eq.h8 F.c1.4; "
            + "2 Pick .45 noise.l.35; 3 Ring .5 G.r.25; 4 Room .3 verb.m.3; out-3.4",
        "Muted Guitar|A clean electric guitar with the palm on the strings|"
            + "A Plucked_string@.7 u2 d.12 l.78; noise l.48 c.1 t8; F low12 c1700 r.2 e1.8 k.4; E1 0 0 260 0 60; E2 0 0 110 .1 60; V z.05 y.55; "
            + "chorus one r.55 d.35 m.35; squeeze; comp smooth a.4; echo 1/8. f.35 m.12; verb room s.4 m.07; eq c110; @vel F.c1.3; "
            + "drive warm a.18; 1 Brightness .4 F.c2.4; 2 Mute .6 E1.d-.35 E2.d-.2; 3 Chorus .5 chorus.m.45; 4 Echo .4 echo.m.3; pre10.0; "
            + "out-2.6",
        "Dulcimer|Wire strings struck with little hammers|"
            + "A Plucked_string@.62 u2 d.17 w.7 l.62; B Plucked_string@.8 o1 l.25; noise l.56 c.3 t6; G comb c261.63 r.88 k1 m.5; "
            + "E1 0 0 2000 0 700; E2 0 0 120 0 90; V z0 y.55; eq h4 c140; chorus wide r.3 d.4 m.25; verb hall s.4 m.14; @e2 B.l.3; "
            + "@vel A.x.25 noise.l.2; @key E1.d-.12; 1 Brightness .4 A.x.35 eq.h6; 2 Hammer .45 noise.l.35 B.l.3; 3 Ring .5 E1.d.25; "
            + "4 Hall .4 verb.m.3; out-7.4",
        "Tropical Pluck|Soft, woody and sunny|"
            + "A sin fm0 l.78; B sin *4 l0; C tri o1 l.24; noise l.36 c-.2 t12; F low12 c3000 r.05 k.4; E1 1 0 460 0 180; E2 0 0 120 0 90; "
            + "V z.05 y.5; chorus wide r.4 d.4 m.35; echo 1/8. f.35 m.12; verb plate s.45 m.13; @e2 A.a.27; @vel A.a.14; drive warm a.18; "
            + "1 Brightness .4 F.c2 C.l.35; 2 Knock .45 A.a.24; 3 Length .4 E1.d.3; 4 Space .4 verb.m.3 echo.m.12; out.8",
        "Future Pluck|A tight glassy bounce for future bass and pop|"
            + "A saw u5 d.34 l.68; B Phase_distortion@.3 o1 l.4; F low24 c700 r.22 e3.4 k.4; G high12 c180 k.4; E1 1 0 300 0 130; "
            + "E2 0 0 150 0 100; E3 0 0 40 0 40; V v6 z.05 y.45; squeeze; comp multi a.3; chorus wide r.5 d.5 m.45; verb plate s.45 p15 m.15; "
            + "@e3 pitch3; @e2 B.x.4; @vel F.e1.4; drive warm a.18; 1 Brightness .4 F.c2.4 B.x.25; 2 Length .35 E1.d.3 E2.d.25; "
            + "3 Bubble .4 E3.d.25; 4 Space .4 verb.m.3; pre3.7; out.9",
        "Bubble Pluck|Round drops of sound popping upwards|"
            + "A sin l.85; B Resonance@.1 l.35; F lad24 c900 r.55 e2.2 k.6; E1 2 0 300 0 140; E2 0 0 120 0 90; E3 0 0 55 0 50; V z.05 y.5; "
            + "echo 1/8 f.4 m.15; verb plate s.45 m.13; @e3 pitch-7; @e2 B.x.35; @vel F.c1; drive warm a.18; 1 Brightness .4 F.c2.2 B.x.25; "
            + "2 Pop .5 E3.d.3; 3 Length .4 E1.d.3; 4 Space .4 verb.m.3 echo.m.15; out3.3",
        "Detroit Stab|A deep techno chord hit with a moody filter|"
            + "A sqr f-6 l.6; B saw f5 l.6; C FM_hollow@.25 l.42; F lad12 c620 r.35 d.25 e2.4 k.4; E1 1 0 600 .05 260; E2 0 0 340 0 260; "
            + "V v8 z.2 y.5; drive warm a.22; chorus two r.35 d.45 m.38; echo 1/8. f.45 t-.3 m.14; verb hall s.5 t-.2 m.15; eq c90; @e2 C.x.35; "
            + "@vel F.c1.2; 1 Brightness .4 F.c2.5; 2 Metal .45 C.l.5; 3 Length .4 E1.d.25 E2.d.2; 4 Space .4 verb.m.3 echo.m.12; out-1.8",
    };

    private static final String[] WIND_SOUNDS = {
        "Jump Brass|In the style of the 1980 Oberheim OB-Xa, the stadium chord stab|"
            + "A saw f-5 u2 d.16 w.7 l.72; B saw f6 u2 d.16 w.7 l.72; F low12 c3500 r.06 e.7 k.3; E1 4 0 1200 .9 170; E2 2 0 700 .3 200; "
            + "V v8 z.35 y.35; drive warm a.15; chorus wide r.25 d.3 m.25; verb plate s.45 p15 m.12; eq l1 h1; @vel F.c.9; "
            + "1 Brightness .5 F.c2.8; 2 Detune .4 A.f-14 B.f14; 3 Punch .3 F.e2.4 E1.s-.3; 4 Space .35 verb.m.3; out-9.5",
        "Eight-Voice Brass|In the style of a 1981 Jupiter-8 brass section|"
            + "A saw f-3 u2 d.14 l.7; B pw@.25 f5 l.6; F low24 c900 r.14 e2.4 k.4; G high12 c70; E1 25 0 1100 .85 220; E2 70 0 700 .45 260; "
            + "E3 0 0 80 0 60; L1 tri r.5; V v8 z.3 y.35; chorus two r.35 d.3 m.25; verb hall s.4 m.11; @e3 pitch-.35; @l1 B.x.15; @vel F.e1.4; "
            + "1 Brightness .4 F.c2.4; 2 Attack .4 E2.a.25 E1.a.15; 3 Blare .4 F.e2; 4 Space .35 verb.m.3; out-6.9",
        "Five-Voice Brass|In the style of a 1978 Prophet-5, warm and close|"
            + "A saw l.7; B saw f9 l.66; F lad24 c620 r.2 d.25 e2.6 k.5; E1 12 0 900 .8 160; E2 45 0 520 .35 200; L1 sine r5 f1200 note; "
            + "V v5 z.4 y.4; drive warm a.2; verb plate s.35 m.08; eq l1; @l1 pitch.05; @vel F.e1.6; 1 Brightness .4 F.c2.5; "
            + "2 Attack .35 E2.a.25; 3 Bite .4 F.r.35 F.e1.6; 4 Detune .4 B.f22; out-6.5",
        "Soft Brass|Mellow horns in the back row|"
            + "A Brass@.22 f-5 l.72; B saw f6 l.42; F low12 c900 r.05 e1.2 k.4; E1 70 0 900 .85 330; E2 130 0 900 .5 350; "
            + "L1 sine r4.8 f1100 note; V v8 z.25 y.45; chorus ens r.35 d.35 m.25; verb hall s.5 m.15; @l1 pitch.06; @vel F.c1.2 A.x.3; "
            + "1 Brightness .4 F.c2.4 A.x.3; 2 Swell .4 E1.a.3 E2.a.3; 3 Section .4 A.f-10 B.f10; 4 Hall .4 verb.m.3; out-5.5",
        "Trumpet|A solo trumpet that brightens as it is blown harder|"
            + "A Brass@.5 l.82; noise l.2 c.1 t35; F low12 c2600 r.08 e1.2 k.35; E1 28 0 260 .88 90; E2 55 0 300 .6 120; E3 0 0 50 0 40; "
            + "L1 sine r5.4 f650 note; V legato g25 z.1 y.6; eq m4 f1400 h1 c150; verb hall s.4 m.12; @e3 pitch-.8; @e2 A.x.2; "
            + "@l1 pitch.12 lev.02; @vel A.x.5 F.c1.2; 1 Brightness .4 A.x.35 F.c1.8; 2 Vibrato .35 L1.f-.5; 3 Mute 0 G.m1; "
            + "G band c1900 r.35 k.2 m0; 4 Hall .4 verb.m.3; out-4.7",
        "Saxophone|A smoky tenor saxophone|"
            + "A Double_reed@.22 l.72 r0; B saw l.4 r0; noise l.26 c.15; F low12 c2100 r.12 e.8 k.35; E1 32 0 300 .88 100; E2 45 0 350 .55 130; "
            + "E3 0 0 90 0 60; L1 sine r5.1 f550 note; L2 drift r3; V legato g45 z.25 y.55; drive tube a.3; eq l1 m4 f1100 h-1 c90; "
            + "verb room s.5 m.1; @e3 pitch-1.1; @l1 pitch.16 lev.03; @l2 F.c.25; @vel F.c1.4 A.x.3; 1 Brightness .4 F.c2 A.x.3; "
            + "2 Growl .4 drive.a.5; 3 Breath .4 noise.l.35; 4 Room .35 verb.m.3; out-4.2",
        "Flute|A concert flute, with air around the note|"
            + "A Flute@.18 l.82; noise l.3 c.05; F low12 c3600 r0 k.5; G high12 c220 k.7; E1 45 0 300 .9 130; E2 0 0 80 0 60; "
            + "L1 sine r5 f500 note; V legato g25 z.12 y.5; eq h1; verb hall s.45 m.14; @e2 noise.l.25; @l1 lev.05 pitch.06; @vel A.x.45; "
            + "1 Brightness .35 A.x.6 F.c1.4; 2 Breath .4 noise.l.4; 3 Vibrato .45 L1.f-.55; 4 Hall .4 verb.m.3; out-4.7",
        "French Horn|A noble horn from the back of the hall|"
            + "A Brass@.16 l.82 r0; B sin l.3 r0; noise l.14 c-.4 t60; F low12 c950 r.08 e.9 k.45; E1 65 0 500 .88 220; E2 110 0 500 .55 240; "
            + "E3 0 0 90 0 60; L1 sine r4.6 f1000 note; V v6 z.15 y.55; eq m2 f500 h-3; verb hall s.6 p25 m.21; @e3 pitch-.6; @l1 pitch.06; "
            + "@vel A.x.45 F.c1.2; 1 Brightness .35 A.x.4 F.c2; 2 Swell .4 E1.a.3 E2.a.25; 3 Section 0 chorus.m.5; chorus ens r.3 d.5 m0; "
            + "4 Hall .5 verb.m.3; out-9.0",
        "Pan Flute|Blown bamboo pipes with a breathy chiff|"
            + "A sin l.8; B sin *3 l.2; noise l.42 c-.05; F low12 c3000 k.6; G band c523 r.62 k1 m.4; E1 25 0 260 .75 170; E2 0 0 110 .15 80; "
            + "E3 0 0 60 0 50; L1 sine r5 f500 note; V v6 z.15 y.45; verb hall s.5 m.17; eq c150; @e2 noise.l.35 B.l.2; @e3 pitch.5; @l1 lev.05; "
            + "@vel B.l.2; 1 Brightness .35 B.l.45 F.c1.6; 2 Breath .45 noise.l.4; 3 Vibrato .4 L1.f-.55; 4 Hall .4 verb.m.3; out-.4",
        "Clarinet|Woody, hollow and round|"
            + "A Clarinet@.35 l.82; noise l.13 c.1; F low12 c2600 r.05 k.5; E1 32 0 300 .92 90; E2 0 0 60 0 50; L1 sine r4.8 f1100 note; "
            + "V legato g20 z.1 y.5; eq m2 f1200; verb room s.55 m.11; @e2 noise.l.15; @l1 pitch.05; @vel A.x.5 F.c.8; "
            + "1 Brightness .35 A.x.5 F.c1.6; 2 Breath .35 noise.l.35; 3 Vibrato .3 L1.f-.5; 4 Room .4 verb.m.3; out-6.5",
        "Oboe|A thin, singing double reed|"
            + "A Double_reed@.72 l.8; noise l.1 c.3; F low12 c4200 r.05 k.3; G high12 c260 r.1 k.6; E1 28 0 260 .92 80; L1 sine r5.3 f500 note; "
            + "V legato g18 z.1 y.45; eq m3 f1300; verb hall s.42 m.12; @l1 pitch.1 lev.025; @vel F.c1; 1 Brightness .4 F.c1.8 A.x.3; "
            + "2 Vibrato .45 L1.f-.55; 3 Breath .35 noise.l.35; 4 Hall .4 verb.m.3; out-4.2",
        "Shakuhachi|In the style of the 1984 Emulator II bamboo flute|"
            + "A Flute@.42 l.72; noise l.46 c-.05; F dig c9000 r.18 k.1 m.5; G band c261.63 r.4 k1 m.3; E1 40 0 700 .7 320; E2 0 0 200 .1 120; "
            + "E3 0 0 130 0 100; L1 sine r4.6 f700 note; V v6 z.15 y.5; echo 1/4 f.35 t-.2 m.1; verb hall s.62 m.22; eq c140; @e2 noise.l.42; "
            + "@e3 pitch-1.6 A.x.4; @l1 pitch.16 lev.06; @vel A.x.3; 1 Brightness .35 A.x.4 eq.h7; 2 Breath .45 noise.l.4; 3 Scoop .45 E3.d.3; "
            + "4 Space .45 verb.m.3; out-4.8",
        "Harmonica|A blues harp cupped in both hands|"
            + "A Reed_piano@.75 l.66; B Double_reed@.5 f6 l.45; noise l.12 c.3; F band c1500 r.0 k.25 m.55; E1 35 0 300 .92 90; E3 0 0 120 0 80; "
            + "L1 sine r5.2; V v6 z.15 y.5; drive tube a.38; eq m3 f1800 c200; verb room s.45 m.08; echo 1/16. f.15 t-.2 m.04; @e3 pitch-.9; "
            + "@l1 lev.07 F.c.35; @vel F.c.9; 1 Brightness .4 F.c1.8 A.x.2; 2 Bend .4 E3.d.35; 3 Amp .4 drive.a.5; 4 Hand_speed .5 L1.r1.5; "
            + "out-.8",
        "Tape Brass|A three-piece brass section on a tape keyboard|"
            + "A Brass@.45 f-4 l.66; B Brass@.35 o-1 f4 l.5; C saw f3 l.3; noise l.2 c.1; F low12 c2100 r.05 e.8 k.3; G high12 c180; "
            + "E1 40 0 450 .82 130; E2 50 0 400 .5 150; L1 sine r.8; L2 drift r6.5; V v8 z.5 y.2; drive tube a.38; eq m3 f1200 h-6; "
            + "verb room s.5 t-.3 m.1; @l1 pitch.05; @l2 pitch.04 lev.05; 1 Brightness .4 F.c2.2; 2 Tape_wobble .4 L1.r2 L2.r1.5; "
            + "3 Hiss .35 noise.l.35; 4 Room .35 verb.m.3; out-3.1",
    };

    private static final String[] STRING_SOUNDS = {
        "Eight-Voice Strings|In the style of a 1981 Jupiter-8 string pad|"
            + "A saw u3 d.28 w.9 l.68; B pw@.15 f7 l.56; F low24 c2600 r.06 e.6 k.35; G high12 c190 k.5; E1 260 0 900 .9 700; "
            + "E2 300 0 1200 .6 700; L1 tri r.7; L2 tri r.43; V v8 z.3 y.3; chorus two r.4 d.45 m.45; verb hall s.5 m.14; @l1 B.x.3; @l2 F.c.12; "
            + "@vel F.c.7; drive warm a.18; 1 Brightness .45 F.c2.6; 2 Movement .45 L1.r2.5 B.x.2; 3 Swell .45 E1.a.35 E1.r.25; "
            + "4 Space .4 verb.m.3; out-5.7",
        "String Machine|In the style of a 1974 Solina String Ensemble|"
            + "A saw l.6; B saw o1 l.52; F low12 c4200 r0 k.15; G high12 c260 k.3; E1 90 0 100 1 480; V v12 z.05 y.2; chorus ens r.5 d.75 m.75; "
            + "phaser r.12 d.6 f.4 c1200 m0; eq m1 f1500; verb hall s.4 m.09; drive warm a.18; 1 Brightness .45 F.c2.2; 2 Phaser 0 phaser.m.5; "
            + "3 Swell .35 E1.a.4 E1.r.25; 4 Octave .5 B.l.5 A.l-.25; out-3.9",
        "Violin|A solo violin with bow noise and late vibrato|"
            + "A Strings@.62 l.8 r0; B asaw@.1 l.3 r0; noise l.17 c.25; F low12 c4200 r.05 k.3; G high12 c230 k.6; E1 70 0 400 .92 140; "
            + "E2 0 0 130 0 80; L1 sine r5.8 f600 note; L2 drift r4; V legato g45 z.2 y.5; eq m3 f2800 h-1; verb hall s.45 m.14; "
            + "@l1 pitch.16 lev.025; @l2 lev.03 F.c.2; @e2 noise.l.2 pitch-.2; @vel F.c1.2; 1 Brightness .4 F.c1.8 A.x.3; "
            + "2 Vibrato .45 L1.f-.55; 3 Bow .4 noise.l.35; 4 Hall .4 verb.m.3; out-6.1",
        "Cello|A solo cello, dark and close|"
            + "A Strings@.32 l.82 r0; B saw l.32 r0; noise l.2 c-.1; F low12 c1700 r.1 k.35; E1 85 0 450 .92 180; E2 0 0 160 0 90; "
            + "L1 sine r5.1 f750 note; L2 drift r3.2; V legato g60 z.2 y.5 tr-12; eq l1 m4 f420 h-2 c55; verb hall s.42 m.12; "
            + "@l1 pitch.15 lev.02; @l2 lev.03 F.c.2; @e2 noise.l.2; @vel F.c1.3; 1 Brightness .4 F.c2; 2 Vibrato .45 L1.f-.55; "
            + "3 Bow .4 noise.l.35; 4 Hall .4 verb.m.3; out-9.2",
        "Pizzicato|A string section plucking together|"
            + "A Plucked_string@.35 u3 d.2 l.75; noise l.62 c-.35 t14; F low12 c1500 r.1 e1.6 k.45; E1 1 0 330 0 150; E2 0 0 110 .1 80; "
            + "V v8 z.15 y.6; eq m3 f500 c120; verb hall s.48 m.18; @vel F.c1.5; drive warm a.18; 1 Brightness .4 F.c2.4 A.x.3; "
            + "2 Finger .45 noise.l.35; 3 Length .4 E1.d.3; 4 Hall .45 verb.m.3; pre10.0; out-2.3",
        "Cinematic Strings|A large orchestra section, slow bows and a long hall|"
            + "A Strings@.5 u5 d.33 w.95 l.7; B Strings@.3 o-1 u3 d.35 l.45; C Strings@.7 o1 u2 d.3 l.22; noise l.12 c.1; "
            + "F low12 c2900 r.03 k.3; E1 330 0 900 .92 900; L1 sine r5.2 f1200 note; L2 drift r.8; V v6 z.35 y.55; eq l1 m1 f400 c45; "
            + "verb hall s.66 p25 m.25; @l1 pitch.05; @l2 F.c.35; @vel F.c1.6; 1 Brightness .4 F.c2.2 A.x.3; 2 Swell .5 E1.a.35; "
            + "3 Basses .45 B.l.5; 4 Hall .5 verb.m.3; out-6.7",
        "Tremolo Strings|A nervous shiver of short bows|"
            + "A Strings@.6 u4 d.38 l.75; noise l.2 c.15; F low12 c3300 r.05 k.3; G high12 c170 k.4; E1 90 0 500 .92 320; L1 tri r9.5; "
            + "L2 drift r8; V v6 z.35 y.5; eq m2 f2500; verb hall s.52 m.17; @l1 lev.17 noise.l.12; @l2 lev.08 pitch.05; @vel F.c1.3; "
            + "drive warm a.18; 1 Brightness .4 F.c2; 2 Shiver_speed .5 L1.r1.5 L2.r1; 3 Bow .4 noise.l.35; 4 Hall .4 verb.m.3; out-5.5",
        "Short Strings|Tight, biting ensemble bows for ostinatos|"
            + "A Strings@.68 u4 d.32 l.75; B Strings@.4 o-1 l.38; noise l.36 c.05 t45; F low12 c2600 r.08 e1.4 k.35; E1 10 0 260 .12 170; "
            + "E2 4 0 150 .15 120; V v8 z.25 y.6; squeeze; comp punch a.25; eq m2 f1100 c60; verb hall s.48 m.17; @vel F.c1.6 noise.l.15; "
            + "drive warm a.18; 1 Brightness .4 F.c2.2; 2 Length .35 E1.d.3 E1.s.6; 3 Bow .45 noise.l.35; 4 Hall .4 verb.m.3; pre1.7; out-.5",
        "Disco Strings|Sweet octave strings with a fast wide ensemble|"
            + "A saw o1 u3 d.22 l.6; B Strings@.7 l.5; F low24 c5200 r.05 k.2; G high12 c330 k.4; E1 55 0 400 .9 260; E3 0 0 110 0 80; "
            + "L1 sine r5.6 f500 note; V v8 z.25 y.4; chorus ens r.62 d.6 m.5; verb plate s.5 m.15; eq h2; @e3 pitch-1.2; @l1 pitch.1; "
            + "@vel F.c.9; drive warm a.18; 1 Brightness .45 F.c2; 2 Scoop .4 E3.d.35; 3 Octave .5 A.l.35 B.l-.3; 4 Space .4 verb.m.3; out-4.6",
        "Two-String Fiddle|In the style of the Chinese erhu, a voice on two strings|"
            + "A Throat@.35 l.62 r0; B Strings@.75 l.5 r0; noise l.14 c.2; F band c1500 r.0 k.45 m.5; G low12 c4600 k.2; E1 60 0 400 .92 160; "
            + "E3 0 0 170 0 120; L1 sine r5.7 f350 note; V legato g110 z.2 y.5; eq m4 f1200 c220; verb hall s.5 m.17; @e3 pitch-1.4; "
            + "@l1 pitch.2; @vel F.c.9; 1 Brightness .4 G.c1.8 F.c1; 2 Vibrato .5 L1.f-.55; 3 Slide .45 E3.d.3 glide.2; 4 Hall .45 verb.m.3; "
            + "out-3.5",
    };

    private static final String[] BELL_SOUNDS = {
        "Tubular Bells|Long orchestral chimes|"
            + "A sin fm.26 l.72; B sin *3.5 l.14; C sin *1 l.38; E1 1 0 5500 0 2600; E2 0 0 2600 .1 2000; E3 0 0 60 0 50; V z.03 y.5; "
            + "chorus wide r.2 d.3 m.25; verb hall s.6 m.2; eq c120; @e2 A.a.2; @vel A.a.14; @e3 noise.l.3; noise l.14 c.3 t30; "
            + "1 Brightness .4 A.a.26; 2 Strike .4 noise.l.35 B.l.35; 3 Ring .5 E1.d.2 E1.r.2; 4 Hall .45 verb.m.3; out-5.1",
        "FM Bell|In the style of the 1983 DX7 bell, two pairs of operators|"
            + "A sin fm.1 l.7; B sin *3.5 l0; C sin fm.24 o1 l.3; E1 1 0 3600 0 1500; E2 0 0 1500 0 1200; E3 0 0 400 0 300; V z.03 y.55; "
            + "chorus one r.35 d.35 m.35; echo 1/8. f.35 m.08; verb plate s.55 m.17; @e2 A.a.36; @e3 C.l.22; @vel A.a.18; "
            + "1 Brightness .4 A.a.28; 2 Sparkle .4 C.l.4 C.a.25; 3 Ring .5 E1.d.2 E1.r.2; 4 Space .45 verb.m.3; out-4.3",
        "Crystal|In the style of the glassy bells inside a Roland D-50|"
            + "A Glass@.55 l.58; B FM_metal@.08 o1 l.3; C saw u2 d.25 l.26; F low12 c6000 r.05 k.3; G high12 c260 k.5; E1 2 0 2400 .15 1400; "
            + "E2 0 0 800 .1 600; L1 sine r.4; V z.08 y.5; chorus two r.45 d.5 m.45; echo 1/8. f.45 m.15; verb shim s.45 m.14; @e2 A.x.35 B.x.2; "
            + "@l1 B.x.05; @vel A.x.25; 1 Brightness .4 F.c1.6 A.x.35; 2 Bells .5 B.l.45; 3 Air .4 C.l.45; 4 Space .45 verb.m.3 echo.m.12; "
            + "out.0",
        "Gong|A huge struck bronze plate, more colour than note|"
            + "A Metallic@.55 u3 d.42 o-1 l.62; B sin *1.41 fm.35 o-1 l.45; C sin *2.76 o-1 l.0; noise l.32 c-.3 t500; "
            + "F low12 c1100 r.1 e1.5 k.2; E1 6 0 7000 0 3500; E2 350 0 3000 .1 2000; L1 drift r2.5; V v6 z.3 y.6; chorus wide r.15 d.5 m.4; "
            + "verb hall s.72 m.24; @e2 A.x.35 B.a.2; @l1 lev.06 F.c.3; @vel F.c1.5; 1 Brightness .4 F.c2.4; 2 Strike .4 noise.l.4; "
            + "3 Clash .4 B.l.45 B.a.25; 4 Temple .5 verb.m.3; out-.3",
        "Steel Drum|A Trinidad tenor pan|"
            + "A sin fm.12 l.8; B sin *2 l.38; C sin *3.01 l.12; noise l.39 c.05 t9; E1 1 0 780 0 260; E2 40 0 380 .05 220; E3 0 0 60 0 50; "
            + "L1 sine r6.5; V z.12 y.55; eq m3 f1100 c150; verb room s.55 m.13; @e2 B.l.25 A.a.22; @e3 pitch.35; @l1 lev.03; @vel A.a.2; "
            + "drive warm a.18; 1 Brightness .4 A.a.26 C.l.35; 2 Stick .4 noise.l.35; 3 Length .45 E1.d.25; 4 Room .4 verb.m.3; pre1.0; out-3.5",
        "Glockenspiel|Small steel bars, high and clear|"
            + "A sin l.78; B sin *2.76 l0; C sin *5.4 l0; noise l.42 c.6 t5; E1 0 0 1900 0 900; E2 0 0 420 0 300; E3 0 0 110 0 90; "
            + "V z.02 y.55 tr12; verb hall s.4 m.15; eq h2; @e2 B.l.36; @e3 C.l.38; @vel C.l.3; @key E1.d-.1; 1 Brightness .4 B.l.35 C.l.3; "
            + "2 Mallet .45 noise.l.4; 3 Ring .5 E1.d.2 E1.r.2; 4 Hall .4 verb.m.3; out-4.6",
        "Marimba|Rosewood bars over long resonators|"
            + "A sin l.85; B sin *4 l0; C sin *9.9 l0; noise l.48 c-.4 t12; E1 1 0 750 0 260; E2 0 0 130 0 90; E3 0 0 32 0 30; V z.03 y.6; "
            + "eq l1; verb room s.55 m.12; @e2 B.l.42; @e3 C.l.36; @vel B.l.35; @key E1.d-.22; drive warm a.18; 1 Brightness .4 B.l.35 eq.h6; "
            + "2 Mallet .4 noise.l.35 C.l.25; 3 Length .45 E1.d.25; 4 Room .35 verb.m.3; out-1.7",
        "Vibraphone|Metal bars with turning fans|"
            + "A sin l.82; B sin *4 l.1; C sin *10 l0; noise l.28 c-.35 t9; E1 2 0 3600 0 700; E2 0 0 500 0 300; E3 0 0 40 0 30; L1 sine r5.4; "
            + "V z.02 y.6; chorus wide r.3 d.2 m.15; verb hall s.4 m.13; @l1 lev.085; @e2 B.l.28; @e3 C.l.28; @vel B.l.35; @key E1.d-.14; "
            + "1 Brightness .4 B.l.4; 2 Fan_speed .5 L1.r2; 3 Ring .5 E1.d.15 E1.r.25; 4 Hall .4 verb.m.3; out-6.7",
        "Music Box|A little comb plucked by a turning drum|"
            + "A sin l.78; B sin *5.9 l0; C sin *2 l.16; noise l.34 c.65 t4; E1 0 0 1300 0 700; E2 0 0 140 0 100; L1 drift r1.4; "
            + "V z.22 y.45 tr12; eq c300 h2; echo 1/8. f.25 m.06; verb room s.45 m.12; @e2 B.l.34; @l1 pitch.05; @vel B.l.25; drive warm a.18; "
            + "1 Brightness .4 C.l.4 B.l.25; 2 Pluck .45 noise.l.4; 3 Winding_down .3 L1.r3 z.6; 4 Room .4 verb.m.3; out-1.4",
        "Celesta|A keyboard of soft bells|"
            + "A sin l.82; B sin *3 l.1; C sin *5.4 l0; noise l.25 c-.1 t8; E1 1 0 1700 0 520; E2 0 0 350 0 250; E3 0 0 70 0 60; "
            + "V z.02 y.55 tr12; verb hall s.4 m.15; @e2 B.l.26; @e3 C.l.24; @vel B.l.25; @key E1.d-.1; 1 Brightness .4 B.l.4 C.l.2; "
            + "2 Hammer .4 noise.l.35 C.l.2; 3 Ring .5 E1.d.2; 4 Hall .4 verb.m.3; out-3.8",
        "Church Bell|One great bronze bell with its minor-third hum|"
            + "A sin l.6; B sin *1.2 l.5; C Bell_partials@.4 o-1 l.45; noise l.3 c.0 t60; F low12 c3600 r.05 e1.2 k.3; E1 2 0 8000 0 4000; "
            + "E2 0 0 2200 .1 2000; L1 sine r1.1; V v6 z.05 y.45; verb hall s.74 p20 m.24; @e2 B.l.25; @l1 lev.04 A.p.2; @vel F.c1.2; "
            + "1 Brightness .4 F.c2.2 C.x.3; 2 Clapper .4 noise.l.4; 3 Ring .5 E1.d.15 E1.r.1; 4 Distance .45 verb.m.3; out-6.6",
        "Singing Bowl|A bowl rubbed at the rim, beating slowly|"
            + "A sin f-3 l.75; B sin f4 l.55; C sin *2.83 l.3; noise l.06 c.2; E1 700 0 6000 .6 3000; E2 1200 0 4000 .6 3000; L1 sine r1.3; "
            + "L2 sine r.21; V v6 z.1 y.4; verb hall s.76 m.26; @l1 lev.06; @l2 C.l.15; @e2 C.l.1; 1 Brightness .35 C.l.45; "
            + "2 Beating .4 A.f-7 B.f7 L1.r1; 3 Rub .5 E1.a.3; 4 Temple .5 verb.m.3; out-9.5",
        "Gamelan Bell|Bronze keys tuned to shimmer in pairs|"
            + "A Gamelan@.3 f-9 l.7; B Gamelan@.45 f10 l.5; noise l.48 c-.05 t14; F low12 c3400 r.1 e1.4 k.4; E1 1 0 2200 0 1100; "
            + "E2 0 0 600 .1 500; V z.05 y.5; verb hall s.5 m.17; eq c110; @e2 A.x.25; @vel F.c1.3; drive warm a.18; 1 Brightness .4 F.c2 A.x.3; "
            + "2 Shimmer .45 A.f-12 B.f12; 3 Mallet .4 noise.l.35; 4 Temple .45 verb.m.3; out-2.6",
        "Hang Drum|A steel hand pan, hollow and gentle|"
            + "A sin l.82; B sin *2 l.34; C sin *3 l.2; noise l.59 c-.55 t18; E1 3 0 1500 0 800; E2 0 0 700 0 500; E3 0 0 90 0 80; V z.06 y.6; "
            + "chorus wide r.2 d.3 m.2; verb hall s.5 m.18; eq l1 h-1; @e2 B.l.25 C.l.2; @e3 C.l.15; @vel C.l.3 B.l.2; "
            + "1 Brightness .4 C.l.4 B.l.25; 2 Hand .45 noise.l.4; 3 Ring .5 E1.d.25; 4 Space .45 verb.m.3; out-7.1",
        "Xylophone|Hard sticks on short wooden bars|"
            + "A sin l.8; B sin *3 l0; C sin *6.2 l0; noise l.59 c.15 t6; E1 0 0 300 0 160; E2 0 0 90 0 60; E3 0 0 30 0 30; V z.02 y.55 tr12; "
            + "verb room s.5 m.12; @e2 B.l.5; @e3 C.l.45; @vel C.l.3 B.l.2; @key E1.d-.1; drive warm a.18; 1 Brightness .4 B.l.35 eq.h7; eq h1; "
            + "2 Stick .45 noise.l.35 C.l.25; 3 Length .4 E1.d.3; 4 Room .35 verb.m.3; out2.3",
        "Hyper Bell|A sweet, tight digital bell for pop hooks|"
            + "A sin fm.16 u3 d.16 l.72; B sin *4 l0; C FM_bright@.15 o1 l.3; F high12 c200 k.6; E1 0 0 900 0 350; E2 0 0 300 0 200; "
            + "E3 0 0 35 0 30; V z.03 y.45; squeeze; comp punch a.35; chorus wide r.5 d.5 m.45; echo 1/16. f.3 m.09; verb plate s.45 m.14; "
            + "eq h3; @e2 A.a.32 C.x.3; @e3 pitch12; @vel A.a.14; drive warm a.18; 1 Brightness .4 A.a.26 C.l.25; 2 Chirp .4 E3.d.25; "
            + "3 Length .45 E1.d.25; 4 Space .4 verb.m.3; pre10.0; out-1.9",
    };

    private static final String[] CHIP_SOUNDS = {
        "Pulse Chip|In the style of a 1983 NES pulse channel|"
            + "A Chip_pulses@.333 l.8; E1 0 0 400 .7 30; L1 sine r6 f280 note; L2 step:0,.5,1,1 r8 once; V mono z0 y.3; drive bits a.45; "
            + "@l1 pitch.15; @l2 A.x.33; 1 Duty .3 A.x.6; 2 Vibrato .4 L1.f-.5; 3 Length .5 E1.s.6 E1.d.2; 4 Echo 0 echo.m.3; "
            + "echo 1/8 f.35 clean m0; out-5.2",
        "Chip Arp|One key plays a tumbling octave and fifth, like old computer games|"
            + "A Chip_pulses@.12 l.8; E1 0 0 500 .6 40; L1 step:0,.5833,1,.5833 r12 note; V mono z0 y.3; drive bits a.4; "
            + "echo 1/8. f.3 clean m.08; @l1 pitch12; 1 Duty .3 A.x.55; 2 Arp_speed .5 L1.r2.5; 3 Length .5 E1.s.5 E1.d.2; 4 Echo .3 echo.m.3; "
            + "out-4.6",
        "Triangle Bass|In the style of the NES triangle channel|"
            + "A Four-bit_triangle@0 l.9; E1 0 0 100 1 12; E3 0 0 28 0 20; V mono z0 y.3; @e3 pitch7; 1 Brightness 0 A.x.75 drive.m.8; "
            + "drive hard a.4 m0; 2 Kick .4 E3.d.3; 3 Glide 0 glide.4; 4 Octave 0 B.l.6; B Four-bit_triangle@0 o1 l0; out-9.3",
        "SID Sync|In the style of the 1982 Commodore 64 chip, two voices locked|"
            + "A sqr sync.25 l.75; B Bit_saw@.1 l.4; F low12 c3000 r.4 d.35 k.2; E1 2 0 600 .75 90; E2 0 0 700 .2 200; L1 sine r6.4 f350 note; "
            + "L2 tri r.6; V mono g25 z0 y.3; drive bits a.25; echo 1/8. f.3 m.07; @e2 A.a.42; @l1 pitch.16; @l2 F.c.6; @vel A.a.1; "
            + "1 Sync .35 A.a.5; 2 Brightness .5 F.c2.2; 3 Vibrato .4 L1.f-.5; 4 Echo .3 echo.m.3; out-8.9",
        "SID Pad|A Commodore 64 chord with sweeping pulse widths|"
            + "A pw@.35 l.72; B pw@.2 f12 l.55; C tri o-1 l.4; F low12 c1500 r.35 d.3 k.2; E1 120 0 600 .85 420; L1 tri r.9; L2 tri r.62; "
            + "L3 sine r.2; V v6 z.05 y.25; drive bits a.32 m.7; chorus one r.4 d.3 m.25; echo 1/8. f.35 m.1; verb plate s.35 m.06; @l1 A.x.42; "
            + "@l2 B.x.38; @l3 F.c.7; @vel F.c.5; 1 Movement .4 F.c2.2 L1.r2; 2 Pulse_speed .4 L2.r2.5; 3 Crunch .4 drive.a.35; "
            + "4 Echo .35 echo.m.3; out-11.2",
        "Chip Lead|A bold console lead with a fast wobble in width|"
            + "A Chip_pulses@.05 l.75; B Chip_pulses@.4 f9 l.5; E1 0 0 500 .8 60; L1 sine r6.8 f220 note; L2 sqr r11; V legato g40 z0 y.3; "
            + "drive bits a.38; echo 1/8. f.35 clean m.12; @l1 pitch.2; @l2 A.x.08; 1 Duty .3 A.x.5 B.x.3; 2 Vibrato .5 L1.f-.5; "
            + "3 Slide .35 glide.4; 4 Echo .4 echo.m.3; out-6.6",
        "Handheld Wave|In the style of the 1989 Game Boy wave channel|"
            + "A Four-bit_waves@.4 l.8; B sqr o1 l.18; F low12 c4600 k.2; E1 1 0 600 .75 50; L1 sine r5.8 f300 note; L2 tri r.7; "
            + "V mono g20 z0 y.25; drive bits a.5; eq c110; @l1 pitch.14; @l2 A.x.12; 1 Wave .4 A.x.7; 2 Vibrato .4 L1.f-.5; "
            + "3 Brightness .5 F.c2; 4 Echo 0 echo.m.3; echo 1/8 f.3 m0; out-5.2",
        "SID Bass|A growling home-computer bass with a dirty filter|"
            + "A Bit_saw@.0 l.7; B pw@.2 f7 l.6; F low12 c650 r.5 d.55 e2.3 k.3; E1 1 0 500 .7 60; E2 0 0 280 .15 90; L1 tri r1.1; "
            + "V mono g20 z0 y.35; drive bits a.3 m.7; eq c32; @l1 B.x.35; @vel F.c.8; 1 Brightness .4 F.c2.4; 2 Squelch .45 F.r.35 F.e1.6; "
            + "3 Pulse .4 L1.r2.5; 4 Crunch .35 drive.a.35; out-9.8",
        "Console FM|In the style of the 1988 Mega Drive sound chip|"
            + "A sin fm.36 l.78; B sin self.35 *2 l.0; C sin fm.2 o1 l.24; E1 1 0 700 .6 80; E2 0 0 350 .25 120; L1 sine r6.2 f350 note; "
            + "V mono g15 z0 y.35; drive bits a.32 m.6; echo 1/8 f.3 m.07; eq l1; @e2 A.a.2; @l1 pitch.13; @vel A.a.12; 1 Brightness .4 A.a.3; "
            + "2 Metal .4 B.a.5; 3 Vibrato .4 L1.f-.5; 4 Echo .3 echo.m.3; out-4.6",
        "Chip Bell|A pixel coin and its little tail|"
            + "A Chip_pulses@.6 l.6; B sin o2 l.4; C tri o1 l.4; E1 0 0 700 0 150; E3 0 0 70 0 60; V z0 y.35; F dig c12000 r.42; "
            + "drive warm a.18; echo 1/16. f.45 clean m.16; eq c200; @e3 B.l.4; @l1 lev.05; L1 sqr r14; 1 Brightness .4 B.l.4 A.x-.4; "
            + "2 Length .4 E1.d.3; 3 Flutter .4 L1.r1.5; 4 Echo .45 echo.m.3 echo.f.2; pre4.0; out-2.2",
    };

    private static final String[] TEXTURE_SOUNDS = {
        "Riser|Climbs for four bars, then holds its breath|"
            + "A saw u7 d.5 l.6; B Sync_saw@.1 l.4; noise l.4 c-.1; F low24 c350 r.3 k0; G high12 c120; E1 1800 0 2000 1 350; "
            + "L1 draw:0,1 t64 once; L2 tri t2; V v4 z.2 y.2; phaser r.2 d.6 f.5 c900 m.25; echo 1/8. f.4 m.12; verb hall s.62 m.22; "
            + "@l1 pitch12 F.c4.6 noise.l.22 B.x.7; @l2 lev.05; 1 Brightness .4 F.c2 noise.c.4; 2 Length .15 L1.r7; 3 Noise .5 noise.l.4; "
            + "4 Space .45 verb.m.3; out-5.3",
        "Downer|Falls away and leaves room for the beat|"
            + "A saw u5 d.5 l.6; B FM_hollow@.6 l.4; noise l.48 c.1; F low24 c9000 r.25 k0; E1 2 0 5000 0 1200; "
            + "L1 draw:0,.35,.6,.78,.9,1 t32 once; V v4 z.2 y.2; phaser r.3 d.6 f.4 c800 m.2; echo 1/8. f.45 m.15; verb hall s.66 m.25; "
            + "@l1 pitch-24 F.c-5.6 B.x-.5; 1 Brightness .5 F.c1.6; 2 Length .25 L1.r6 E1.d-.2; 3 Noise .5 noise.l.4; 4 Space .5 verb.m.3; "
            + "out-3.4",
        "Laser|A zap from a toy space gun|"
            + "A saw sync.2 l.75; B sin o1 l.5; F lad24 c2500 r.45 k.3 e1.5; E1 0 0 330 0 90; E2 0 0 150 0 80; E3 0 0 210 0 100; V v4 z.05 y.3; "
            + "drive warm a.25; echo 1/16. f.45 m.17; verb plate s.4 m.1; @e3 pitch40 A.a.5; @vel F.c.7; 1 Brightness .45 F.c2; "
            + "2 Length .4 E3.d.25 E1.d.25; 3 Sync .4 A.a.5; 4 Echo .4 echo.m.3; out3.8",
        "Wind|Air moving over an open field|"
            + "noise l.62 c-.15; A sin l0; F band c520 r.42 k.5; G low12 c3000; E1 900 0 1000 .95 1800; L1 drift r.22; L2 drift r.5; "
            + "L3 sine r.1; V v4 z.3 y.2; chorus wide r.1 d.5 m.4; verb hall s.68 m.24; @l1 F.c1.6; @l2 noise.l.32 F.r.18; @l3 F.c.4; "
            + "drive warm a.18; 1 Movement .4 F.c2 L1.r2; 2 Whistle .4 F.r.45; 3 Gusts .4 L2.r3; 4 Distance .5 verb.m.3; pre10.0; out4.8",
        "Vinyl Dust|The crackle and hum of an old record|"
            + "noise l.62 c.12; A sin l.0; B sin o-1 l.16; F band c1500 r.03 k0 m.7; E1 20 0 200 1 300; "
            + "L1 step:0,.05,.9,0,0,.3,0,.1,0,0,1,0,.2,0,0,.6,0,.1,.4,0,0,.8,0,0,.15,0,0,.5,0,.05,0,.3 r1.3; L2 steps r23; L3 sine r.55; "
            + "V v2 z.1 y.3; drive hard a.3; eq c60 h-3; verb room s.2 m.03; @l1 noise.l.34; @l2 noise.l.3 F.c.8; @l3 lev.04; "
            + "1 Brightness .4 F.c1.8 eq.h8; 2 Crackle .5 noise.l.3 L2.r1.5; 3 Hum .4 B.l.4; 4 Turntable_speed .4 L1.r1.5 L3.r1; out-2.0",
        "Radio|Lost between stations on a short-wave dial|"
            + "A sin fm.3 l.55; B Vowels_a_e_i_o_u@.3 o-1 l0; noise l.42 c.25; F band c1500 r.2 d.3 k0; G dig c4500 r.4 m.6; "
            + "E1 40 0 300 .95 200; L1 drift r1.4; L2 steps r7; L3 drift r.5; V v4 z.8 y.3; drive tube a.4; eq c280 h-5; "
            + "phaser r.15 d.7 f.5 c1300 m.3; verb room s.3 m.05; @l1 F.c.8 A.a.25; @l2 B.x.6 noise.l.12; @l3 pitch.4 A.l.2; "
            + "1 Dial .4 F.c1.8 A.a.3; 2 Static .5 noise.l.45; 3 Speech .4 L2.r2; 4 Crunch .4 G.r.55 G.c-2; out2.1",
        "Swarm|A cloud of insects that will not settle|"
            + "A saw u9 d.72 w1 l.62; B Grit@.4 u5 d.7 l.45; F band c1400 r.12 k.2 m.8; E1 350 0 800 .95 900; L1 drift r3.4; L2 tri r11; "
            + "L3 drift r1.1; V v4 z1 y.3; chorus ens r.8 d.8 m.5; verb hall s.52 m.17; @l1 F.c.9 pitch.25; @l2 lev.1; @l3 A.d.25 B.x.4; "
            + "@vel F.c.6; drive warm a.18; 1 Brightness .4 F.c2.2; 2 Agitation .45 L1.r2.5 L2.r1.2; 3 Spread .5 A.d.4 B.d.35; "
            + "4 Distance .4 verb.m.3; out-1.8",
        "Machine Room|Motors, pipes and a loose plate somewhere|"
            + "A FM_metal@.4 o-1 l.5 r0; B Grit@.2 o-1 ring.6 l.45 r0; C sqr *1.41 l0 r0; noise l.36 c-.4; F comb c130.81 r.78 k1 m.55; "
            + "G low24 c2200 r.15; E1 250 0 500 .95 700; L1 step:1,.2,.55,.1,.8,.15,.4,0 t8; L2 drift r.6; L3 sqr r8.5; V v3 z.3 y.3; "
            + "drive hard a.4; verb room s.6 t-.3 m.16; @l1 A.x.45 noise.l.15; @l2 G.c.8 B.x.4; @l3 lev.06; 1 Movement .4 G.c2 A.x.3; "
            + "2 Machine_speed .4 L1.r6 L3.r1.5; 3 Rust .45 drive.a.4 B.a.3; 4 Hall .4 verb.m.3; out-7.3",
        "Rain|Steady rain with drops close by|"
            + "noise l.66 c.42; A sin o2 l0; F high12 c900 r.05 k0; G low12 c9500; E1 700 0 500 1 1200; L1 steps r17; L2 steps r26; "
            + "L3 drift r.4; V v3 z.3 y.3; chorus wide r.3 d.7 m.5; verb room s.6 m.14; @l1 noise.l.13 F.c.6; @l2 A.l.3 pitch9; @l3 G.c.5; "
            + "drive warm a.18; 1 Brightness .45 G.c1.4 F.c1; 2 Drops .4 A.l.6 L2.r.8; 3 Heaviness .5 noise.l.25; 4 Shelter .4 verb.m.3; "
            + "out-3.8",
        "Siren|A dub siren with its speed on a knob|"
            + "B sin l.5 r0; F lad24 c2300 r.2 d.2 k.4; E1 5 0 400 1 200; L1 tri r1.6; V mono g60 z.1 y.2; drive tube a.3; "
            + "echo 1/8. f.6 t-.35 tape m.26; verb room s.6 m.12; @l1 pitch4; 1 Brightness .45 F.c2.2; 2 Siren_speed .4 L1.r4; 3 Shape .3 A.a.5; "
            + "A sqr soft0 l.7 r0; 4 Echo .5 echo.m.25 echo.f.25; out-6.9",
        "Impact|A slow-motion hit from a film trailer|"
            + "A sin o-1 l.95 r0; B Metallic@.3 o-1 l.5 r0; noise l.62 c-.4 t700; F low24 c2600 r.1 e2 k0; E1 1 0 3600 0 1800; E2 0 0 900 0 600; "
            + "E3 0 0 260 0 200; V v3 z.15 y.35; drive hard a.45; comp punch a.35; verb hall s.8 m.3; eq l3 c26; @e3 pitch24; @e2 noise.l.25; "
            + "@vel F.c1; 1 Brightness .4 F.c2.2; 2 Metal .45 B.l.5; 3 Length .5 E1.d.2; 4 Distance .5 verb.m.3 verb.s.15; out-6.3",
        "Tape Hiss|Warm hiss from a slow reel, with a little hum|"
            + "noise l.7 c.18; A sin o-1 l.22; F low12 c7000 r0 k0; G high12 c350; E1 350 0 200 1 900; L1 drift r.5; L2 sine r.7; V v2 z.6 y.3; "
            + "drive warm a.2; chorus wide r.4 d.5 m.45; @l1 noise.l.05 F.c.3; @l2 lev.025; 1 Brightness .45 F.c2.2; 2 Hum .3 A.l.45; "
            + "3 Unsteady .4 L1.r3 L2.r1.5; 4 Room 0 verb.m.35; verb room s.5 m0; out.4",
        "Sub Drop|The floor falling out from under the mix|"
            + "A sin l.95; B tri o1 l.15; E1 3 0 3800 0 700; L1 draw:1,.8,.62,.47,.34,.23,.14,.06,0 t16 once; V mono z0 y.35; drive warm a.35; "
            + "eq c22; verb hall s.5 t-.6 m.05; @l1 pitch22 B.l.25; 1 Brightness .3 B.l.5 drive.a.4; 2 Fall_time .45 L1.r5; 3 Length .5 E1.d.15; "
            + "4 Space .25 verb.m.3; out-7.2",
        "Data Stream|Random digital chatter from a busy machine|"
            + "A Phase_distortion@.2 l.7; B sin *4 l.0; F dig c7500 r.3 k.1 m.6; G high12 c220; E1 3 0 400 .9 120; L1 steps t1; L2 steps t2; "
            + "L3 step:1,0,1,1,0,1,0,0,1,0,1,0,1,1,0,1 t16; V v3 z0 y.2; echo 1/8. f.4 m.17; verb plate s.4 m.09; @l1 A.x.6 F.c.8; @l2 B.l.4; "
            + "@l3 lev.35; 1 Brightness .4 A.x.5 F.c1; 2 Chatter_speed .5 L1.r5 L2.r5; 3 Beeps .4 B.l.45; 4 Space .4 verb.m.3 echo.m.15; "
            + "out-7.7",
        "Space Station|Far-off hums and pings in an empty corridor|"
            + "A Hollow@.3 o-1 u2 d.3 l.55; B sin *5.33 l0; C Glass@.2 l.3; noise l.16 c-.45; F low12 c900 r.3 k.3; E1 1000 0 1000 .92 2200; "
            + "L1 drift r.15; L2 draw:1,.5,.22,.08,0,0,0,0,0,0,0,0,0,0,0,0 r.33; L3 sine r.09; V v4 z.4 y.25; phaser r.08 d.6 f.5 c700 m.3; "
            + "echo 1/4. f.55 m.2; verb hall s.78 m.28; @l1 F.c1.1 A.x.3; @l2 B.l.36; @l3 C.x.4 C.p.6; 1 Movement .4 F.c2.2 L1.r2.5; "
            + "2 Pings .45 B.l.35 L2.r1; 3 Crystal .4 C.l.45; 4 Distance .5 verb.m.3; out-2.8",
        "Haze|A grainy mist made from one held note|"
            + "A Dust_cloud@.5 u4 d.35 l.6; B Noisy_tone@.4 o1 l.35; noise l.26 c.05; F band c1100 r.05 k.4 m.7; E1 600 0 800 .92 1700; "
            + "L1 steps r13; L2 drift r.7; L3 sine r.13; V v4 z.5 y.3; chorus ens r.25 d.6 m.45; echo 1/16. f.5 m.16; verb shim s.55 m.21; "
            + "@l1 A.x.3 lev.07 A.p.6; @l2 F.c.9; @l3 B.x.4; @vel F.c.6; 1 Brightness .4 F.c2.2; 2 Grain .45 L1.r1.5 B.l.35; "
            + "3 Mist .4 noise.l.4; 4 Space .5 verb.m.3; out-4.7",
    };

    static final String[] NAMES, ABOUT, CATEGORY;
    private static final String[] RECIPE;
    private static final int[] KIND;

    static {
        String[][] all = {BASS_SOUNDS, KEY_SOUNDS, PAD_SOUNDS, LEAD_SOUNDS, PLUCK_SOUNDS, WIND_SOUNDS, STRING_SOUNDS, BELL_SOUNDS, CHIP_SOUNDS, TEXTURE_SOUNDS};
        int n = 0;
        for (String[] a : all) n += a.length;
        NAMES = new String[n];
        ABOUT = new String[n];
        CATEGORY = new String[n];
        RECIPE = new String[n];
        KIND = new int[n];
        n = 0;
        for (int c = 0; c < all.length; c++) for (String s : all[c]) {
            int a = s.indexOf('|'), b = s.indexOf('|', a + 1);
            NAMES[n] = s.substring(0, a);
            ABOUT[n] = s.substring(a + 1, b);
            RECIPE[n] = s.substring(b + 1);
            CATEGORY[n] = CATEGORIES[c];
            KIND[n++] = c;
        }
    }

    private Patches() {}

    static int count() { return NAMES.length; }

    /** Names from before 4.5.1, which saved songs may still hold. */
    static String current(String name) {
        return "Vangelis Brass".equals(name) ? "Swelling Brass" : "Ambient Works".equals(name) ? "Bedroom Tape" : name;
    }

    static int find(String name) {
        name = current(name);
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
        return 0;
    }

    private static final int[][] FOR = {
        {TEXTURES, BASS, PLUCKS}, {BASS, CHIP, KEYS, LEADS}, {KEYS, PADS, PLUCKS, STRINGS, WINDS, LEADS}, {LEADS, KEYS, WINDS, BELLS, STRINGS, PLUCKS, CHIP},
        {PLUCKS, BELLS, CHIP, KEYS, LEADS}, {TEXTURES, PADS, STRINGS, BELLS}};

    /** Categories that suit a role, best first, as places in CATEGORIES. */
    static int[] forRole(int role) { return FOR[Math.max(0, Math.min(FOR.length - 1, role))].clone(); }

    static void load(Project.Track t, int i) {
        i = Math.max(0, Math.min(NAMES.length - 1, i));
        apply(t, RECIPE[i], KIND[i]);
        t.patch = NAMES[i];
    }

    // ---- reading a recipe ----

    private static final String[] OSC = {"o", "s", "f", null, null, "u", "d", "b", "w", "l", "p", "r"};
    private static final String[] WARP = {"none", "sync", "soft", "bend", "pwm", "skew", "mirror", "flip", "stairs", "formant", "fm", "am", "ring", "self"};
    private static final String[] FILTER = {"off", "lad24", "lad12", "low12", "low24", "high12", "high24", "band", "notch", "acid", "scream", "comb", "hollow",
        "vow", "phs", "dig"};
    private static final String[] SHAPE = {"sine", "tri", "up", "down", "sqr", "steps", "drift"};
    private static final String[] SOURCE = {"", "e2", "e3", "l1", "l2", "l3", "l4", "vel", "key", "rnd", "slide", "1", "2", "3", "4", "e1"};
    private static final String[] RACK = {"drive", "chorus", "phaser", "eq", "comp", "gate", "echo", "verb"};
    /** Letters of the effect controls after the on switch. A capital W is the slot of the type word. */
    private static final String[] LETTERS = {"Watom", "Wrdfm", "rdfcm", "lmfhc", "Wasgm", "WPlsm", "TftWm", "Wstpm"};
    private static final String[][] TYPE = {{"warm", "hard", "tube", "fold", "bits", "rate"}, {"one", "two", "ens", "flange", "wide"}, {}, {}, {"smooth", "punch", "multi"},
        {"even", "off", "gallop", "trance", "broken", "swell"}, {"ping", "tape", "clean"}, {"room", "hall", "plate", "shim", "gate"}};
    private static final String[] TIMES = {"1/32", "1/16t", "1/16", "1/8t", "1/16.", "1/8", "1/4t", "1/8.", "1/4", "1/4.", "1/2", "1/1"};

    private static int in(String[] list, String s) {
        for (int i = 0; i < list.length; i++) if (s.equals(list[i])) return i;
        return -1;
    }

    /** Place of the first digit, sign or dot that starts a number, or the length. */
    private static int split(String s) {
        int i = 0;
        while (i < s.length() && "-.0123456789".indexOf(s.charAt(i)) < 0) i++;
        return i;
    }

    /** Control named by a part and a letter, or -1. */
    private static int control(String part, String letter) {
        char c = part.charAt(0);
        if (part.length() == 1 && c >= 'A' && c <= 'C') {
            int k = letter.equals("x") ? Params.O_FRAME : letter.equals("a") ? Params.O_AMOUNT : in(OSC, letter) < 0 ? -1 : in(OSC, letter) + Params.O_OCTAVE;
            return k < 0 ? -1 : Params.OSC + (c - 'A') * Params.OSC_SIZE + k;
        }
        if (part.equals("sub")) return letter.equals("l") ? Params.SUB_LEVEL : letter.equals("o") ? Params.SUB_OCTAVE : -1;
        if (part.equals("noise")) return letter.equals("l") ? Params.NOISE_LEVEL : letter.equals("c") ? Params.NOISE_COLOUR : letter.equals("t") ? Params.NOISE_DECAY : -1;
        if (part.equals("F") || part.equals("G")) {
            int k = " crdekm".indexOf(letter);
            return k < 1 ? -1 : Params.FILTER + (c - 'F') * Params.FILTER_SIZE + k;
        }
        if (part.length() == 2 && c == 'E') {
            int k = "ahdsr".indexOf(letter);
            return k < 0 ? -1 : Params.ENV + (part.charAt(1) - '1') * Params.ENV_SIZE + k;
        }
        if (part.length() == 2 && c == 'L') {
            int k = letter.equals("r") || letter.equals("t") ? Params.L_RATE : letter.equals("f") ? Params.L_FADE : -1;
            return k < 0 ? -1 : Params.LFO + (part.charAt(1) - '1') * Params.LFO_SIZE + k;
        }
        int m = in(RACK, part), k = m < 0 ? -1 : LETTERS[m].indexOf(letter);
        return k < 0 ? -1 : Params.fx(m, k + 1);
    }

    /** Controls named by one word. */
    private static int control(String word) {
        switch (word) {
            case "pitch": return Project.Mod.PITCH;
            case "lev": return Params.V_LEVEL;
            case "glide": case "g": return Params.V_GLIDE;
            case "z": return Params.V_DRIFT;
            case "y": return Params.V_VELOCITY;
            case "v": return Params.V_VOICES;
            case "tr": return Params.V_PITCH;
            default: return -1;
        }
    }

    /** How far a stored value moves for one unit of a recipe, or 0 when the scale is not even. */
    private static float unit(float[] p, int id) {
        if (id == Project.Mod.PITCH) return 1 / 48f;
        switch (Params.KIND[id]) {
            case Params.HZ: return 0.1003433f;
            case Params.RATE: return id < Params.V_MODE && p[id + 1] > 0.5f ? 1 / 17f : 1 / 10.965784f;
            case Params.CENTS: return 1 / 200f;
            case Params.BIPOLAR:
                if (id == Params.FILTER + Params.F_ENV || id == Params.FILTER + Params.FILTER_SIZE + Params.F_ENV) return 1 / 16f;
                if (id >= Params.fx(Params.X_EQ, 1) && id <= Params.fx(Params.X_EQ, 4)) return 1 / 30f;
                return id == Params.fx(Params.X_COMP, 4) ? 1 / 24f : 0.5f;
            case Params.CHOICE: case Params.WHOLE: return 1f / (Params.HIGH[id] - Params.LOW[id]);
            default: return 1;
        }
    }

    private static float value(float[] p, int id, float x) {
        switch (Params.KIND[id]) {
            case Params.HZ: return Params.fromHz(Math.max(20, x));
            case Params.TIME: return Params.fromMs(x);
            case Params.RATE: return Params.fromRate(x);
            case Params.GLIDE: return Params.fromGlide(x);
            case Params.CENTS: case Params.BIPOLAR: return 0.5f + x * unit(p, id);
            default: return x;
        }
    }

    private static void bad(String word, String part) { throw new IllegalArgumentException(word + " in " + part); }

    private static int wave(String s) {
        switch (s) {
            case "asaw": return Wavetables.find("Analog saw");
            case "apw": return Wavetables.find("Analog pulse");
            case "pw": return Wavetables.find("Pulse sweep");
            default:
                int i = Wavetables.find(s.replace('_', ' '));
                if (i == 0) bad(s, "waves");
                return i;
        }
    }

    /** Sets everything that belongs to a sound. Mixer and pads stay. */
    private static void apply(Project.Track t, String recipe, int kind) {
        float[] p = t.p.clone();
        System.arraycopy(Params.START, 0, p, 0, Params.PATCH_END);
        System.arraycopy(Params.START, Params.REC, p, Params.REC, Params.REC_SIZE);
        p[Params.OSC] = 0;
        p[Params.FILTER] = Params.FT_OFF;
        p[Params.FILTER + Params.F_RESONANCE] = p[Params.FILTER + Params.FILTER_SIZE + Params.F_RESONANCE] = 0;
        float[][] drawn = new float[Params.LFOS][];
        String[] macros = {"Macro 1", "Macro 2", "Macro 3", "Macro 4"}, parts = recipe.split(";");
        int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
        List<Project.Mod> mods = new ArrayList<>();
        for (String x : parts) {
            String[] w = x.trim().split(" +");
            if (w[0].isEmpty() || w[0].charAt(0) == '@' || w[0].startsWith("out") || w[0].startsWith("pre") || Character.isDigit(w[0].charAt(0))) continue;
            char c = w[0].charAt(0);
            if (w[0].length() == 1 && c <= 'C') oscillator(p, (c - 'A') * Params.OSC_SIZE, w, kind);
            else if (w[0].equals("side")) p[Params.F_ROUTE] = 1;
            else if (w[0].equals("squeeze")) order = new int[] {4, 0, 1, 2, 3, 5, 6, 7};
            else if (w[0].equals("V")) {
                for (int i = 1; i < w.length; i++) {
                    if (w[i].equals("mono")) p[Params.V_MODE] = 1;
                    else if (w[i].equals("poly")) p[Params.V_MODE] = 0;
                    else if (w[i].equals("legato")) p[Params.V_MODE] = 2;
                    else { int k = split(w[i]), id = control(w[i].substring(0, k)); if (id < 0) bad(w[i], x); p[id] = value(p, id, Float.parseFloat(w[i].substring(k))); }
                }
            } else if (c == 'E') {
                int at = Params.ENV + (w[0].charAt(1) - '1') * Params.ENV_SIZE;
                for (int k = 0; k < 5; k++) p[at + k] = value(p, at + k, Float.parseFloat(w[k + 1]));
            } else if (c == 'L') lfo(p, w, drawn);
            else section(p, w, x);
        }
        // Wires. A resting macro or an ordinary touch must leave the written value alone, so the stored value steps back by that much.
        for (String x : parts) {
            String[] w = x.trim().split(" +");
            boolean macro = !w[0].isEmpty() && Character.isDigit(w[0].charAt(0));
            if (!macro && !w[0].startsWith("@")) continue;
            int source = in(SOURCE, macro ? w[0] : w[0].substring(1)), first = macro ? 3 : 1;
            if (source < 1) bad(w[0], x);
            float rest = source == Project.Mod.VELOCITY ? 0.8f : 0;
            if (macro) {
                macros[w[0].charAt(0) - '1'] = w[1].replace('_', ' ');
                p[Params.MACRO + w[0].charAt(0) - '1'] = rest = Float.parseFloat(w[2]);
            }
            for (int i = first; i < w.length; i++) {
                int k = split(w[i]), id;
                String head = w[i].substring(0, k);
                if (control(head) >= 0) id = control(head);
                else {
                    k = w[i].indexOf('.');
                    head = w[i].substring(0, k);
                    id = control(head, w[i].substring(k + 1, k + 2));
                    k += 2;
                }
                if (id < 0) bad(w[i], x);
                float amount = Float.parseFloat(w[i].substring(k)) * unit(p, id);
                if (id != Project.Mod.PITCH && rest > 0) {
                    float was = p[id], base = was - amount * rest;
                    if (base < Params.LOW[id] || base > Params.HIGH[id]) {
                        // No room to step back all the way: a gentler wire, though never a dead one.
                        base = base < Params.LOW[id] ? Params.LOW[id] : Params.HIGH[id];
                        float least = amount * (macro ? 0.6f : 0.3f), fit = (was - base) / rest;
                        amount = Math.abs(fit) > Math.abs(least) ? fit : least;
                    }
                    p[id] = base;
                }
                mods.add(new Project.Mod(source, id, amount));
            }
        }
        for (String x : parts) {
            x = x.trim();
            if (x.startsWith("out")) trim(p, mods, order, Float.parseFloat(x.substring(3)));
            if (x.startsWith("pre")) level(p, mods, Float.parseFloat(x.substring(3)));
        }
        for (int i = 0; i < Params.PATCH_END; i++) p[i] = Params.clamp(i, p[i]);
        t.mods = new Project.Mod[0];
        for (int l = 0; l < Params.LFOS; l++) for (int i = 0; i < Project.DRAW; i++) t.drawn[l][i] = drawn[l] != null ? drawn[l][i] : 1 - i / (Project.DRAW - 1f);
        t.macros = macros;
        t.order = order;
        t.p = p;
        t.mods = mods.toArray(new Project.Mod[0]);
    }

    private static void oscillator(float[] p, int at, String[] w, int kind) {
        p[at + Params.O_ON] = 1;
        int a = w[1].indexOf('@');
        String name = a < 0 ? w[1] : w[1].substring(0, a);
        int basic = in(new String[] {"sin", "tri", "saw", "sqr"}, name);
        p[at + Params.O_TABLE] = basic >= 0 ? 0 : wave(name);
        p[at + Params.O_FRAME] = basic >= 0 ? basic / 3f : a < 0 ? 0 : Float.parseFloat(w[1].substring(a + 1));
        boolean said = false;
        for (int i = 2; i < w.length; i++) {
            if (w[i].charAt(0) == '*') {
                double semis = 12 * Math.log(Double.parseDouble(w[i].substring(1))) / Math.log(2);
                int octave = (int) Math.floor((semis + 0.5) / 12);
                long semi = Math.round(semis - 12 * octave);
                p[at + Params.O_OCTAVE] = octave;
                p[at + Params.O_SEMI] = semi;
                p[at + Params.O_FINE] = (float) (0.5 + (semis - 12 * octave - semi) / 2);
                continue;
            }
            int k = split(w[i]), warp = in(WARP, w[i].substring(0, k)), id = Params.OSC + at;
            float v = Float.parseFloat(w[i].substring(k));
            if (warp > 0) { p[at + Params.O_WARP] = warp; p[at + Params.O_AMOUNT] = v; continue; }
            int c = in(OSC, w[i].substring(0, k));
            if (c < 0) bad(w[i], w[1]);
            id += c + Params.O_OCTAVE;
            if (id == at + Params.O_PHASE) said = true;
            p[id] = value(p, id, v);
        }
        // Struck and plucked sounds start the same way every time, blown and bowed ones never do.
        boolean same = kind == BASS || kind == KEYS || kind == PLUCKS || kind == BELLS || kind == CHIP;
        if (!said) p[at + Params.O_PHASE] = same && p[at + Params.O_UNISON] < 2 ? 0 : 1;
    }

    private static void lfo(float[] p, String[] w, float[][] drawn) {
        int l = w[0].charAt(1) - '1', at = Params.LFO + l * Params.LFO_SIZE;
        if (w[1].startsWith("draw:") || w[1].startsWith("step:")) {
            String[] n = w[1].substring(5).split(",");
            float[] d = drawn[l] = new float[Project.DRAW];
            boolean hold = w[1].startsWith("step");
            for (int i = 0; i < d.length; i++) {
                float x = hold ? i * n.length / (float) d.length : i * (n.length - 1) / (d.length - 1f);
                int k = Math.min(n.length - 1, (int) x);
                float a = Float.parseFloat(n[k]), b = Float.parseFloat(n[Math.min(n.length - 1, k + 1)]);
                d[i] = hold ? a : a + (b - a) * (x - k);
            }
            p[at] = Params.DRAWN;
        } else {
            int s = in(SHAPE, w[1]);
            if (s < 0) bad(w[1], w[0]);
            p[at] = s;
        }
        for (int i = 2; i < w.length; i++) {
            char c = w[i].charAt(0);
            if (w[i].equals("note")) p[at + Params.L_MODE] = 1;
            else if (w[i].equals("once")) p[at + Params.L_MODE] = 2;
            else {
                float v = Float.parseFloat(w[i].substring(1));
                if (c == 'r') p[at + Params.L_RATE] = Params.fromRate(v);
                else if (c == 't') { p[at + Params.L_SYNC] = 1; p[at + Params.L_RATE] = Params.fromCycle(v); }
                else if (c == 'f') p[at + Params.L_FADE] = Params.fromMs(v);
                else bad(w[i], w[0]);
            }
        }
    }

    /** Sub, noise, filters and effects: type words and lettered values. */
    private static void section(float[] p, String[] w, String x) {
        int fx = in(RACK, w[0]);
        if (fx >= 0) p[Params.fx(fx, 0)] = 1;
        for (int i = 1; i < w.length; i++) {
            if (w[0].equals("sub") && in(new String[] {"sine", "tri", "sq", "saw"}, w[i]) >= 0) {
                p[Params.SUB_SHAPE] = in(new String[] {"sine", "tri", "sq", "saw"}, w[i]);
                continue;
            }
            if (w[0].equals("F") || w[0].equals("G")) {
                int type = in(FILTER, w[i]);
                if (type >= 0) { p[Params.FILTER + (w[0].charAt(0) - 'F') * Params.FILTER_SIZE] = type; continue; }
            }
            if (fx >= 0) {
                int type = in(TYPE[fx], w[i]), time = in(TIMES, w[i]);
                if (type >= 0) { p[Params.fx(fx, fx == Params.X_GATE ? 2 : fx == Params.X_DELAY ? 4 : 1)] = type; continue; }
                if (time >= 0) { p[Params.fx(fx, 1)] = time; continue; }
            }
            int k = split(w[i]), id = control(w[0], w[i].substring(0, k));
            if (id < 0) bad(w[i], x);
            p[id] = value(p, id, Float.parseFloat(w[i].substring(k)));
        }
    }

    /** Trims the loudness at the last place that bends the sound, so its colour stays. */
    private static void trim(float[] p, List<Project.Mod> mods, int[] order, float db) {
        int gain = Params.fx(Params.X_COMP, 4), out = Params.fx(Params.X_DRIVE, 4);
        if (p[Params.fx(Params.X_COMP, 0)] > 0.5f && order[0] == 0) {
            float x = Math.max(-11, Math.min(11, db));
            p[gain] += x / 24;
            db -= x;
        }
        if (db != 0 && p[Params.fx(Params.X_DRIVE, 0)] > 0.5f && p[Params.fx(Params.X_DRIVE, 5)] > 0.99f) {
            float v = Math.max(0.05f, Math.min(1, p[out] * (float) Math.pow(10, db / 40)));
            db -= 40 * (float) Math.log10(v / p[out]);
            p[out] = v;
        }
        level(p, mods, db);
    }

    /** Changes the patch level, together with the wires that move it. */
    private static void level(float[] p, List<Project.Mod> mods, float db) {
        float k = (float) Math.pow(10, db / 40);
        p[Params.V_LEVEL] = Math.min(1, p[Params.V_LEVEL] * k);
        for (Project.Mod m : mods) if (m.target == Params.V_LEVEL) m.amount *= k;
    }

    // ---- dice ----

    private static final String[] BUZZY = {"saw", "sqr", "pw@", "asaw@", "apw@", "Sine_to_saw@", "Sine_to_square@", "Shark_tooth@", "Acid_square@", "Super_saw@", "Reese@",
        "Phase_distortion@", "Resonance@", "Wave_sweep@", "Eight-bit_waves@", "Sync_saw@", "Bit_saw@", "Brass@", "Strings@"};
    private static final String[] SOFT = {"sin", "tri", "Tine_piano@", "Reed_piano@", "FM_soft@", "FM_hollow@", "Glass@", "Flute@", "Clarinet@", "Choir@", "Hollow@",
        "Octaves_only@", "Warm_octaves@", "Plucked_string@", "Bell_partials@", "Folded_sine@", "Throat@"};
    private static final String[] HEAVY = {"Neuro@", "Growl@", "Tear_out@", "Monster@", "Talking@", "Robot@", "Screech@"};
    private static final String[] FIRST = {"Velvet", "Copper", "Neon", "Paper", "Amber", "Frosted", "Hollow", "Electric", "Quiet", "Wild", "Silver", "Dusty", "Liquid", "Crooked",
        "Golden", "Midnight", "Plastic", "Solar"};
    /** What a rolled sound is: names follow the kinds below. */
    private static final int LOW = 0, STRUCK = 1, HELD = 2, SOLO = 3, STAB = 4;
    private static final String[] SECOND = {"bass", "keys", "pad", "lead", "pluck"};

    private static String any(Random r, String... list) { return list[r.nextInt(list.length)]; }

    /** Random number written short. */
    private static String num(Random r, double lo, double hi) { return "" + Math.round((lo + (hi - lo) * r.nextDouble()) * 1000) / 1000f; }

    private static String wave(Random r, String[] from, double most) {
        String w = any(r, from);
        return w.endsWith("@") ? w + num(r, 0.05, most) : w;
    }

    /**
     * Rolls a new sound that fits the track: every pitch in it is the key played or a whole number of times that.
     * It listens to the result to set the loudness, which can take a few tenths of a second on a phone: call it off the main thread.
     */
    static void surprise(Project.Track t, Random r) {
        int[][] kinds = {{STAB}, {LOW}, {HELD, STRUCK, STAB, HELD}, {SOLO, SOLO, STRUCK, STAB}, {STAB, STAB, STRUCK}, {HELD}};
        int kind = kinds[t.role][r.nextInt(kinds[t.role].length)], role = kind == LOW ? BASS : kind == HELD ? PADS : kind == SOLO ? LEADS : PLUCKS;
        Project.Track x = new Project.Track(t.role);
        for (int go = 0; go < 6; go++) {
            String s = roll(r, kind);
            apply(x, s, role);
            float[] m = hear(x, kind == LOW ? 40 : 60, kind == LOW || kind == SOLO);
            float db = 0;
            for (int k = 0; k < 2 && m[0] > 1e-3f && m[1] < 40; k++) {
                double want = Math.min(0.126 / m[0], 0.84 / m[1]);
                db += (float) (20 * Math.log10(want));
                if (Math.abs(db) > 20) break;
                apply(x, s + ";out" + db, role);
                m = hear(x, kind == LOW ? 40 : 60, kind == LOW || kind == SOLO);
            }
            // Too quiet, too spiky or too wild: roll again.
            if (!(m[0] > 0.07f && m[0] < 0.2f && m[1] < 0.95f)) continue;
            apply(t, s + ";out" + db, role);
            t.patch = any(r, FIRST) + " " + SECOND[kind];
            return;
        }
        int[] fit = forRole(t.role);
        int i;
        do i = r.nextInt(NAMES.length); while (KIND[i] != fit[0]);
        load(t, i);
    }

    private static String roll(Random r, int kind) {
        boolean low = kind == LOW, held = kind == HELD, solo = kind == SOLO, short1 = kind == STRUCK || kind == STAB;
        StringBuilder s = new StringBuilder("A ");
        boolean heavy = low && r.nextInt(3) == 0;
        String[] bag = heavy ? HEAVY : r.nextInt(kind == STRUCK ? 4 : held ? 2 : 3) == 0 ? kind == STRUCK ? BUZZY : SOFT : kind == STRUCK ? SOFT : BUZZY;
        s.append(wave(r, bag, 0.7));
        int warp = r.nextInt(6);
        boolean fm = warp == 0 || warp == 1 && kind == STRUCK, bent = !fm && warp < 3;
        if (fm) s.append(" fm").append(num(r, 0.05, 0.22));
        else if (bent) s.append(any(r, " sync", " formant", " bend", " self")).append(num(r, 0.1, 0.35));
        boolean wide = !low && !fm && r.nextInt(3) > 0;
        if (wide) s.append(any(r, " u2", " u3", " u3", " u5")).append(" d").append(num(r, 0.13, 0.24));
        s.append(" l.72;");
        if (fm) s.append("B sin *").append(any(r, "1", "2", "3", "4", "5", "7")).append(" l0;");
        else {
            s.append("B ").append(wave(r, r.nextBoolean() ? BUZZY : SOFT, 0.6)).append(" l").append(num(r, 0.3, 0.55)).append(" f").append(num(r, 3, 6));
            s.append(any(r, "", "", " o1", low ? "" : " o1", low ? "" : " o-1")).append(';');
        }
        boolean third = r.nextBoolean();
        if (third) s.append("C ").append(wave(r, SOFT, 0.5)).append(any(r, " o1", low ? " o1" : " o2")).append(" l").append(num(r, 0.12, 0.3)).append(';');
        if (low) s.append("sub ").append(any(r, "sine", "sine", "tri")).append(" o0 l").append(num(r, 0.35, 0.5)).append(';');
        if (!low && r.nextInt(3) == 0) s.append("noise l").append(num(r, 0.12, 0.26)).append(" c").append(num(r, -0.3, 0.4)).append(held || solo ? ";" : " t15;");

        double cut = low ? 350 + 900 * r.nextDouble() * r.nextDouble() : held ? 700 + 2800 * r.nextDouble() : solo ? 1200 + 3500 * r.nextDouble() : 700 + 2500 * r.nextDouble();
        String type = low ? any(r, "lad24", "lad24", "low24", "acid", "scream") : any(r, "lad24", "lad12", "low12", "low24", "low24");
        s.append("F ").append(type).append(" c").append((int) cut).append(" r").append(num(r, 0.05, type.equals("acid") ? 0.7 : 0.35)).append(" d").append(num(r, 0, 0.3))
                .append(" e").append(num(r, held ? 0.2 : 0.8, held ? 1.2 : low ? 2.4 : 2.8)).append(" k").append(num(r, 0.3, 0.6)).append(';');
        if (!low) s.append("G high12 c").append(held ? "110" : "140").append(" k.4;");
        if (short1) {
            int d = 250 + r.nextInt(kind == STRUCK ? 2200 : 600);
            s.append("E1 1 0 ").append(d).append(" 0 ").append(d / 3).append(";E2 0 0 ").append(d / 2).append(" .05 ").append(d / 3).append(';');
        } else if (held) s.append("E1 ").append(120 + r.nextInt(400)).append(" 0 900 .88 ").append(600 + r.nextInt(1200)).append(";E2 ").append(200 + r.nextInt(500)).append(" 0 1500 .5 900;");
        else s.append("E1 3 0 700 .8 ").append(80 + r.nextInt(120)).append(";E2 2 0 ").append(180 + r.nextInt(500)).append(" .2 150;");
        s.append("V ").append(low ? "mono g" + r.nextInt(50) : solo ? "legato g" + (20 + r.nextInt(100)) : "poly v8").append(" y.4 z").append(num(r, 0.05, 0.3)).append(';');

        s.append("L1 ").append(any(r, "sine", "tri", "drift")).append(" r").append(num(r, 0.1, 0.9)).append(";@l1 A.x").append(num(r, 0.05, 0.25)).append(" F.c").append(num(r, 0, 0.5)).append(';');
        if (solo) s.append("L2 sine r5.5 f600 note;@l2 pitch.13;");
        s.append(fm ? "@e2 A.a.2 A.x.15;" : "@e2 A.x" + num(r, -0.1, 0.3) + ";").append("@vel F.c").append(num(r, 0.6, 1.4)).append(fm ? " A.a.1;" : ";");
        if (low || r.nextBoolean()) s.append("drive ").append(any(r, "warm", "tube", heavy ? "hard" : "warm")).append(" a").append(num(r, 0.12, heavy ? 0.45 : 0.3)).append(';');
        else s.append("drive warm a.12;");
        if (heavy) s.append("comp multi a.35;");
        if (!low) s.append("chorus ").append(any(r, "one", "two", "ens", "wide")).append(" r").append(num(r, 0.25, 0.6)).append(" d.4 m").append(num(r, 0.1, 0.4)).append(';');
        if (!low) s.append("echo ").append(any(r, "1/8.", "1/8.", "1/8", "1/4")).append(" f.35 m").append(num(r, 0.03, 0.15)).append(';');
        s.append("verb ").append(low ? "room s.35 m.03;" : any(r, "hall", "plate", "room") + " s" + num(r, 0.35, 0.6) + " m" + num(r, 0.07, held ? 0.2 : 0.15) + ";");
        if (low) s.append("eq c30;");

        s.append("1 Brightness .4 F.c2.4;");
        s.append(fm ? "2 Metal .4 A.a.25;" : bent ? "2 Bite .4 A.a.3;" : "2 Colour .4 A.x.4;");
        s.append(short1 ? "3 Length .4 E1.d.25 E2.d.2;" : held ? "3 Swell .4 E1.a.3 E1.r.2;" : "3 Dirt .3 drive.a.5;");
        s.append(low ? "4 Punch .4 F.e2" : "4 Space .4 verb.m.3 echo.m.12");
        return s.toString();
    }

    /** Brings a sound that was made elsewhere to the loudness of ours. Not on the screen thread. */
    static void even(Project.Track t) {
        boolean solo = t.p[Params.V_MODE] > 0.5f;
        List<Project.Mod> mods = new ArrayList<>(java.util.Arrays.asList(t.mods));
        for (int k = 0; k < 3; k++) {
            float[] m = hear(t, 48, solo);
            if (!(m[0] > 1e-4f) || m[1] > 40) return;
            double db = 20 * Math.log10(Math.min(0.126 / m[0], 0.84 / m[1]));
            if (Math.abs(db) < 0.5) return;
            float[] p = t.p.clone();
            trim(p, mods, t.order, (float) Math.max(-24, Math.min(24, db)));
            for (int i = 0; i < Params.PATCH_END; i++) p[i] = Params.clamp(i, p[i]);
            t.p = p;
        }
    }

    /** Loudness of one held note over its strongest 0.3 seconds, and the highest peak of a chord (or of the note for one-voice sounds). */
    private static float[] hear(Project.Track t, int key, boolean solo) {
        float peak = 0, loud = 0;
        for (int pass = 0; pass < (solo ? 1 : 2); pass++) {
            SynthTrack s = new SynthTrack(7);
            FxRack f = new FxRack();
            float[] l = new float[64], r = new float[64], p = new float[Params.COUNT], e = new float[225];
            int[] chord = {0, 3, 7, 12};
            for (int i = 0; i < (pass == 0 ? 1 : 4); i++) s.on(0, key + chord[i], 0.8f, i + 1, false, 0);
            float sum = 0;
            for (int b = 0; b < (pass == 0 ? 500 : 200); b++) {
                double beat = b * 64.0 / Synth.SR * 2;
                System.arraycopy(t.p, 0, p, 0, Params.COUNT);
                s.effectMods(t, p, 120, beat);
                f.run(t.order, p, l, r, 120, beat, s.render(t, p, l, r, 120, beat));
                float q = 0;
                for (int i = 0; i < 64; i++) { q += l[i] * l[i] + r[i] * r[i]; peak = Math.max(peak, Math.max(Math.abs(l[i]), Math.abs(r[i]))); }
                sum += q - e[b % 225];
                e[b % 225] = q;
                if (pass == 0) loud = Math.max(loud, sum);
                if (q != q) return new float[] {0, 99};
            }
        }
        return new float[] {(float) Math.sqrt(loud / (225 * 128)), peak};
    }
}
