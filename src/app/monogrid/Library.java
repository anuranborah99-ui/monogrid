package app.monogrid;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.json.JSONException;
import org.json.JSONObject;

/** The recordings on the phone: one sound file and one small text file each, in a folder only this app can read. */
final class Library implements Samples.Source {
    /** One line of the list. */
    static final class Item {
        int id, role, set, wave;
        String name, uid;
        float seconds;
        boolean loop;
        double root;
        long made;
    }

    private final File dir;
    private List<Item> items;

    Library(File dir) { this.dir = dir; dir.mkdirs(); }

    private File sound(int id) { return new File(dir, id + ".wav"); }

    private File text(int id) { return new File(dir, id + ".json"); }

    /** Every recording, newest first. The list is read once and then kept up to date. */
    synchronized List<Item> list() {
        if (items != null) return items;
        List<Item> l = new ArrayList<>();
        String[] names = dir.list();
        for (String n : names == null ? new String[0] : names) {
            if (!n.matches("[0-9]{3,4}\\.json")) continue;
            int id = Integer.parseInt(n.substring(0, n.length() - 5));
            if (!Samples.is(id) || !sound(id).exists()) continue;
            try { l.add(item(id, new JSONObject(read(text(id))))); } catch (IOException | JSONException e) { /* A broken entry is left out. */ }
        }
        Collections.sort(l, new Comparator<Item>() { @Override public int compare(Item a, Item b) { return a.made != b.made ? Long.compare(b.made, a.made) : b.id - a.id; } });
        for (Item i : l) Samples.info(i.id, new Samples.Info(i.name, i.role, i.set, i.wave));
        return items = Collections.unmodifiableList(l);
    }

    private static Item item(int id, JSONObject o) {
        Item i = new Item();
        i.id = id;
        i.name = name(o.optString("name", "Recording"));
        i.uid = o.optString("uid", "");
        i.role = Project.range(o.optInt("role", Drums.PERC), 0, Drums.TONAL);
        i.set = o.optInt("set");
        i.wave = Math.max(0, o.optInt("wave"));
        i.seconds = Math.max(0, o.optInt("end") - o.optInt("start")) / (float) Samples.SR;
        i.loop = o.optBoolean("loop");
        i.root = o.optDouble("root", 60);
        i.made = o.optLong("made");
        return i;
    }

    /** Real recordings, without the imported wavetables. */
    List<Item> sounds() { return part(false); }

    /** Imported wavetables. */
    List<Item> waves() { return part(true); }

    private List<Item> part(boolean waves) {
        List<Item> l = new ArrayList<>();
        for (Item i : list()) if (i.wave > 0 == waves) l.add(i);
        return l;
    }

    synchronized Item find(int id) {
        for (Item i : list()) if (i.id == id) return i;
        return null;
    }

    /** Number of a recording that is already here, or 0. */
    synchronized int find(String uid) {
        if (!uid.isEmpty()) for (Item i : list()) if (i.uid.equals(uid)) return i.id;
        return 0;
    }

    private static String read(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }

    /** A name without line breaks, not too long. */
    static String name(String s) {
        s = s.replaceAll("[\\p{Cntrl}]", " ").trim();
        return s.isEmpty() ? "Recording" : s.length() > 40 ? s.substring(0, 40).trim() : s;
    }

    /** Keeps a new recording and makes it ready to play. Returns its number, or 0 when there is no room for more. */
    synchronized int add(Samples.Take t) throws IOException {
        int id = Samples.FIRST;
        File next = new File(dir.getParentFile(), dir.getName() + " next");
        try { id = Math.max(id, Integer.parseInt(read(next).trim())); } catch (IOException | NumberFormatException e) { /* The first one. */ }
        for (Item i : list()) id = Math.max(id, i.id + 1);
        if (id > Samples.LAST) { // every number was used once: take one that is free again
            for (id = Samples.FIRST; id <= Samples.LAST && (sound(id).exists() || text(id).exists()); ) id++;
            if (id > Samples.LAST) return 0;
        } else write(next, "" + (id + 1));
        t.quieter();
        if (t.uid.isEmpty()) t.uid = UUID.randomUUID().toString();
        t.name = name(t.name);
        t.check();
        sound(id, t);
        settings(id, t, System.currentTimeMillis());
        Samples.put(id, t);
        return id;
    }

    private void sound(int id, Samples.Take t) throws IOException {
        File part = new File(dir, id + ".part");
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(part), 1 << 16)) {
            Wav.write(t, o);
        } catch (IOException e) { part.delete(); throw e; }
        if (!part.renameTo(sound(id))) throw new IOException("rename");
    }

    /** Stores name, piece, loop and pitch of a recording that is already kept, and its sound if that changed too. */
    synchronized void change(int id, Samples.Take t, boolean sound) throws IOException {
        Item was = find(id);
        t.name = name(t.name);
        t.check();
        if (sound) sound(id, t);
        settings(id, t, was == null ? System.currentTimeMillis() : was.made);
        Samples.put(id, t);
    }

    private void settings(int id, Samples.Take t, long made) throws IOException {
        try { write(text(id), json(t).put("made", made).toString()); } catch (JSONException e) { throw new IOException(e); }
        items = null;
    }

    static JSONObject json(Samples.Take t) throws JSONException {
        return new JSONObject().put("name", t.name).put("uid", t.uid).put("start", t.start).put("end", t.end).put("loop", t.loop)
                .put("from", t.loopFrom).put("to", t.loopTo).put("root", t.root).put("role", t.role).put("set", t.set).put("wave", t.wave);
    }

    static void settings(JSONObject o, Samples.Take t) {
        int n = t.l.length;
        t.name = name(o.optString("name", t.name));
        String uid = o.optString("uid", "");
        t.uid = uid.length() <= 64 ? uid : "";
        t.start = o.optInt("start", 0);
        t.end = o.optInt("end", n);
        t.loop = o.optBoolean("loop");
        t.loopFrom = o.optInt("from", t.start);
        t.loopTo = o.optInt("to", t.end);
        t.root = o.optDouble("root", 60);
        t.role = o.optInt("role", Drums.PERC);
        t.set = o.optInt("set");
        t.wave = o.optInt("wave");
        t.check();
    }

    private void write(File f, String s) throws IOException {
        File part = new File(f.getParentFile(), f.getName() + ".part");
        Files.write(part.toPath(), s.getBytes(StandardCharsets.UTF_8));
        if (!part.renameTo(f)) throw new IOException("rename");
    }

    /** The recording as it was made, or null when it is gone or broken. Reads the file: not on the screen thread. */
    @Override public Samples.Take read(int id) {
        if (!Samples.is(id) || !sound(id).exists()) return null;
        try (InputStream in = new BufferedInputStream(new FileInputStream(sound(id)), 1 << 16)) {
            Samples.Take t = Wav.read(in);
            File about = text(id).exists() ? text(id) : new File(dir, id + ".gone");
            if (about.exists()) settings(new JSONObject(read(about)), t);
            return t;
        } catch (IOException | JSONException | RuntimeException e) { return null; }
    }

    /** Writes the sound file of a recording to a stream. */
    void copy(int id, OutputStream o) throws IOException { Files.copy(sound(id).toPath(), o); }

    /** Takes a recording out of the list. It can be brought back until the app starts again. */
    synchronized void remove(int id) {
        text(id).renameTo(new File(dir, id + ".gone"));
        Samples.info(id, null);
        items = null;
    }

    /** Deletes a recording that nothing uses yet, for good. */
    synchronized void drop(int id) {
        text(id).delete();
        sound(id).delete();
        Samples.info(id, null);
        items = null;
    }

    synchronized void restore(int id) {
        new File(dir, id + ".gone").renameTo(text(id));
        items = null;
        list();
    }

    /** Deletes sounds whose entry was taken out, and entries left over from an interrupted write. Call once at the start. */
    synchronized void tidy() {
        items = null;
        String[] names = dir.list();
        for (String n : names == null ? new String[0] : names) {
            if (n.endsWith(".gone") || n.endsWith(".part")) new File(dir, n).delete();
        }
        for (String n : names == null ? new String[0] : names) {
            if (n.matches("[0-9]{3,4}\\.wav") && !new File(dir, n.replace(".wav", ".json")).exists()) new File(dir, n).delete();
        }
    }

    /** Reads a stream to its end, but no more than a limit. */
    static byte[] all(InputStream in, int most) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[1 << 16];
        for (int n; (n = in.read(b)) > 0; ) {
            if (o.size() + n > most) throw new IOException("too large");
            o.write(b, 0, n);
        }
        return o.toByteArray();
    }
}
