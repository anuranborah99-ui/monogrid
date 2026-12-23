package app.monogrid;

/** Every word of in-app help: the tour, the explanations and the gesture list. */
final class Help {
    /** Tour stops: {tab to show or -1, control to point at, control index or -1, title, text}. */
    static final Object[][] TOUR = {
        {0, GrooveView.H_PLAY, 0, "PRESS PLAY",
            "A demo beat is loaded. The bright column on the grid is the step you are hearing."},
        {0, GrooveView.H_ROW, 1, "PICK A SOUND",
            "Each row of the grid is one of eight sounds. Tap a row to select it."},
        {0, GrooveView.H_STEP, -1, "PLACE A HIT",
            "Tap a step to add a hit, tap again to remove it. Drag sideways to paint a run of steps."},
        {0, GrooveView.H_STEP, -1, "GO DEEPER ON ONE STEP",
            "Drag up or down on a step for louder or softer. Hold it to set a roll, a note or a chance of playing."},
        {1, GrooveView.H_SLIDER, -1, "SHAPE THE SOUND",
            "These sliders change the selected sound. Drag anywhere in a column. Tap twice to reset it."},
        {1, GrooveView.H_GEN, 0, "LET IT WRITE FOR YOU",
            "GEN writes a whole new beat or tune in the kit's style, spreads hits evenly, or varies what is there."},
        {2, GrooveView.H_SLIDER, -1, "CHANGE THE WHOLE MIX",
            "FX works on everything at once. Try FILT while the beat plays."},
        {4, GrooveView.H_LIVE, -1, "PERFORM IT",
            "Hold these pads while the beat plays: repeats, tape stop, filter dives and fills. EVOLVE keeps the beat changing by itself."},
        {3, GrooveView.H_BANK, 1, "SWITCH PATTERNS",
            "A to H are eight patterns. Tap one while playing and it comes in when the current one ends."},
        {3, GrooveView.H_CHAIN_ADD, 0, "BUILD A SONG",
            "Tap + to add the current pattern to the song. Then switch PLAYS PATTERN to PLAYS SONG."},
        {-1, GrooveView.H_VISUAL, 0, "WATCH YOUR BEAT",
            "Tap here for full-screen visuals. Every sound draws a shape on a clock, and even rhythms make even shapes. Tap on to visit my dungeon."},
        {-1, GrooveView.H_KITS, 0, "CHANGE THE KIT",
            "Five kits: techno, dubstep, industrial, synthwave and trap. Each has its own demo beat. Tap ? any time for help."}};

    /** First tour stop when there is no beat to listen to. */
    static final String EMPTY = "This pattern is empty, so it plays silence for now. "
            + "Place some hits next, or load a demo beat with the kit button, top left.";

    static final String[][] GESTURES = {
        {"TAP STEP", "ADD OR REMOVE A HIT"}, {"DRAG ACROSS", "PAINT OR ERASE STEPS"},
        {"DRAG UP/DOWN", "HIT LEVEL"}, {"HOLD STEP", "ROLL, NOTE, CHANCE"},
        {"HOLD TRACK", "MUTE IT"}, {"TAP TWICE", "RESET A SLIDER"},
        {"DRAG TEMPO", "FAST CHANGE"}, {"HOLD LIVE PAD", "EFFECT WHILE HELD"},
        {"TAP WAVEFORM", "FULL-SCREEN VISUALS"}, {"HOLD SONG PART", "REMOVE IT"}};

    private static final String[] TRACK = {
        "How loud this sound is in the mix.",
        "Tunes the whole sound up or down by as much as 12 semitones.",
        "How long the sound rings. Lower is tighter. FULL plays it untouched.",
        "Moves the sound left or right.",
        "Middle is off. Down removes highs (LP), up removes lows (HP).",
        "Adds grit and weight.",
        "How much of this sound goes to the echo. Set the echo time in FX.",
        "How much of this sound goes to the reverb. Set the room size in FX."};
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
        "Hands-on effects to play while the beat runs."};
    private static final String[] STEP = {
        "How hard this hit plays.", "Repeats the hit up to 4 times inside one step. Great for trap hats.",
        "Plays this hit up to 12 semitones higher or lower. Use it for basslines and melodies.",
        "How often this hit plays. Below 100% the beat changes a little every time round.",
        "Spreads this many hits as evenly as possible over 16 steps. This replaces the track.",
        "Slides the even pattern later, one step at a time.",
        "The notes that tunes may use. MINOR is dark, MAJOR is bright, PENTA is the safest. FREE allows every note.",
        "Moves this hit a little early or late. Late feels lazy, early feels urgent."};
    private static final String[][] LIVE = {
        {"REPEAT 1/4", "Loops the last beat while held."}, {"REPEAT 1/8", "Loops the last half beat."},
        {"REPEAT 1/16", "Loops the last step. A classic build-up."}, {"REPEAT 1/32", "Loops half a step, for a buzz."},
        {"REVERSE", "Plays the last beat backwards."}, {"TAPE STOP", "Slows to a halt like a tape machine losing power."},
        {"CRUSH", "Old game console sound."}, {"ECHO OUT", "Drops the beat and leaves its echoes ringing."},
        {"DIVE", "Sinks the mix underwater. Let go for the drop."}, {"RISE", "Thins the mix out to build tension."},
        {"NO KICK", "Takes the kick away. Bring it back on step 1."}, {"DRUM FILL", "Plays a growing roll while held."}};

    private Help() {}

    /** {title, text} for whatever was touched, or null when there is nothing to say. */
    static String[] explain(int kind, int a, int kit, int track) {
        String sound = Kits.SOUNDS[kit][track];
        switch (kind) {
            case GrooveView.H_STEP: return t("STEP", "Tap to add or remove a hit. Drag across to paint. "
                    + "Drag up or down for level. Hold for roll, note and chance.");
            case GrooveView.H_ROW: return t(Kits.SOUNDS[kit][a] + " TRACK",
                    "Tap to select this sound. Hold to mute it. A block is a hit, and brighter means louder.");
            case GrooveView.H_PAGE: return t("PAGE " + (a + 1), "Shows steps " + (a * 16 + 1) + " to " + (a * 16 + 16)
                    + ". A + page makes the pattern longer, starting as a copy of page 1.");
            case GrooveView.H_LEN: return t("LENGTH", "Pattern length: 16, 32, 48 or 64 steps. Shortening keeps the hidden steps.");
            case GrooveView.H_FOLLOW: return t("FOLLOW", "On: the grid moves with the music. Off: it stays on the page you are editing.");
            case GrooveView.H_TAB: return t(new String[]{"STEPS", "SOUND", "FX", "SONG", "LIVE"}[a], TAB[a]);
            case GrooveView.H_SLIDER: return a < 8 ? t(sound + ": " + new String[]{"VOLUME", "PITCH", "DECAY", "PAN",
                    "FILTER", "DRIVE", "DELAY", "REVERB"}[a], TRACK[a] + " Tap twice to reset.")
                    : t(new String[]{"MASTER VOLUME", "SWING", "MASTER FILTER", "MASTER DRIVE", "DUCK", "DELAY TIME",
                    "DELAY FEEDBACK", "ROOM SIZE"}[a - 8], MASTER[a - 8] + " Tap twice to reset.");
            case GrooveView.H_PLAY: return t("PLAY / STOP", "Starts from the top of the pattern or song.");
            case GrooveView.H_BPM: return t("TEMPO", "Drag up or down to change it quickly, 50 to 220 BPM.");
            case GrooveView.H_NUDGE: return t("TEMPO", "One BPM at a time. Hold to keep going.");
            case GrooveView.H_MUTE: return t("MUTE", "Silences this track.");
            case GrooveView.H_SOLO: return t("SOLO", "Plays only the soloed tracks.");
            case GrooveView.H_GEN: return t("GENERATE", "Writes an even pattern for " + sound + ", or varies the one you have.");
            case GrooveView.H_AUDITION: return t(sound, "Tap to hear the selected sound. The shape follows its decay setting.");
            case GrooveView.H_BANK: return t("PATTERN " + (char) ('A' + a),
                    "Eight patterns per beat. While playing, the one you tap comes in when the current one ends.");
            case GrooveView.H_COPY: return t("COPY", "Copies the pattern on screen.");
            case GrooveView.H_PASTE: return t("PASTE", "Replaces the pattern on screen with the copied one.");
            case GrooveView.H_CLEAR: return t("CLEAR", "Empties the pattern on screen. UNDO brings it back.");
            case GrooveView.H_CHAIN: return t("SONG PART", "Tap to repeat this part x2, x4 or x8. Hold to remove it.");
            case GrooveView.H_CHAIN_ADD: return t("ADD TO SONG", "Adds the current pattern to the end of the song.");
            case GrooveView.H_MODE: return t("PATTERN OR SONG", "Loop one pattern, or play the song parts in order.");
            case GrooveView.H_EXPORT: return t("EXPORT", "Saves a pattern or the whole song as a WAV file you can share.");
            case GrooveView.H_KITS: return t("KIT", "Switch sounds, or load a demo beat for each style.");
            case GrooveView.H_PROJECTS: return t("BEATS", "Eight beats, saved automatically as you work.");
            case GrooveView.H_UNDO: return t("UNDO", "Steps back through your last 40 changes.");
            case GrooveView.H_USE_KIT: return t(Kits.NAMES[a], "Plays your current steps with these sounds. The mixer returns to the kit's own settings.");
            case GrooveView.H_DEMO: return t(Kits.NAMES[a] + " DEMO", "Replaces this beat with a ready-made one. UNDO brings yours back.");
            case GrooveView.H_SLOT: return t("BEAT " + (a + 1), "Tap to open it. The beat you are leaving is saved first.");
            case GrooveView.H_DELETE: return t("ERASE", "Deletes this beat. It asks once more before doing it.");
            case GrooveView.H_STEP_VALUE: return t(new String[]{"LEVEL", "ROLL", "NOTE", "CHANCE", "HITS", "SHIFT", "SCALE", "TIMING"}[a], STEP[a]);
            case GrooveView.H_STEP_OFF: return t("REMOVE STEP", "Deletes this hit and closes the panel.");
            case GrooveView.H_VARY: return t("VARY", "Makes small random changes to this track. Tap again for more, or UNDO to go back.");
            case GrooveView.H_CLEAR_TRACK: return t("CLEAR TRACK", "Removes every hit on this track in this pattern.");
            case GrooveView.H_RENDER: return t("RENDER", a == Session.STEMS ? "Saves each sound as its own WAV, for mixing in studio software."
                    : a == Session.MIDI ? "Saves the notes as a MIDI file, to use with other instruments and software."
                    : a == 0 ? "Saves every song part in order."
                    : "Saves this pattern played " + a + (a == 1 ? " time." : " times."));
            case GrooveView.H_VISUAL: return t("LIVE VIEW", "Shows the pattern, step and sound. Tap it for full-screen visuals that move with your beat.");
            case GrooveView.H_LIVE: return t(LIVE[a][0], LIVE[a][1]);
            case GrooveView.H_TEMPO_TAP: return t("TAP TEMPO", "Tap along to any music, at least three times, to copy its speed.");
            case GrooveView.H_LATCH: return t("LATCH", "On: a tap keeps an effect running until you tap it again, so your hand is free.");
            case GrooveView.H_EVOLVE: return t("EVOLVE", "Changes the beat a little on every loop, with a fill now and then. Turn it off and your original returns.");
            case GrooveView.H_SHIFT: return t("NUDGE", "Moves the whole track one step earlier or later.");
            case GrooveView.H_HUMANISE: return t("HUMANISE", "Adds small level and timing differences, like a real player.");
            case GrooveView.H_NEW_BEAT: return t("NEW BEAT", "Writes a new beat for all eight sounds in this kit's style. Keep tapping until you like one.");
            case GrooveView.H_NEW_TUNE: return t("NEW TUNE", "Writes new notes for the bass and melody sounds, in the chosen scale.");
            case GrooveView.H_SHARE: return t("SHARE", "Sends your last export to another app.");
            default: return null;
        }
    }

    private static String[] t(String title, String text) { return new String[]{title, text}; }
}
