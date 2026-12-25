package app.monogrid;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.os.Process;

/** Feeds the engine to the phone's low-latency output, and sleeps when there is nothing to hear. */
final class AudioOut extends Thread {
    private final Engine engine;
    private final int burst;
    private final Object lock = new Object();
    private final AudioTimestamp stamp = new AudioTimestamp();
    private volatile boolean foreground, quit;
    private volatile AudioTrack track;
    private volatile long base;

    AudioOut(Engine engine, int burst) {
        super("audio");
        this.engine = engine;
        this.burst = Math.max(96, Math.min(1024, burst));
    }

    void setForeground(boolean on) { synchronized (lock) { foreground = on; lock.notifyAll(); } }

    /** Call after start() or tap(), in case the output is asleep. */
    void wake() { synchronized (lock) { lock.notifyAll(); } }

    void quit() { synchronized (lock) { quit = true; lock.notifyAll(); } }

    /** Engine frame leaving the speaker now. Any thread. */
    long heardFrame() { return heardFrame(System.nanoTime()); }

    /** Engine frame that leaves the speaker at a moment close to now. */
    synchronized long heardFrame(long nanos) {
        return nowFrame() + (nanos - System.nanoTime()) * Engine.SR / 1000000000L;
    }

    /** Moment at which an engine frame leaves the speaker, in nanoseconds of the system clock. */
    synchronized long heardAt(long frame) { return System.nanoTime() + (frame - nowFrame()) * 1000000000L / Engine.SR; }

    private long nowFrame() {
        AudioTrack t = track;
        if (t == null) return engine.framesRendered();
        try {
            long head = t.getPlaybackHeadPosition() & 0xFFFFFFFFL;
            if (t.getTimestamp(stamp)) {
                long at = stamp.framePosition + (System.nanoTime() - stamp.nanoTime) * Engine.SR / 1000000000L;
                if (at <= head && head - at < Engine.SR / 2) return base + at;
            }
            return base + head;
        } catch (IllegalStateException e) {
            return engine.framesRendered();
        }
    }

    private AudioTrack open() {
        AudioFormat format = new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(Engine.SR).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build();
        int min = AudioTrack.getMinBufferSize(Engine.SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT);
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(format).setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(Math.max(min, burst * 8 * 8)).build();
        t.setBufferSizeInFrames(burst * 3);
        base = engine.framesRendered();
        track = t;
        return t;
    }

    @Override public void run() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        } catch (RuntimeException ignored) {
            // Playback still works at normal priority.
        }
        float[] buf = new float[burst * 2];
        AudioTrack t = null;
        boolean running = false;
        int quiet = 0, underruns = 0, away = 0;
        while (!quit) {
            boolean idle = quiet > Engine.SR * 3 && !engine.hasWork();
            // Leaving the app lets echo and reverb ring out for up to two seconds, so that they are not heard at the next start.
            if (!foreground && !engine.stopping() && (!running || quiet > Engine.SR / 10 || away > Engine.SR * 2) || idle) {
                if (running) { t.pause(); running = false; }
                synchronized (lock) {
                    while (!quit && (!foreground && !engine.stopping() || !engine.hasWork() && !engine.stopping())) {
                        try { lock.wait(); } catch (InterruptedException e) { return; }
                    }
                }
                quiet = 0;
                continue;
            }
            try {
                if (t == null) { t = open(); underruns = 0; }
                if (!running) { t.play(); running = true; }
                float top = engine.render(buf, burst);
                away = foreground ? 0 : away + burst;
                quiet = top > 0.0005f ? 0 : quiet + burst;
                int n = t.write(buf, 0, buf.length, AudioTrack.WRITE_BLOCKING);
                if (n < 0) throw new IllegalStateException("write " + n);
                int u = t.getUnderrunCount();
                if (u > underruns) {
                    // The phone could not keep up at this buffer size, so give it one more burst.
                    underruns = u;
                    t.setBufferSizeInFrames(Math.min(t.getBufferCapacityInFrames(), t.getBufferSizeInFrames() + burst));
                }
            } catch (RuntimeException e) {
                // Output went away, for example when headphones changed. Reopen it shortly.
                track = null;
                running = false;
                if (t != null) t.release();
                t = null;
                try { Thread.sleep(100); } catch (InterruptedException i) { return; }
            }
        }
        track = null;
        if (t != null) t.release();
    }
}
