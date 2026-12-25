package app.monogrid;

import android.content.Context;
import android.media.midi.MidiDevice;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiManager;
import android.media.midi.MidiOutputPort;
import android.media.midi.MidiReceiver;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Plays the selected track from a MIDI keyboard plugged into the phone. */
final class MidiKeys extends MidiManager.DeviceCallback {
    private final StudioView view;
    private final MidiManager manager;
    private final List<MidiDevice> open = new ArrayList<>();
    private final int[] trackOf = new int[128];

    @SuppressWarnings("deprecation")
    MidiKeys(Context c, StudioView v) {
        view = v;
        manager = c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_MIDI) ? c.getSystemService(MidiManager.class) : null;
        if (manager == null) return;
        manager.registerDeviceCallback(this, v.s.main);
        for (MidiDeviceInfo i : manager.getDevices()) onDeviceAdded(i);
    }

    @Override public void onDeviceAdded(MidiDeviceInfo info) {
        if (info.getOutputPortCount() == 0) return;
        manager.openDevice(info, new MidiManager.OnDeviceOpenedListener() {
            @Override public void onDeviceOpened(MidiDevice d) {
                if (d == null) return;
                open.add(d);
                MidiOutputPort p = d.openOutputPort(0);
                if (p != null) p.connect(receiver);
                view.say("MIDI keyboard connected");
            }
        }, view.s.main);
    }

    private final MidiReceiver receiver = new MidiReceiver() {
        private int status;
        @Override public void onSend(byte[] m, int offset, int count, long at) {
            for (int i = offset, end = offset + count; i < end; ) {
                int b = m[i] & 255;
                if (b >= 0xF8) { i++; continue; }
                if (b >= 0x80) { status = b; i++; if (b >= 0xF0) return; continue; }
                int kind = status & 0xF0;
                if (kind == 0xC0 || kind == 0xD0) { i++; continue; }
                if (i + 1 >= end) return;
                final int key = b, vel = m[i + 1] & 127;
                i += 2;
                if (kind == 0x90 || kind == 0x80) {
                    final boolean on = kind == 0x90 && vel > 0;
                    view.s.main.post(new Runnable() { @Override public void run() { note(key, on ? vel : 0); } });
                }
            }
        }
    };

    private void note(int key, int vel) {
        if (vel > 0) trackOf[key] = view.track;
        int t = trackOf[key];
        if (t >= view.project().tracks.length) return;
        int k = view.project().tracks[t].drums() ? key % 12 % Params.PADS : key;
        if (vel > 0) view.press(t, k, vel / 127f, 0); else view.lift(t, k);
    }

    void close() {
        if (manager != null) manager.unregisterDeviceCallback(this);
        for (MidiDevice d : open) try { d.close(); } catch (IOException ignored) { }
    }
}
