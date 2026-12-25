package app.monogrid;

/** Takes a stream of MIDI bytes apart, however it was cut into packets. Anything unknown or broken is skipped. */
final class MidiParser {
    /** What came in. at: when it happened, in nanoseconds of the system clock. channel 0 to 15. */
    interface Listener {
        void note(int channel, int key, int velocity, long at);
        void control(int channel, int number, int value);
        /** -8192 to 8191. */
        void bend(int channel, int amount);
        void clock(long at);
        void start();
        void resume();
        void stop();
        /** Song position in steps (sixteenth notes). */
        void position(int steps);
    }

    private static final int NONE = 0, SKIP = -1;
    private final Listener to;
    /** Message being put together: its first byte, NONE while waiting for one, or SKIP inside something not understood. */
    private int status = NONE, first = -1;

    MidiParser(Listener to) { this.to = to; }

    void take(byte[] m, int offset, int count, long at) {
        for (int i = Math.max(0, offset); i < Math.min(m.length, offset + count); i++) {
            int b = m[i] & 255;
            if (b >= 0xF8) { // these may stand anywhere, even inside other messages
                if (b == 0xF8) to.clock(at);
                else if (b == 0xFA) to.start();
                else if (b == 0xFB) to.resume();
                else if (b == 0xFC) to.stop();
            } else if (b >= 0x80) {
                status = b < 0xF0 || b == 0xF2 ? b : SKIP;
                first = -1;
            } else if (status > 0) data(b, at);
        }
    }

    private void data(int b, long at) {
        int kind = status & 0xF0, channel = status & 15;
        if (kind == 0xC0 || kind == 0xD0) return; // one data byte, not used
        if (first < 0) { first = b; return; }
        int a = first;
        first = -1;
        switch (kind) {
            case 0x80: to.note(channel, a, 0, at); break;
            case 0x90: to.note(channel, a, b, at); break;
            case 0xB0: to.control(channel, a, b); break;
            case 0xE0: to.bend(channel, (a | b << 7) - 8192); break;
            case 0xF0: to.position(a | b << 7); status = SKIP; break;
            default:
        }
    }
}
