package app.monogrid;

/** Every word of in-app help: the tour, the explanations and the gesture list. */
final class Help {
    /** Tour stops: {tab to show or -1, control to point at, control index or -1, title, text}. */
    static final Object[][] TOUR = {
        {0, GrooveView.H_PLAY, 0, "Press play", "A beat is loaded. The bright column on the grid is the step you are hearing."},
        {0, GrooveView.H_ROW, 1, "Pick a sound", "Each row is one of eight sounds, and each sound has its own colour. Tap a row to select it."},
        {0, GrooveView.H_STEP, -1, "Place a hit", "Tap a step to add a hit, tap again to remove it. Drag sideways to paint a run of steps."},
        {0, GrooveView.H_STEP, -1, "Go deeper on one step",
            "Drag up or down for louder or softer. Hold it for rolls, notes, length, chance and more."},
        {0, GrooveView.H_GEN, 0, "Let it write for you",
            "Create writes a whole new beat or tune in this style, spreads hits evenly, or varies what is there."},
        {1, GrooveView.H_ENGINE, 0, "Change the instrument",
            "Every sound can become an acid bass, a warm poly synth, strings, bells, a choir, a broken-up drum loop and more."},
        {1, GrooveView.H_SLIDER, -1, "Shape it", "Drag any control up or down while it plays. Tap twice to put it back."},
        {4, GrooveView.H_PLAYMODE, 0, "Play it yourself",
            "The keys only hold notes that fit together. Turn on a chord and one finger plays them all. The red button records you."},
        {4, GrooveView.H_LIVE, -1, "Perform the mix",
            "Hold these while the beat plays. Below them you can store two versions of the mix and morph between them."},
        {2, GrooveView.H_SLIDER, -1, "Move the whole piece",
            "Density, Motion, Colour and Space change everything at once. Start here when a loop feels flat."},
        {3, GrooveView.H_BANK, 1, "Switch patterns", "A to H are eight patterns. Tap one while playing and it comes in when the current one ends."},
        {3, GrooveView.H_CHAIN_ADD, 0, "Build a song", "Tap plus to add the current pattern. Then switch from one pattern to the whole song."},
        {-1, GrooveView.H_VISUAL, 0, "Watch your beat",
            "Tap here for full-screen visuals: shapes on a clock, creatures, a flower, towers and more, all drawn from your beat."},
        {-1, GrooveView.H_KITS, 0, "Visit other worlds",
            "Thirteen ready-made pieces, from techno to ambient, or roll the dice for a new one. Tap the question mark any time for help."}};

    /** First tour stop when there is no beat to listen to. */
    static final String EMPTY = "This pattern is empty, so it plays silence for now. "
            + "Place some hits next, or open a world with the button at the top left.";

    static final String[][] GESTURES = {
        {"Tap a step", "Add or remove a hit"}, {"Drag across steps", "Paint or erase"},
        {"Drag a step up or down", "Louder or softer"}, {"Hold a step", "Roll, note, length, chance"},
        {"Hold a sound", "Mute it"}, {"Tap a control twice", "Reset it"},
        {"Drag the tempo", "Change it fast"}, {"Hold a live effect", "Works while held"},
        {"Slide along the keys", "Glide between notes"}, {"Tap the waveform", "Full-screen visuals"}, {"Hold a song part", "Remove it"}};

    private static final String[] TRACK = {
        "How loud this sound is in the mix.",
        "Tunes the whole sound up or down by as much as 12 semitones.",
        "How long the sound rings. Lower is tighter.",
        "Moves the sound left or right.",
        "Middle is off. Down removes highs, up removes lows.",
        "Adds grit and weight.",
        "How much of this sound goes to the echo. Set the echo time in Mix.",
        "How much of this sound goes to the reverb. Set the room size in Mix."};
    private static final String[] MASTER = {
        "Overall loudness.",
        "Delays every second step for a looser, shuffled feel.",
        "Filters the whole mix, like a DJ mixer. Middle is off. Down removes highs, up removes lows.",
        "Warms, then crunches, the whole mix.",
        "Dips everything else each time the first track (kick) hits, for a pumping feel.",
        "Echo time, locked to the tempo.",
        "How many times the echo repeats.",
        "Reverb size, from small room to large hall."};
    private static final String[] TAB = {
        "Program hits for the selected sound.", "Shape the selected sound.",
        "Effects and mix controls for everything.", "Patterns, song order and export.",
        "Play keys and pads, record yourself, and use live effects."};
    private static final String[] STEP = {
        "How hard this hit plays.", "Repeats the hit up to 4 times inside one step. Great for trap hats.",
        "Plays this hit higher or lower. Use it for basslines and melodies.",
        "How often this hit plays. Below 100% the beat changes a little every time round.",
        "Spreads this many hits as evenly as possible over 16 steps. This replaces the track.",
        "Slides the even pattern later, one step at a time.",
        "The notes that tunes may use. Minor is dark, major is bright, penta is the safest. Free allows every note.",
        "Moves this hit a little early or late. Late feels lazy, early feels urgent.",
        "How long the note is held. On acid and mono, a note that reaches the next one slides into it.",
        "Gives this one step its own tone. Slide fully left to follow the main control."};
    private static final String[][] LIVE = {
        {"REPEAT 1/4", "Loops the last beat while held."}, {"REPEAT 1/8", "Loops the last half beat."},
        {"REPEAT 1/16", "Loops the last step. A classic build-up."}, {"REPEAT 1/32", "Loops half a step, for a buzz."},
        {"REVERSE", "Plays the last beat backwards."}, {"TAPE STOP", "Slows to a halt like a tape machine losing power."},
        {"CRUSH", "Old game console sound."}, {"ECHO OUT", "Drops the beat and leaves its echoes ringing."},
        {"DIVE", "Sinks the mix underwater. Let go for the drop."}, {"RISE", "Thins the mix out to build tension."},
        {"NO KICK", "Takes the kick away. Bring it back on step 1."}, {"DRUM FILL", "Plays a growing roll while held."},
        {"HALF SPEED", "Drops the whole mix to half speed, one octave down."}, {"GATE", "Chops the mix on and off, in time."},
        {"WOBBLE", "Swings a filter up and down in time."}, {"FREEZE", "Catches this moment in the reverb and holds it."}};
    private static final String[] DREAM = {
        "Middle plays the beat as written. Down thins it out, up adds quiet extra hits.",
        "Lets tones and positions wander slowly, so a loop never sounds quite the same.",
        "Down is dark and warm, up is bright and thin.",
        "Moves everything except the kick further away, into echo and reverb."};
    private static final String[] MACRO = {"The main tone of this instrument. Steps can have their own setting."};

    private Help() {}

    /** {title, text} for whatever was touched, or null when there is nothing to say. */
    static String[] explain(int kind, int a, Project p, int track) {
        String sound = Look.nice(p.sound(track));
        switch (kind) {
            case GrooveView.H_STEP: return t("Step", "Tap to add or remove a hit. Drag across to paint. "
                    + "Drag up or down for level. Hold for roll, note, length and chance.");
            case GrooveView.H_ROW: return t(Look.nice(p.sound(a)), "Tap to select this sound. Hold to mute it.");
            case GrooveView.H_PAGE: return t("Page " + (a + 1), "Shows steps " + (a * 16 + 1) + " to " + (a * 16 + 16)
                    + ". A plus makes the pattern longer, starting as a copy of page 1.");
            case GrooveView.H_LEN: return t("Pattern length", "16, 32, 48 or 64 steps. Shortening keeps the hidden steps.");
            case GrooveView.H_FOLLOW: return t("Follow", "On: the grid moves with the music. Off: it stays on the page you are editing.");
            case GrooveView.H_TAB: return t(new String[]{"Beat", "Sound", "Mix", "Song", "Play"}[a], TAB[a]);
            case GrooveView.H_SLIDER:
                if (a < 8) return t(sound + ": " + new String[]{"level", "pitch", "decay", "pan", "filter", "drive", "echo", "reverb"}[a], TRACK[a] + " Tap twice to reset.");
                if (a < 16) return t(new String[]{"Master level", "Swing", "Master filter", "Master drive", "Duck", "Echo time", "Echo repeats", "Room size"}[a - 8], MASTER[a - 8] + " Tap twice to reset.");
                if (a < 24) return t(Look.nice(p.sound(a - 16)) + " level", "How loud this sound is in the mix.");
                if (a < 28) return t(Tones.MACROS[p.engine[track]][a - 24], a == 24 ? MACRO[0] : "Changes the character of the " + Tones.NAMES[p.engine[track]].toLowerCase(java.util.Locale.US)
                        + " instrument. Turn it while playing to hear what it does. Tap twice to reset.");
                return t(new String[]{"Density", "Motion", "Colour", "Space"}[a - 28], DREAM[a - 28] + " Tap twice to reset.");
            case GrooveView.H_PLAY: return t("Play and stop", "Starts from the top of the pattern or song.");
            case GrooveView.H_REC: return t("Record", "Notes you play on the keys and pads are written into the pattern, in time. "
                    + "Moving the first control in Sound is recorded too, one setting per hit.");
            case GrooveView.H_BPM: return t("Tempo", "Drag up or down to change it quickly, 50 to 220 beats per minute.");
            case GrooveView.H_NUDGE: return t("Tempo", "One beat per minute at a time. Hold to keep going.");
            case GrooveView.H_MUTE: return t("Mute", "Silences this sound.");
            case GrooveView.H_SOLO: return t("Solo", "Plays only the soloed sounds.");
            case GrooveView.H_GEN: return t("Create", "Writes beats and tunes, or varies the ones you have.");
            case GrooveView.H_AUDITION: return t(sound, "Tap to hear the selected sound.");
            case GrooveView.H_ENGINE: return t("Instrument", "Swaps the instrument on this sound. The steps stay, even while it plays.");
            case GrooveView.H_USE_ENGINE: return t(Tones.NAMES[a], Tones.ABOUT[a] + ".");
            case GrooveView.H_PRESET: return t("Preset", "Steps through ready-made versions of this instrument.");
            case GrooveView.H_CHORD: return t("Chord", "One note plays a whole chord that fits the scale. Bass + triad adds a low note too. "
                    + "Acid and mono play one note at a time, so for them it only works with the arp.");
            case GrooveView.H_ARP: return t("Arpeggio", "Plays the notes of the chord one after another instead of together.");
            case GrooveView.H_ROOT: return t("Key", "The home note. Every instrument that plays notes moves with it.");
            case GrooveView.H_SCALE: return t("Scale", STEP[6]);
            case GrooveView.H_KEY: return t("Key", "Hold to play, slide to glide. The strong coloured keys are the home note.");
            case GrooveView.H_PAD: return t(Look.nice(p.sound(a)), "Tap to play this sound. With record on, it goes into the pattern.");
            case GrooveView.H_PLAYMODE: return a == 0 ? t("Keys and pads", "Play the selected sound with your fingers.") : t("Live effects", "Effects over the whole mix, to play by hand.");
            case GrooveView.H_SCENE: return t("Version " + (a == 0 ? "A" : "B"), "Stores how everything sounds right now. Store A, change things, store B, then slide between them.");
            case GrooveView.H_MORPH: return t("Morph", "Moves every control smoothly from version A to version B.");
            case GrooveView.H_MIXMODE: return a == 0 ? t("Master effects", "Swing, filter, pumping, echo and room for the whole mix.") : t("Track levels", "The volume of all eight sounds side by side.");
            case GrooveView.H_KITMODE: return a == 0 ? t("Worlds", "Complete pieces to start from.") : t("Drum kits", "Other drums under the beat you already have.");
            case GrooveView.H_COLOURS: return t("Colours", "Follow the world you are playing, or your phone's wallpaper.");
            case GrooveView.H_BANK: return t("Pattern " + (char) ('A' + a),
                    "Eight patterns per beat. While playing, the one you tap comes in when the current one ends.");
            case GrooveView.H_COPY: return t("Copy", "Copies the pattern on screen.");
            case GrooveView.H_PASTE: return t("Paste", "Replaces the pattern on screen with the copied one.");
            case GrooveView.H_CLEAR: return t("Clear", "Empties the pattern on screen. Undo brings it back.");
            case GrooveView.H_CHAIN: return t("Song part", "Tap to repeat this part 2, 4 or 8 times. Hold to remove it.");
            case GrooveView.H_CHAIN_ADD: return t("Add to the song", "Adds the current pattern to the end of the song.");
            case GrooveView.H_MODE: return t("Pattern or song", "Loop one pattern, or play the song parts in order.");
            case GrooveView.H_EXPORT: return t("Export", "Saves a pattern or the whole song as a sound file you can share.");
            case GrooveView.H_KITS: return t("Worlds", "Ready-made pieces, drum kits and a dice for something new.");
            case GrooveView.H_PROJECTS: return t("My beats", "Eight beats, saved automatically as you work.");
            case GrooveView.H_UNDO: return t("Undo", "Steps back through your last 40 changes.");
            case GrooveView.H_USE_KIT: return t(Worlds.NAMES[a] + " kit", "Plays your steps with these drums. The track mixer returns to the kit's own settings.");
            case GrooveView.H_DEMO: return a == Worlds.COUNT ? t("Surprise me", "Makes a new piece from scratch. Undo brings yours back.")
                    : t(Worlds.NAMES[a], Worlds.ABOUT[a] + ". Replaces this beat; undo brings yours back.");
            case GrooveView.H_SLOT: return t("Beat " + (a + 1), "Tap to open it. The beat you are leaving is saved first.");
            case GrooveView.H_DELETE: return t("Delete", "Deletes this beat. It asks once more before doing it.");
            case GrooveView.H_STEP_VALUE: return t(new String[]{"Level", "Roll", "Note", "Chance", "Hits", "Shift", "Scale", "Timing", "Length", "Tone"}[a], STEP[a]);
            case GrooveView.H_STEP_OFF: return t("Remove step", "Deletes this hit and closes the panel.");
            case GrooveView.H_VARY: return t("Vary", "Makes small random changes to this sound. Tap again for more, or undo to go back.");
            case GrooveView.H_CLEAR_TRACK: return t("Clear", "Removes every hit of this sound in this pattern.");
            case GrooveView.H_RENDER: return t("Render", a == Session.STEMS ? "Saves each sound as its own file, for mixing in studio software."
                    : a == Session.MIDI ? "Saves the notes as a MIDI file, to use with other instruments and software."
                    : a == 0 ? "Saves every song part in order."
                    : "Saves this pattern played " + a + (a == 1 ? " time." : " times."));
            case GrooveView.H_VISUAL: return t("Now playing", "Shows the pattern, step and sound. Tap it for full-screen visuals that move with your beat.");
            case GrooveView.H_LIVE: return t(Look.nice(LIVE[a][0]), LIVE[a][1]);
            case GrooveView.H_TEMPO_TAP: return t("Tap tempo", "Tap along to any music, at least three times, to copy its speed.");
            case GrooveView.H_LATCH: return t("Latch", "On: a tap keeps an effect running until you tap it again, so your hand is free.");
            case GrooveView.H_EVOLVE: return t("Evolve", "Changes the beat a little on every loop, with a fill now and then. Turn it off and your original returns.");
            case GrooveView.H_SHIFT: return t("Earlier and later", "Moves the whole sound by one step.");
            case GrooveView.H_HUMANISE: return t("Humanise", "Adds small level and timing differences, like a real player.");
            case GrooveView.H_NEW_BEAT: return t("New beat", "Writes a new beat for all eight sounds in this kit's style. Keep tapping until you like one.");
            case GrooveView.H_NEW_TUNE: return t("New tune", "Writes new notes for the bass and melody sounds, in the chosen scale.");
            case GrooveView.H_SHARE: return t("Share", "Sends your last export to another app.");
            default: return null;
        }
    }

    private static String[] t(String title, String text) { return new String[]{title, text}; }
}
