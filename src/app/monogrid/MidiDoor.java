package app.monogrid;

import android.media.midi.MidiDeviceService;
import android.media.midi.MidiDeviceStatus;
import android.media.midi.MidiReceiver;
import java.io.IOException;

/** Lets other music apps on the phone play Monogrid and be played by it. Only the system may open it, and it does nothing while Monogrid is closed. */
public final class MidiDoor extends MidiDeviceService {
    private MidiLink.In in;
    private MidiLink made;
    static volatile MidiReceiver open;

    private final MidiReceiver receiver = new MidiReceiver() {
        @Override public void onSend(byte[] m, int offset, int count, long at) throws IOException {
            MidiLink l = MidiLink.current;
            if (l == null) return;
            if (made != l) { made = l; in = l.new In(); }
            in.onSend(m, offset, count, at);
        }
    };

    @Override public MidiReceiver[] onGetInputPortReceivers() { return new MidiReceiver[]{receiver}; }

    @Override public void onDeviceStatusChanged(MidiDeviceStatus s) {
        open = s.getOutputPortOpenCount(0) > 0 || s.isInputPortOpen(0) ? getOutputPortReceivers()[0] : null;
        MidiLink l = MidiLink.current;
        if (l != null) l.door(open);
    }

    @Override public void onClose() { open = null; MidiLink l = MidiLink.current; if (l != null) l.door(null); }
}
