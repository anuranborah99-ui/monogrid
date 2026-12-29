package app.monogrid;

/** Every explanation in the app: one for each control, and a page for each screen. */
final class Help {
    private Help() {}

    // ---- controls ----

    private static final String[] OSC = {
        "Turns # on or off. More oscillators make a fuller sound.",
        "The basic wave # plays. This choice sets its character more than any other: smooth, buzzy, hollow, vocal or metallic.",
        "Moves through the shapes stored in the wave of #. Let an LFO move it for a sound that keeps changing.",
        "Moves # up or down by whole octaves. One octave down adds weight, one up adds sparkle.",
        "Moves # in single semitones. Try 7 for a strong, open sound, or 12 for an octave.",
        "Detunes # by a hair, up to a semitone. A few cents against another oscillator give a slow, warm shimmer.",
        "How the wave of # is bent out of shape. Sync tears, FM rings like metal, Pulse width thins, Stairs sounds like an old console.",
        "How strongly the chosen warp bends #. At zero you hear the plain wave. It is a good target for an envelope.",
        "How many copies of # play at once. One is clear and focused, seven is the wide wall of trance and pop.",
        "How far the unison copies of # drift apart in pitch. Low is a gentle chorus, high is a rough swarm. Needs unison above 1.",
        "How loud the side copies of # are next to the middle one. Lower it to keep the note clear inside a wide sound.",
        "Spreads the unison copies of # between left and right. Keep it low on basses so they stay solid.",
        "How loud # is compared with the other sources in this sound.",
        "Places # left or right inside the sound. Two oscillators on opposite sides sound wide.",
        "At 100% each note catches the wave of # at a random point, which sounds alive. At 0% every note starts the same, for a firm punch."};

    private static final String[] FILTERS = {
        "What # does with the tone. Low-pass darkens, high-pass thins, band-pass sounds like a telephone, vowel talks, comb rings like a string.",
        "Where # starts to work. On a low-pass, turn it down for dark and muffled, up for bright and open. The most important knob of a synth.",
        "Boosts the tone right at the cutoff of #. A little adds focus, a lot whistles and squelches when the cutoff moves.",
        "Pushes the sound harder into #. It gets thicker first, then growls.",
        "How far the filter envelope moves the cutoff of #. Right opens it on each note for a pluck or a wah, left does the opposite.",
        "Opens # further on high notes, so they do not sound duller than low ones. At 0% all notes meet the same filter.",
        "Blends the sound before # with the sound after it. At 100% you hear only the filtered one."};

    private static final String[] AMP = {
        "How long a note takes to reach full loudness. Short hits at once, long fades in like a pad.",
        "How long a note stays at full loudness before it starts to fall. Useful for solid, punchy basses.",
        "How long a note takes to fall from its peak to the sustain level. Short is a pluck, long is a piano.",
        "How loud a note stays while the key is held. At 0% it dies away by itself, however long you hold it.",
        "How long a note rings after you let go. Long tails blur together nicely in pads and get muddy in basses."};
    private static final String[] TONE = {
        "How long the filter takes to open when a note starts. Longer turns a pluck into a slow wah.",
        "How long the filter stays fully open before it closes again.",
        "How long the filter takes to close. Short clicks and plucks, long sweeps down through the note.",
        "How open the filter stays while a note is held.",
        "How the brightness fades after you let go of the key."};
    private static final String[] FREE = {
        "How long the extra envelope takes to rise. It does nothing until it is set to move a control, such as pitch or wave position.",
        "How long the extra envelope stays at the top before it falls.",
        "How long the extra envelope takes to fall. Aim it at pitch with a short decay for a drum-like knock.",
        "Where the extra envelope rests while a key is held.",
        "How long the extra envelope takes to return to zero after you let go."};

    private static final String[] LFOS = {
        "The path # follows as it moves a control. Sine sways, square jumps between two values, steps are random, and drawn is your own shape.",
        "How fast # goes round. Slow drifts over many bars, fast wobbles, very fast turns into a buzz.",
        "Locks # to the tempo, so its movement lands on the beat. Off lets it run at its own speed.",
        "When # begins. Free never stops, each note restarts it with every key, once runs through a single time like an envelope.",
        "How long # takes to reach full strength after a note starts. Good for vibrato that arrives late, as singers do it."};

    private static final String[][] FX = {
        {"Turns drive on. It adds grit and warmth, and helps a sound cut through a busy mix.",
            "The kind of dirt. Warm and tube are gentle, hard is a guitar pedal, fold turns metallic, bits and rate sound like old game consoles.",
            "How hard the sound is driven. Low warms it, high tears it apart.",
            "Balance of the driven sound. Left is darker and heavier, right is brighter and sharper.",
            "How loud the driven sound comes out. Turn it down if drive makes everything jump forward.",
            "Blends the clean sound with the driven one. Half and half keeps the punch and adds the dirt."},
        {"Turns chorus on. It makes one sound seem like several, wider and softer.",
            "The kind of doubling. Chorus one and two are classic synth choruses, ensemble is lush, flanger sweeps like a jet, wide only spreads.",
            "How fast the doubled copies wander. Slow is dreamy, fast is a wobble.",
            "How far the copies wander in pitch. Low is a gentle glow, high is seasick.",
            "Sends the chorus back into itself. It turns sharper and more hollow, most of all with the flanger.",
            "How much of the doubled sound you hear next to the original."},
        {"Turns the phaser on. It sends a slow swoosh through the sound, as on old electric pianos.",
            "How fast the swoosh goes up and down.",
            "How far the swoosh travels. Low is a shimmer, high sweeps through everything.",
            "Makes the swoosh sharper and more vocal.",
            "Where in the sound the swoosh sits. Lower touches the body, higher touches the air.",
            "How much of the phased sound is mixed in. Half gives the deepest swoosh."},
        {"Turns the equaliser on. It makes the lows, middles and highs of this track louder or quieter.",
            "Bass of this track. Lift for weight, cut when it fights with the kick.",
            "Turns the range chosen by Middle at up or down. A small cut there removes a boxy or nasal tone.",
            "Which range the middle control works on. Lift Middle, sweep this until the bad spot jumps out, then cut Middle.",
            "Treble of this track. Lift for air and detail, cut to push it further back.",
            "Removes everything below this point. Raise it on chords and melodies to leave the lows to kick and bass."},
        {"Turns the compressor on. It evens out loud and quiet moments, so the sound stays in front.",
            "How it squeezes. Smooth levels gently, punch keeps the hit of each note, multiband makes everything loud and dense.",
            "How strongly loud moments are held down. Low is hardly noticed, high is thick and flat.",
            "How quickly it reacts and lets go. Fast is tight and can pump, slow breathes more naturally.",
            "Makes up for the loudness that squeezing takes away.",
            "Blends the squeezed sound with the untouched one. Half keeps the life and still adds body."},
        {"Turns the gate on. It chops a held sound into a rhythm, a favourite for pads.",
            "The length of one step of the chopping pattern. Smaller values chop faster.",
            "The rhythm of the chopping. Even is regular, offbeat fills the gaps between kicks, trance and broken skip about.",
            "How long each chop stays open. Short is choppy, long almost joins up.",
            "Rounds the edges of each chop. Low clicks open and shut, high swells.",
            "How deep the chopping cuts. Below 100% some of the held sound stays between the chops."},
        {"Turns on an echo for this track alone. The echo in the mixer is shared by all tracks.",
            "The gap between repeats, in time with the tempo. 1/8 dotted is the classic bouncing echo.",
            "How much of each repeat is fed back. More means more repeats, close to the top they hardly end.",
            "Colour of the repeats. Left gets darker each time, right gets thinner.",
            "How the repeats behave. Ping-pong jumps between the ears, tape wavers and warms, clean repeats exactly.",
            "How loud the repeats are next to the sound itself."},
        {"Turns on a reverb for this track alone. The reverb in the mixer puts all tracks in one shared room.",
            "The kind of space. Room is close, hall is large, plate is bright and dense, shimmer adds a glow an octave up, gated stops short.",
            "How big the space is, and so how long the sound hangs in the air.",
            "Colour of the space. Left is soft and dark, right is bright and airy.",
            "A short wait before the reverb starts. It keeps the note clear in front of a large space.",
            "How much space you hear. Low sits the sound in a room, high carries it far away."}};

    private static final String[] MIXER = {
        "How loud this track is in the mix. Set the drums and bass first, then bring the rest up until you can just hear each part.",
        "Places this track left or right. Keep the kick and bass in the middle and spread the others for a wide mix.",
        "How much of this track goes to the echo that all tracks share. Lovely on leads and stabs, messy on basses.",
        "How much of this track goes into the shared room. More places it further away. Keep basses and kicks almost dry.",
        "Ducks this track each time the kick hits. It clears room for the kick and gives dance music its breathing feel.",
        "One sweep for the whole track. Middle is off, left takes the highs away, right takes the lows away. Good for building tension.",
        "How far this track spreads between the ears. 0% is a single point, 50% is as made, 100% is extra wide."};

    private static final String[] REC = {
        "Which of your recordings the keys play. It sounds together with the oscillators, so both can be mixed into one sound.",
        "Loudness of the recording. The oscillators have their own level.",
        "Plays the recording whole octaves higher or lower.",
        "Where in the recording a note begins. Later leaves out the attack."};

    private static final String[] PADS = {
        "Which drum sound # plays.",
        "How loud # is compared with the other pads of this kit.",
        "Tunes # up or down by as much as 12 semitones. Lower is heavier, higher is lighter.",
        "How long # rings. Shorten it for a tight, dry beat.",
        "Places # left or right. Small moves on hats and percussion make a kit feel wide.",
        "Changes the tone of #. Middle is off, left takes the highs away, right takes the lows away.",
        "Adds grit and loudness to #. A little makes it hit harder.",
        "How much of # goes into the shared room. Try it on the snare or clap, and keep the kick dry."};

    private static final String[] MASTER = {
        "How loud the finished song is. Leave it near 80% and use Loudness when you want it to feel stronger.",
        "Plays every second step a little late. Zero marches straight, 10 to 30% dances. Turn it up while the hats play to hear it.",
        "Gently squeezes the whole mix, so that the parts sound like one record. Too much makes it flat.",
        "Soft saturation over the whole mix, like old tape. Low values are felt more than heard.",
        "Bass of the whole mix. Small moves go a long way. Compare with a song you know on the same headphones.",
        "Treble of the whole mix. Lift for sparkle, lower for a softer, older sound.",
        "How far the whole mix spreads between the ears. 50% is as made. The deep bass stays in the middle.",
        "The gap between the repeats of the shared echo, in time with the tempo. Each track has its own amount, called To echo.",
        "How many times the shared echo repeats. Low is one or two, high trails on for bars.",
        "Colour of the shared echo. Left is dark and stays in the background, right is thin and clear.",
        "Size of the shared room, from a small studio to a cathedral. Slow music can take more than fast music.",
        "Colour of the shared room. Left is soft and dark, right is bright and splashy.",
        "How deep the pump goes for all tracks that use it. Each track sets its own share with its Pump knob.",
        "How long the pump takes to let the sound back in after a kick. Match it to the tempo until the music breathes.",
        "One filter over the whole song, as on a DJ mixer. Middle is off, left goes under water, right takes the bass away.",
        "Pushes the song into a limiter, so quiet parts come up while peaks stay safe. High is loud and dense, low keeps the punch."};

    private static String of(String text, String what) { return text.replace("#", what); }

    /** What a control does, in one or two sentences. track -1: a master control. */
    static String control(int track, int param) {
        if (track < 0) return MASTER[param];
        if (param < Params.SUB_LEVEL) return of(OSC[param % Params.OSC_SIZE], "oscillator " + (param / Params.OSC_SIZE + 1));
        if (param == Params.SUB_LEVEL) return "Adds a plain, deep tone below the note. It gives basses a floor you can feel.";
        if (param == Params.SUB_SHAPE) return "The wave of the sub. Sine is pure depth, the others can also be heard on small speakers.";
        if (param == Params.SUB_OCTAVE) return "How far below the note the sub plays. One octave is usual, two is for shaking walls.";
        if (param == Params.NOISE_LEVEL) return "Mixes in noise, like breath or wind. A little brings strings, flutes and plucks to life.";
        if (param == Params.NOISE_COLOUR) return "Tone of the noise. Left rumbles like the sea, right hisses like steam.";
        if (param == Params.NOISE_DECAY) return "How long the noise lasts on each note. Short is a click or a breath at the start, fully up follows the note.";
        if (param < Params.F_ROUTE) return of(FILTERS[(param - Params.FILTER) % Params.FILTER_SIZE], "filter " + ((param - Params.FILTER) / Params.FILTER_SIZE + 1));
        if (param == Params.F_ROUTE) return "How the two filters are connected. One into two shapes the sound twice, side by side mixes two different colours.";
        if (param < Params.LFO) {
            int e = (param - Params.ENV) / Params.ENV_SIZE, slot = (param - Params.ENV) % Params.ENV_SIZE;
            return (e == 0 ? AMP : e == 1 ? TONE : FREE)[slot];
        }
        if (param < Params.V_MODE) return of(LFOS[(param - Params.LFO) % Params.LFO_SIZE], "LFO " + ((param - Params.LFO) / Params.LFO_SIZE + 1));
        if (param == Params.V_MODE) return "Poly plays chords. Mono plays one note at a time. Legato is like mono, but joined notes flow on without a new attack.";
        if (param == Params.V_GLIDE) return "How long the pitch slides from one note to the next. Short is a scoop, long is a siren.";
        if (param == Params.V_VOICES) return "How many notes can sound at once. Lower saves the phone some work, and old synths had only a few.";
        if (param == Params.V_DRIFT) return "Lets tuning and tone wander a little, as in old hardware that never quite settles. Low is clean, high is worn out.";
        if (param == Params.V_VELOCITY) return "How much harder notes play louder. At 0% every note is equally loud.";
        if (param == Params.V_LEVEL) return "Loudness of the sound before the effects. Use the track volume for mixing and this to feed drive or compression.";
        if (param == Params.V_PITCH) return "Moves the whole sound up or down in semitones. 12 is one octave.";
        if (param < Params.FX) {
            int m = param - Params.MACRO + 1;
            return "Macro " + m + " moves several controls of this sound at once. What it changes was chosen by whoever made the sound, so turn it and listen.";
        }
        if (param < Params.PATCH_END) return FX[(param - Params.FX) / Params.FX_SIZE][(param - Params.FX) % Params.FX_SIZE];
        if (param < Params.PAD) return MIXER[param - Params.VOLUME];
        if (param >= Params.REC && param < Params.COUNT) return REC[param - Params.REC];
        if (param < Params.PAD_END) return of(PADS[(param - Params.PAD) % Params.PAD_SIZE], "pad " + ((param - Params.PAD) / Params.PAD_SIZE + 1));
        return "Moves the pitch of the whole sound.";
    }

    // ---- pages: key, title, picture, then pairs of heading and text ----

    static final String[][] TOPICS = {
        {"start", "How it all fits together", "help",
            "In one sentence", "Tracks play clips, clips that play together are a scene, and scenes one after another are a song.",
            "Tracks", "A track is one player: the drums, the bass, a piano. Each track has its own sound.",
            "Clips", "A clip is a short loop that a track plays, usually one to four bars long.",
            "Scenes", "A scene is a set of clips that belong together, such as a verse or a drop. Start a scene and all its clips play.",
            "Timeline", "The timeline puts the scenes in order from left to right. That is your finished song. Changing a clip changes it everywhere it is used.",
            "Four places", "Song shows everything, Track is one player up close, Synth is where its sound is built, and Mix is the balance between them. The chosen track and scene stay the same wherever you go.",
            "Nothing can break", "Every change can be undone, and songs save themselves. Hold any knob or slider to read what it does."},
        {"song", "Song: scenes", "grid",
            "The grid", "Every row is a track and every column is a scene. A filled box is a clip. Tap one to play it, and it joins in on the next bar. Tap it again to open it.",
            "Whole scenes", "Tap the name of a scene to start all its clips together. Going from one scene to the next is already half a song.",
            "Next scene", "Writes a new scene from the chosen one: a build, a drop, a break or a fill.",
            "The next step", "Beside Add track is always one suggestion that brings this song further, from the first beat to the finished file.",
            "Mixing scenes", "Each track plays one clip at a time, but they need not be from the same scene. Tap single boxes to combine them.",
            "Chords", "The chords of a scene lead every track in it. Change them and the notes move along."},
        {"timeline", "Song: timeline", "timeline",
            "Left to right", "The timeline shows the song as blocks. Each block plays one clip for as many bars as it is wide.",
            "Arrange for me", "Automatic arranging lays out an intro, builds, drops and an ending from the scenes you have. You can move everything afterwards.",
            "One scene after another", "The buttons under Add to the end put a whole scene behind everything that is there.",
            "One track only", "Pick a clip of the chosen track at the bottom and drag over the bars where it should play. The eraser clears bars.",
            "Curves", "A curve moves a control while the song runs, such as a filter that opens before the drop.",
            "Start anywhere", "Tap a bar number, or drag the coloured marker, and play starts there. Tapping the song itself moves the marker too, and Play from here starts at the chosen block. After a stop the song goes on from the same bar. To the start goes back.",
            "Hear it", "Press play while the timeline is open. While the scenes are open, play starts the chosen scene."},
        {"track", "Track", "piano",
            "One thing at a time", "The buttons under the tracks switch between writing, playing and the sound: Steps, Pads and Sound for drums, Notes and Keys for the rest. On a tablet all of them are in view at once.",
            "Ideas", "New idea writes the clip anew. The arrow beside it opens a row with more: Vary, Simpler, Busier, Fill, Mangle, humming and chords.",
            "Drum steps", "The large steps belong to the drum you chose on the pads. Tap to add or remove a hit, slide to paint, hold for more. Choose one bar or All bars, and use Pattern to fill the drum with one tap. The arrows at the top right show all drums together.",
            "Another track", "The row above shows all tracks. Tap one and the whole page follows. Tap the chosen one again for mute, rename and more.",
            "Zoom in", "The arrows at the top right open the notes over the whole page, with all their tools. Go back with the arrow on the left or the back gesture.",
            "Keep that", "Play along with the music. When you liked it, tap Keep that and it becomes a clip, even though nothing was recording."},
        {"pads", "Drum pads", "pads",
            "Repeat", "Tap Pads above, then Repeat. Hold a speed and a pad together and the drum repeats in time, for rolls and fast hats. Latch keeps the speed on.",
            "Levels", "Puts the chosen drum on all eight pads: from quiet to loud, or from low to high. Good for lively hats, and for playing a tune on one drum.",
            "Full level", "Every hit is equally loud, wherever you touch the pad.",
            "Mute", "Silences single drums while the beat goes on. Take the kick out for two bars and bring it back: that is half of a live set.",
            "Erase", "Hold a pad while the music plays and its hits disappear as they come by. When the music is stopped, one tap clears that drum. Undo brings it back.",
            "Record in rounds", "Press the red dot and play one drum per round. Every round is added to the ones before."},
        {"chop", "Chop a recording", "pads",
            "Slices on pads", "Cuts a loop or any recording into up to eight slices, one for each pad. Then play them in a new order.",
            "Where to cut", "By its hits cuts where a drum or note begins. Equal parts divides it evenly. Tap a slice to hear it and drag a line to move a cut.",
            "The clip", "Write a clip too places the slices so that they follow the tempo of the song. Move them around on the steps to make the loop your own.",
            "One at a time", "A new slice silences the one before, as on the classic sampling grooveboxes. Every slice is also kept in your recordings."},
        {"ideas", "Changing a clip", "dice",
            "New idea", "Writes a new clip for this track that fits the chords and the style.",
            "Vary", "Keeps the clip and changes a few notes.",
            "Simpler and Busier", "Take away the less important notes, or add some between the others.",
            "Fill", "Ends the clip with a run-up into whatever comes next.",
            "Mangle", "Chops, repeats and turns around pieces of the clip. Good for surprises.",
            "Hum it, Tap a beat", "Your own idea: sing a tune or tap a rhythm and it becomes the clip."},
        {"notes", "Notes", "roll",
            "Drums", "Each row is a drum and each box is a moment in the loop, sixteen to a bar. Tap to add a hit, tap again to remove it.",
            "Notes", "For other tracks, higher is a higher note and wider is a longer one. Only notes that fit the key are offered, so nothing sounds wrong.",
            "One note in depth", "A note can have its own loudness, a chance of playing, quick repeats and a slide from the note before.",
            "Automation", "A control can move along with the clip. Draw its path here, or press record and turn the knob while the loop plays."},
        {"play", "Play", "piano",
            "Keys and pads", "Play the selected track with your fingers. The keys only hold notes that fit the song.",
            "Chords and Flow", "Chords gives you eight chords that suit the song, each on one pad. Flow plays by itself while you hold and slide a finger, and every note fits.",
            "Record", "Press the red dot at the bottom and what you play is written into the clip. If you forgot to record, the last minute can still be kept.",
            "Live effects", "Hold an effect while the music plays: repeats, tape stop, filters. Let go and the song is back as it was."},
        {"sound", "Synth", "wave",
            "A place of its own", "Synth in the bar at the bottom opens the instrument behind the chosen track. The row above shows every track that has one. The kits of drum tracks are on the Track page.",
            "Pick a sound", "Start from the library. It holds basses, keys, pads, leads, bells and noises, many in the manner of famous old instruments.",
            "Four macros", "The macros are the quickest way to change a sound. Each one moves several controls in a way that suits it.",
            "Build your own", "Underneath is a complete synth. Oscillators make the raw tone, filters carve it, envelopes shape it over time and LFOs keep it moving.",
            "Movement", "Hold a control and add something under Moved by. A thin ring around the knob shows how far it is moved."},
        {"mix", "Mix", "mixer",
            "Tracks", "One strip per track. The fader sets how loud it is, and the bars next to it show what is coming out. Tap a name to select it, hold it to rename.",
            "Mute and solo", "Mute silences a track. Solo lets you hear only the tracks where it is on.",
            "Balance", "Every track is a dot on a stage in front of you. Drag it closer to make it louder, or to a side to place it there.",
            "Master", "These controls work on the finished song. The ready-made styles already set them, so small moves are enough.",
            "A good order", "Drums and bass first, then the main tune, then everything else, quieter than you think."},
        {"tempo", "Tempo and key", "metronome",
            "Tempo", "The speed in beats per minute. Around 80 is relaxed, 125 is house, 140 is trance and 174 is drum and bass. You can also tap along to a song you like.",
            "Swing", "Plays every second step a little late. It turns a stiff beat into one that dances.",
            "Key", "The home note of the song. Changing it moves every tune and chord up or down together.",
            "Scale", "The set of notes that fit together, and with it the mood. Major sounds happy, minor sounds dark."},
        {"songs", "Your songs", "folder",
            "Saved as you go", "There is no save button. The open song is written to the phone a moment after each change.",
            "New song", "Pick a style and it starts to play. Tap the same style again for another version. The song you had stays in the list.",
            "Duplicate", "Make a copy before trying something bold. Then you have both."},
        {"styles", "Starting a new song", "magic",
            "Styles", "Each style is written fresh when you tap it: drums, bass, chords, melody, four scenes and a whole song. No two are the same.",
            "Try many", "Tap one after the other and listen. Only the last one is kept.",
            "Empty", "Begin with a drum track and a keyboard track and nothing in them."},
        {"hum", "Hum a tune", "mic",
            "Sing the idea", "Hum, sing or whistle a melody. The app listens for the notes and the speed, and writes a beat, bass and chords around them.",
            "Compare it", "Play lets you hear the notes, and the microphone below it plays your voice. The line through the notes is your voice as well, with its slides.",
            "As sung or on beat", "As sung keeps your timing and slides. On beat moves every note to the nearest step and holds it still.",
            "Solo or band", "Band shares the tune between two instruments, phrase by phrase, and lets bass, chords and drums join. Solo keeps it on one.",
            "For a good result", "Go to a quiet place and use short, clear sounds, such as doo or dah. Leave a small gap between the notes.",
            "Beats too", "Make drum noises with your mouth, boom for the kick and ka for the snare, and they become a beat."},
        {"record", "Recording sounds", "record",
            "Any sound becomes an instrument", "Record one note of a synth, a whole clip, everything you do for up to a minute, or the microphone. You can also bring a sound file.",
            "On a pad", "Open the kit of a drum track, hold a pad and choose Record, or pick one of your recordings. The pad then plays it.",
            "On the keys", "Choose Play on keys. The recording follows every key, higher and lower, and the filter, envelope and effects of the track work on it.",
            "Trim", "Drag the two edges to cut the beginning and the end. Loop keeps a held key sounding. The note it was played on is found for you, and you can correct it.",
            "Kept on this phone", "Recordings stay private to the app until you share them. A deleted one can be brought back right away with Undo."},
        {"import", "Import your own sounds", "folder",
            "What it opens", "Sounds and wavetables made for the free synth Vital, WAV wavetables, single waves, drum samples and other sound files, and ZIP packs with any of these inside. You can choose several files at once.",
            "Where it is", "Import stands in the list of sounds, in the list of waves and beside the drum sounds. You can also share a file to Monogrid from another app. The app never goes online by itself, so download first and open the file here.",
            "Listen first", "Tap anything in the list to hear it. A synth sound goes onto the synth track, a wavetable onto the oscillator you last looked at. Keep stores it for every song. What you only tried is removed again.",
            "Make a kit", "Fills the pads of a drum track from the pack, going by the names of the files: a kick, a snare, a clap, hats and more. Tap again for another kit.",
            "How close it sounds", "Monogrid translates a Vital sound into its own synth. Most come close, few are exactly the same. The line at the bottom says what is different.",
            "What does not work", "Presets of Serum, Massive and other paid synths are locked to those programs, and plug-ins made for computers cannot run on a phone. Their wavetables usually come as WAV files, and those do open.",
            "Before you publish", "Look at the licence of a pack. Some are free for everything, some only for music you do not sell."},
        {"connect", "Connections", "link",
            "MIDI keyboards", "Plug one in and play. The sustain pedal, pitch wheel and the usual knobs work at once. To choose what a knob moves, hold any control in the app and tap Use a knob.",
            "Grooveboxes and computers", "Send notes lets other gear play the tracks. Drums go out on channel 10, the first track on channel 1, the second on channel 2 and so on. On a computer, set the phone's USB mode to MIDI.",
            "Keeping time", "Send clock when Monogrid leads, Follow a clock when the other device leads. Both share start, stop and tempo.",
            "Gear without MIDI", "The sync pulse puts a tick on the left side of the headphone output and the music on the right. You need a splitter cable for it.",
            "Other apps on this phone", "Music apps that know MIDI see Monogrid as a device, while it is open. Switch on Keep sounding in the background to use both together.",
            "Files it opens", "Songs from another Monogrid, MIDI files, presets and wavetables of Vital, ZIP packs, and sound files the phone can play, such as WAV, MP3, M4A, FLAC and OGG, up to a minute long.",
            "What is not possible", "Ableton Link and MIDI over Wi-Fi need the internet permission, which this app does not ask for. Android has no plug-in format, so it cannot sit inside a studio program on a computer. Sound leaves as one stereo pair; for single tracks use the export."},
        {"export", "Export", "share",
            "Finished mix", "One sound file of everything, ready to send or upload. WAV keeps the full quality, the small file is easier to send.",
            "One file per track", "Each track by itself, for mixing in a studio program on a computer.",
            "MIDI", "Only the notes, without any sound. Other music programs can play them with their own instruments.",
            "The song itself", "One file with all tracks, clips, sounds and the recordings they use. Open it in Monogrid on another phone, or keep it safe somewhere else.",
            "Where it goes", "Files are saved on this phone in Music, in the folder Monogrid, and songs in Download. Nothing is uploaded."},
        {"settings", "Settings", "settings",
            "Colours", "Open Colours to choose from eight looks. Each has a dark and a light side, and Theme above it decides which one you see. Every track keeps a colour of its own in all of them.",
            "Size of everything", "Automatic fits every page to the window, from a folded phone to a tablet, and follows the font size of the phone. Choose Large or Largest when things are hard to read or to hit.",
            "Recording snap", "Moves recorded notes to the nearest step, so small timing slips disappear. Turn it off to keep your timing exactly.",
            "Clip start", "How long a clip waits after you tap it. One bar keeps everything together.",
            "Tuning", "Most music divides the octave into twelve equal steps. Older tunings make some chords purer and others rougher."},
        {"visuals", "Visuals", "image",
            "Watch the music", "Full-screen pictures drawn from what is playing. Tap or swipe to change them, and use the back gesture to return."},
        {"learn", "Lessons", "school",
            "One idea at a time", "Each lesson takes about a minute: read, compare, then try it.",
            "Your song is safe", "Lessons open a practice song of their own. At the end you can keep it or go back to yours."},
        {"trouble", "Something does not work", "help",
            "No sound", "Turn up the media volume while a song plays. Then look in Mix whether the track is muted or another one is on solo, and whether its slider is up.",
            "Crackles or gaps", "Close other apps and turn off battery saving. If it goes on, lower Unison or switch off effects on the biggest sounds. A finished export never crackles, however full the song is.",
            "Sound comes too late", "Bluetooth headphones always delay sound. Use a cable or the phone's speaker when you play along or record.",
            "A MIDI device does not show up", "Unlock the phone, plug the device in again and try another cable, because some only charge. Pair Bluetooth gear in a Bluetooth MIDI app first. It then appears under Connections.",
            "The microphone hears nothing", "Allow the microphone for Monogrid in the phone's settings, and close calls and other apps that use it.",
            "Music stops when I leave the app", "Switch on Keep sounding in the background under Connections. If it still stops, set the battery use of Monogrid to unrestricted in the phone's settings.",
            "A file does not open", "Use Open a file in the list of songs. Monogrid reads its own songs, MIDI files, WAV, MP3, M4A, FLAC and OGG, sounds of Vital and ZIP packs, and takes the first minute of long sounds.",
            "Something was changed by mistake", "The arrow at the top takes back one step at a time. Every song is saved by itself, and the ones before it are in the list behind the song's name.",
            "Still stuck", "Open the three dots, then Feedback, then Report a problem."},
        {"feedback", "Feedback", "chat",
            "Reviews and ideas", "They open a form in your browser and everybody can read them, so leave out private things. The form needs a free GitHub account.",
            "Reports", "A report holds the version of Monogrid, the model of the phone, its Android version and the size of the window. You see all of it before it goes anywhere.",
            "After a crash", "When Monogrid stops by itself, it writes down the place in its code. No song names or music are in it, it stays on the phone, and you decide whether a report includes it.",
            "Without an account", "Copy the report and paste it wherever you can reach the makers, such as a comment under the video."}};

    /** The page for a key. Unknown keys lead to the overview. */
    static String[] topic(String key) {
        for (String[] t : TOPICS) if (t[0].equals(key)) return t;
        return TOPICS[0];
    }
}

/** One page of help. */
final class HelpSheet extends Screen {
    private final String[] topic;

    HelpSheet(String key) { topic = Help.topic(key); }

    @Override String title() { return topic[1]; }

    @Override void shown() { v.u.scroll("sheet " + title()).to(0, 0); }

    @Override float height(float width) {
        float h = 12;
        for (int i = 3; i < topic.length; i += 2) h += 22 + v.u.wrap(topic[i + 1], width - 40, Ui.BODY).size() * 20 + 14;
        return h + 48;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        float y = t;
        for (int i = 3; i < topic.length; i += 2) {
            u.text(topic[i], l + 20, y + 10, Ui.SUBHEAD, u.k.on, Ui.LEFT);
            y = u.paragraph(topic[i + 1], l + 20, y + 22, r - l - 40, Ui.BODY, u.k.soft) + 14;
        }
        u.button(1, 0, l + 10, y, l + 30 + u.width("All help topics", Ui.SMALL), y + 36, "All help topics", null, Ui.PLAIN, true);
    }

    @Override void tap(int id, int a, int b, float x, float y) { v.closeSheet(); if (!(v.topSheet() instanceof HelpTopics)) v.open(new HelpTopics()); }
}

/** The list of help pages. */
final class HelpTopics extends Screen {
    @Override String title() { return "Help"; }

    @Override float height(float width) { return Help.TOPICS.length * 48 + 116; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        u.text("Hold any knob or slider to read what it does.", l + 20, t + 10, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 40);
        u.button(2, 0, l + 16, t + 28, r - 16, t + 68, "Show me around this page", "help", Ui.TONAL, true);
        float y = t + 82;
        for (int i = 0; i < Help.TOPICS.length; i++) y = u.row(1, i, l + 4, y, r - 4, Help.TOPICS[i][2], Help.TOPICS[i][1], null, null, false);
    }

    @Override void tap(int id, int a, int b, float x, float y) { if (id == 2) v.startTour(); else v.open(new HelpSheet(Help.TOPICS[a][0])); }
}
