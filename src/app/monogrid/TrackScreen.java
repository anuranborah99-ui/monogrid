package app.monogrid;

/**
 * One track at work: its notes, its sound and something to play it with, all on one page. The three parts are the pages for notes,
 * sound and playing in small. The arrow on a part gives it the whole page.
 */
final class TrackScreen extends Screen {
    static final int SCENE = 1, ZOOM = 2, KEEP = 3, HEAR = 4, NAME = 5, STEP = 6, PAD = 7, MODE = 8, DICE = 9;

    /** Places of the three parts, so that a part can grow out of its place. */
    final float[][] place = new float[StudioView.PAGES][4];

    /** The large steps of a drum track. */
    final StepsPart steps = new StepsPart();

    private NotesScreen notes() { return (NotesScreen) v.pages[StudioView.NOTES]; }

    private PlayScreen play() { return (PlayScreen) v.pages[StudioView.PLAY]; }

    private SoundScreen sound() { return (SoundScreen) v.pages[StudioView.SOUND]; }

    @Override void shown() { notes().shown(); play().shown(); }

    @Override void hidden() { notes().hidden(); play().hidden(); }

    @Override String help() { return "track"; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        boolean wide = r - l >= 560 && r - l > (b - t) * 0.95f || r - l >= 420 && b - t < 300, low = !wide && b - t < 440;
        steps.v = v;
        if (v.track().drums() && v.clip() != null && drums(u, l, t, r, b, wide, low)) return;
        if (!wide && v.low()) { // no room for keys: they have a page of their own
            head(u, l, t, r);
            notes(u, l, t + 40, r, b - 90);
            ideas(u, l, b - 90, r);
            sound(u, l, b - 48, r, true);
            u.spot("keys", r - 90, b - 48, r - 52, b - 4);
            return;
        }
        if (wide) {
            float mid = Math.round(l + (r - l) * 0.52f);
            head(u, l, t, mid);
            notes(u, l, t + 40, mid, b);
            float y = t;
            if (b - t >= 280) { ideas(u, mid, t, r); y += 40; }
            y = sound(u, mid + 4, y, r, b - y < 300);
            keys(u, mid + 4, y, r, b);
            return;
        }
        float fixed = 80 + (low ? 48 : 112) + 44, room = b - t - fixed - 8;
        float n = Math.round(room * (v.track().drums() ? 0.60f : 0.52f));
        head(u, l, t, r);
        notes(u, l, t + 40, r, t + 40 + n);
        ideas(u, l, t + 40 + n, r);
        float y = sound(u, l, t + 82 + n, r, low);
        keys(u, l, y, r, b);
    }

    /** A drum track: large steps for the chosen drum next to the pads that choose it. False when there is no room for them. */
    private boolean drums(Ui u, float l, float t, float r, float b, boolean wide, boolean low) {
        if (wide) {
            float mid = Math.round(l + (r - l) * 0.55f), y = t, h = b - t - 40, w = mid - l, all = steps.tall(w, 56, false);
            if (steps.tall(w, 34, false) > h) return false;
            head(u, l, t, mid);
            boolean both = h - all >= 170; // room for all drums at once below
            steps(u, l, t + 40, mid, both ? t + 40 + all : b, false);
            if (both) notes(u, l, t + 44 + all, mid, b, false);
            if (b - t >= 280) { ideas(u, mid, t, r); y += 40; }
            y = sound(u, mid + 4, y, r, b - y < 300);
            keys(u, mid + 4, y, r, b);
            return true;
        }
        float w = r - l, rest = b - t - 40 - 42 - (low ? 48 : 112), least = steps.tall(w, 44, false);
        head(u, l, t, r);
        if (rest - least >= 150) {
            float grid = rest - steps.tall(w, 64, false) - 230 >= 150 ? rest - steps.tall(w, 64, false) - 230 : 0; // tablets show all drums too
            float n = grid > 0 ? steps.tall(w, 64, false) : Math.max(least, Math.min(steps.tall(w, 64, false), rest * 0.5f)), y = t + 40;
            steps(u, l, y, r, y + n, false);
            y += n;
            if (grid > 0) { notes(u, l, y + 4, r, y + grid, false); y += grid; }
            keys(u, l, y, r, y + rest - n - grid + 4);
            y = b - 42 - (low ? 48 : 112);
            ideas(u, l, y, r);
            sound(u, l, y + 42, r, low);
            return true;
        }
        // Too low for pads: a line of small ones chooses the drum.
        rest = b - t - 40 - 42 - 48;
        if (steps.tall(w, 30, true) > rest) return false;
        steps(u, l, t + 40, r, t + 40 + rest, true);
        ideas(u, l, b - 90, r);
        sound(u, l, b - 48, r, true);
        u.spot("keys", l + 8, t + 40, r - 8, t + 86);
        return true;
    }

    private void steps(Ui u, float l, float t, float r, float b, boolean strip) {
        set(StudioView.NOTES, l, t, r, b);
        u.owner(steps);
        steps.draw(u, l, t, r, b, strip);
        u.owner(this);
    }

    private void ideas(Ui u, float l, float t, float r) {
        SongScreen s = (SongScreen) v.pages[StudioView.SONG];
        u.spot("ideas", l + 4, t, r - 4, t + 40);
        u.owner(s);
        s.ideas(u, l, t, r);
        u.owner(this);
    }

    private void set(int page, float l, float t, float r, float b) { float[] q = place[page]; q[0] = l; q[1] = t; q[2] = r; q[3] = b; }

    private void zoom(Ui u, int page, float r, float cy) { u.iconButton(ZOOM, page, r - 26, cy, "expand", false, true); }

    /** Scene, what is waiting to be kept, and the way into the full note editor. */
    private void head(Ui u, float l, float t, float r) {
        Project p = v.project();
        String s = NotesScreen.scene(p, v.scene);
        float cy = t + 20, x = l + 12, end = r - 50;
        Engine e = v.s.engine;
        boolean kept = !v.recorder.on && v.recorder.hasLast(v.track), other = v.clip() != null && v.playing() && !e.song && e.sceneOf(v.track) != v.scene;
        if (kept) { end -= u.chipWidth("Keep that", "loop"); u.chip(KEEP, 0, end, t + 4, "Keep that", "loop", true); end -= 8; }
        else if (other) {
            boolean soon = e.queuedOf(v.track) == v.scene;
            String w = soon ? "Starts soon" : "Hear this";
            end -= u.chipWidth(w, "play");
            u.chip(HEAR, 0, end, t + 4, w, "play", soon);
            end -= 8;
        }
        float w = Math.min(end - x - 24, u.width(s, Ui.SUBHEAD));
        if (u.hot(SCENE, 0, 0)) u.round(x - 4, t + 3, x + w + 28, t + 37, 10, u.k.high);
        u.text(s, x + 4, cy, Ui.SUBHEAD, u.k.on, Ui.LEFT, w);
        u.icon("down", x + w + 15, cy, 14, u.k.soft);
        u.hit(SCENE, 0, 0, l, t, x + w + 30, t + 40);
        Project.Clip c = v.clip();
        x += w + 34;
        String more = c == null ? "No clip here yet" : c.steps % 16 == 0 ? c.steps == 16 ? "1 bar" : c.steps / 16 + " bars" : c.steps + " steps";
        if (end - x > 34) u.text(more, x, cy, Ui.NOTE, u.k.faint, Ui.LEFT, end - x);
        u.spot("scene", l + 6, t + 2, x - 4, t + 38);
        if (c != null) { zoom(u, StudioView.NOTES, r, cy); u.spot("zoom", r - 46, t + 1, r - 6, t + 39); }
    }

    private void notes(Ui u, float l, float t, float r, float b) { notes(u, l, t, r, b, true); }

    private void notes(Ui u, float l, float t, float r, float b, boolean only) {
        if (only) {
            set(StudioView.NOTES, l, t, r, b);
            u.spot("notes", l + 4, t, r - 4, b);
        }
        NotesScreen n = notes();
        u.owner(n);
        n.little = true;
        n.draw(u, l, t, r, b);
        n.little = false;
        u.owner(this);
    }

    /** The sound and its four most useful knobs. Drums: the pad touched last. Returns the y below. */
    private float sound(Ui u, float l, float t, float r, boolean low) {
        Project.Track k = v.track();
        Look q = u.k;
        float a = l + 12, z = r - 12, b = t + (low ? 44 : 108), cy = t + 22;
        set(StudioView.SOUND, a, t, z, b);
        u.spot("sound", a, t, z, b);
        u.round(a, t, z, b, 14, q.tint(q.surface, v.track, 0.2f));
        zoom(u, StudioView.SOUND, r - 2, cy);
        float end = z - 42;
        if (low && v.low()) { u.iconButton(ZOOM, StudioView.PLAY, end - 18, cy, "piano", false, true); end -= 38; }
        int pad = Project.range(notes().row, 0, Params.PADS - 1);
        if (k.drums()) { // which drum the knobs turn
            int s = Drums.on(k, pad);
            String n = Drums.label(s);
            float w = Math.min(120, u.width(n, Ui.SMALL) + 40);
            end -= w;
            u.round(end, cy - 16, end + w, cy + 16, 8, u.hot(PAD, 0, 0) ? q.highest : q.high);
            u.icon(Drums.picture(s), end + 16, cy, 17, q.track(v.track));
            u.text(n, end + 30, cy, Ui.SMALL, q.on, Ui.LEFT, w - 36);
            u.hit(PAD, pad, 0, end, t, end + w, t + 44);
            end -= 6;
        }
        if (!k.drums()) { u.iconButton(DICE, 0, end - 18, cy, "dice", false, true); end -= 38; }
        String name = k.patch.isEmpty() ? "Choose a sound" : k.patch;
        u.icon("left", a + 18, cy, 18, q.soft);
        u.icon("right", end - 14, cy, 18, q.soft);
        u.hit(STEP, -1, 0, a, t, a + 34, t + 44);
        u.hit(STEP, 1, 0, end - 30, t, end, t + 44);
        if (u.hot(NAME, 0, 0)) u.round(a + 34, cy - 17, end - 30, cy + 17, 10, q.high);
        u.text(name, (a + end) / 2 + 2, cy, Ui.LABEL, q.on, Ui.CENTRE, end - a - 72);
        u.hit(NAME, 0, 0, a + 34, t, end - 30, t + 44);
        if (low) return b + 4;
        float w = (z - a - 8) / 4;
        int[] drum = {Params.P_LEVEL, Params.P_TUNE, Params.P_DECAY, Params.P_FILTER};
        for (int i = 0; i < 4; i++) v.knob(v.track, k.drums() ? Params.pad(pad, drum[i]) : Params.MACRO + i, a + 4 + w * (i + 0.5f), t + 64, 17);
        return b + 4;
    }

    private void keys(Ui u, float l, float t, float r, float b) {
        PlayScreen p = play();
        set(StudioView.PLAY, l, t, r, b);
        u.spot("keys", l + 4, t, r - 4, b);
        u.owner(p);
        p.little = true;
        p.draw(u, l, t, r - 38, b);
        p.little = false;
        u.owner(this);
        zoom(u, StudioView.PLAY, r, t + 21);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case SCENE: pickScene(v); break;
            case ZOOM: v.go(a); break;
            case KEEP: play().keepThat(); break;
            case HEAR: v.s.engine.launch(v.track, v.scene); break;
            case NAME: v.open(new SoundSheet()); break;
            case STEP: sound().step(a); break;
            case DICE: sound().dice(); break;
            case PAD: v.open(new NotesPadSheet(a)); break;
            default:
        }
        v.invalidate();
    }

    /** Asks for a scene. What is on the screen is also what is heard. */
    static void pickScene(final StudioView v) {
        final Project p = v.project();
        int n = Math.min(Project.SCENES, Math.max(v.scene + 1, p.sceneCount() + 1));
        String[] names = new String[n], more = new String[n];
        for (int i = 0; i < n; i++) {
            names[i] = i >= p.sceneCount() ? "New scene" : NotesScreen.scene(p, i);
            Project.Clip c = v.track().clips[i];
            more[i] = c == null ? "No clip for " + v.track().name : NotesScreen.length(c.steps) + ", " + c.notes.length + " notes";
        }
        v.choose("Scene", names, more, null, v.scene, new StudioView.Pick() {
            @Override public void picked(int i) {
                v.select(v.track, i);
                if (Session.filled(p, i) == 0) return;
                if (v.s.engine.song) v.setSong(false); else v.s.engine.launchScene(i);
            }
        });
    }
}
