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
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;
import org.json.JSONObject;

/** The open song with undo, the songs and sounds kept on the phone, settings and export. Screen thread only, unless noted. */
final class Session {
    private static final int UNDO = 60;

    interface Listener { void changed(); }

    final Context context;
    final Engine engine;
    final Handler main = new Handler(Looper.getMainLooper());
    final SharedPreferences prefs;
    /** Slow jobs, one after another: rendering drums, writing files. */
    final ExecutorService work = Executors.newSingleThreadExecutor();
    Project project;
    /** File name of the open song. */
    String file;
    Listener listener;

    private final ArrayDeque<String> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private final Runnable autosave = new Runnable() { @Override public void run() { save(); } };

    volatile float exportProgress = -1;
    volatile boolean exportCancel;
    final ArrayList<Uri> exported = new ArrayList<>();
    String exportMessage;

    /** One line of the song list. */
    static final class Entry {
        String file, title;
        int style, bpm;
        long changed;
    }

    Session(Context c) {
        context = c.getApplicationContext();
        prefs = context.getSharedPreferences("monogrid", Context.MODE_PRIVATE);
        file = prefs.getString("open", null);
        if (file == null) { // coming from version 2: open the beat that was open there
            int slot = prefs.getInt("slot", 0);
            if (new File(context.getFilesDir(), "project" + slot + ".json").exists()) file = "project" + slot + ".json";
        }
        Project p = file == null ? null : read(file);
        if (p == null) {
            p = Styles.make(Math.max(0, find("Deep house")), 7);
            p.title = "First song";
            file = fresh();
        }
        project = p;
        engine = new Engine(p, System.nanoTime());
        engine.live = true;
        for (int s = 0; s < Project.SCENES; s++) if (filled(p, s) > 2) { engine.adopt(p, s); break; }
        work.execute(new Runnable() { @Override public void run() { Wavetables.prepare(); } });
        prepare(p);
    }

    private static int find(String style) {
        for (int i = 0; i < Styles.NAMES.length; i++) if (Styles.NAMES[i].equals(style)) return i;
        return -1;
    }

    /** How many tracks have a clip in a scene. */
    static int filled(Project p, int s) {
        int n = 0;
        for (Project.Track t : p.tracks) if (t.clips[s] != null) n++;
        return n;
    }

    /** Renders the drum sounds a song needs, in the background. Call after changing a pad's sound. */
    void prepare(final Project p) {
        work.execute(new Runnable() {
            @Override public void run() {
                for (Project.Track t : p.tracks) if (t.drums()) for (int d = 0; d < Params.PADS; d++) Drums.need((int) t.p[Params.pad(d, Params.P_SOUND)]);
            }
        });
    }

    private void use(Project p) {
        project = p;
        engine.project = p;
        prepare(p);
        touched();
    }

    /** Call after any change. */
    void touched() {
        main.removeCallbacks(autosave);
        main.postDelayed(autosave, 1500);
        if (listener != null) listener.changed();
    }

    boolean flag(String name, boolean start) { return prefs.getBoolean(name, start); }

    void setFlag(String name, boolean on) { prefs.edit().putBoolean(name, on).apply(); if (listener != null) listener.changed(); }

    // ---- undo ----

    /** Call before any change. */
    void snapshot() {
        String s = project.save();
        redo.clear();
        if (s.equals(undo.peekLast())) return;
        undo.addLast(s);
        if (undo.size() > UNDO) undo.removeFirst();
    }

    boolean canUndo() { return !undo.isEmpty(); }

    boolean canRedo() { return !redo.isEmpty(); }

    void undo() { step(undo, redo); }

    void redo() { step(redo, undo); }

    private void step(ArrayDeque<String> from, ArrayDeque<String> to) {
        String now = project.save(), s = null;
        while (!from.isEmpty()) {
            s = from.removeLast();
            if (!s.equals(now)) break;
            s = null;
        }
        if (s == null) return;
        to.addLast(now);
        try { use(Project.load(s)); } catch (JSONException e) { Log.e("Monogrid", "undo", e); }
    }

    Project copy() {
        try { return Project.load(project.save()); } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    // ---- songs ----

    private AtomicFile at(String name) { return new AtomicFile(new File(context.getFilesDir(), name)); }

    private static String fresh() { return "song-" + Long.toString(System.currentTimeMillis(), 36) + ".json"; }

    Project read(String name) {
        AtomicFile f = at(name);
        if (!f.getBaseFile().exists()) return null;
        try {
            return Project.load(new String(f.readFully(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException | RuntimeException e) {
            Log.e("Monogrid", name, e);
            return null;
        }
    }

    /** Every song on the phone, newest first, with beats of earlier versions among them. Reads files: call when a list opens, not per frame. */
    List<Entry> songs() {
        List<Entry> l = new ArrayList<>();
        File[] all = context.getFilesDir().listFiles();
        for (File f : all == null ? new File[0] : all) {
            String n = f.getName();
            if (!n.endsWith(".json") || !n.startsWith("song-") && !n.matches("project[0-7]\\.json")) continue;
            Entry e = new Entry();
            e.file = n;
            e.changed = f.lastModified();
            if (n.equals(file)) {
                e.title = project.title; e.style = project.style; e.bpm = project.bpm;
            } else try {
                JSONObject o = new JSONObject(new String(at(n).readFully(), StandardCharsets.UTF_8));
                e.title = o.optString("title", "Beat " + (n.length() > 7 ? n.charAt(7) - '0' + 1 : 1));
                e.style = o.optInt("style", o.optInt("kit"));
                e.bpm = o.optInt("bpm");
            } catch (IOException | JSONException x) { continue; }
            l.add(e);
        }
        Collections.sort(l, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return Long.compare(b.changed, a.changed); }
        });
        return l;
    }

    /** Writes the open song. The text is made here, the file is written in the background. */
    void save() {
        main.removeCallbacks(autosave);
        final String text = project.save(), name = file;
        prefs.edit().putString("open", name).apply();
        work.execute(new Runnable() { @Override public void run() { write(name, text); } });
    }

    private void write(String name, String text) {
        AtomicFile f = at(name);
        FileOutputStream o = null;
        try {
            o = f.startWrite();
            o.write(text.getBytes(StandardCharsets.UTF_8));
            f.finishWrite(o);
        } catch (IOException e) {
            Log.e("Monogrid", "save", e);
            if (o != null) f.failWrite(o);
        }
    }

    void open(String name) {
        if (name.equals(file)) return;
        Project p = read(name);
        if (p == null) return;
        begin(p, name);
    }

    /** Starts a new song file with this project. The song that was open is kept. */
    void create(Project p) { begin(p, fresh()); }

    private void begin(Project p, String name) {
        save();
        undo.clear();
        redo.clear();
        file = name;
        project = p;
        int scene = 0;
        for (int s = 0; s < Project.SCENES; s++) if (filled(p, s) > filled(p, scene)) scene = s;
        engine.adopt(p, scene);
        if (p.songBars() == 0) engine.song = false;
        engine.startBar = engine.loopFrom = engine.loopTo = 0;
        prepare(p);
        touched();
        save();
    }

    void delete(String name) { if (!name.equals(file)) at(name).delete(); }

    void duplicate() {
        Project p = copy();
        p.title = project.title + " copy";
        create(p);
    }

    // ---- own sounds ----

    private File sounds() {
        File d = new File(context.getFilesDir(), "sounds");
        d.mkdirs();
        return d;
    }

    /** Names of saved sounds, A to Z. */
    List<String> mySounds() {
        List<String> l = new ArrayList<>();
        String[] n = sounds().list();
        for (String s : n == null ? new String[0] : n) if (s.endsWith(".json")) l.add(Uri.decode(s.substring(0, s.length() - 5)));
        Collections.sort(l);
        return l;
    }

    void keepSound(Project.Track t, String name) {
        t.patch = name;
        try {
            write("sounds/" + Uri.encode(name) + ".json", Project.sound(t).toString());
        } catch (JSONException e) { Log.e("Monogrid", "sound", e); }
    }

    boolean loadSound(Project.Track t, String name) {
        try {
            Project.sound(new JSONObject(new String(at("sounds/" + Uri.encode(name) + ".json").readFully(), StandardCharsets.UTF_8)), t);
            prepare(project);
            return true;
        } catch (IOException | JSONException e) { Log.e("Monogrid", "sound", e); return false; }
    }

    void deleteSound(String name) { at("sounds/" + Uri.encode(name) + ".json").delete(); }

    // ---- export ----

    static final int MIX = 0, STEMS = 1, MIDI = 2;

    private interface Body { boolean write(OutputStream o) throws IOException; }

    /** Writes one file into Music/Monogrid. Returns null if it was cancelled. */
    private Uri put(String name, String mime, Body body) throws IOException {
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

    /**
     * Writes files in the background and reports through the listener.
     * @param scene scene to export, played {@code repeats} times, or -1 for the song
     */
    void export(final int what, final int scene, final int repeats) {
        if (exportProgress >= 0) return;
        final Project p = copy();
        exportProgress = 0;
        exportCancel = false;
        exported.clear();
        exportMessage = null;
        final String name = p.title.replaceAll("[^A-Za-z0-9 _-]", "").trim() + " " + p.bpm + " bpm "
                + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        new Thread("export") {
            @Override public void run() {
                final ArrayList<Uri> done = new ArrayList<>();
                String message = "Saved to Music/Monogrid";
                try {
                    Wavetables.prepare();
                    for (Project.Track t : p.tracks) {
                        if (t.drums()) for (int d = 0; d < Params.PADS; d++) Drums.need((int) t.p[Params.pad(d, Params.P_SOUND)]);
                    }
                    if (what == MIDI) {
                        done.add(put(name + ".mid", "audio/midi", new Body() {
                            @Override public boolean write(OutputStream o) throws IOException { o.write(Midi.write(p, scene)); return true; }
                        }));
                    } else {
                        final int files = what == STEMS ? p.tracks.length : 1;
                        for (int i = 0; i < files && !exportCancel; i++) {
                            final int n = i;
                            if (what == STEMS && silent(p, i, scene)) continue;
                            String part = what == STEMS ? " " + (i + 1) + " " + p.tracks[i].name.replaceAll("[^A-Za-z0-9 _-]", "") : "";
                            Uri u = put(name + part + ".wav", "audio/x-wav", new Body() {
                                @Override public boolean write(OutputStream o) throws IOException {
                                    return Wav.write(p, scene, repeats, what == STEMS ? n : -1, o, new Wav.Progress() {
                                        @Override public boolean update(float f) { exportProgress = (n + f) / files; return !exportCancel; }
                                    });
                                }
                            });
                            if (u != null) done.add(u);
                        }
                    }
                    if (exportCancel) message = "Export cancelled";
                    else if (done.isEmpty()) message = "Nothing to export yet";
                } catch (IOException | RuntimeException e) {
                    Log.e("Monogrid", "export", e);
                    message = "The export failed";
                }
                final String text = message;
                main.post(new Runnable() {
                    @Override public void run() {
                        exported.addAll(done);
                        exportMessage = text;
                        exportProgress = -1;
                        if (listener != null) listener.changed();
                    }
                });
            }
        }.start();
    }

    private static boolean silent(Project p, int t, int scene) {
        if (!p.audible(t)) return true;
        Project.Track k = p.tracks[t];
        if (scene >= 0) return k.clips[scene] == null || k.clips[scene].notes.length == 0;
        for (Project.Block b : k.song) if (k.clips[b.scene] != null && k.clips[b.scene].notes.length > 0) return false;
        return true;
    }
}
