package app.monogrid;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Short lessons: read, compare, try. Every lesson runs the real studio in a practice song of its own. */
final class Learn {
    private Learn() {}

    /** Greets somebody who opens the app for the first time. Called once when the app starts. */
    static void welcome(StudioView v) {
        SettingsSheet.restore(v);
        if (!v.s.flag("welcomed3", false)) v.open(new WelcomeSheet());
        else if (!v.s.flag("toured", false)) v.startTour();
    }

    /** What a page of a lesson offers. */
    static final class Page {
        final String head, text;
        /** Two versions to compare, or null. */
        String[] pair;
        /** Drum row to fill in (0 kick, 1 snare, 3 hat) and the steps that solve it. */
        int row = -1;
        int[] goal;
        String solved;
        /** Things to press. */
        String[] acts;
        /** Control to move: role of the track (-1 master, -2 none) and its number. */
        int role = -2, param;
        boolean chords, form;

        Page(String head, String text) { this.head = head; this.text = text; }
        Page pair(String a, String b) { pair = new String[]{a, b}; return this; }
        Page row(int row, String solved, int... goal) { this.row = row; this.solved = solved; this.goal = goal; return this; }
        Page acts(String... a) { acts = a; return this; }
        Page slide(int role, int param) { this.role = role; this.param = param; return this; }
        Page chords() { chords = true; return this; }
        Page form() { form = true; return this; }
    }

    static final String[] NAMES = {"The beat", "The backbeat", "Hats and swing", "Bass and kick", "Chords and mood", "A melody that fits", "Build and drop",
        "Shaping a sound", "Space and pump", "Finishing a song", "Pads and slices", "From your voice", "Sounds you bring"};
    static final String[] ABOUT = {"The pulse everything stands on", "The snare that makes people clap", "Small sounds that set the speed", "Two low sounds, one space",
        "Happy, sad and in between", "Why some notes sound right", "Tension and release", "Bright, dark, still and moving", "Near, far and breathing", "From a loop to a whole piece", "Mutes, rolls and chopped loops", "Why a hum beats a grid", "Wavetables, presets and packs"};
    static final String[] ICONS = {"KICK", "SNARE", "HAT", "BASS", "chords", "roll", "bolt", "filter", "image", "timeline", "pads", "mic", "folder"};

    static final Page[][] PAGES = {
        {new Page("A steady pulse", "Nearly all music has a pulse, the part you nod along to. Tap to compare a kick that wanders with one that is even.").pair("Wandering", "Even"),
            new Page("Your turn", "These 16 boxes are one bar, played from left to right. Fill boxes 1, 5, 9 and 13.")
                .row(0, "That is it. House, techno and disco all stand on this.", 0, 4, 8, 12),
            new Page("Speed is a mood", "The same four kicks feel different at another tempo. You can change it any time with the number at the bottom.").pair("Slow, 84", "Fast, 134")},
        {new Page("The answer", "The kick asks and the snare answers. Listen to how the beat wakes up when the snare joins on the second and fourth count.").pair("Kick only", "With snare"),
            new Page("Your turn", "Count 1, 2, 3, 4 along with the kick. Put the snare on 2 and 4, which are boxes 5 and 13.")
                .row(1, "This is the backbeat. Most pop songs of the last 70 years have it.", 4, 12),
            new Page("Leave a gap", "A beat gets more interesting when something is missing. Here the kick steps aside for the snare and comes back early.").pair("Every count", "With gaps")},
        {new Page("The ticking on top", "Low sounds carry the weight, high sounds carry the speed. Hats fill the space between kick and snare.").pair("Without", "With hats"),
            new Page("Your turn", "Put a hat on every second box: 1, 3, 5 and so on.").row(3, "Low, middle and high are covered. That is a complete beat.", 0, 2, 4, 6, 8, 10, 12, 14),
            new Page("Loud and soft", "Machines hit everything equally hard, people do not. Making some hats quieter gives the beat its shape.").pair("All equal", "Loud and soft"),
            new Page("Swing", "Swing plays every second step a little late. Too little is stiff, too much limps. Find the point where you start to move.")
                .pair("Straight", "Swung").slide(-1, Params.M_SWING)},
        {new Page("The bass joins in", "The bass links the drums to the tune. You feel it more than you hear it, so headphones help here.").pair("Drums alone", "With bass"),
            new Page("Making way", "Kick and bass are both low and get in each other's way. Pump ducks the bass for a moment whenever the kick hits.")
                .pair("On top of each other", "Making way").slide(Project.BASS, Params.DUCK),
            new Page("Not too loud", "Loud bass impresses for a minute and then swallows the song. Set it so that you can still hear the kick clearly.")
                .pair("Too loud", "Balanced").slide(Project.BASS, Params.VOLUME)},
        {new Page("Dark or bright", "A chord is several notes at once, and the scale decides its mood. This is the same music in two scales.").pair("Minor", "Major").chords(),
            new Page("Chords in a row", "Songs move through a few chords and come home again. Ask for others until you hear a journey you like. Bass and keys follow.")
                .acts("Other chords").chords(),
            new Page("Plain or rich", "Adding one or two notes to a chord makes it softer and more grown-up. Jazz, soul and deep house live from that.").pair("Plain", "Rich").chords()},
        {new Page("Notes that belong", "A tune sounds right when its long notes also appear in the chord below. The rhythm is the same in both versions.").pair("Any notes", "Notes that fit"),
            new Page("Your turn", "Every tap writes another tune over the same chords. Keep the one you catch yourself humming.").acts("Another tune"),
            new Page("Its own place", "A tune needs room. Played low it hides among the chords, played higher it stands in front.").pair("Low", "High")},
        {new Page("Up, then release", "A build takes the ground away and gets busier. A drop gives everything back at once. The change comes on the next bar.").pair("Build", "Drop"),
            new Page("You are the DJ", "Tap Break, wait a few bars, tap Build, and then Drop. The longer the wait, the bigger the drop.").acts("Break", "Build", "Drop"),
            new Page("By hand", "Move the filter to the right to take the bass out, hold it there, and return to the middle on the first beat of a bar.").slide(-1, Params.M_FILTER)},
        {new Page("Bright and dark", "A filter takes away the high part of a sound. Closing it moves the sound to the back of the room.")
                .pair("Closed", "Open").slide(Project.CHORDS, Params.FILTER + Params.F_CUTOFF),
            new Page("Still or moving", "The ear gets used to things that stay the same. An LFO turns a knob for you, over and over. Here it moves the filter.")
                .pair("Still", "Moving").slide(Project.CHORDS, Params.LFO + Params.L_RATE),
            new Page("Slow or sudden", "The envelope decides how a note begins and ends. The same sound becomes a cloud or a pluck.").pair("Cloud", "Pluck")},
        {new Page("Near and far", "Reverb is the sound of a room. A little gives a sound a place, a lot moves it away. Leave kick and bass dry.")
                .pair("Dry", "In a room").slide(Project.CHORDS, Params.SEND_REVERB),
            new Page("Echo in time", "An echo that follows the tempo fills gaps without a single extra note.").pair("Dry", "With echo").slide(Project.CHORDS, Params.SEND_DELAY),
            new Page("Breathing", "Letting everything dip when the kick hits makes room for it, and gives dance music its pull.").pair("Steady", "Pumping").slide(Project.CHORDS, Params.DUCK)},
        {new Page("A loop is not a song yet", "A loop stays where it is. A song goes somewhere: it begins small, grows, takes a breath and comes back.").pair("Loop", "Song"),
            new Page("Pick a shape", "Each of these arranges the same clips in another way. The bar shows the parts and where you are.").acts("Short", "Club", "Song", "Slow burn").form(),
            new Page("Call it done", "Finished is better than perfect. Export the song, listen to it tomorrow on other speakers, and start the next one.").acts("Export").form()},
        {new Page("Take it out, bring it back", "Taking a drum away makes people wait for it. Listen to the beat with and without its kick. On the Track page, choose Mute above the pads and tap a pad to do this live.").pair("Without kick", "All drums"),
            new Page("A roll", "Quick repeats lead the ear into the next bar. Tap Pads above and then Repeat, hold a speed such as 1/32 and then a pad. Let go on the first beat.").pair("Plain", "With a roll"),
            new Page("Louder and softer", "One drum on eight pads, from quiet to loud, makes a part that sounds played. Choose Levels above the pads to do it with your fingers.").pair("One level", "Many levels"),
            new Page("Chop a loop", "Cut a recorded loop into slices, put them on the pads and play them in another order. Every tap here shuffles the same break. Your own recordings have a button for it, called Chop onto pads.").acts("Another order")},
        {new Page("Between the notes", "A voice slides into notes and trembles on long ones. A grid leaves that out. This is the same tune in both ways.").pair("On the beat", "As sung"),
            new Page("Two voices", "A tune stays fresh when instruments take turns, like a question and its answer.").pair("One instrument", "Taking turns"),
            new Page("Your turn", "Choose a melody track and tap the arrow beside New idea, then Hum it, on the Song or Track page. Sing doo or dah with small gaps, then compare the notes with your voice.")},
        {new Page("One wave or many", "A wavetable is a row of waves. When the sound walks through them it changes all the time, and that is what makes it modern.").pair("Standing still", "Walking"),
            new Page("Raw or finished", "A preset is much more than a wave. It brings filters, envelopes and effects as well. The notes are the same in both.").pair("Only the wave", "The whole preset"),
            new Page("Bring your own", "Open the list of sounds and tap Import. Monogrid reads presets and wavetables made for Vital, WAV wavetables and ZIP packs, and can fill the pads from a pack. Until then, every tap here tries another sound.").acts("Another sound")}};

    static boolean done(StudioView v, int n) { return v.s.flag("lesson" + n, false); }
}

/** First steps, over the running app. */
final class WelcomeSheet extends Screen {
    private static final String[] NAMES = {"Pick a style", "Hum a tune", "Show me around"};
    private static final String[] MORE = {"Hear a finished beat and make it yours", "Sing it, and a beat grows around it", "A short tour that explains every part of the app"};
    private static final String[] ICONS = {"magic", "mic", "help"};
    private static final String TEXT = "Make music right away, without knowing how. Everything can be undone, so nothing can go wrong.";

    @Override String title() { return "Welcome to Monogrid"; }

    @Override float height(float width) { return v.u.wrap(TEXT, width - 40, Ui.BODY).size() * 20 + 14 + 3 * 72 + 8; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        t = u.paragraph(TEXT, l + 20, t, r - l - 40, Ui.BODY, u.k.soft) + 14;
        for (int i = 0; i < 3; i++, t += 72) {
            u.round(l + 16, t, r - 16, t + 64, 16, u.hot(1, i, 0) ? u.k.highest : u.k.container);
            u.round(l + 28, t + 12, l + 68, t + 52, 20, u.k.second);
            u.icon(ICONS[i], l + 48, t + 32, 20, u.k.onSecond);
            u.text(NAMES[i], l + 82, t + 23, Ui.LABEL, u.k.on, Ui.LEFT);
            u.text(MORE[i], l + 82, t + 43, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 106);
            u.hit(1, i, 0, l + 16, t, r - 16, t + 68);
        }
    }

    @Override void hidden() { v.s.setFlag("welcomed3", true); }

    @Override void tap(int id, int a, int b, float x, float y) {
        v.closeSheet();
        if (a == 0) v.open(new NewSongSheet());
        else if (a == 1) v.open(new HumSheet());
        else {
            v.startTour();
        }
    }
}

/** All lessons, with ticks for those that are done. */
final class LessonsSheet extends Screen {
    @Override String title() { return "Lessons"; }

    @Override String help() { return "learn"; }

    private static int columns(float width) { return width > 560 ? 2 : 1; }

    @Override float height(float width) { return Learn.NAMES.length / columns(width) * 58 + 46 + (Learn.NAMES.length % columns(width) > 0 ? 58 : 0); }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        int n = Learn.NAMES.length, done = 0, rows = (n + columns(r - l) - 1) / columns(r - l);
        for (int i = 0; i < n; i++) if (Learn.done(v, i)) done++;
        u.text(done == 0 ? "About a minute each" : done == n ? "All done" : done + " of " + n + " done", l + 20, t + 9, Ui.NOTE, u.k.soft, Ui.LEFT);
        u.round(l + 20, t + 23, r - 20, t + 27, 2, u.k.highest);
        if (done > 0) u.round(l + 20, t + 23, l + 20 + (r - l - 40) * done / n, t + 27, 2, u.k.primary);
        float w = (r - l) / columns(r - l);
        for (int i = 0; i < n; i++) {
            float x = l + i / rows * w, y = t + 36 + i % rows * 58;
            u.row(1, i, x + 4, y, x + w - 44, Learn.ICONS[i], Learn.NAMES[i], Learn.ABOUT[i], null, false);
            if (Learn.done(v, i)) u.icon("check", x + w - 32, y + 29, 20, u.k.primary);
            u.hit(1, i, 0, x + w - 60, y, x + w, y + 58);
        }
    }

    @Override void tap(int id, int a, int b, float x, float y) { v.closeSheet(); v.open(new LessonSheet(a)); }
}

/** One lesson over the studio it is about. */
final class LessonSheet extends Screen {
    private static final int H_PAIR = 1, H_STEP = 2, H_ACT = 3, H_BACK = 4, H_NEXT = 5, H_PLAY = 6, H_HOME = 7, H_KEEP = 8, H_MORE = 9;
    private int lesson, page, side, act;
    /** Song that was open before, and the practice file. */
    private String home, own;
    private boolean left;
    private final Random r = new Random(5);
    // Things remembered from the start of the lesson, to switch back to.
    private Project.Clip saved;
    private Project.Chord[] chords;
    /** Second instrument of the lesson on humming. */
    private int answer = -1;

    LessonSheet(int lesson) { this.lesson = lesson; }

    @Override String title() { return Learn.NAMES[lesson]; }

    private boolean over() { return page >= Learn.PAGES[lesson].length; }

    private Learn.Page now() { return Learn.PAGES[lesson][page]; }

    @Override void shown() {
        home = v.s.file;
        if (v.project().title.startsWith("Lesson: ")) home = v.s.prefs.getString("lessonHome", home);
        v.s.prefs.edit().putString("lessonHome", home).apply();
        start(lesson);
    }

    private boolean hasHome() { return home != null && !home.equals(own) && v.s.context.getFileStreamPath(home).exists(); }

    // ---- what the lessons do to the practice song ----

    private int scene() { return v.scene; }

    /** Track with a role, preferring one that plays in this scene. */
    private int track(int role) {
        Project.Track[] ts = v.project().tracks;
        for (int i = 0; i < ts.length; i++) if (ts[i].role == role && ts[i].clips[scene()] != null) return i;
        for (int i = 0; i < ts.length; i++) if (ts[i].role == role) return i;
        return 0;
    }

    private Project.Clip clip(int role) { return v.project().tracks[track(role)].clips[scene()]; }

    private void only(int... roles) {
        Project.Track[] ts = v.project().tracks;
        for (int i = 0; i < ts.length; i++) {
            boolean keep = false;
            for (int k : roles) keep |= i == track(k);
            ts[i].mute = !keep;
        }
    }

    private void hits(int row, int vel, int... steps) {
        Project.Clip c = v.project().tracks[0].clips[0];
        int pad = Maker.pads(v.project().tracks[0])[row];
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) if (n.key != pad) l.add(n);
        for (int s : steps) l.add(new Project.Note(s * Project.TICKS, Project.TICKS, pad, vel));
        c.set(l);
    }

    private static final int[] EVEN = {0, 4, 8, 12}, BACK = {4, 12}, EIGHTHS = {0, 2, 4, 6, 8, 10, 12, 14};

    private static Project drums() {
        Project p = new Project();
        p.style = Maker.HOUSE;
        p.bpm = 112;
        Project.Track t = p.addTrack(Project.DRUMS);
        Drums.load(t, Styles.kit("909"));
        t.name = "Drums";
        t.clips[0] = new Project.Clip(16);
        return p;
    }

    private void start(int n) {
        lesson = n;
        page = act = 0;
        int[] style = {0, 0, 0, Maker.HOUSE, Maker.DEEP, Maker.SYNTHWAVE, Maker.TRANCE, Maker.SYNTHWAVE, Maker.DEEP, Maker.HOUSE, 0, Maker.SYNTHWAVE, Maker.SYNTHWAVE};
        Project p = n < 3 || n == 10 ? drums() : Styles.make(style[n], 11);
        p.title = "Lesson: " + Learn.NAMES[n].toLowerCase(java.util.Locale.US);
        own = SongsSheet.bring(v, p, own, false);
        p = v.project();
        Project.Track k = p.tracks[track(Project.CHORDS)];
        switch (n) {
            case 1: hits(0, 90, EVEN); break;
            case 2: hits(0, 90, EVEN); hits(1, 85, BACK); break;
            case 3: only(Project.DRUMS, Project.BASS); break;
            case 4: only(Project.DRUMS, Project.BASS, Project.CHORDS); home(p); break;
            case 5: only(Project.DRUMS, Project.BASS, Project.CHORDS, Project.MELODY); saved = clip(Project.MELODY).copy(); break;
            case 6: {
                int from = scene();
                Arranger.scene(r, p, from, 4, Arranger.BREAK);
                Arranger.scene(r, p, from, 5, Arranger.BUILD);
                Arranger.scene(r, p, from, 6, Arranger.DROP);
                break;
            }
            case 7: {
                only(Project.DRUMS, Project.CHORDS);
                Project.Clip c = k.clips[scene()];
                for (Project.Lane l : c.lanes) c.dropLane(l.param);
                if (Math.round(k.p[Params.FILTER]) == Params.FT_OFF) k.p[Params.FILTER] = Params.FT_LADDER24;
                List<Project.Mod> m = new ArrayList<>();
                for (Project.Mod w : k.mods) if (w.target != Params.FILTER + Params.F_CUTOFF && w.source != Project.Mod.LFO1) m.add(w);
                k.mods = m.toArray(new Project.Mod[0]);
                k.p[Params.VOLUME] = 0.7f;
                break;
            }
            case 8: only(Project.DRUMS, Project.CHORDS); k.p[Params.SEND_REVERB] = k.p[Params.SEND_DELAY] = k.p[Params.DUCK] = 0; k.p[Params.VOLUME] = 0.65f; break;
            case 10: hits(0, 92, EVEN); hits(1, 88, BACK); hits(3, 74, EIGHTHS); break;
            case 11: {
                only(Project.DRUMS, Project.BASS, Project.CHORDS, Project.MELODY);
                saved = clip(Project.MELODY).copy();
                for (Project.Lane l : saved.lanes) saved.dropLane(l.param);
                Patches.load(p.tracks[track(Project.MELODY)], Patches.find("Mini Lead"));
                answer = -1;
                if (p.tracks.length < Project.MAX_TRACKS) {
                    Project.Track a = p.addTrack(Project.ARP);
                    a.name = "Answer";
                    Patches.load(a, Patches.find("Flute"));
                    a.p[Params.VOLUME] = p.tracks[track(Project.MELODY)].p[Params.VOLUME];
                    answer = p.tracks.length - 1;
                    a.clips[scene()] = new Project.Clip(saved.steps);
                }
                v.s.prepare(p);
                break;
            }
            case 12: only(Project.DRUMS, Project.CHORDS); k.p[Params.VOLUME] = 0.75f; break;
            default:
        }
        v.s.touched();
        enter();
        if (v.playing()) v.s.engine.start(); else v.setPlaying(true);
    }

    /** Home, away, tension, home: the plainest journey, so that only the mood differs between scales. */
    private void home(Project p) {
        p.scale = 1;
        int s = scene();
        p.scenes[s].chords = new Project.Chord[]{Theory.diatonic(0, 4, p.key, 1, 16), Theory.diatonic(3, 4, p.key, 1, 16), Theory.diatonic(4, 4, p.key, 1, 16), Theory.diatonic(0, 4, p.key, 1, 16)};
        for (int t : new int[]{track(Project.BASS), track(Project.CHORDS)}) p.tracks[t].clips[s] = Maker.make(new Random(3), p, t, s, p.style, new Maker.Feel(0.5f, 0.5f, 0.1f));
    }

    private void enter() {
        if (over()) {
            v.s.setFlag("lesson" + lesson, true);
            return;
        }
        side = 0;
        act = lesson == 6 ? 2 : -1;
        Learn.Page p = now();
        if (p.row >= 0) hits(p.row, 85);
        if (lesson == 2 && page == 3) sixteenths(true);
        if (lesson == 10) breaks(page == 3);
        if (lesson == 4 && page == 2) chords = v.project().scenes[scene()].chords;
        if (p.pair != null) compare(0);
        v.s.touched();
    }

    /** Leaves a page with the better version, so the next one builds on it. */
    private void leave() {
        if (over()) return;
        if (now().pair != null && side == 0) compare(1);
        if (now().row >= 0) hits(now().row, 85, now().goal);
        if (lesson == 6 && page == 2) v.project().master[Params.M_FILTER] = 0.5f;
        v.s.touched();
    }

    private void sixteenths(boolean shaped) {
        int[] all = new int[16];
        for (int i = 0; i < 16; i++) all[i] = i;
        hits(3, 80, all);
        int pad = Maker.pads(v.project().tracks[0])[3];
        if (shaped) for (Project.Note n : v.project().tracks[0].clips[0].notes) if (n.key == pad) { int s = n.at / Project.TICKS; n.vel = s % 4 == 2 ? 90 : s % 2 == 0 ? 58 : 34; }
    }

    private void set(int role, int param, float a, float b) { v.project().tracks[track(role)].p[param] = side == 0 ? a : b; }

    /** Switches between the two versions of this page. */
    private void compare(int to) {
        side = to;
        Project p = v.project();
        boolean a = to == 0;
        Project.Track k = p.tracks[track(Project.CHORDS)];
        switch (lesson * 10 + page) {
            case 0: if (a) hits(0, 90, 0, 3, 5, 10, 13); else hits(0, 90, EVEN); break;
            case 2: p.bpm = a ? 84 : 134; break;
            case 10: if (a) hits(1, 85); else hits(1, 85, BACK); break;
            case 12: if (a) hits(0, 90, EVEN); else hits(0, 90, 0, 7, 10); break;
            case 20: if (a) hits(3, 70); else hits(3, 70, EIGHTHS); break;
            case 22: sixteenths(!a); break;
            case 23: p.master[Params.M_SWING] = a ? 0 : 0.4f; break;
            case 30: p.tracks[track(Project.BASS)].mute = a; break;
            case 31: set(Project.BASS, Params.DUCK, 0, 0.9f); break;
            case 32: set(Project.BASS, Params.VOLUME, 1, 0.7f); break;
            case 40: TempoSheet.shift(p, p.key, a ? 1 : 4); break;
            case 42: rich(!a); break;
            case 50: case 52: tune(a); break;
            case 60: v.s.engine.launchScene(a ? 5 : 6); break;
            case 70: set(Project.CHORDS, Params.FILTER + Params.F_CUTOFF, 0.36f, 0.78f); break;
            case 71: {
                List<Project.Mod> m = new ArrayList<>();
                for (Project.Mod w : k.mods) if (w.source != Project.Mod.LFO1) m.add(w);
                if (!a && m.size() < Project.MAX_MODS) m.add(new Project.Mod(Project.Mod.LFO1, Params.FILTER + Params.F_CUTOFF, 0.22f));
                k.mods = m.toArray(new Project.Mod[0]);
                k.p[Params.FILTER + Params.F_CUTOFF] = 0.55f;
                k.p[Params.LFO + Params.L_SHAPE] = 0;
                k.p[Params.LFO + Params.L_SYNC] = 1;
                k.p[Params.LFO + Params.L_MODE] = 0;
                k.p[Params.LFO + Params.L_RATE] = Params.fromCycle(8);
                break;
            }
            case 72:
                set(Project.CHORDS, Params.ENV + Params.E_ATTACK, 0.55f, 0.08f);
                set(Project.CHORDS, Params.ENV + Params.E_DECAY, 0.6f, 0.36f);
                set(Project.CHORDS, Params.ENV + Params.E_SUSTAIN, 1, 0);
                set(Project.CHORDS, Params.ENV + Params.E_RELEASE, 0.6f, 0.3f);
                break;
            case 80: set(Project.CHORDS, Params.SEND_REVERB, 0, 0.75f); break;
            case 81: set(Project.CHORDS, Params.SEND_DELAY, 0, 0.7f); break;
            case 82: set(Project.CHORDS, Params.DUCK, 0, 1); break;
            case 90: v.setSong(!a); break;
            case 100: p.tracks[0].off = a ? 1 << Maker.pads(p.tracks[0])[0] : 0; break;
            case 101: roll(!a); break;
            case 102: if (a) hits(3, 74, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15); else sixteenths(true); break;
            case 120: walk(k, !a); break;
            case 121: if (a) walk(k, false); else Patches.load(k, Patches.find("PWM Pad")); break;
            case 110: case 111: sung(page == 1 || !a, page == 1 && !a); break;
            default:
        }
        v.s.touched();
    }

    /** One oscillator without anything else, whose wave stands or moves. */
    private void walk(Project.Track k, boolean on) {
        System.arraycopy(Params.START, 0, k.p, 0, Params.PATCH_END);
        k.p[Params.OSC + Params.O_TABLE] = Wavetables.find("Talking");
        k.p[Params.OSC + Params.O_FRAME] = on ? 0 : 0.3f;
        k.p[Params.FILTER] = Params.FT_OFF;
        k.p[Params.LFO + Params.L_SHAPE] = 1;
        k.p[Params.LFO + Params.L_RATE] = Params.fromCycle(16);
        k.p[Params.LFO + Params.L_SYNC] = 1;
        k.mods = on ? new Project.Mod[]{new Project.Mod(Project.Mod.LFO1, Params.OSC + Params.O_FRAME, 1)} : new Project.Mod[0];
        k.patch = on ? "Moving wave" : "One wave";
    }

    /** The same chord rhythm with plain or with coloured chords. */
    private void rich(boolean on) {
        Project p = v.project();
        Project.Chord[] c = new Project.Chord[chords.length];
        for (int i = 0; i < c.length; i++) {
            boolean dark = Theory.in(new Project.Chord(0, chords[i].type, 1), 3) && !Theory.in(new Project.Chord(0, chords[i].type, 1), 4);
            c[i] = new Project.Chord(chords[i].root, on ? dark ? Theory.MIN9 : Theory.MAJ9 : dark ? Theory.MINOR : Theory.MAJOR, chords[i].steps);
        }
        p.scenes[scene()].chords = c;
        int t = track(Project.CHORDS);
        p.tracks[t].clips[scene()] = Maker.make(new Random(3), p, t, scene(), p.style, new Maker.Feel(0.5f, 0.5f, 0.2f));
    }

    /** Snare hits that run into the next bar. */
    private void roll(boolean on) {
        hits(1, 88, BACK);
        if (!on) return;
        Project.Clip c = v.project().tracks[0].clips[0];
        int pad = Maker.pads(v.project().tracks[0])[1];
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) l.add(n);
        for (int i = 0; i < 6; i++) l.add(new Project.Note(13 * Project.TICKS + i * Project.TICKS / 2, Project.TICKS / 2, pad, 45 + i * 9));
        c.set(l);
    }

    /** The practice track plays a sliced break, or the kit it began with. */
    private void breaks(boolean on) {
        Project.Track t = v.project().tracks[0];
        boolean now = t.patch.equals("Break slices");
        if (on == now) return;
        Drums.load(t, Styles.kit(on ? "Break slices" : "909"));
        t.off = 0;
        if (on) { saved = t.clips[0].copy(); slices(false); } else if (saved != null) t.clips[0] = saved.copy();
        v.s.prepare(v.project());
    }

    private void slices(boolean mixed) {
        List<Project.Note> l = new ArrayList<>();
        for (int i = 0; i < 8; i++) l.add(new Project.Note(i * 2 * Project.TICKS, 2 * Project.TICKS, mixed && i % 4 != 0 ? r.nextInt(8) : i, 90));
        v.project().tracks[0].clips[0].set(l);
    }

    /** The tune as a grid has it or as a voice sings it, by one instrument or by two in turn. */
    private void sung(boolean free, boolean two) {
        Project p = v.project();
        Project.Clip c = saved.copy(), other = new Project.Clip(c.steps);
        other.speed = c.speed;
        List<Project.Note> one = new ArrayList<>(), rest = new ArrayList<>();
        int turn = Math.max(1, Math.min(2, c.steps / 32)) * Project.BAR;
        for (Project.Note n : c.notes) {
            if (free && n.roll == 1) {
                byte[] w = new byte[48];
                double long1 = Math.min(1, n.len / 96.0);
                for (int i = 0; i < w.length; i++) { double x = i / 47.0; w[i] = (byte) Math.round((-1.6 * Math.exp(-x * 14 * long1) + (x > 0.35 ? Math.sin(x * long1 * 38) * 0.35 * long1 : 0)) / Project.Note.FINE); }
                n.curve = w;
            }
            (two && answer >= 0 && n.at / turn % 2 == 1 ? rest : one).add(n);
        }
        c.set(one);
        other.set(rest);
        p.tracks[track(Project.MELODY)].clips[scene()] = c;
        if (answer >= 0 && answer < p.tracks.length) p.tracks[answer].clips[scene()] = other;
    }

    /** Lesson on melodies: notes from anywhere, or the tune an octave or two down. */
    private void tune(boolean a) {
        Project p = v.project();
        Project.Clip c = saved.copy();
        Random q = new Random(8);
        for (Project.Note n : c.notes) if (a) {
            if (page == 0) {
                n.key += 1 + q.nextInt(3);
                while (Theory.fits(n.key, p.key, p.scale)) n.key++;
            } else n.key = Math.max(30, n.key - 24);
        }
        p.tracks[track(Project.MELODY)].clips[scene()] = c;
    }

    private void press(int a) {
        Project p = v.project();
        act = a;
        if (lesson == 4) {
            Project.Chord[] was = p.scenes[scene()].chords, c = was;
            for (int i = 0; i < 8 && java.util.Arrays.equals(names(c), names(was)); i++) c = Maker.progression(r, p.style, p.key, p.scale, 0.4f);
            p.scenes[scene()].chords = c;
            for (Project.Track t : p.tracks) if (!t.drums() && t.clips[scene()] != null) Theory.refit(t.clips[scene()], was, c, p.key, p.scale);
            act = -1;
        } else if (lesson == 5) {
            int t = track(Project.MELODY);
            p.tracks[t].clips[scene()] = Maker.make(r, p, t, scene(), p.style, new Maker.Feel(0.6f, 0.5f, 0.4f));
            saved = p.tracks[t].clips[scene()].copy();
            act = -1;
        } else if (lesson == 10) {
            slices(true);
            act = -1;
        } else if (lesson == 12) {
            Project.Track k = p.tracks[track(Project.CHORDS)];
            String was = k.patch;
            while (k.patch.equals(was)) Patches.load(k, r.nextInt(Patches.NAMES.length));
            v.s.prepare(p);
            act = -1;
        } else if (lesson == 6) v.s.engine.launchScene(4 + a);
        else if (page == 1) {
            Arranger.song(r, p, a);
            v.s.engine.startBar = 0;
            if (v.s.engine.song && v.playing()) v.s.engine.start(); else v.setSong(true);
        } else { v.open(new ExportSheet()); act = -1; }
        v.s.touched();
        if (!v.playing()) v.setPlaying(true);
    }

    private static String[] names(Project.Chord[] c) {
        String[] s = new String[c.length];
        for (int i = 0; i < s.length; i++) s[i] = Theory.name(c[i]);
        return s;
    }

    private boolean solved() {
        Learn.Page q = now();
        boolean[] on = steps(q.row);
        int n = 0;
        for (boolean b : on) if (b) n++;
        for (int s : q.goal) if (!on[s]) return false;
        return n == q.goal.length;
    }

    private boolean[] steps(int row) {
        boolean[] on = new boolean[16];
        int pad = Maker.pads(v.project().tracks[0])[row];
        for (Project.Note n : v.project().tracks[0].clips[0].notes) if (n.key == pad && n.at / Project.TICKS < 16) on[n.at / Project.TICKS] = true;
        return on;
    }

    // ---- drawing ----

    private float tall(Learn.Page p, float width) {
        float h = 26 + v.u.wrap(p.text, width - 40, Ui.BODY).size() * 20 + 12;
        if (p.pair != null) h += 48;
        if (p.row >= 0) h += width > 500 ? 40 + 34 : 84 + 34;
        if (p.chords) h += 44;
        if (p.form) h += 44;
        if (p.acts != null) h += 48;
        if (p.role > -2) h += 52;
        return h;
    }

    /** The height of the tallest page, so the sheet stays still while turning pages. */
    @Override float height(float width) {
        float h = 0;
        for (Learn.Page p : Learn.PAGES[lesson]) h = Math.max(h, tall(p, width));
        return Math.max(h, 208) + 60;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        float foot = b - 52;
        if (over()) { finished(u, l, t, r, b); return; }
        Learn.Page p = now();
        u.text(p.head, l, t + 10, Ui.HEAD, u.k.on, Ui.LEFT, r - l);
        t = u.paragraph(p.text, l, t + 26, r - l, Ui.BODY, u.k.soft) + 12;
        if (p.pair != null) { u.segments(H_PAIR, l, t, r, p.pair, side); t += 48; }
        if (p.row >= 0) t = row(u, p, l, t, r);
        if (p.chords) { chords(u, l, t, r); t += 44; }
        if (p.form) { form(u, l, t, r); t += 44; }
        if (p.acts != null) {
            float words = 0, x = l;
            for (String s : p.acts) words += u.width(s, Ui.SMALL);
            for (int i = 0; i < p.acts.length; i++, x += 6) {
                float w = p.acts.length < 2 ? 160 : u.width(p.acts[i], Ui.SMALL) + (r - l - 6 * (p.acts.length - 1) - words) / p.acts.length;
                u.button(H_ACT, i, x, t, x + w, t + 36, p.acts[i], p.acts.length > 1 ? null : lesson == 9 ? "share" : "dice", i == act || p.acts.length < 2 ? Ui.TONAL : Ui.OUTLINED, true);
                x += w;
            }
            t += 48;
        }
        if (p.role > -2) v.slider(p.role < 0 ? -1 : track(p.role), p.param, l, t, r);
        if (page > 0) u.button(H_BACK, 0, l - 10, foot, l + 11 + u.width("Back", Ui.LABEL), foot + 40, "Back", null, Ui.PLAIN, true);
        else u.button(H_PLAY, 0, l - 10, foot, l + 11 + u.width(v.playing() ? "Stop" : "Play", Ui.LABEL), foot + 40, v.playing() ? "Stop" : "Play", null, Ui.PLAIN, true);
        int n = Learn.PAGES[lesson].length;
        for (int i = 0; i < n; i++) u.dot((l + r) / 2 + (i - (n - 1) / 2f) * 14, foot + 20, 3.5f, i == page ? u.k.primary : u.k.highest);
        u.button(H_NEXT, 0, r - 96, foot, r, foot + 40, page == n - 1 ? "Finish" : "Next", null, Ui.TONAL, true);
    }

    private float row(Ui u, Learn.Page p, float l, float t, float r) {
        boolean[] on = steps(p.row);
        boolean one = r - l > 460;
        double at = v.s.engine.clipTick(0, v.tick());
        int here = at < 0 ? -1 : (int) (at / Project.TICKS), across = one ? 16 : 8;
        float w = (r - l - 4 * (across - 1)) / across;
        for (int i = 0; i < 16; i++) {
            float x = l + i % across * (w + 4), y = t + i / across * 42;
            u.round(x, y, x + w, y + 38, 8, on[i] ? u.k.track(0) : i / 4 % 2 == 0 ? u.k.highest : u.k.high);
            if (i == here) u.outline(x, y, x + w, y + 38, 8, u.k.on, 2);
            u.text("" + (i + 1), x + w / 2, y + 19, Ui.TINY, on[i] ? u.k.onTrack(0) : u.k.faint, Ui.CENTRE);
            u.hit(H_STEP, i, 0, x - 2, y - 2, x + w + 2, y + 40);
        }
        t += one ? 44 : 86;
        if (solved()) {
            u.icon("check", l + 8, t + 10, 18, u.k.primary);
            List<String> s = u.wrap(p.solved, r - l - 26, Ui.NOTE);
            for (int i = 0; i < s.size(); i++) u.text(s.get(i), l + 24, t + 10 + i * 16, Ui.NOTE, u.k.on, Ui.LEFT);
        }
        return t + 32;
    }

    /** The chords of the scene; the one that sounds is marked. */
    private void chords(Ui u, float l, float t, float r) {
        Project.Chord[] c = v.project().scenes[scene()].chords;
        int n = c.length, now = -1;
        double tick = v.tick();
        if (tick >= 0 && n > 0) {
            int step = (int) (tick / Project.TICKS) % Math.max(1, Theory.total(c));
            for (int i = 0; i < n && now < 0; i++) { if (step < c[i].steps) now = i; step -= c[i].steps; }
        }
        float w = (r - l - 4 * (n - 1)) / Math.max(1, n);
        for (int i = 0; i < n; i++) {
            float x = l + i * (w + 4);
            u.round(x, t, x + w, t + 32, 8, i == now ? u.k.second : u.k.high);
            u.text(Theory.name(c[i]), x + w / 2, t + 16, Ui.SMALL, i == now ? u.k.onSecond : u.k.soft, Ui.CENTRE, w - 4);
        }
    }

    /** The parts of the song and where it is. */
    private void form(Ui u, float l, float t, float r) {
        Project p = v.project();
        int bars = Math.max(1, p.songBars()), n = p.marks.length;
        double bar = v.s.engine.song && v.tick() >= 0 ? v.tick() / Project.BAR : -1;
        if (n == 0) { u.round(l, t, r, t + 32, 8, u.k.high); return; }
        // Every part gets the room its name needs; what is left is shared by length.
        float rest = r - l, x = l;
        for (int i = 0; i < n; i++) rest -= u.width(p.marks[i].name, Ui.TINY) + 7;
        float tight = rest < 0 ? (r - l) / (r - l - rest) : 1;
        for (int i = 0; i < n; i++) {
            int from = p.marks[i].bar, to = i + 1 < n ? p.marks[i + 1].bar : bars;
            float w = (u.width(p.marks[i].name, Ui.TINY) + 7) * tight + Math.max(0, rest) * (to - from) / Math.max(1, bars - p.marks[0].bar), e = x + w - 2;
            boolean here = bar >= from && bar < to;
            u.round(x, t, e, t + 32, 6, here ? u.k.second : u.k.high);
            if (e - x > 24) u.text(p.marks[i].name, (x + e) / 2, t + 16, Ui.TINY, here ? u.k.onSecond : u.k.soft, Ui.CENTRE, e - x - 2);
            if (here) { float at = x + w * (float) ((bar - from) / (to - from)); u.round(at - 1, t - 3, at + 1, t + 35, 1, u.k.primary); }
            x += w;
        }
    }

    private void finished(Ui u, float l, float t, float r, float b) {
        int done = 0, n = Learn.NAMES.length;
        for (int i = 0; i < n; i++) if (Learn.done(v, i)) done++;
        u.round(l, t, l + 40, t + 40, 20, u.k.second);
        u.icon("check", l + 20, t + 20, 22, u.k.onSecond);
        u.text("Lesson finished", l + 54, t + 11, Ui.HEAD, u.k.on, Ui.LEFT);
        u.text(done == n ? "You have done them all" : done + " of " + n + " done", l + 54, t + 31, Ui.NOTE, u.k.faint, Ui.LEFT);
        float y = t + 56;
        if (r - l < 460) {
            if (lesson < n - 1) { u.button(H_MORE, 0, l, y, r, y + 40, "Next: " + Learn.NAMES[lesson + 1].toLowerCase(java.util.Locale.US), null, Ui.FILLED, true); y += 48; }
            if (hasHome()) { u.button(H_HOME, 0, l, y, r, y + 40, "Back to my song", null, Ui.TONAL, true); y += 48; }
            u.button(H_KEEP, 0, l, y, r, y + 40, "Keep working on this one", null, Ui.OUTLINED, true);
            y += 50;
        } else {
            float w = (r - l - 16) / 3, x = l;
            if (lesson < n - 1) { u.button(H_MORE, 0, x, y, x + w, y + 40, "Next lesson", null, Ui.FILLED, true); x += w + 8; }
            if (hasHome()) { u.button(H_HOME, 0, x, y, x + w, y + 40, "Back to my song", null, Ui.TONAL, true); x += w + 8; }
            u.button(H_KEEP, 0, x, y, x + w, y + 40, "Keep this one", null, Ui.OUTLINED, true);
            y += 50;
        }
        u.paragraph("Going back removes the practice song. Keeping it leaves both in your list.", l, y, r - l, Ui.NOTE, u.k.faint);
    }

    // ---- touch ----

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id != H_NEXT && id != H_BACK || !over()) tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case H_PAIR:
                v.s.snapshot();
                compare(a);
                if (!v.playing()) v.setPlaying(true);
                break;
            case H_STEP: {
                v.s.snapshot();
                Project.Clip c = v.project().tracks[0].clips[0];
                int pad = Maker.pads(v.project().tracks[0])[now().row];
                Project.Note was = null;
                for (Project.Note n : c.notes) if (n.key == pad && n.at / Project.TICKS == a) was = n;
                if (was != null) c.remove(was); else c.add(new Project.Note(a * Project.TICKS, Project.TICKS, pad, 85));
                v.s.touched();
                break;
            }
            case H_ACT: v.s.snapshot(); press(a); break;
            case H_PLAY: v.setPlaying(!v.playing()); break;
            case H_BACK: leave(); page--; enter(); break;
            case H_NEXT: leave(); page++; enter(); break;
            case H_MORE: start(lesson + 1); break;
            case H_KEEP: left = true; v.closeSheet(); break;
            case H_HOME: left = true; v.closeSheet(); goHome(v, home, own); break;
            default:
        }
        v.invalidate();
    }

    private static void goHome(StudioView v, String home, String own) {
        v.setPlaying(false);
        if (!own.equals(v.s.file)) return;
        SongsSheet.open(v, home);
        if (home.equals(v.s.file)) SongsSheet.remove(v, own);
    }

    @Override void hidden() {
        if (left || !hasHome() || own == null || !own.equals(v.s.file)) return;
        final String was = home, mine = own;
        v.say("This is a practice song", "Go back", new Runnable() { @Override public void run() { goHome(v, was, mine); } });
    }
}
