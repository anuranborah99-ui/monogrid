package app.monogrid;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** WAV files: offline renders of songs, and recordings in and out. */
final class Wav {
    interface Progress { boolean update(float done); }

    private Wav() {}

    /**
     * @param scene scene to loop, or -1 for the song
     * @param stem one track on its own, or -1 for the full mix
     * @return false if cancelled
     */
    static boolean write(Project p, int scene, int repeats, int stem, final OutputStream out, Progress cb) throws IOException {
        header(out, frames(p, scene, repeats), 2);
        final byte[] b = new byte[Engine.BLOCK * 8 * 3];
        return render(p, scene, repeats, stem, new Sink() {
            @Override public void write(float[] x, int n) throws IOException {
                for (int i = 0; i < n * 2; i++) three(b, i * 3, x[i]);
                out.write(b, 0, n * 6);
            }
        }, cb);
    }

    /** Takes stereo sound, n frames at a time. */
    interface Sink { void write(float[] x, int n) throws IOException; }

    private static int body(Project p, int scene, int repeats) {
        double ticks = scene < 0 ? p.songBars() * (double) Project.BAR : p.sceneSteps(scene) * (double) Project.TICKS * repeats;
        return (int) Math.round(ticks / Engine.perFrame(p.bpm));
    }

    /** Length with room for echoes to ring out. */
    private static int frames(Project p, int scene, int repeats) { return body(p, scene, repeats) + Synth.SR * 3; }

    static boolean render(Project p, int scene, int repeats, int stem, Sink out, Progress cb) throws IOException {
        int body = body(p, scene, repeats), total = frames(p, scene, repeats);
        Engine e = new Engine(p, 1);
        e.stem = stem;
        if (scene < 0) { e.song = true; e.loop = false; } else e.launchScene(scene);
        e.start();
        float[] f = new float[Engine.BLOCK * 8];
        int n = f.length / 2;
        for (int at = 0; at < total; at += n) {
            if (at >= body && e.isPlaying()) e.stop();
            n = Math.min(f.length / 2, (at < body ? body : total) - at);
            e.render(f, n);
            for (int i = 0; i < n; i++) {
                float fade = Math.min(1, (total - at - i) / (Synth.SR * 0.5f));
                f[i * 2] *= fade;
                f[i * 2 + 1] *= fade;
            }
            out.write(f, n);
            if (cb != null && !cb.update(at / (float) total)) return false;
        }
        return true;
    }

    /** One sample as three bytes. */
    private static void three(byte[] b, int at, float x) {
        int s = Math.round(Math.max(-1, Math.min(1, x)) * 8388607);
        b[at] = (byte) s;
        b[at + 1] = (byte) (s >> 8);
        b[at + 2] = (byte) (s >> 16);
    }

    /** A recording, whole and as it was made. */
    static void write(Samples.Take t, OutputStream out) throws IOException {
        int channels = t.r == null ? 1 : 2, n = t.l.length;
        header(out, n, channels);
        byte[] b = new byte[3 * channels * 1024];
        for (int at = 0; at < n; ) {
            int m = Math.min(1024, n - at);
            for (int i = 0; i < m; i++) {
                three(b, i * 3 * channels, t.l[at + i]);
                if (channels == 2) three(b, i * 6 + 3, t.r[at + i]);
            }
            out.write(b, 0, m * 3 * channels);
            at += m;
        }
    }

    /** Reads any common WAV file and brings it to our rate. More than two channels: the first two. Longer than a minute: the first minute. */
    static Samples.Take read(InputStream in) throws IOException {
        if (word(in) != 0x46464952) throw new IOException("not a WAV file");
        word(in);
        if (word(in) != 0x45564157) throw new IOException("not a WAV file");
        int kind = 0, channels = 0, rate = 0, bits = 0;
        while (true) {
            int id = word(in);
            long size = word(in) & 0xFFFFFFFFL;
            if (id == 0x20746D66) {
                if (size < 16 || size > 4096) throw new IOException("bad format");
                byte[] f = new byte[(int) (size + (size & 1))];
                full(in, f, f.length);
                kind = half(f, 0);
                channels = half(f, 2);
                rate = half(f, 4) | half(f, 6) << 16;
                bits = half(f, 14);
                if (kind == 0xFFFE && size >= 26) kind = half(f, 24);
                continue;
            }
            if (id != 0x61746164) { skip(in, size + (size & 1)); continue; }
            boolean fine = kind == 1 && (bits == 8 || bits == 16 || bits == 24 || bits == 32) || kind == 3 && (bits == 32 || bits == 64);
            if (!fine || channels < 1 || channels > 32 || rate < 4000 || rate > 768000) throw new IOException("this kind of WAV is not supported");
            int wide = bits / 8, frame = wide * channels;
            long most = Samples.MOST * (long) rate, frames = Math.min(most, size / frame);
            // The size in the file is only a claim: memory grows with what really arrives.
            float[] l = new float[(int) Math.min(frames, 1 << 16)], r = channels > 1 ? new float[l.length] : null;
            byte[] b = new byte[frame * 1024];
            int n = 0;
            while (n < frames) {
                int got = some(in, b, (int) Math.min(1024, frames - n) * frame) / frame;
                if (got == 0) break;
                if (n + got > l.length) {
                    int to = (int) Math.min(frames, l.length * 2L);
                    l = java.util.Arrays.copyOf(l, to);
                    if (r != null) r = java.util.Arrays.copyOf(r, to);
                }
                for (int i = 0; i < got; i++) {
                    l[n + i] = sample(b, i * frame, kind, wide);
                    if (r != null) r[n + i] = sample(b, i * frame + wide, kind, wide);
                }
                n += got;
            }
            if (n < 64) throw new IOException("no sound inside");
            l = Samples.resample(java.util.Arrays.copyOf(l, n), rate);
            if (r != null) r = Samples.resample(java.util.Arrays.copyOf(r, n), rate);
            if (l.length < 64) throw new IOException("too short");
            return new Samples.Take("Recording", l, r);
        }
    }

    /** First channel of a WAV file at its own rate, for wavetables. */
    static float[] raw(byte[] b) throws IOException {
        int f = chunk(b, "fmt "), d = chunk(b, "data");
        if (f < 0 || d < 0 || f + 24 > b.length) throw new IOException("not a WAV file");
        int kind = half(b, f + 8), channels = half(b, f + 10), bits = half(b, f + 22), wide = bits / 8;
        if (kind == 0xFFFE && f + 34 <= b.length) kind = half(b, f + 32);
        boolean fine = kind == 1 && (bits == 8 || bits == 16 || bits == 24 || bits == 32) || kind == 3 && (bits == 32 || bits == 64);
        if (!fine || channels < 1 || channels > 32) throw new IOException("this kind of WAV is not supported");
        long size = Math.min(b.length - d - 8L, (half(b, d + 4) | (long) half(b, d + 6) << 16));
        int n = (int) Math.min(1 << 22, size / (wide * channels));
        if (n < 16) throw new IOException("no sound inside");
        float[] x = new float[n];
        for (int i = 0; i < n; i++) x[i] = sample(b, d + 8 + i * wide * channels, kind, wide);
        return x;
    }

    /** Length of one cycle as written by wavetable editors, or 0 when the file says nothing about it. */
    static int cycle(byte[] b) {
        int c = chunk(b, "clm ");
        if (c < 0 || c + 15 > b.length) return 0;
        int n = 0;
        for (int i = c + 11; i < Math.min(b.length, c + 16) && b[i] >= '0' && b[i] <= '9'; i++) n = n * 10 + b[i] - '0';
        return n >= 64 && n <= 8192 ? n : 0;
    }

    /** Where a part of the file begins, or -1. */
    private static int chunk(byte[] b, String name) {
        if (b.length < 20 || b[0] != 'R' || b[1] != 'I' || b[2] != 'F' || b[8] != 'W') return -1;
        for (long at = 12; at + 8 <= b.length; ) {
            int i = (int) at;
            if (b[i] == name.charAt(0) && b[i + 1] == name.charAt(1) && b[i + 2] == name.charAt(2) && b[i + 3] == name.charAt(3)) return i;
            long n = half(b, i + 4) | (long) half(b, i + 6) << 16;
            at += 8 + n + (n & 1);
        }
        return -1;
    }

    private static float sample(byte[] b, int at, int kind, int wide) {
        if (kind == 3) {
            float x = wide == 4 ? Float.intBitsToFloat(half(b, at) | half(b, at + 2) << 16)
                    : (float) Double.longBitsToDouble((half(b, at) | half(b, at + 2) << 16) & 0xFFFFFFFFL | (long) (half(b, at + 4) | half(b, at + 6) << 16) << 32);
            return x >= -64 && x <= 64 ? x : 0; // also throws out what is not a number
        }
        if (wide == 1) return ((b[at] & 255) - 128) / 128f;
        int v = 0;
        for (int i = 0; i < wide; i++) v |= (b[at + i] & 255) << 8 * (i + 4 - wide);
        return v / 2147483648f;
    }

    private static int half(byte[] b, int at) { return b[at] & 255 | (b[at + 1] & 255) << 8; }

    private static int word(InputStream in) throws IOException {
        byte[] b = new byte[4];
        full(in, b, 4);
        return half(b, 0) | half(b, 2) << 16;
    }

    private static void full(InputStream in, byte[] b, int n) throws IOException { if (some(in, b, n) < n) throw new IOException("the file ends too early"); }

    /** Fills as much as there is. */
    private static int some(InputStream in, byte[] b, int n) throws IOException {
        int at = 0;
        while (at < n) {
            int k = in.read(b, at, n - at);
            if (k < 0) break;
            at += k;
        }
        return at;
    }

    private static void skip(InputStream in, long n) throws IOException {
        while (n > 0) {
            long k = in.skip(n);
            if (k <= 0) { if (in.read() < 0) throw new IOException("the file ends too early"); k = 1; }
            n -= k;
        }
    }

    private static void header(OutputStream out, int frames, int channels) throws IOException {
        int data = frames * 3 * channels;
        out.write(new byte[]{'R', 'I', 'F', 'F'});
        le(out, 36 + data, 4);
        out.write(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '});
        le(out, 16, 4);
        le(out, 1, 2);
        le(out, channels, 2);
        le(out, Synth.SR, 4);
        le(out, Synth.SR * 3 * channels, 4);
        le(out, 3 * channels, 2);
        le(out, 24, 2);
        out.write(new byte[]{'d', 'a', 't', 'a'});
        le(out, data, 4);
    }

    private static void le(OutputStream out, int v, int n) throws IOException {
        for (int i = 0; i < n; i++) out.write(v >> 8 * i);
    }
}
