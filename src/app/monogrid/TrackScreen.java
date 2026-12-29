package app.monogrid;

/**
 * One track at work, starting with the notes of its clip. Pads or keys and the sound are the views next to it; where there is room
 * for a desk, all three are here in small.
 */
final class TrackScreen extends Screen {
    static final int SCENE = 1, ZOOM = 2, KEEP = 3, HEAR = 4, NAME = 5, STEP = 6, PAD = 7, IDEAS = 8, DICE = 9, IDEA = 10;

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

    /** Is there room for the whole desk: the clip on top, something to play and the sound below it? Tablets and large folds. */
    static boolean desk(float w, float h) { return w >= 560 && h >= 430; }

    /**
     * Phones show the clip and what belongs to it; playing and sound are views of their own. On its side a phone has the steps left
     * and the pads right. Tablets have a desk with all three.
     */
    @Override void draw(Ui u, float l, float t, float r, float b) {
        boolean drums = v.track().drums(), has = v.clip() != null;
        steps.v = v;
        head(u, l, t, r);
        t += 40;
        if (has && v.ideas() && b - t > 230) { ideas(u, l, t - 2, r); t += 40; }
        if (desk(r - l, b - t + 40)) { desk(u, l, t, r, b, drums, has); return; }
        boolean wide = r - l >= 420 && r - l > (b - t) * 1.2f;
        if (!drums || !has) {
            boolean slim = b - t >= 210;
            notes(u, l, t, r, slim ? b - 50 : b, true);
            if (slim) sound(u, l, b - 48, r, 0);
            return;
        }
        float w = r - l, h = b - t;
        if (wide) {
            float mid = Math.round(l + w * 0.58f);
            if (steps.tall(mid - l, 34, false) <= h) {
                steps(u, l, t, mid, b, false);
                pads(u, mid - 4, t - 4, r, b);
                return;
            }
        } else if (h - steps.tall(w, 44, false) >= 150) {
            float n = Math.max(steps.tall(w, 44, false), Math.min(steps.tall(w, 72, false), h * 0.56f));
            steps(u, l, t, r, t + n, false);
            pads(u, l, t + n, r, b);
            return;
        }
        if (steps.tall(w, 30, true) <= h) { // too low for pads: a line of small ones chooses the drum
            steps(u, l, t, r, b, true);
            u.spot("keys", l + 8, t, r - 8, t + 46);
        } else notes(u, l, t, r, b, true);
    }

    private void desk(Ui u, float l, float t, float r, float b, boolean drums, boolean has) {
        float low = Math.round(Math.max(200, Math.min(330, (b - t) * 0.44f))), y = b - low, mid = r - Math.round(Math.max(256, Math.min(380, (r - l) * 0.36f)));
        if (drums && has && (r - l - 112) / 16 < 38) { // too narrow for every step of every drum: one drum in large steps, all of them below if they fit
            float n = Math.min(y - t, steps.tall(r - l, 64, false));
            boolean all = y - t - n >= 170;
            steps(u, l, t, r, all ? t + n : y, false);
            if (all) notes(u, l, t + n + 4, r, y, false);
        } else notes(u, l, t, r, y, true);
        keys(u, l, y + 2, mid, b);
        sound(u, mid + 2, y + 6, r, low - 14 >= 178 ? 2 : 1);
    }

    /** Pads that choose the drum for the steps, and play it. */
    private void pads(Ui u, float l, float t, float r, float b) {
        PlayScreen p = play();
        set(StudioView.PLAY, l, t, r, b);
        u.spot("keys", l + 4, t, r - 4, b);
        u.owner(p);
        p.little = p.bare = true;
        p.draw(u, l, t, r, b);
        p.little = p.bare = false;
        u.owner(this);
    }

    private void steps(Ui u, float l, float t, float r, float b, boolean strip) {
        set(StudioView.NOTES, l, t, r, b);
        u.owner(steps);
        steps.draw(u, l, t, r, b, strip);
        u.owner(this);
    }

    private void ideas(Ui u, float l, float t, float r) {
        SongScreen s = (SongScreen) v.pages[StudioView.SONG];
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
        float cy = t + 20, x = l + 12, end = r - 8;
        Engine e = v.s.engine;
        Project.Clip c = v.clip();
        if (c != null) {
            u.iconButton(ZOOM, StudioView.NOTES, r - 26, cy, "expand", false, true);
            u.spot("zoom", r - 46, t + 1, r - 6, t + 39);
            end -= 40;
        }
        boolean kept = !v.recorder.on && v.recorder.hasLast(v.track), other = v.clip() != null && v.playing() && !e.song && e.sceneOf(v.track) != v.scene;
        if (kept) { end -= u.chipWidth("Keep that", "loop"); u.chip(KEEP, 0, end, t + 4, "Keep that", "loop", true); end -= 8; }
        else if (other) {
            boolean soon = e.queuedOf(v.track) == v.scene;
            String w = soon ? "Starts soon" : "Hear this";
            end -= u.chipWidth(w, "play");
            u.chip(HEAR, 0, end, t + 4, w, "play", soon);
            end -= 8;
        }
        if (c != null) { // one tap for a new idea; the arrow shows the others
            boolean open = v.ideas(), words = end - x > 262;
            u.iconButton(IDEAS, 0, end - 18, cy, open ? "up" : "down", open, true);
            float iw = words ? u.chipWidth("New idea", "dice") : 38, from = end - 42 - iw;
            if (words) u.chip(IDEA, 0, from, t + 4, "New idea", "dice", false); else u.iconButton(IDEA, 0, from + 20, cy, "dice", false, true);
            u.spot("ideas", from - 2, t + 2, end + 2, t + 38);
            end = from - 8;
        }
        float w = Math.min(end - x - 24, u.width(s, Ui.SUBHEAD));
        if (u.hot(SCENE, 0, 0)) u.round(x - 4, t + 3, x + w + 28, t + 37, 10, u.k.high);
        u.text(s, x + 4, cy, Ui.SUBHEAD, u.k.on, Ui.LEFT, w);
        u.icon("down", x + w + 15, cy, 14, u.k.soft);
        u.hit(SCENE, 0, 0, l, t, x + w + 30, t + 40);
        x += w + 34;
        String more = c == null ? "No clip here yet" : c.steps % 16 == 0 ? c.steps == 16 ? "1 bar" : c.steps / 16 + " bars" : c.steps + " steps";
        if (end - x > 40) u.text(more, x, cy, Ui.NOTE, u.k.faint, Ui.LEFT, end - x);
        u.spot("scene", l + 6, t + 2, x - 4, t + 38);
    }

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

    /** The sound, with none, one or two rows of its most useful knobs. Drums: the pad touched last. */
    private void sound(Ui u, float l, float t, float r, int rows) {
        Project.Track k = v.track();
        Look q = u.k;
        float a = l + 12, z = r - 12, b = t + 44 + rows * 66, cy = t + 22;
        set(StudioView.SOUND, a, t, z, b);
        u.spot("sound", a, t, z, b);
        u.round(a, t, z, b, 14, q.tint(q.surface, v.track, 0.2f));
        zoom(u, StudioView.SOUND, r - 2, cy);
        float end = z - 42;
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
        float w = (z - a - 8) / 4;
        int[] drum = {Params.P_LEVEL, Params.P_TUNE, Params.P_DECAY, Params.P_FILTER, Params.P_PAN, Params.P_DRIVE, Params.P_SEND};
        int[] synth = {Params.FILTER + Params.F_CUTOFF, Params.FILTER + Params.F_RESONANCE, Params.ENV + Params.E_ATTACK, Params.ENV + Params.E_RELEASE};
        for (int i = 0; i < rows * 4; i++) {
            if (k.drums() && i >= drum.length) break;
            v.knob(v.track, k.drums() ? Params.pad(pad, drum[i]) : i < 4 ? Params.MACRO + i : synth[i - 4], a + 4 + w * (i % 4 + 0.5f), t + 64 + i / 4 * 66, 17);
        }
    }

    private void keys(Ui u, float l, float t, float r, float b) {
        PlayScreen p = play();
        set(StudioView.PLAY, l, t, r, b);
        u.spot("keys", l + 4, t, r - 4, b);
        u.owner(p);
        p.little = true;
        p.draw(u, l, t, r, b);
        p.little = false;
        u.owner(this);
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
            case IDEAS: v.flipIdeas(); break;
            case IDEA: ((SongScreen) v.pages[StudioView.SONG]).act(SongScreen.IDEA); break;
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
