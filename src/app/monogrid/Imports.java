package app.monogrid;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Log;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** Brings files from elsewhere into the app. They are only read, in the background, and copied. */
final class Imports {
    private Imports() {}

    /** Opens whatever another app or the file chooser hands over. */
    static void open(StudioView v, Uri uri, String type) {
        if (uri == null || !"content".equals(uri.getScheme())) { v.say("This file cannot be read"); return; } // never a path another app made up
        String name = name(v.getContext(), uri).toLowerCase(Locale.ROOT);
        boolean notes = type != null && type.toLowerCase(Locale.ROOT).contains("mid") || name.endsWith(".mid") || name.endsWith(".midi");
        if (notes || name.endsWith(SongFile.ENDING) || type == null || !type.startsWith("audio/")) song(v, uri);
        else sound(v, uri);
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

    private static void song(final StudioView v, final Uri uri) {
        final Context c = v.getContext();
        v.say("Opening the file");
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                Project p = null;
                try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("no stream");
                    p = SongFile.any(new BufferedInputStream(in, 1 << 16), v.s.library);
                    if (p.title.isEmpty() || p.title.equals(MidiFile.TITLE)) p.title = title(name(c, uri), MidiFile.TITLE);
                } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.e("Monogrid", "open", e); p = null; }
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
