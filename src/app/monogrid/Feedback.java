package app.monogrid;

import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a report says and where it goes. The app cannot use the internet: a report is only text, shown to the person first,
 * and leaves the phone when they send it from their browser.
 */
final class Feedback {
    private Feedback() {}

    static final String PAGE = "https://github.com/anuranborah99-ui/monogrid";
    /** Longest crash that is kept, and that fits into a link. */
    private static final int KEEP = 6000, LINK = 2400;

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) { return "unknown"; }
    }

    static String phone() { return Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE; }

    /** Window and text size, because many faults only show at one of them. */
    static String screen(StudioView v) {
        float d = v.getResources().getDisplayMetrics().density;
        return Math.round(v.getWidth() / d) + " x " + Math.round(v.getHeight() / d) + String.format(Locale.US, ", text size %.2f", v.getResources().getConfiguration().fontScale);
    }

    static String report(StudioView v, boolean crash) {
        String c = crash ? crash(v.getContext()) : null;
        return "Monogrid " + version(v.getContext()) + "\n" + phone() + "\nWindow " + screen(v) + (c == null ? "" : "\n\n" + c);
    }

    // ---- links ----

    static String problem(StudioView v, boolean crash) {
        String c = crash ? crash(v.getContext()) : null;
        if (c != null && c.length() > LINK) c = c.substring(0, LINK);
        return form("bug", "version", version(v.getContext()), "phone", phone(), "window", screen(v), "crash", c);
    }

    static String review(StudioView v, int stars) { return form("review", "stars", stars + " of 5", "version", version(v.getContext()), "phone", phone()); }

    static String idea() { return form("idea"); }

    private static String form(String name, String... fields) {
        StringBuilder b = new StringBuilder(PAGE + "/issues/new?template=" + name + ".yml");
        for (int i = 0; i < fields.length; i += 2) if (fields[i + 1] != null) b.append('&').append(fields[i]).append('=').append(Uri.encode(fields[i + 1]));
        return b.toString();
    }

    // ---- the last crash ----

    private static File file(Context c) { return new File(c.getNoBackupFilesDir(), "crash.txt"); }

    /** Writes down where the app stopped, should it ever stop by itself. The phone then deals with it as usual. */
    static void watch(Context c) {
        final Context app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler was = Thread.getDefaultUncaughtExceptionHandler();
        if (was instanceof Watch) return;
        Thread.setDefaultUncaughtExceptionHandler(new Watch(app, was));
    }

    private static final class Watch implements Thread.UncaughtExceptionHandler {
        private final Context app;
        private final Thread.UncaughtExceptionHandler was;

        Watch(Context app, Thread.UncaughtExceptionHandler was) { this.app = app; this.was = was; }

        @Override public void uncaughtException(Thread t, Throwable e) {
            try { keep(app, t.getName(), e); } catch (Throwable x) { Log.e("Monogrid", "crash", x); } // never in the way of the real error
            if (was != null) was.uncaughtException(t, e);
        }
    }

    /** Only the kind of error and the places in the code. Messages are left out, because they can hold names of songs and files. */
    static void keep(Context c, String thread, Throwable e) throws IOException {
        StringBuilder b = new StringBuilder("Version " + version(c) + ", thread " + thread + "\n");
        for (int depth = 0; e != null && depth < 4 && b.length() < KEEP; depth++, e = e.getCause()) {
            b.append(depth == 0 ? "" : "Caused by ").append(e.getClass().getName()).append('\n');
            StackTraceElement[] s = e.getStackTrace();
            for (int i = 0; i < s.length && i < 24; i++) b.append("  ").append(s[i]).append('\n');
        }
        if (b.length() > KEEP) b.setLength(KEEP);
        try (FileOutputStream o = new FileOutputStream(file(c))) { o.write(b.toString().getBytes(StandardCharsets.UTF_8)); }
    }

    /** The last crash in words, or null. */
    static String crash(Context c) {
        File f = file(c);
        if (!f.exists()) return null;
        byte[] b = new byte[KEEP * 2];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = in.read(b);
            return n <= 0 ? null : new String(b, 0, n, StandardCharsets.UTF_8);
        } catch (IOException e) { return null; }
    }

    static void forget(Context c) { if (!file(c).delete()) Log.w("Monogrid", "crash file stays"); }

    /** After a crash, offers once to report it. */
    static void ask(final StudioView v) {
        String now = crash(v.getContext());
        if (now == null || now.hashCode() == v.s.prefs.getInt("crash seen", 0)) return;
        v.s.prefs.edit().putInt("crash seen", now.hashCode()).apply();
        v.say("Monogrid stopped by itself last time", "Report", new Runnable() { @Override public void run() { v.open(new ReportSheet()); } });
    }
}

/** Help when something is wrong, and the ways to tell the makers. */
final class FeedbackSheet extends Screen {
    private static final int GO = 1, STAR = 2;
    private static final String[] NAMES = {"Something does not work", "Report a problem", "Suggest an idea", "Look for a new version"};
    private static final String[] MORE = {"No sound, crackles, MIDI, files and more", "See the report before you send it", "What should Monogrid learn next?", "Opens the list of releases"};
    private static final String[] ICONS = {"help", "bug", "idea", "download"};
    private static final String NOTE = "Monogrid itself cannot use the internet. Reviews, reports and ideas open a form in your browser and are public. Nothing is sent until you submit it there. The form needs a free GitHub account.";

    @Override String title() { return "Feedback"; }

    @Override String help() { return "feedback"; }

    @Override float height(float width) { return 104 + NAMES.length * 58 + 16 + v.u.wrap(NOTE, width - 40, Ui.NOTE).size() * v.u.lineHeight(Ui.NOTE) + 16; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        u.round(l + 16, t, r - 16, t + 92, 12, u.k.high);
        u.text("Do you like Monogrid?", (l + r) / 2, t + 20, Ui.SUBHEAD, u.k.on, Ui.CENTRE);
        float w = Math.min(52, (r - l - 48) / 5), x = (l + r) / 2 - w * 2.5f;
        for (int i = 1; i <= 5; i++, x += w) {
            u.icon("star", x + w / 2, t + 48, 26, u.hot(STAR, i, 0) ? u.k.on : u.k.primary);
            u.hit(STAR, i, 0, x, t + 30, x + w, t + 72);
        }
        u.text("Tap the stars to write a review", (l + r) / 2, t + 78, Ui.NOTE, u.k.faint, Ui.CENTRE, r - l - 48);
        float y = t + 104;
        for (int i = 0; i < NAMES.length; i++) y = u.row(GO, i, l + 4, y, r - 4, ICONS[i], NAMES[i], MORE[i], null, false);
        u.paragraph(NOTE, l + 20, y + 10, r - l - 40, Ui.NOTE, u.k.faint);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == STAR) v.host.browse(Feedback.review(v, a));
        else if (a == 0) v.open(new HelpSheet("trouble"));
        else if (a == 1) v.open(new ReportSheet());
        else if (a == 2) v.host.browse(Feedback.idea());
        else v.host.browse(Feedback.PAGE + "/releases");
    }
}

/** Shows exactly what a report about this phone says, before it goes anywhere. */
final class ReportSheet extends Screen {
    private static final int CRASH = 1, OPEN = 2, COPY = 3, FORGET = 4;
    private static final String INTRO = "The form asks what happened. This is filled in for you, so that the fault can be found:";
    private boolean with = true;
    private String crash;

    @Override String title() { return "Report a problem"; }

    @Override String help() { return "feedback"; }

    @Override void shown() { crash = Feedback.crash(v.getContext()); }

    private String text() { return Feedback.report(v, with); }

    /** The report in rows that fit. Places in the code have no spaces, so they are cut where the room ends. */
    private List<String> rows(float room) {
        List<String> l = new ArrayList<>();
        for (String q : text().split("\n")) {
            if (q.trim().isEmpty()) { l.add(""); continue; }
            for (String w : v.u.wrap(q, room, Ui.NOTE)) {
                while (v.u.width(w, Ui.NOTE) > room && w.length() > 8) {
                    int n = w.length();
                    while (n > 8 && v.u.width(w.substring(0, n), Ui.NOTE) > room) n--;
                    l.add(w.substring(0, n));
                    w = w.substring(n);
                }
                l.add(w);
            }
        }
        return l;
    }

    @Override float height(float width) {
        float h = v.u.wrap(INTRO, width - 40, Ui.BODY).size() * v.u.lineHeight(Ui.BODY) + 12 + (crash != null ? 58 : 0) + 24 + 12 + 40 + 16;
        return h + rows(width - 64).size() * v.u.lineHeight(Ui.NOTE) + (crash != null ? 48 : 0);
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20; r -= 20;
        float y = u.paragraph(INTRO, l, t, r - l, Ui.BODY, u.k.soft) + 12;
        if (crash != null) {
            u.text("Include the last crash", l, y + 20, Ui.BODY, u.k.on, Ui.LEFT, r - l - 60);
            u.text("Only places in the code, no names", l, y + 39, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 60);
            u.toggle(CRASH, 0, r, y + 28, with);
            u.hit(CRASH, 0, 0, l, y, r, y + 58);
            y += 58;
        }
        u.button(OPEN, 0, r - 136, y, r, y + 40, "Open the form", null, Ui.FILLED, true);
        u.button(COPY, 0, l, y, l + 100, y + 40, "Copy", "copy", Ui.OUTLINED, true);
        y += 52;
        List<String> rows = rows(r - l - 24);
        float line = u.lineHeight(Ui.NOTE);
        u.round(l, y, r, y + 24 + rows.size() * line, 12, u.k.high);
        y += 12;
        for (String q : rows) { u.text(q, l + 12, y + line / 2, Ui.NOTE, u.k.soft, Ui.LEFT); y += line; }
        if (crash != null) u.button(FORGET, 0, l - 8, y + 16, l + 150, y + 52, "Delete this crash", null, Ui.PLAIN, true);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case CRASH: with = !with; break;
            case OPEN: v.host.browse(Feedback.problem(v, with)); break;
            case COPY: v.host.copy(text()); v.say("Copied. You can paste it anywhere."); break;
            case FORGET: Feedback.forget(v.getContext()); crash = null; break;
            default:
        }
        v.invalidate();
    }
}
