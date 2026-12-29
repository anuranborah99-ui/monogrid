package app.monogrid;

import android.os.Build;
import java.util.List;

/** Everything that links this app to other gear, apps and files. */
final class ConnectSheet extends Screen {
    private static final int NOTES = 1, CHANNEL = 2, CLOCK_IN = 3, CLOCK_OUT = 4, PULSE = 5, BACKGROUND = 6, OPEN = 7, SAVE = 8, LIMITS = 9;
    private static final int[] PULSES = {0, 1, 2, 4};
    private static final String[] PULSE_NAMES = {"Off", "Every beat", "Every half beat", "Every step"};
    private static final String[] PULSE_ABOUT = {"Music on both sides, as usual", "One pulse a beat", "Two pulses a beat, as Volca and Pocket Operator expect", "Four pulses a beat, for modular gear"};

    @Override String title() { return "Connections"; }

    @Override String help() { return "connect"; }

    private List<String> names() { return v.midi == null ? new java.util.ArrayList<String>() : v.midi.names(); }

    private static final String NOBODY = "Nothing is connected. Plug a keyboard, a groovebox or a computer into the USB port, or pair Bluetooth MIDI gear first. It shows up here by itself.";

    private float devices(float width) { return names().isEmpty() ? v.u.wrap(NOBODY, width - 40, Ui.BODY).size() * 20 + 6 : names().size() * 30 + 6; }

    @Override float height(float width) { return 28 + devices(width) + 34 + 5 * 58 + 34 + 58 + 34 + 2 * 58 + 58 + 12; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        List<String> names = names();
        float x = l + 20;
        t = head(u, "Connected now", x, t);
        if (names.isEmpty()) u.paragraph(NOBODY, x, t, r - 20 - x, Ui.BODY, u.k.soft);
        for (int i = 0; i < names.size(); i++) { u.dot(x + 5, t + 14 + i * 30, 5, u.k.primary); u.text(names.get(i), x + 22, t + 14 + i * 30, Ui.BODY, u.k.on, Ui.LEFT, r - x - 42); }
        t += devices(r - l);
        t = head(u, "MIDI, over USB, Bluetooth or between apps", x, t + 6);
        t = line(u, NOTES, l, t, r, "Send notes", "Other gear plays what the tracks play", MidiLink.NOTES_OUT);
        t = line(u, CHANNEL, l, t, r, "Channel chooses the track", "Off: a keyboard always plays the chosen track", MidiLink.CHANNELS);
        t = line(u, CLOCK_OUT, l, t, r, "Send clock", "Other gear keeps time with this song", MidiLink.CLOCK_OUT);
        t = line(u, CLOCK_IN, l, t, r, "Follow a clock", following(), MidiLink.CLOCK_IN);
        int p = v.s.prefs.getInt("sync pulse", 0), at = 0;
        for (int i = 0; i < PULSES.length; i++) if (PULSES[i] == p) at = i;
        row(u, PULSE, l, t, r, "Sync pulse on the left side", "For gear with a sync input and no MIDI");
        u.text(PULSE_NAMES[at], r - 42, t + 20, Ui.SMALL, u.k.primary, Ui.RIGHT);
        u.icon("right", r - 28, t + 20, 16, u.k.soft);
        t = head(u, "Together with other apps", x, t + 64);
        t = line(u, BACKGROUND, l, t, r, "Keep sounding in the background", "Music and MIDI go on when you leave the app", Background.FLAG);
        t = head(u, "Files", x, t + 6);
        t = u.row(OPEN, 0, l + 4, t, r - 4, "folder", "Open a file", "Songs, MIDI, sounds, wavetables, ZIP packs", null, false);
        t = u.row(SAVE, 0, l + 4, t, r - 4, "share", "Export", "Sound, single tracks, MIDI or the song itself", null, false);
        u.row(LIMITS, 0, l + 4, t, r - 4, "help", "What works with what", "And what a phone cannot do", null, false);
    }

    private String following() {
        double x = v.midi == null ? 0 : v.midi.following();
        return x > 0 ? "Hearing a clock at " + Math.round(x) + " bpm" : "This song keeps time with other gear";
    }

    private float head(Ui u, String s, float x, float t) { u.text(s, x, t + 10, Ui.SUBHEAD, u.k.soft, Ui.LEFT); return t + 28; }

    private void row(Ui u, int id, float l, float t, float r, String title, String more) {
        if (u.hot(id, 0, 0)) u.round(l + 8, t + 1, r - 8, t + 57, 16, u.k.high);
        u.text(title, l + 20, t + 20, Ui.BODY, u.k.on, Ui.LEFT, r - l - (id == PULSE ? 150 : 100));
        u.text(more, l + 20, t + 39, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - (id == PULSE ? 40 : 100));
        u.hit(id, 0, 0, l, t, r, t + 58);
    }

    private float line(Ui u, int id, float l, float t, float r, String title, String more, String flag) {
        row(u, id, l, t, r, title, more);
        u.toggle(id, 0, r - 20, t + 29, v.s.flag(flag, false));
        return t + 58;
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case NOTES: flip(MidiLink.NOTES_OUT, null); break;
            case CHANNEL: flip(MidiLink.CHANNELS, null); break;
            case CLOCK_OUT: flip(MidiLink.CLOCK_OUT, MidiLink.CLOCK_IN); break;
            case CLOCK_IN: flip(MidiLink.CLOCK_IN, MidiLink.CLOCK_OUT); break;
            case BACKGROUND:
                flip(Background.FLAG, null);
                if (v.s.flag(Background.FLAG, false) && Build.VERSION.SDK_INT >= 33) v.host.allowNotice();
                break;
            case PULSE:
                int now = 0;
                for (int i = 0; i < PULSES.length; i++) if (PULSES[i] == v.s.prefs.getInt("sync pulse", 0)) now = i;
                v.choose("Sync pulse on the left side", PULSE_NAMES, PULSE_ABOUT, null, now, new StudioView.Pick() {
                    @Override public void picked(int i) {
                        v.s.prefs.edit().putInt("sync pulse", PULSES[i]).apply();
                        v.s.engine.pulse = PULSES[i];
                        if (i > 0) v.say("The left side now ticks and the right side has the music. Use a cable, not a speaker.");
                    }
                });
                break;
            case OPEN: v.host.pick(StudioView.PICK_FILES); break;
            case SAVE: v.closeSheet(); v.open(new ExportSheet()); break;
            case LIMITS: v.open(new HelpSheet("connect")); break;
            default:
        }
        v.invalidate();
    }

    /** Two devices that follow each other would drift away together, so following and leading exclude each other. */
    private void flip(String flag, String against) {
        boolean on = !v.s.flag(flag, false);
        v.s.setFlag(flag, on);
        if (on && against != null) v.s.setFlag(against, false);
        if (v.midi != null) v.midi.settings();
    }
}
