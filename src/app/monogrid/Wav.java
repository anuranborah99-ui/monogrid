package app.monogrid;

import java.io.IOException;
import java.io.OutputStream;

/** Offline render to a 16-bit stereo WAV. */
final class Wav {
    interface Progress { boolean update(float done); }

    private Wav() {}

    /**
     * @param repeats loops of one pattern, or 0 to render the song chain once
     * @param stem one track on its own, or -1 for the full mix
     * @return false if cancelled
     */
    static boolean write(Project p, float[][] kit, int pattern, int repeats, int stem, OutputStream out, Progress cb)
            throws IOException {
        int steps = repeats == 0 ? p.songSteps() : p.patterns[pattern].length * repeats;
        int body = (int) Math.round(steps * Synth.SR * 15.0 / p.bpm);
        int total = body + Synth.SR * 2; // two seconds for echoes and reverb to ring out
        Engine e = new Engine(p, kit, 1);
        if (repeats == 0) { e.songMode = true; e.loopSong = false; } else e.pattern = pattern;
        e.stem = stem;
        header(out, total);
        e.start();
        float[] f = new float[2048];
        byte[] b = new byte[4096];
        for (int at = 0; at < total; ) {
            int n = Math.min(1024, (at < body ? body : total) - at);
            e.render(f, n);
            at += n;
            if (at >= body && e.isPlaying()) e.stop();
            for (int i = 0; i < n; i++) {
                float fade = Math.min(1, (total - (at - n + i)) / (Synth.SR * 0.3f));
                for (int c = 0; c < 2; c++) {
                    int s = Math.round(f[i * 2 + c] * fade * 32767);
                    b[i * 4 + c * 2] = (byte) s;
                    b[i * 4 + c * 2 + 1] = (byte) (s >> 8);
                }
            }
            out.write(b, 0, n * 4);
            if (!cb.update(at / (float) total)) return false;
        }
        return true;
    }

    private static void header(OutputStream out, int frames) throws IOException {
        int data = frames * 4;
        out.write(new byte[]{'R', 'I', 'F', 'F'});
        le(out, 36 + data, 4);
        out.write(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '});
        le(out, 16, 4);
        le(out, 1, 2);
        le(out, 2, 2);
        le(out, Synth.SR, 4);
        le(out, Synth.SR * 4, 4);
        le(out, 4, 2);
        le(out, 16, 2);
        out.write(new byte[]{'d', 'a', 't', 'a'});
        le(out, data, 4);
    }

    private static void le(OutputStream out, int v, int n) throws IOException {
        for (int i = 0; i < n; i++) out.write(v >> 8 * i);
    }
}
