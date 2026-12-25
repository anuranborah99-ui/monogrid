package app.monogrid;

/** Everything that Monogrid can do for the player, in one place on every page: the next step on top, then ideas for the part, its sound, the scene and the song. */
final class IdeasSheet extends Screen {
    static final int NEXT = 1, PART = 2, SOUND = 3, SCENE = 4, SONG = 5;
    private static final int[] FULL = {SongScreen.IDEA, SongScreen.VARY, SongScreen.SIMPLER, SongScreen.BUSIER, SongScreen.FILL, SongScreen.MANGLE},
            NONE = {SongScreen.MAKE, SongScreen.MAKE_ALL, SongScreen.EMPTY};
    /** What the card on top can offer. The first ones add a track of that role. */
    static final int STYLE = 10, PART_HERE = 11, SCENES = 12, ARRANGE = 13, EXPORT = 14;

    private SongScreen song() { return (SongScreen) v.pages[StudioView.SONG]; }

    @Override String title() { return "Ideas"; }

    @Override String help() { return "ideas"; }

    /** The step that brings this song furthest: parts first, then scenes, then the whole song. */
    static int next(StudioView v) {
        Project p = v.project();
        if (p.tracks.length == 0) return STYLE;
        int filled = 0;
        for (int s = 0; s < Project.SCENES; s++) if (Session.filled(p, s) > 0) filled++;
        if (v.clip() == null && (filled == 0 || v.scene < p.sceneCount() && Session.filled(p, v.scene) == 0)) return PART_HERE;
        if (p.tracks.length < Project.MAX_TRACKS) for (int role : new int[]{Project.DRUMS, Project.BASS, Project.CHORDS, Project.MELODY}) {
            boolean has = false;
            for (Project.Track t : p.tracks) has |= t.role == role;
            if (!has) return role;
        }
        return filled < 3 ? SCENES : p.songBars() == 0 ? ARRANGE : EXPORT;
    }

    private static String head(int n) {
        switch (n) {
            case Project.DRUMS: return "Add drums";
            case Project.BASS: return "Add a bass";
            case Project.CHORDS: return "Add chords";
            case Project.MELODY: return "Add a melody";
            case STYLE: return "Start with a style";
            case PART_HERE: return "Make a part here";
            case SCENES: return "Make the next scene";
            case ARRANGE: return "Turn it into a song";
            default: return "Save and share it";
        }
    }

    private static String about(int n) {
        switch (n) {
            case Project.DRUMS: return "A beat for the parts you have";
            case Project.BASS: return "Low notes that follow the chords";
            case Project.CHORDS: return "The harmony under everything";
            case Project.MELODY: return "A tune that fits the chords";
            case STYLE: return "A finished groove to change as you like";
            case PART_HERE: return "It fits the chords and the style";
            case SCENES: return "A build, a drop or a break from this one";
            case ARRANGE: return "Your scenes, laid out from start to end";
            default: return "Your song as a sound file";
        }
    }

    private static String icon(int n) { return n < 6 ? SongScreen.ROLE_ICONS[n] : n == EXPORT ? "share" : n == SCENES ? "plus" : "magic"; }

    private float laid(Ui u, float l, float t, float r, boolean draw) {
        Project p = v.project();
        int n = next(v);
        if (draw) {
            u.round(l, t, r, t + 64, 16, u.hot(NEXT, n, 0) ? Look.mix(u.k.primaryBox, u.k.on, 0.08f) : u.k.primaryBox);
            u.icon(icon(n), l + 26, t + 32, 22, u.k.onPrimaryBox);
            u.text(head(n), l + 52, t + 23, Ui.SUBHEAD, u.k.onPrimaryBox, Ui.LEFT, r - l - 84);
            u.text(about(n), l + 52, t + 42, Ui.NOTE, u.k.onPrimaryBox, Ui.LEFT, r - l - 84);
            u.icon("right", r - 20, t + 32, 18, u.k.onPrimaryBox);
            u.hit(NEXT, n, 0, l, t, r, t + 64);
        }
        t += 78;
        if (p.tracks.length == 0) return t;
        Project.Track k = v.track();
        String where = v.scene >= p.sceneCount() ? "new scene" : NotesScreen.scene(p, v.scene);
        boolean has = v.clip() != null;
        int[] acts = has ? FULL : NONE;
        String[] names = new String[acts.length + 1];
        for (int i = 0; i < acts.length; i++) names[i] = SongScreen.label(acts[i]);
        names[acts.length] = k.drums() ? "Tap a beat" : "Hum it";
        t = group(u, "This part: " + k.name + " in " + where, PART, names, l, t, r, draw);
        t = group(u, "Its sound: " + (k.patch.isEmpty() ? "none yet" : k.patch), SOUND, new String[]{"Next sound", "Surprise me", "Choose"}, l, t, r, draw);
        t = group(u, "This scene", SCENE, new String[]{"Next scene", "Chords", "Add a track"}, l, t, r, draw);
        return group(u, "The song", SONG, new String[]{"Arrange for me", "New song", "Export"}, l, t, r, draw);
    }

    private float group(Ui u, String title, int id, String[] names, float l, float t, float r, boolean draw) {
        if (draw) u.text(title, l, t + 8, Ui.SMALL, u.k.faint, Ui.LEFT, r - l);
        t += 22;
        float x = l;
        for (int i = 0; i < names.length; i++) {
            float w = u.chipWidth(names[i], null);
            if (x > l && x + w > r) { x = l; t += 40; }
            if (draw) u.chip(id, i, x, t, names[i], null, false);
            x += w + 8;
        }
        return t + 46;
    }

    @Override float height(float width) { return laid(v.u, 20, 0, width - 20, false) + 4; }

    @Override void draw(Ui u, float l, float t, float r, float b) { laid(u, l + 20, t, r - 20, true); }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == NEXT) {
            v.closeSheet();
            if (a < 6) song().addRole(a);
            else if (a == STYLE) v.open(new NewSongSheet());
            else if (a == PART_HERE) song().act(SongScreen.MAKE);
            else if (a == SCENES) song().next();
            else if (a == ARRANGE) song().arrange();
            else v.open(new ExportSheet());
        } else if (id == PART) {
            int[] acts = v.clip() != null ? FULL : NONE;
            if (a < acts.length) { // the sheet stays, so one idea can follow another
                if (acts[a] == SongScreen.EMPTY) v.closeSheet();
                song().act(acts[a]);
                if (acts[a] != SongScreen.EMPTY) v.sayUndo(SongScreen.done(acts[a]));
            } else { v.closeSheet(); v.open(v.track().drums() ? new NotesBeatSheet() : new HumSheet()); }
        } else if (id == SOUND) {
            SoundScreen s = (SoundScreen) v.pages[StudioView.SOUND];
            if (a == 0) s.step(1); else if (a == 1) s.dice(); else { v.closeSheet(); v.open(new SoundSheet()); }
        } else if (id == SCENE) {
            v.closeSheet();
            if (a == 0) song().next(); else if (a == 1) v.open(new ChordSheet(v.scene)); else song().addTrack();
        } else if (id == SONG) {
            v.closeSheet();
            if (a == 0) song().arrange(); else if (a == 1) v.open(new NewSongSheet()); else v.open(new ExportSheet());
        }
        v.invalidate();
    }
}
