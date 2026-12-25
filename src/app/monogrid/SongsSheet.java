package app.monogrid;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The songs on this phone: open, copy, delete, or begin another. */
final class SongsSheet extends Screen {
    private static final int H_NEW = 1, H_RENAME = 2, H_OPEN = 3, H_MORE = 4, H_COPY = 5, H_FILE = 6;
    private List<Session.Entry> songs = new ArrayList<>();

    @Override String title() { return "Songs"; }

    @Override String help() { return "songs"; }

    @Override void shown() { refresh(); }

    /** Reads the list now, and again when files still being written are done. */
    private void refresh() {
        read();
        v.s.work.execute(new Runnable() {
            @Override public void run() { v.s.main.post(new Runnable() { @Override public void run() { read(); } }); }
        });
    }

    private void read() {
        List<Session.Entry> l = new ArrayList<>();
        for (Session.Entry e : v.s.songs()) if (!e.file.equals(v.s.file)) l.add(e);
        songs = l;
        v.invalidate();
    }

    @Override float height(float width) { return 172 + Math.max(songs.size() * 58, 44); }

    static String style(int s) { return Styles.NAMES[Project.range(s, 0, Styles.NAMES.length - 1)]; }

    static int colour(StudioView v, int s) {
        int c = Styles.COLOURS[Project.range(s, 0, Styles.COLOURS.length - 1)];
        return Look.mix(c, v.look.dark ? 0xFFFFFFFF : 0xFF000000, v.look.dark ? 0.25f : 0.05f);
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Project p = v.project();
        u.round(l + 16, t, r - 16, t + 64, 16, u.k.container);
        u.dot(l + 36, t + 32, 6, colour(v, p.style));
        u.text(p.title, l + 56, t + 23, Ui.HEAD, u.k.on, Ui.LEFT, r - l - 184);
        u.text(style(p.style) + ", " + p.bpm + " bpm", l + 56, t + 44, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 184);
        u.iconButton(H_COPY, 0, r - 84, t + 32, "copy", false, true);
        u.iconButton(H_RENAME, 0, r - 42, t + 32, "edit", false, true);
        u.button(H_NEW, 0, l + 16, t + 76, (l + r) / 2 - 4, t + 116, "New song", "plus", Ui.FILLED, true);
        u.button(H_FILE, 0, (l + r) / 2 + 4, t + 76, r - 16, t + 116, "Open a file", "folder", Ui.TONAL, true);
        float y = t + 130;
        u.text("Other songs", l + 20, y + 10, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        y += 26;
        if (songs.isEmpty()) u.text("Songs you start will be listed here.", l + 20, y + 14, Ui.BODY, u.k.faint, Ui.LEFT);
        long now = System.currentTimeMillis();
        for (int i = 0; i < songs.size(); i++, y += 58) {
            Session.Entry e = songs.get(i);
            if (u.hot(H_OPEN, i, 0)) u.round(l + 8, y + 1, r - 8, y + 57, 16, u.k.high);
            u.dot(l + 36, y + 29, 6, colour(v, e.style));
            u.text(e.title, l + 56, y + 20, Ui.BODY, u.k.on, Ui.LEFT, r - l - 120);
            u.text(style(e.style) + ", " + e.bpm + " bpm, " + ago(now, e.changed), l + 56, y + 39, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 120);
            u.hit(H_OPEN, i, 0, l, y, r - 64, y + 58);
            u.iconButton(H_MORE, i, r - 42, y + 29, "more", false, true);
        }
    }

    /** "5 minutes ago", "yesterday", "12 March". */
    static String ago(long now, long then) {
        long min = (now - then) / 60000;
        if (min < 1) return "just now";
        if (min < 60) return min + (min == 1 ? " minute ago" : " minutes ago");
        java.util.Calendar a = java.util.Calendar.getInstance(), b = java.util.Calendar.getInstance();
        a.setTimeInMillis(now);
        b.setTimeInMillis(then);
        int days = 0;
        while (days < 8 && (a.get(java.util.Calendar.YEAR) != b.get(java.util.Calendar.YEAR) || a.get(java.util.Calendar.DAY_OF_YEAR) != b.get(java.util.Calendar.DAY_OF_YEAR))) {
            a.add(java.util.Calendar.DAY_OF_YEAR, -1);
            days++;
        }
        if (days == 0) return min / 60 + (min / 60 == 1 ? " hour ago" : " hours ago");
        if (days == 1) return "yesterday";
        if (days < 8) return days + " days ago";
        return new SimpleDateFormat(now - then < 300L * 86400000 ? "d MMMM" : "d MMM yyyy", Locale.US).format(new Date(then));
    }

    /** Opens a song file and selects its fullest scene. */
    static void open(StudioView v, String file) {
        v.recorder.on = false;
        v.s.open(file);
        settle(v);
    }

    /** Points the screen at the fullest scene, which is the one the engine has ready. */
    private static void settle(StudioView v) {
        int scene = 0;
        for (int i = 0; i < Project.SCENES; i++) if (Session.filled(v.project(), i) > Session.filled(v.project(), scene)) scene = i;
        v.s.engine.song = false;
        v.select(0, scene);
    }

    /**
     * Brings in a freshly made song. When own names the file that is open, its content is exchanged instead of adding another file.
     * The song starts from its first beat when play is set. Returns the file it is in.
     */
    static String bring(StudioView v, Project p, String own, boolean play) {
        v.recorder.on = false;
        Engine e = v.s.engine;
        e.song = false;
        if (own != null && own.equals(v.s.file)) {
            v.s.snapshot();
            int scene = 0;
            for (int i = 0; i < Project.SCENES; i++) if (Session.filled(p, i) > Session.filled(p, scene)) scene = i;
            v.s.project = p;
            e.adopt(p, scene);
            e.startBar = e.loopFrom = e.loopTo = 0;
            v.s.prepare(p);
            v.s.touched();
        } else v.s.create(p);
        settle(v);
        if (play) if (v.playing()) e.start(); else v.setPlaying(true);
        return v.s.file;
    }

    static void remove(StudioView v, String file) { remove(v, file, null); }

    /** Removes a song file once everything still being written is on disk. */
    static void remove(final StudioView v, final String file, final Runnable then) {
        v.s.work.execute(new Runnable() {
            @Override public void run() { v.s.main.post(new Runnable() { @Override public void run() { v.s.delete(file); if (then != null) then.run(); } }); }
        });
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == H_NEW) v.open(new NewSongSheet());
        else if (id == H_FILE) v.host.pick(StudioView.PICK_SONG);
        else if (id == H_RENAME) v.host.ask("Song name", v.project().title, new StudioView.Answer() {
            @Override public void text(String s) { v.s.snapshot(); v.project().title = s; v.s.touched(); }
        });
        else if (id == H_COPY) {
            Project p = v.s.copy();
            p.title += " copy";
            v.closeSheet();
            bring(v, p, null, false);
            v.say("Working on the copy now");
        } else if (a < songs.size()) {
            final Session.Entry e = songs.get(a);
            if (id == H_OPEN) {
                v.closeSheet();
                open(v, e.file);
                if (!v.s.file.equals(e.file)) v.say("This song could not be read");
            } else if (id == H_MORE) v.choose(e.title, new String[]{"Open", "Duplicate", "Delete"}, null, new String[]{"folder", "copy", "trash"}, -1, new StudioView.Pick() {
                @Override public void picked(int i) { choice(e, i); }
            });
        }
    }

    private void choice(final Session.Entry e, int i) {
        if (i == 0) { v.closeSheet(); open(v, e.file); }
        else if (i == 1) {
            Project p = v.s.read(e.file);
            if (p == null) { v.say("This song could not be read"); return; }
            p.title = e.title + " copy";
            v.closeSheet();
            bring(v, p, null, false);
            v.say("Working on the copy now");
        } else v.open(new DeleteSheet(e.title, new Runnable() {
            @Override public void run() {
                remove(v, e.file, new Runnable() { @Override public void run() { refresh(); v.say(e.title + " deleted"); } });
            }
        }));
    }
}

/** Asks before a song is gone for good. */
final class DeleteSheet extends Screen {
    private final String name;
    private final Runnable then;

    DeleteSheet(String name, Runnable then) { this.name = name; this.then = then; }

    @Override String title() { return "Delete this song?"; }

    private String text() { return "\u201c" + name + "\u201d will be removed from this phone. This cannot be undone."; }

    @Override float height(float width) { return v.u.wrap(text(), width - 40, Ui.BODY).size() * 20 + 72; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        t = u.paragraph(text(), l + 20, t, r - l - 40, Ui.BODY, u.k.soft) + 16;
        float m = (l + r) / 2;
        u.button(1, 0, l + 20, t, m - 4, t + 40, "Keep it", null, Ui.OUTLINED, true);
        u.round(m + 4, t, r - 20, t + 40, u.hot(2, 0, 0) ? 8 : 20, u.k.error);
        u.text("Delete", (m + 4 + r - 20) / 2, t + 20, Ui.LABEL, u.k.onError, Ui.CENTRE);
        u.hit(2, 0, 0, m + 4, t - 2, r - 20, t + 42);
    }

    @Override void tap(int id, int a, int b, float x, float y) { v.closeSheet(); if (id == 2) then.run(); }
}

/** Every style as a card. A tap writes a song and plays it at once, so styles can be tried one after another. */
final class NewSongSheet extends Screen {
    private static final int H_STYLE = 1, H_SURPRISE = 2, H_HUM = 3, H_EMPTY = 4, H_PLAY = 5, H_AGAIN = 6, H_USE = 7;
    static final int SURPRISE = -2, NONE = -1;
    /** The song that was open before, and the file the tried ones share. */
    private String home, own;
    private int chosen = NONE;
    private boolean kept;

    @Override String title() { return "New song"; }

    @Override String help() { return "styles"; }

    @Override boolean scrolls() { return true; }

    @Override void shown() { home = v.s.file; }

    private static int columns(float width) { return width > 520 ? 3 : 2; }

    private static float list(float width) { int c = columns(width); return (Styles.NAMES.length + c - 1) / c * 80 + 50; }

    @Override float height(float width) { return list(width) + (chosen == NONE ? 8 : 72); }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        float foot = chosen == NONE ? 0 : 64;
        int n = columns(r - l);
        Ui.Scroll s = u.scroll("styles", l, t, r, b - foot, r - l, list(r - l), -1);
        float x = l + 16, y = t - s.y;
        String[] labels = {"Surprise me", "Hum a tune", "Empty"}, icons = {"dice", "mic", "plus"};
        float all = 16;
        for (int i = 0; i < 3; i++) all += u.chipWidth(labels[i], icons[i]);
        for (int i = 0; i < 3; i++) x = u.chip(H_SURPRISE + i, 0, x, y + 4, labels[i], all > r - l - 32 ? null : icons[i], i == 0 && chosen == SURPRISE);
        y += 48;
        float w = (r - l - 32 - 8 * (n - 1)) / n;
        for (int i = 0; i < Styles.NAMES.length; i++) {
            float cx = l + 16 + i % n * (w + 8), cy = y + i / n * 80;
            if (cy > b || cy < t - 80) continue;
            boolean on = i == chosen;
            u.round(cx, cy, cx + w, cy + 72, 12, on ? u.k.second : u.hot(H_STYLE, i, 0) ? u.k.highest : u.k.container);
            u.icon(i == Maker.ACID ? "filter" : Styles.PICTURES[i], cx + 22, cy + 20, 19, on ? u.k.onSecond : SongsSheet.colour(v, i));
            u.text(Styles.NAMES[i], cx + 40, cy + 20, Ui.LABEL, on ? u.k.onSecond : u.k.on, Ui.LEFT, w - 48);
            List<String> about = u.wrap(Styles.ABOUT[i], w - 22, Ui.TINY);
            for (int k = 0; k < Math.min(2, about.size()); k++) u.text(about.get(k), cx + 12, cy + 42 + k * 15, Ui.TINY, on ? u.k.onSecond : u.k.faint, Ui.LEFT);
            u.hit(H_STYLE, i, 0, cx, cy, cx + w, cy + 76);
        }
        u.endScroll();
        if (chosen == NONE) return;
        // What is being tried, and the way out.
        u.fill.setColor(u.k.high);
        u.c.drawRect(l, b - foot, r, b + 60, u.fill);
        float cy = b - foot / 2;
        u.iconButton(H_PLAY, 0, l + 34, cy, v.playing() ? "stop" : "play", false, true);
        u.iconButton(H_AGAIN, 0, l + 74, cy, "dice", false, true);
        u.text(v.project().title, l + 98, cy - 9, Ui.LABEL, u.k.on, Ui.LEFT, r - l - 206);
        u.text(SongsSheet.style(v.project().style) + ", " + v.project().bpm + " bpm", l + 98, cy + 10, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 206);
        u.button(H_USE, 0, r - 104, cy - 19, r - 16, cy + 19, "Use this", null, Ui.FILLED, true);
    }

    private void make(int style) {
        chosen = style;
        long seed = v.random.nextInt(1 << 30);
        own = SongsSheet.bring(v, style == SURPRISE ? Styles.surprise(seed) : Styles.make(style, seed), own, true);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id != H_USE && id != H_EMPTY) tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case H_STYLE: make(a); break;
            case H_SURPRISE: make(SURPRISE); break;
            case H_AGAIN: make(chosen); break;
            case H_PLAY: v.setPlaying(!v.playing()); break;
            case H_USE: kept = true; v.closeSheets(); break;
            case H_HUM:
                kept = true;
                v.closeSheets();
                v.open(new HumSheet());
                break;
            case H_EMPTY:
                kept = true;
                own = SongsSheet.bring(v, empty(), own, false);
                v.setPlaying(false);
                v.closeSheets();
                break;
            default:
        }
    }

    /** One drum track and one keyboard track, with an empty clip each. */
    static Project empty() {
        Project p = new Project();
        p.title = "New song";
        p.style = Maker.HOUSE;
        Project.Track d = p.addTrack(Project.DRUMS), k = p.addTrack(Project.CHORDS);
        Drums.load(d, Styles.kit("909"));
        d.name = "Drums";
        Patches.load(k, Patches.find("Tine Piano"));
        k.role = Project.CHORDS;
        k.name = "Keys";
        k.p[Params.SEND_REVERB] = 0.3f;
        d.clips[0] = new Project.Clip(16);
        k.clips[0] = new Project.Clip(32);
        return p;
    }

    @Override void hidden() {
        if (kept || own == null || !own.equals(v.s.file)) return;
        final String mine = own, was = home;
        v.say(v.project().title + " is open", "Go back", new Runnable() {
            @Override public void run() {
                if (!mine.equals(v.s.file)) return;
                v.setPlaying(false);
                SongsSheet.open(v, was);
                SongsSheet.remove(v, mine);
            }
        });
    }
}
