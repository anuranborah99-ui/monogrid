package app.monogrid;

import java.io.IOException;
import java.io.OutputStream;

/** Offline render to a 24-bit stereo WAV. */
final class Wav {
    interface Progress { boolean update(float done); }

    private Wav() {}

    /**
     * @param scene scene to loop, or -1 for the song
     * @param stem one track on its own, or -1 for the full mix
     * @return false if cancelled
     */
    static boolean write(Project p, int scene, int repeats, int stem, OutputStream out, Progress cb) throws IOException {
        double ticks = scene < 0 ? p.songBars() * (double) Project.BAR : p.sceneSteps(scene) * (double) Project.TICKS * repeats;
        int body = (int) Math.round(ticks / Engine.perFrame(p.bpm)), total = body + Synth.SR * 3; // room for echoes to ring out
        Engine e = new Engine(p, 1);
        e.stem = stem;
        if (scene < 0) { e.song = true; e.loop = false; } else e.launchScene(scene);
        header(out, total);
        e.start();
        float[] f = new float[Engine.BLOCK * 8];
        byte[] b = new byte[f.length * 3];
        int n = f.length / 2;
        for (int at = 0; at < total; at += n) {
            if (at >= body && e.isPlaying()) e.stop();
            n = Math.min(f.length / 2, (at < body ? body : total) - at);
            e.render(f, n);
            for (int i = 0; i < n; i++) {
                float fade = Math.min(1, (total - at - i) / (Synth.SR * 0.5f));
                for (int c = 0; c < 2; c++) {
                    int s = Math.round(f[i * 2 + c] * fade * 8388607), k = i * 6 + c * 3;
                    b[k] = (byte) s;
                    b[k + 1] = (byte) (s >> 8);
                    b[k + 2] = (byte) (s >> 16);
                }
            }
            out.write(b, 0, n * 6);
            if (cb != null && !cb.update(at / (float) total)) return false;
        }
        return true;
    }

    private static void header(OutputStream out, int frames) throws IOException {
        int data = frames * 6;
        out.write(new byte[]{'R', 'I', 'F', 'F'});
        le(out, 36 + data, 4);
        out.write(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '});
        le(out, 16, 4);
        le(out, 1, 2);
        le(out, 2, 2);
        le(out, Synth.SR, 4);
        le(out, Synth.SR * 6, 4);
        le(out, 6, 2);
        le(out, 24, 2);
        out.write(new byte[]{'d', 'a', 't', 'a'});
        le(out, data, 4);
    }

    private static void le(OutputStream out, int v, int n) throws IOException {
        for (int i = 0; i < n; i++) out.write(v >> 8 * i);
    }
}
