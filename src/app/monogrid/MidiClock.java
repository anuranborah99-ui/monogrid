package app.monogrid;

/**
 * Follows the clock of another device, which ticks 24 times a beat and never quite evenly. Finds the tempo behind the ticks and how far
 * our own playing is off, and gives a tempo that brings both together. Plain arithmetic, so that it can be tested without devices. Any thread.
 */
final class MidiClock {
    private static final int SPAN = 48;
    /** Ticks of our own count per clock tick. */
    static final int STEP = Project.TICKS * 4 / 24;

    private final long[] times = new long[SPAN];
    private int seen;
    private long last;
    /** Position of the last clock tick, in our ticks. */
    private double position = -STEP;

    /** The next clock tick is this position. */
    synchronized void place(double ticks) { position = ticks - STEP; }

    synchronized double position() { return position; }

    /** Notes a clock tick. */
    synchronized void tick(long at, boolean rolling) {
        if (seen > 0 && (at - last > 500000000L || at < last)) seen = 0; // a pause: what was learned before no longer holds
        times[seen++ % SPAN] = at;
        last = at;
        if (rolling) position += STEP;
    }

    /** Has the clock fallen silent? */
    synchronized boolean silent(long now) { return seen == 0 || now - last > 1000000000L; }

    /** Tempo in beats per minute, or 0 while there are too few ticks. A straight line is laid through the last two beats. */
    synchronized double tempo() {
        int n = Math.min(seen, SPAN);
        if (n < 7) return 0;
        double sx = 0, sy = 0, sxx = 0, sxy = 0;
        for (int i = 0; i < n; i++) {
            double x = i, y = times[(seen - n + i) % SPAN] - last;
            sx += x; sy += y; sxx += x * x; sxy += x * y;
        }
        double each = (n * sxy - sx * sy) / (n * sxx - sx * sx);
        double bpm = 60e9 / (each * 24);
        return bpm >= 20 && bpm <= 400 ? bpm : 0;
    }

    /** Tempo to play at so that a difference disappears within about a beat. behind: how many of our ticks we lag. */
    static double pull(double tempo, double behind) { return tempo * (1 + Math.max(-0.08, Math.min(0.08, behind / 96 * 0.6))); }
}
