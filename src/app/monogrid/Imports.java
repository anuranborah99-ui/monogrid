package app.monogrid;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Log;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Brings files from elsewhere into the app. They are only read, in the background, and copied. */
final class Imports {
    private Imports() {}

    /** Opens whatever another app or the file chooser hands over. */
    static void open(StudioView v, Uri uri, String type) {
        if (uri == null || !"content".equals(uri.getScheme())) { v.say("This file cannot be read"); return; } // never a path another app made up
        String name = name(v.getContext(), uri).toLowerCase(Locale.ROOT);
        boolean notes = type != null && type.toLowerCase(Locale.ROOT).contains("mid") || name.endsWith(".mid") || name.endsWith(".midi");
        boolean wave = v.topSheet() instanceof WaveSheet;
        if (!wave && (notes || name.endsWith(SongFile.ENDING))) song(v, uri, null);
        else if (!wave && (type != null && type.startsWith("audio/") || name.matches(".*\\.(wav|mp3|flac|ogg|m4a|aac)"))) sound(v, uri);
        else files(v, Collections.singletonList(uri), wave);
    }

    /** Several files at once become one list. */
    static void open(StudioView v, List<Uri> all, String type) {
        if (all.size() == 1) { open(v, all.get(0), type); return; }
        for (Uri u : all) if (u == null || !"content".equals(u.getScheme())) { v.say("These files cannot be read"); return; }
        if (!all.isEmpty()) files(v, all.size() > 500 ? all.subList(0, 500) : all, v.topSheet() instanceof WaveSheet);
    }

    /** Looks into files that are not plainly a song or a recording: packs, synth sounds and wavetables. */
    private static void files(final StudioView v, final List<Uri> all, final boolean wave) {
        final Context c = v.getContext();
        v.say("Opening");
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                final Pack p = new Pack();
                boolean ours = false;
                try {
                    Pack.clean(c);
                    int n = 0;
                    for (Uri u : all) {
                        String name = name(c, u);
                        File f = Pack.copy(c, u, n++);
                        String head = Pack.head(f);
                        if (all.size() == 1 && head.startsWith("PK")) ours = !p.open(f, title(name, "Your pack"));
                        else if (all.size() == 1 && !wave && (head.startsWith("MThd") || head.trim().startsWith("{") && !name.toLowerCase(Locale.ROOT).contains(".vital") && !vital(f))) ours = true;
                        else if (head.startsWith("RIFF")) p.add(f, name, wave ? Pack.WAVE : -1);
                        else if (head.trim().startsWith("{")) p.add(f, name, name.toLowerCase(Locale.ROOT).endsWith(".vitaltable") ? Pack.WAVE : name.toLowerCase(Locale.ROOT).endsWith(".vital") || vital(f) ? Pack.PATCH : Pack.WAVE);
                        else p.add(f, name, -1);
                    }
                    if (p.entries.size() == 1) p.name = p.entries.get(0).name;
                } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.e("Monogrid", "files", e); p.entries.clear(); }
                final boolean song = ours;
                v.s.main.post(new Runnable() {
                    @Override public void run() {
                        if (song) { song(v, all.get(0), Pack.first(c)); return; }
                        if (p.entries.isEmpty()) { v.say(all.size() > 1 ? "There is nothing in these files the app can read" : "There is no song, sound, wavetable or MIDI in this file"); return; }
                        v.closeSheets();
                        v.open(new PackSheet(p));
                    }
                });
            }
        });
    }

    /** Is this text a sound of Vital, whatever its name says? */
    private static boolean vital(File f) throws IOException {
        byte[] b = new byte[1 << 16];
        try (InputStream in = new FileInputStream(f)) {
            int n = 0;
            for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
            String s = new String(b, 0, n, StandardCharsets.UTF_8);
            return s.contains("\"preset_style\"") || s.contains("\"settings\"") && s.contains("osc_1");
        }
    }

    /** Name of a file as people see it, or nothing. */
    static String name(Context c, Uri uri) {
        try (Cursor q = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            String s = q != null && q.moveToFirst() ? q.getString(0) : null;
            return s == null ? "" : s.length() > 200 ? s.substring(0, 200) : s;
        } catch (RuntimeException e) { return ""; } // anything can go wrong in the app that offers the file
    }

    /** File name without its ending, short enough for a list. */
    static String title(String file, String otherwise) {
        int dot = file.lastIndexOf('.');
        String s = (dot > 0 ? file.substring(0, dot) : file).replaceAll("\\p{Cntrl}", " ").trim();
        return s.isEmpty() ? otherwise : s.length() > 40 ? s.substring(0, 40).trim() : s;
    }

    static Samples.Take take(Context c, Uri uri) throws IOException {
        Samples.Take t = AudioFile.read(c, uri);
        t.name = Library.name(title(name(c, uri), "Recording"));
        return t;
    }

    private static void sound(StudioView v, final Uri uri) {
        if (v.project().tracks.length == 0) { v.say("Add a track first, then open the sound again"); return; }
        final Context c = v.getContext();
        Screen top = v.topSheet();
        RecordSheet s;
        if (top instanceof RecordSheet) s = (RecordSheet) top;
        else { v.closeSheets(); s = new RecordSheet(-1); v.open(s); }
        s.file(new RecordSheet.Maker() { @Override public Samples.Take make() throws IOException { return take(c, uri); } });
    }

    /** copy: the file when it was already fetched, or null. */
    private static void song(final StudioView v, final Uri uri, final File copy) {
        final Context c = v.getContext();
        v.say("Opening the file");
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                Project p = null;
                try (InputStream in = copy != null ? new FileInputStream(copy) : c.getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("no stream");
                    p = SongFile.any(new BufferedInputStream(in, 1 << 16), v.s.library);
                    if (p.title.isEmpty() || p.title.equals(MidiFile.TITLE)) p.title = title(name(c, uri), MidiFile.TITLE);
                } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.e("Monogrid", "open", e); p = null; }
                if (copy != null) Pack.clean(c);
                final Project done = p;
                v.s.main.post(new Runnable() {
                    @Override public void run() {
                        if (done == null) { v.say("This is not a song, MIDI or sound file the app can read"); return; }
                        v.setPlaying(false);
                        v.closeSheets();
                        SongsSheet.bring(v, done, null, false);
                        v.go(StudioView.SONG);
                        if (done.songBars() > 0) { v.s.engine.song = true; ((SongScreen) v.pages[StudioView.SONG]).view = SongScreen.TIMELINE; }
                        v.say(done.title + " is open. Your other songs are kept.");
                    }
                });
            }
        });
    }
}
