package app.monogrid;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.AtomicFile;
import android.util.Log;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import org.json.JSONException;

/** The open project plus undo, the eight save slots and export. UI thread only, unless noted. */
final class Session {
    static final int SLOTS = 8;
    private static final int UNDO = 40;

    interface Listener { void changed(); }

    final Context context;
    final Engine engine;
    final Handler main = new Handler(Looper.getMainLooper());
    Project project;
    int slot;
    Listener listener;

    /** Short outline of each sound, for the waveform display. */
    float[][] outline = new float[Project.TRACKS][0];

    private final ArrayDeque<String> undo = new ArrayDeque<>();
    private final float[][][] kits = new float[Kits.COUNT][][];
    private final SharedPreferences prefs;
    private final Runnable autosave = new Runnable() { public void run() { save(); } };

    volatile float exportProgress = -1;
    volatile boolean exportCancel;
    final ArrayList<Uri> exported = new ArrayList<>();
    String exportMessage;

    Session(Context c) {
        context = c.getApplicationContext();
        prefs = context.getSharedPreferences("monogrid", Context.MODE_PRIVATE);
        slot = Math.max(0, Math.min(QUEST_SLOT, prefs.getInt("slot", 0)));
        if (slot == QUEST_SLOT) slot = Math.max(0, Math.min(SLOTS - 1, prefs.getInt("home", 0)));
        Project p = read(slot);
        if (p == null) p = Kits.demo(Kits.TECHNO);
        project = p;
        engine = new Engine(p, sounds(p.kit), System.nanoTime());
        makeOutline();
        new Thread("breaks") { @Override public void run() { Tones.prepare(); } }.start();
    }

    private float[][] sounds(int kit) {
        if (kits[kit] == null) kits[kit] = Synth.render(kit);
        return kits[kit];
    }

    private void makeOutline() {
        float[][] o = new float[Project.TRACKS][72];
        for (int t = 0; t < o.length; t++) {
            float[] d = engine.kit[t];
            for (int i = 0; i < d.length; i++) {
                int k = i * 72 / d.length;
                o[t][k] = Math.max(o[t][k], Math.abs(d[i]));
            }
        }
        outline = o;
    }

    private void use(Project p) {
        float[][] s = sounds(p.kit);
        project = p;
        engine.kit = s;
        engine.project = p;
        makeOutline();
        touched();
    }

    void touched() {
        main.removeCallbacks(autosave);
        main.postDelayed(autosave, 1500);
        if (listener != null) listener.changed();
    }

    boolean firstRun() { return !prefs.getBoolean("welcomed", false); }

    void welcomed() { prefs.edit().putBoolean("welcomed", true).apply(); }

    // ---- undo ----

    /** Call before any change. */
    void snapshot() {
        String s = project.save();
        if (s.equals(undo.peekLast())) return;
        undo.addLast(s);
        if (undo.size() > UNDO) undo.removeFirst();
    }

    boolean canUndo() { return !undo.isEmpty(); }

    void undo() {
        String now = project.save(), s = null;
        while (!undo.isEmpty()) {
            s = undo.removeLast();
            if (!s.equals(now)) break; // skip snapshots from gestures that changed nothing
            s = null;
        }
        if (s == null) return;
        try {
            use(Project.load(s));
        } catch (JSONException e) {
            Log.e("Monogrid", "undo", e);
        }
    }

    // ---- kits ----

    void setKit(int kit) {
        snapshot();
        Project p = copy();
        Kits.applyMix(p, kit);
        p.world = kit;
        use(p);
    }

    void loadDemo(int world) {
        snapshot();
        use(Worlds.make(world));
    }

    void surprise(java.util.Random r) {
        snapshot();
        use(Worlds.surprise(r));
    }

    /** True when the app takes its colours from the phone's wallpaper. */
    boolean wallpaper() { return prefs.getBoolean("wallpaper", false); }

    void setWallpaper(boolean on) {
        prefs.edit().putBoolean("wallpaper", on).apply();
        if (listener != null) listener.changed();
    }

    Project copy() {
        try {
            return Project.load(project.save());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- slots ----

    private AtomicFile file(int i) { return new AtomicFile(new File(context.getFilesDir(), "project" + i + ".json")); }

    Project read(int i) {
        AtomicFile f = file(i);
        if (!f.getBaseFile().exists()) return null;
        try {
            return Project.load(new String(f.readFully(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException | RuntimeException e) {
            Log.e("Monogrid", "slot " + i, e);
            return null;
        }
    }

    void save() {
        main.removeCallbacks(autosave);
        AtomicFile f = file(slot);
        FileOutputStream o = null;
        try {
            o = f.startWrite();
            o.write(project.save().getBytes(StandardCharsets.UTF_8));
            f.finishWrite(o);
        } catch (IOException e) {
            Log.e("Monogrid", "save", e);
            if (o != null) f.failWrite(o);
        }
        prefs.edit().putInt("slot", slot).apply();
    }

    /** Opens a slot, or starts an empty beat on the current kit when the slot is free. */
    void open(int i) {
        if (i == slot) return;
        save();
        Project p = read(i);
        if (p == null) p = Kits.blank(project.kit);
        undo.clear();
        slot = i;
        use(p);
        save();
    }

    void delete(int i) {
        if (i == slot) {
            snapshot();
            use(Kits.blank(project.kit));
        } else {
            file(i).delete();
        }
    }

    // ---- quests ----

    /** The practice beat lives in its own file, so lessons never touch the person's beats. */
    static final int QUEST_SLOT = SLOTS;

    int questsDone() { return Math.max(0, Math.min(Quests.ALL.length, prefs.getInt("quests", 0))); }

    void questDone(int q) { if (q + 1 > questsDone()) prefs.edit().putInt("quests", q + 1).apply(); }

    void openQuest(int q) {
        if (slot != QUEST_SLOT) {
            save();
            prefs.edit().putInt("home", slot).apply();
            slot = QUEST_SLOT;
        }
        undo.clear();
        use(Quests.start(q));
        save();
    }

    void leaveQuests() {
        if (slot == QUEST_SLOT) open(Math.max(0, Math.min(SLOTS - 1, prefs.getInt("home", 0))));
    }

    /** Copies the open beat into the first free slot. Returns false when all eight are taken. */
    boolean keepCopy() {
        for (int i = 0; i < SLOTS; i++) {
            if (file(i).getBaseFile().exists()) continue;
            int was = slot;
            slot = i;
            save();
            slot = was;
            save();
            return true;
        }
        return false;
    }

    // ---- export ----

    static final int STEMS = 100, MIDI = 101;

    private interface Body { boolean write(OutputStream o) throws IOException; }

    /** Writes one file into Music/Monogrid. Returns null if it was cancelled. */
    private Uri file(String name, String mime, Body body) throws IOException {
        ContentResolver r = context.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.Audio.Media.DISPLAY_NAME, name);
        v.put(MediaStore.Audio.Media.MIME_TYPE, mime);
        v.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Monogrid");
        v.put(MediaStore.Audio.Media.IS_PENDING, 1);
        Uri uri = r.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
        if (uri == null) throw new IOException("no destination");
        boolean whole = false;
        try {
            OutputStream raw = r.openOutputStream(uri);
            if (raw == null) throw new IOException("no stream");
            try (OutputStream o = new BufferedOutputStream(raw, 1 << 16)) { whole = body.write(o); }
            if (!whole) return null;
            v.clear();
            v.put(MediaStore.Audio.Media.IS_PENDING, 0);
            r.update(uri, v, null, null);
            return uri;
        } finally {
            if (!whole) try { r.delete(uri, null, null); } catch (RuntimeException ignored) { }
        }
    }

    /** @param what loops of the pattern, 0 for the whole song, STEMS or MIDI. */
    void export(final int pattern, final int what) {
        if (exportProgress >= 0) return;
        final Project p = copy();
        final float[][] s = engine.kit;
        final int repeats = what < STEMS ? what : engine.songMode && p.songSteps() > 0 ? 0 : 1;
        exportProgress = 0;
        exportCancel = false;
        exported.clear();
        exportMessage = null;
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        final String name = "Monogrid-" + Worlds.NAMES[p.world].toLowerCase(Locale.US).replace(' ', '-') + "-" + p.bpm + "bpm-" + stamp;
        new Thread("export") {
            @Override public void run() {
                final ArrayList<Uri> done = new ArrayList<>();
                String message = "Saved to Music/Monogrid";
                try {
                    if (what == MIDI) {
                        done.add(file(name + ".mid", "audio/midi", new Body() {
                            public boolean write(OutputStream o) throws IOException {
                                o.write(Midi.write(p, pattern, repeats));
                                return true;
                            }
                        }));
                    } else {
                        final int files = what == STEMS ? Project.TRACKS : 1;
                        for (int i = 0; i < files && !exportCancel; i++) {
                            final int n = i;
                            if (what == STEMS && silent(p, pattern, repeats, i)) continue;
                            String part = what == STEMS ? "-" + (i + 1) + "-"
                                    + p.sound(i).toLowerCase(Locale.US).replace(' ', '-') : "";
                            Uri u = file(name + part + ".wav", "audio/x-wav", new Body() {
                                public boolean write(OutputStream o) throws IOException {
                                    return Wav.write(p, s, pattern, repeats, what == STEMS ? n : -1, o, new Wav.Progress() {
                                        public boolean update(float f) {
                                            exportProgress = (n + f) / files;
                                            return !exportCancel;
                                        }
                                    });
                                }
                            });
                            if (u != null) done.add(u);
                        }
                    }
                    if (exportCancel) message = "Cancelled";
                    else if (done.isEmpty()) message = "Nothing to export yet";
                } catch (IOException | RuntimeException e) {
                    Log.e("Monogrid", "export", e);
                    message = "The export failed";
                }
                final String text = message;
                main.post(new Runnable() {
                    public void run() {
                        exported.addAll(done);
                        exportMessage = text;
                        exportProgress = -1;
                        if (listener != null) listener.changed();
                    }
                });
            }
        }.start();
    }

    /** True when a track never plays in what is being exported. */
    private static boolean silent(Project p, int pattern, int repeats, int t) {
        if (!p.audible(t)) return true;
        int[] e;
        for (int i = 0; repeats == 0 && (e = p.chainAt(i)) != null; i++) if (plays(p.patterns[e[0]], t)) return false;
        return repeats == 0 || !plays(p.patterns[pattern], t);
    }

    private static boolean plays(Project.Pattern p, int t) {
        for (int s = 0; s < p.length; s++) if (p.vel[t][s] > 0) return true;
        return false;
    }
}
