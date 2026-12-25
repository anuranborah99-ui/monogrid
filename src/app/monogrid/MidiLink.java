package app.monogrid;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.midi.MidiDevice;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiInputPort;
import android.media.midi.MidiManager;
import android.media.midi.MidiOutputPort;
import android.media.midi.MidiReceiver;
import android.os.Bundle;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Notes, knobs and clock to and from everything that speaks MIDI: keyboards, grooveboxes and computers on USB, Bluetooth gear that is
 * paired already, and other music apps on the phone. Notes go straight to the engine. Everything that changes the song waits for the screen thread.
 */
final class MidiLink extends MidiManager.DeviceCallback {
    /** What the person can switch, also the names under which it is stored. */
    static final String CLOCK_IN = "midi clock in", CLOCK_OUT = "midi clock out", NOTES_OUT = "midi notes out", CHANNELS = "midi channels";
    /** Knob numbers of master controls start here, those of tracks at 0. */
    static final int MASTER = 10000;
    private static final int MOD = 1, VOLUME = 7, PAN = 10, SUSTAIN = 64, RESONANCE = 71, CUTOFF = 74, REVERB = 91, ECHO = 94, SILENCE = 120, NOTES_OFF = 123;
    private static final String VENDOR = "Monogrid";

    /** The link of the running app, for {@link MidiDoor}. */
    static volatile MidiLink current;

    /** One connected device. */
    private static final class Peer {
        MidiDevice device;
        final List<MidiOutputPort> from = new ArrayList<>();
        final List<MidiInputPort> to = new ArrayList<>();
        String name;
    }

    private final StudioView view;
    private final AudioOut audio;
    private final Engine engine;
    private final MidiManager manager;
    private final Map<Integer, Peer> peers = new LinkedHashMap<>();
    /** Where messages for others go. Replaced as a whole. */
    private volatile MidiReceiver[] receivers = new MidiReceiver[0];
    private volatile MidiReceiver door;
    /** Nothing comes in or goes out while the app is out of sight and may not sound. */
    private volatile boolean asleep;
    private volatile boolean clockIn, channels, clockOut, notesOut;
    private volatile Sender sender;
    /** Knob number to control. */
    private final Map<Integer, Integer> learned = new LinkedHashMap<>();
    private StudioView.Pick learning;
    private long changedAt;

    MidiLink(Context c, StudioView v, AudioOut a) {
        view = v;
        audio = a;
        engine = v.s.engine;
        manager = c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_MIDI) ? c.getSystemService(MidiManager.class) : null;
        try {
            JSONObject o = new JSONObject(v.s.prefs.getString("midi knobs", "{}"));
            for (java.util.Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); learned.put(Integer.parseInt(k), o.getInt(k)); }
        } catch (JSONException | NumberFormatException e) { learned.clear(); }
        settings();
        current = this;
        door = MidiDoor.open;
        routes();
        if (manager == null) return;
        listen();
        for (MidiDeviceInfo i : devices()) onDeviceAdded(i);
    }

    @SuppressWarnings("deprecation")
    private void listen() { manager.registerDeviceCallback(this, view.s.main); }

    @SuppressWarnings("deprecation")
    private MidiDeviceInfo[] devices() { return manager.getDevices(); }

    boolean possible() { return manager != null; }

    /** Names of what is connected now. */
    List<String> names() {
        List<String> l = new ArrayList<>();
        for (Peer p : peers.values()) if (p.device != null) l.add(p.name + (p.from.isEmpty() ? ", listens" : p.to.isEmpty() ? ", plays" : ""));
        if (door != null) l.add("Another app on this phone");
        return l;
    }

    boolean connected() { return !names().isEmpty(); }

    /** Takes over the switches after one of them was changed. */
    void settings() {
        clockIn = view.s.flag(CLOCK_IN, false);
        boolean out = view.s.flag(CLOCK_OUT, false);
        if (out && !clockOut) engine.join = true;
        clockOut = out;
        notesOut = view.s.flag(NOTES_OUT, false);
        channels = view.s.flag(CHANNELS, false);
        if (!clockIn) engine.follow = 0;
        engine.pulse = view.s.prefs.getInt("sync pulse", 0);
        routes();
    }

    // ---- devices ----

    @Override public void onDeviceAdded(final MidiDeviceInfo info) {
        final Bundle about = info.getProperties();
        if (VENDOR.equals(about.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER)) && info.getType() == MidiDeviceInfo.TYPE_VIRTUAL) return; // our own door
        if (peers.containsKey(info.getId())) return;
        final Peer p = new Peer();
        String n = about.getString(MidiDeviceInfo.PROPERTY_NAME);
        if (n == null || n.isEmpty()) n = about.getString(MidiDeviceInfo.PROPERTY_PRODUCT);
        p.name = n == null || n.isEmpty() ? "MIDI device" : Library.name(n);
        peers.put(info.getId(), p);
        manager.openDevice(info, new MidiManager.OnDeviceOpenedListener() {
            @Override public void onDeviceOpened(MidiDevice d) {
                if (d == null || peers.get(info.getId()) != p) { shut(d); peers.remove(info.getId()); return; }
                p.device = d;
                for (int i = 0; i < Math.min(16, info.getOutputPortCount()); i++) {
                    MidiOutputPort o = d.openOutputPort(i);
                    if (o != null) { o.connect(new In()); p.from.add(o); }
                }
                for (int i = 0; i < Math.min(1, info.getInputPortCount()); i++) { // more ports would play every note more than once
                    MidiInputPort o = d.openInputPort(i);
                    if (o != null) p.to.add(o);
                }
                routes();
                view.say(p.name + " is connected");
            }
        }, view.s.main);
    }

    @Override public void onDeviceRemoved(MidiDeviceInfo info) {
        Peer p = peers.remove(info.getId());
        if (p == null) return;
        close(p);
        routes();
        quiet();
        view.say(p.name + " is gone");
    }

    private static void shut(java.io.Closeable c) { if (c != null) try { c.close(); } catch (IOException ignored) { } }

    private static void close(Peer p) {
        for (MidiOutputPort o : p.from) shut(o);
        for (MidiInputPort o : p.to) shut(o);
        shut(p.device);
    }

    /** Another app opened or closed its way to us. to: where our notes go, or null. */
    void door(MidiReceiver to) {
        door = to;
        if (to == null) quiet();
        view.s.main.post(new Runnable() { @Override public void run() { routes(); view.invalidate(); } });
    }

    /** Collects everyone who listens, and starts or ends the thread that serves them. */
    private void routes() {
        List<MidiReceiver> l = new ArrayList<>();
        for (Peer p : peers.values()) l.addAll(p.to);
        MidiReceiver d = door;
        if (d != null) l.add(d);
        boolean more = false;
        for (MidiReceiver x : l) more |= !Arrays.asList(receivers).contains(x);
        receivers = l.toArray(new MidiReceiver[0]);
        boolean need = !l.isEmpty() && (clockOut || notesOut);
        if (clockOut && more) engine.join = true; // who comes late needs to hear where the song is
        Sender s = sender;
        if (need && s == null) { sender = s = new Sender(); s.start(); }
        else if (!need && s != null) { sender = null; s.end(); }
    }

    void sleep(boolean on) {
        if (on && !asleep) quiet();
        asleep = on;
        if (on) rolling = false;
    }

    void close() {
        if (current == this) current = null;
        if (manager != null) manager.unregisterDeviceCallback(this);
        Sender s = sender;
        sender = null;
        if (s != null) { s.end(); try { s.join(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
        for (Peer p : peers.values()) close(p);
        peers.clear();
        engine.follow = 0;
    }

    // ---- coming in ----

    /** Takes in what one device sends. Every device has its own, so that their messages never mix. */
    final class In extends MidiReceiver {
        private final MidiParser parser = new MidiParser(new Ears(this));
        boolean leads(long at) { if (leader != this && leader != null && at - ledAt < 1000000000L) return false; leader = this; ledAt = at; return true; }
        @Override public void onSend(byte[] m, int offset, int count, long at) { if (current == MidiLink.this && !asleep) parser.take(m, offset, count, at > 0 ? at : System.nanoTime()); }
    }

    private final int[] trackOf = new int[16 * 128], bent = new int[16];
    private final Project.Track[] heldOn = new Project.Track[16 * 128];
    private volatile boolean rolling;
    private volatile Object leader;
    private volatile long ledAt;
    private final boolean[] held = new boolean[16], late = new boolean[16 * 128], down = new boolean[16 * 128];
    private final MidiClock clock = new MidiClock();

    /** Track of a channel: the selected one, or the one with the channel's number. Drums are channel 10, as everywhere. */
    private int track(int channel) {
        if (!channels) return view.track;
        Project.Track[] ks = view.project().tracks;
        if (channel == 9) { for (int i = 0; i < ks.length; i++) if (ks[i].drums()) return i; return -1; }
        return channel > 9 ? channel - 1 : channel;
    }

    /** Channel a track sends on: the counterpart of {@link #track}. */
    static int channel(Project p, int t) { return t < p.tracks.length && p.tracks[t].drums() ? 9 : Math.min(15, t < 9 ? t : t + 1); }

    /** Pad for a key: General MIDI drum notes find the drum they mean, everything else counts up from C. */
    static int pad(Project.Track k, int key) {
        int role = key == 35 || key == 36 ? Drums.KICK : key == 38 || key == 40 ? Drums.SNARE : key == 39 ? Drums.CLAP : key == 42 || key == 44 ? Drums.HAT : key == 46 ? Drums.OPEN : key == 56 ? Drums.PERC : key == 45 ? Drums.TONAL : -1;
        if (role >= 0) for (int i = 0; i < Params.PADS; i++) if (Drums.role(Drums.on(k, i)) == role) return i;
        return key % 12 % Params.PADS;
    }

    /** Notes and knobs are taken from everyone, time only from one device until it falls silent. */
    private final class Ears implements MidiParser.Listener {
        final In in;
        Ears(In in) { this.in = in; }
        @Override public void note(int channel, int key, int velocity, long at) { synchronized (trackOf) { play(channel, key, velocity); } }

        @Override public void control(final int channel, final int number, final int value) {
            if (number == SUSTAIN) { synchronized (trackOf) { sustain(channel, value >= 64); } return; }
            if (number == SILENCE || number == NOTES_OFF) { quiet(); return; }
            if (number < 120) view.s.main.post(new Runnable() { @Override public void run() { turn(channel, number, value / 127f); } });
        }

        @Override public void bend(int channel, int amount) { int t = track(channel); if (bent[channel] != t + 1 && bent[channel] > 0) engine.bend(bent[channel] - 1, 0); bent[channel] = t + 1; if (t >= 0) engine.bend(t, amount / 8192f * 2); }

        @Override public void clock(long at) { if (clockIn && in.leads(at)) follow(at); }

        @Override public void start() { if (clockIn && in.leads(System.nanoTime())) { clock.place(0); rolling = true; play(0); } }

        @Override public void resume() { if (clockIn && in.leads(System.nanoTime())) { rolling = true; play(clock.position() + MidiClock.STEP); } }

        @Override public void stop() { if (clockIn && in.leads(System.nanoTime())) { rolling = false; halt(); } }

        @Override public void position(int steps) { if (clockIn && in.leads(System.nanoTime())) clock.place(steps * (double) Project.TICKS); }
    }

    private void play(int channel, final int key, int velocity) {
        int at = channel * 128 + key;
        if (velocity == 0) {
            down[at] = false;
            if (held[channel]) late[at] = true; else lift(channel, key);
            return;
        }
        late[at] = false;
        lift(channel, key); // also one the pedal still holds, maybe on another track
        final int t = track(channel);
        Project.Track[] ks = view.project().tracks;
        if (t < 0 || t >= ks.length) return;
        down[at] = true;
        trackOf[at] = t + 1;
        heldOn[at] = ks[t];
        final int k = ks[t].drums() ? pad(ks[t], key) : key;
        final float v = velocity / 127f;
        engine.pressFrom(t, k, v);
        audio.wake();
        view.s.main.post(new Runnable() { @Override public void run() { view.heard(t, k, v); } });
    }

    private void lift(int channel, int key) {
        int at = channel * 128 + key;
        int was = trackOf[at] - 1;
        if (was < 0) return;
        trackOf[at] = 0;
        Project.Track[] ks = view.project().tracks;
        for (int i = 0; i < ks.length; i++) if (ks[i] == heldOn[at]) was = i; // tracks may have moved
        final int t = was;
        if (t >= ks.length) return;
        final int k = ks[t].drums() ? pad(ks[t], key) : key;
        engine.liftFrom(t, k);
        view.s.main.post(new Runnable() { @Override public void run() { view.heard(t, k, 0); } });
    }

    private void sustain(int channel, boolean on) {
        held[channel] = on;
        if (on) return;
        for (int k = 0; k < 128; k++) if (late[channel * 128 + k]) { late[channel * 128 + k] = false; if (!down[channel * 128 + k]) lift(channel, k); }
    }

    /** Ends every note from outside. */
    private void quiet() {
        synchronized (trackOf) {
            Arrays.fill(held, false);
            Arrays.fill(late, false);
            Arrays.fill(down, false);
            for (int c = 0; c < 16; c++) for (int k = 0; k < 128; k++) lift(c, k);
        }
        for (int t = 0; t < Project.MAX_TRACKS; t++) engine.bend(t, 0);
    }

    // ---- knobs ----

    /** The next knob that moves on a device is reported. Null stops waiting. */
    void learn(StudioView.Pick then) { learning = then; }

    boolean learning() { return learning != null; }

    /** Knob number that moves a control, or -1. */
    int knob(int control) { for (Map.Entry<Integer, Integer> e : learned.entrySet()) if (e.getValue() == control) return e.getKey(); return -1; }

    void assign(int number, int control) {
        learned.values().removeAll(java.util.Collections.singleton(control));
        if (number >= 0) learned.put(number, control);
        JSONObject o = new JSONObject();
        try { for (Map.Entry<Integer, Integer> e : learned.entrySet()) o.put("" + e.getKey(), e.getValue()); } catch (JSONException e) { return; }
        view.s.prefs.edit().putString("midi knobs", o.toString()).apply();
    }

    /** What a knob moves when nobody chose anything. */
    private static int usual(int number) {
        switch (number) {
            case MOD: return Params.MACRO;
            case VOLUME: return Params.VOLUME;
            case PAN: return Params.PAN;
            case RESONANCE: return Params.FILTER + Params.F_RESONANCE;
            case CUTOFF: return Params.FILTER + Params.F_CUTOFF;
            case REVERB: return Params.SEND_REVERB;
            case ECHO: return Params.SEND_DELAY;
            default: return -1;
        }
    }

    private void turn(int channel, int number, float x) {
        StudioView.Pick l = learning;
        if (l != null) { learning = null; l.picked(number); return; }
        Integer own = learned.get(number);
        int control = own != null ? own : usual(number), t = control >= MASTER ? -1 : track(channel);
        if (control < 0 || control >= MASTER + Params.MASTER_COUNT || control >= Params.COUNT && control < MASTER) return;
        if (t >= view.project().tracks.length) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (now - changedAt > 1500) view.s.snapshot(); // one turn of a knob is one step to undo
        changedAt = now;
        int id = control >= MASTER ? control - MASTER : control;
        if (t < 0) view.setParam(-1, id, id == Params.M_ECHO_TIME ? Math.round(x * (Params.DIVISION.length - 1)) : x);
        else if (Params.stepped(id)) view.setParam(t, id, Params.LOW[id] + x * (Params.HIGH[id] - Params.LOW[id]));
        else view.setParam(t, id, x);
        view.invalidate();
    }

    // ---- following a clock ----

    private void play(final double tick) {
        engine.startTick = Math.max(0, tick);
        view.s.main.post(new Runnable() { @Override public void run() { boolean armed = view.recorder.on; view.setPlaying(false); engine.startTick = Math.max(0, tick); view.recorder.on = armed; view.setPlaying(true); } });
    }

    private void halt() { view.s.main.post(new Runnable() { @Override public void run() { view.setPlaying(false); } }); }

    private void follow(long at) {
        clock.tick(at, rolling);
        double bpm = clock.tempo();
        if (bpm == 0) return;
        double here = engine.isPlaying() ? engine.tickAt(audio.heardFrame(at)) : -1;
        double behind = here < 0 || !rolling ? 0 : clock.position() - here;
        // A song that loops is a whole number of bars away: only the place inside the bar matters.
        behind -= Math.rint(behind / Project.BAR) * Project.BAR;
        engine.follow = MidiClock.pull(bpm, behind);
    }

    /** Tempo of the clock that is being followed, or 0. */
    double following() {
        if (!clockIn) return 0;
        if (clock.silent(System.nanoTime())) { engine.follow = 0; return 0; }
        return clock.tempo();
    }

    // ---- going out ----

    /** Sends notes and clock. The system delivers each message at the moment its sound leaves the speaker. */
    private final class Sender extends Thread {
        private long latest;
        private boolean sounding;
        private final Engine.Outbox box = new Engine.Outbox();
        private final int[] playing = new int[16 * 128];
        private final byte[] m = new byte[3];
        private volatile boolean end;

        /** Starts collecting at once, so that a start pressed right away is not missed. */
        Sender() {
            super("midi out");
            setDaemon(true);
            box.reader = this;
            engine.outbox = box;
        }

        void end() { end = true; LockSupport.unpark(this); }

        @Override public void run() {
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO); } catch (RuntimeException ignored) { }
            long[] e = new long[5];
            while (!end) {
                long offset = Long.MIN_VALUE;
                while (box.next(e)) {
                    if (offset == Long.MIN_VALUE) offset = audio.heardAt(e[0]) - e[0] * 1000000000L / Engine.SR; // one measurement for all that came together
                    message(e, e[0] * 1000000000L / Engine.SR + offset);
                }
                if (!notesOut && sounding) { sounding = false; for (int c = 0; c < 16; c++) off(c, Math.max(System.nanoTime(), latest + 1)); }
                LockSupport.park(this);
            }
            if (engine.outbox == box) engine.outbox = null;
            for (int c = 0; c < 16; c++) off(c, Math.max(System.nanoTime(), latest + 1));
        }

        private void message(long[] e, long at) {
            int kind = (int) e[1];
            if (kind == Engine.Outbox.NOTE) {
                if (!notesOut) return;
                Project p = view.project();
                int t = (int) e[2], key = (int) e[3], vel = (int) e[4];
                boolean drums = t < p.tracks.length && p.tracks[t].drums();
                int c = channel(p, t);
                if (key < 0) { for (c = 0; c < 16; c++) off(c, at); return; }
                if (drums) {
                    int n = Midi.drum(p.tracks[t], key);
                    send(0x99, n, vel, 3, at);
                    send(0x89, n, 0, 3, at + 60000000L);
                } else if (vel > 0) {
                    sounding = true;
                    if (playing[c * 128 + key]++ > 0) send(0x80 | c, key, 0, 3, at);
                    send(0x90 | c, key, vel, 3, at);
                } else if (playing[c * 128 + key] > 0 && --playing[c * 128 + key] == 0) send(0x80 | c, key, 0, 3, at);
                return;
            }
            if (kind == Engine.Outbox.STOP) for (int c = 0; c < 16; c++) off(c, at);
            if (!clockOut) return;
            if (kind == Engine.Outbox.POSITION) send(0xF2, (int) e[4] & 127, (int) e[4] >> 7 & 127, 3, at);
            else send(kind == Engine.Outbox.CLOCK ? 0xF8 : kind == Engine.Outbox.START ? 0xFA : kind == Engine.Outbox.RESUME ? 0xFB : 0xFC, 0, 0, 1, at);
        }

        /** Ends what still sounds on a channel. */
        private void off(int c, long at) {
            for (int k = 0; k < 128; k++) if (playing[c * 128 + k] > 0) { playing[c * 128 + k] = 0; send(0x80 | c, k, 0, 3, at); }
        }

        private void send(int status, int a, int b, int n, long at) {
            latest = Math.max(latest, at);
            m[0] = (byte) status;
            m[1] = (byte) a;
            m[2] = (byte) b;
            for (MidiReceiver r : receivers) try { r.send(m, 0, n, at); } catch (IOException e) { /* It was just unplugged. The callback cleans up. */ }
        }
    }
}
