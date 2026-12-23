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
    Uri exported;
    String exportMessage;

    Session(Context c) {
        context = c.getApplicationContext();
        prefs = context.getSharedPreferences("monogrid", Context.MODE_PRIVATE);
        slot = Math.max(0, Math.min(SLOTS - 1, prefs.getInt("slot", 0)));
        Project p = read(slot);
        if (p == null) p = Kits.demo(Kits.TECHNO);
        project = p;
        engine = new Engine(p, sounds(p.kit), System.nanoTime());
        makeOutline();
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
        use(p);
    }

    void loadDemo(int kit) {
        snapshot();
        use(Kits.demo(kit));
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

    // ---- export ----

    /** @param repeats loops of the pattern, or 0 for the whole song. */
    void export(final int pattern, final int repeats) {
        if (exportProgress >= 0) return;
        final Project p = copy();
        final float[][] s = engine.kit;
        exportProgress = 0;
        exportCancel = false;
        exported = null;
        exportMessage = null;
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        final String name = "Monogrid-" + Kits.NAMES[p.kit].toLowerCase(Locale.US) + "-" + p.bpm + "bpm-" + stamp + ".wav";
        new Thread("export") {
            @Override public void run() {
                Uri uri = null;
                String message = "EXPORT FAILED";
                ContentResolver r = context.getContentResolver();
                try {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Audio.Media.DISPLAY_NAME, name);
                    v.put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav");
                    v.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Monogrid");
                    v.put(MediaStore.Audio.Media.IS_PENDING, 1);
                    uri = r.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
                    if (uri == null) throw new IOException("no destination");
                    OutputStream raw = r.openOutputStream(uri);
                    if (raw == null) throw new IOException("no stream");
                    boolean whole;
                    try (OutputStream o = new BufferedOutputStream(raw, 1 << 16)) {
                        whole = Wav.write(p, s, pattern, repeats, o, new Wav.Progress() {
                            public boolean update(float done) { exportProgress = done; return !exportCancel; }
                        });
                    }
                    if (whole) {
                        v.clear();
                        v.put(MediaStore.Audio.Media.IS_PENDING, 0);
                        r.update(uri, v, null, null);
                        message = "SAVED TO MUSIC/MONOGRID";
                    } else {
                        r.delete(uri, null, null);
                        uri = null;
                        message = "CANCELLED";
                    }
                } catch (IOException | RuntimeException e) {
                    Log.e("Monogrid", "export", e);
                    if (uri != null) try { r.delete(uri, null, null); } catch (RuntimeException ignored) { }
                    uri = null;
                }
                final Uri done = uri;
                final String text = message;
                main.post(new Runnable() {
                    public void run() {
                        exported = done;
                        exportMessage = text;
                        exportProgress = -1;
                        if (listener != null) listener.changed();
                    }
                });
            }
        }.start();
    }
}
