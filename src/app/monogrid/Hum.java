package app.monogrid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Turns a phone recording of humming, singing, whistling or beatboxing into notes, and those into a song.
 * Pitch: normalised autocorrelation with a best path through its peaks. Notes: the cheapest way to cut the pitch line into flat
 * pieces. Key, tuning and drift are found together, and so are tempo, bar line and note positions. Slow work: never on the audio thread.
 */
final class Hum {
    static final class Tune {
        /** Ticks and MIDI keys, with the timing and the slides of the voice. */
        Project.Note[] notes = new Project.Note[0];
        /** The same notes put on the beat, without slides. */
        Project.Note[] tidy = new Project.Note[0];
        /** Ticks sung before the first bar line. Those notes stand at the end of the loop. */
        int pickup;
        /** Moment of the first bar line in the recording, in seconds. */
        double from;
        /** Octaves the person moved it by. */
        int up;
        /** 0 to 1, how much of the voice the notes follow, within half a semitone and at the same moment. */
        float match;
        /** Loop length, whole bars, 16 to 128. */
        int steps = 16;
        int bpm = 120, key, scale = 4;
        /** Harmony that fits the tune, for the whole loop. */
        Project.Chord[] chords = new Project.Chord[0];
        /** 0 to 1, how much the result can be trusted. */
        float sure;
        /** Pitch in MIDI per 10 ms, NaN where silent, for drawing. */
        float[] line = new float[0];
    }

    private static final int T = Project.TICKS, RATE = 12000, HOP = 120, LOW = 4, HIGH = 176, FFT = 512;
    private static final double FRAME = .01;

    private Hum() {}

    // ---- signal ----

    /** Input meter: 0 at -60 dB, 1 at full scale. */
    static float level(float[] mono, int from, int to) {
        double sum = 0;
        from = Math.max(0, from);
        to = Math.min(mono.length, to);
        if (to <= from) return 0;
        for (int i = from; i < to; i++) sum += mono[i] * mono[i];
        double db = 10 * Math.log10(2 * sum / (to - from) + 1e-12);
        return (float) Math.max(0, Math.min(1, 1 + db / 60));
    }

    /** A broken recording must not break the rest. */
    private static float real(float x) { return x > -8 && x < 8 ? x : 0; }

    /** A quarter of the sample rate, without rumble and without anything above 5 kHz. */
    private static float[] quarter(float[] in, int length) {
        int taps = 48;
        float[] h = new float[taps];
        double sum = 0;
        for (int i = 0; i < taps; i++) {
            double x = i - (taps - 1) / 2.0, a = 2 * Math.PI * 5000 / Synth.SR * x;
            h[i] = (float) (Math.sin(a) / a * (.5 - .5 * Math.cos(2 * Math.PI * (i + .5) / taps)));
            sum += h[i];
        }
        float[] out = new float[length / 4];
        double w = 2 * Math.PI * 62 / RATE, c = Math.cos(w), al = Math.sin(w) / 1.414, a0 = 1 + al, b0 = (1 + c) / 2 / a0, a1 = -2 * c / a0, a2 = (1 - al) / a0;
        double x1 = 0, x2 = 0, y1 = 0, y2 = 0;
        for (int i = 0; i < out.length; i++) {
            double x = 0;
            int at = i * 4 - taps / 2;
            for (int k = Math.max(0, -at); k < taps && at + k < length; k++) x += real(in[at + k]) * h[k];
            x /= sum;
            double y = b0 * (x - 2 * x1 + x2) - a1 * y1 - a2 * y2;
            x2 = x1; x1 = x; y2 = y1; y1 = y;
            out[i] = (float) y;
        }
        return out;
    }

    private static void fft(float[] re, float[] im, boolean back) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) { float x = re[i]; re[i] = re[j]; re[j] = x; x = im[i]; im[i] = im[j]; im[j] = x; }
        }
        for (int size = 2; size <= n; size <<= 1) {
            double w = 2 * Math.PI / size * (back ? 1 : -1);
            int half = size / 2;
            float sr = (float) Math.cos(w), si = (float) Math.sin(w), cr = 1, ci = 0;
            for (int k = 0; k < half; k++) {
                for (int i = k; i < n; i += size) {
                    int j = i + half;
                    float a = re[j] * cr - im[j] * ci, b = re[j] * ci + im[j] * cr;
                    re[j] = re[i] - a; im[j] = im[i] - b; re[i] += a; im[i] += b;
                }
                float next = cr * sr - ci * si;
                ci = cr * si + ci * sr;
                cr = next;
            }
        }
    }

    /** Learns the room (hiss, fans, mains hum) from the quietest moments and takes it away. */
    private static float[] clean(float[] x) {
        int hop = FFT / 4, n = x.length / hop + 4, bins = FFT / 2 + 1;
        float[][] re = new float[n][FFT], im = new float[n][FFT];
        float[] win = new float[FFT];
        for (int i = 0; i < FFT; i++) win[i] = (float) Math.sin(Math.PI * (i + .5) / FFT);
        final double[] power = new double[n];
        List<Integer> order = new ArrayList<>();
        for (int f = 0; f < n; f++) {
            int at = (f - 3) * hop;
            for (int i = 0; i < FFT; i++) if (at + i >= 0 && at + i < x.length) { re[f][i] = x[at + i] * win[i]; power[f] += re[f][i] * re[f][i]; }
            fft(re[f], im[f], false);
            if (at >= 0 && at + FFT <= x.length && power[f] > 1e-9) order.add(f);
        }
        if (order.size() < 40) return x;
        Collections.sort(order, new Comparator<Integer>() { @Override public int compare(Integer a, Integer b) { return Double.compare(power[a], power[b]); } });
        int quiet = Math.max(8, order.size() / 14);
        // Somebody who never pauses leaves no quiet moment: then nothing can be learned.
        if (power[order.get(quiet)] > power[order.get(order.size() * 3 / 4)] * .16) return x;
        double[] noise = new double[bins];
        for (int k = 0; k < quiet; k++) { int f = order.get(k); for (int b = 0; b < bins; b++) noise[b] += (re[f][b] * re[f][b] + im[f][b] * im[f][b]) / quiet; }
        double[] flat = new double[bins];
        for (int b = 0; b < bins; b++) flat[b] = Math.max(noise[b], (noise[Math.max(0, b - 1)] + noise[b] + noise[Math.min(bins - 1, b + 1)]) / 3);
        float[] out = new float[x.length], gain = new float[bins];
        for (int f = 0; f < n; f++) {
            for (int b = 0; b < bins; b++) {
                double p = re[f][b] * re[f][b] + im[f][b] * im[f][b];
                float g = (float) Math.sqrt(Math.max(.004, 1 - 2.2 * flat[b] / (p + 1e-12)));
                gain[b] = g > gain[b] ? g : gain[b] * .4f + g * .6f; // lets go softly, which avoids chirping
                re[f][b] *= gain[b]; im[f][b] *= gain[b];
                if (b > 0 && b < bins - 1) { re[f][FFT - b] *= gain[b]; im[f][FFT - b] *= gain[b]; }
            }
            fft(re[f], im[f], true);
            int at = (f - 3) * hop;
            for (int i = 0; i < FFT; i++) if (at + i >= 0 && at + i < x.length) out[at + i] += re[f][i] * win[i] / FFT / 2;
        }
        return out;
    }

    // ---- pitch ----

    /** What the recording does every 10 ms. */
    private static final class Track {
        int n;
        /** MIDI pitch or NaN, how periodic, loudness in dB, and how sharply it gets louder here. */
        float[] pitch, clear, db, rise;
        double floor, top;
    }

    private static Track track(float[] x) {
        Track t = new Track();
        int n = t.n = x.length / HOP, cands = 7;
        t.pitch = new float[n]; t.clear = new float[n]; t.db = new float[n]; t.rise = new float[n];
        double[] sq = new double[x.length + 1];
        for (int i = 0; i < x.length; i++) sq[i + 1] = sq[i] + x[i] * x[i];
        for (int f = 0; f < n; f++) {
            int a = Math.max(0, f * HOP - 60), b = Math.min(x.length, f * HOP + 180);
            t.db[f] = (float) (10 * Math.log10((sq[b] - sq[a]) / (b - a) + 1e-10));
        }
        float[] s = t.db.clone();
        Arrays.sort(s);
        t.floor = n == 0 ? -100 : s[n / 20];
        t.top = n == 0 ? -100 : s[Math.min(n - 1, n * 93 / 100)];
        double gate = Math.max(t.top - 27, Math.min(t.floor + 5, t.top - 12));
        float[][] lag = new float[n][cands], score = new float[n][cands];
        float[] r = new float[HIGH + 2];
        int win = 384;
        for (int f = 0; f < n; f++) {
            Arrays.fill(score[f], -1);
            if (t.db[f] < gate - 3) continue;
            int mid = f * HOP + HOP / 2;
            for (int l = LOW - 1; l <= HIGH + 1; l++) {
                int a = Math.max(0, mid - (win + l) / 2), b = Math.min(x.length - l, a + win);
                if (b - a < win / 2) { r[l] = 0; continue; }
                float c = 0, c2 = 0, c3 = 0, c4 = 0;
                int i = a;
                for (; i + 3 < b; i += 4) { c += x[i] * x[i + l]; c2 += x[i + 1] * x[i + 1 + l]; c3 += x[i + 2] * x[i + 2 + l]; c4 += x[i + 3] * x[i + 3 + l]; }
                for (; i < b; i++) c += x[i] * x[i + l];
                r[l] = (float) (2 * (c + c2 + c3 + c4) / (sq[b] - sq[a] + sq[b + l] - sq[a + l] + 1e-9));
            }
            for (int l = LOW; l <= HIGH; l++) {
                if (r[l] < .3f || r[l] < r[l - 1] || r[l] <= r[l + 1]) continue;
                float d = (r[l - 1] - r[l + 1]) / 2 / (r[l - 1] - 2 * r[l] + r[l + 1]), v = Math.min(1, r[l] - (r[l - 1] - r[l + 1]) * d / 4);
                // Every multiple of the true period fits as well: the shortest one wins a tie.
                v -= .035f * (float) (Math.log((l + d) / LOW) / Math.log(2));
                int k = cands - 1;
                if (v <= score[f][k]) continue;
                while (k > 0 && score[f][k - 1] < v) { score[f][k] = score[f][k - 1]; lag[f][k] = lag[f][k - 1]; k--; }
                score[f][k] = v;
                lag[f][k] = l + d;
            }
        }
        // Best path: smooth, few jumps, voiced only where it is periodic and loud enough. State cands is silence.
        double[] cost = new double[cands + 1], next = new double[cands + 1];
        byte[][] from = new byte[n][cands + 1];
        for (int f = 0; f < n; f++) {
            for (int k = 0; k <= cands; k++) {
                double here = k == cands ? .5 : score[f][k] < 0 ? 9 : .93 - score[f][k] + (t.db[f] < gate ? .25 : 0), best = 1e18;
                for (int q = 0; q <= cands; q++) {
                    if (f > 0 && q < cands && score[f - 1][q] < 0) continue;
                    double move = f == 0 || k == cands && q == cands ? 0 : k == cands || q == cands ? .22
                            : Math.min(1.1, 1.6 * Math.abs(Math.log(lag[f][k] / lag[f - 1][q]) / Math.log(2)));
                    if (cost[q] + move < best) { best = cost[q] + move; from[f][k] = (byte) q; }
                }
                next[k] = best + here;
            }
            System.arraycopy(next, 0, cost, 0, cost.length);
        }
        int k = 0;
        for (int q = 1; q <= cands; q++) if (cost[q] < cost[k]) k = q;
        for (int f = n - 1; f >= 0; k = from[f][k], f--) {
            t.pitch[f] = Float.NaN;
            if (k == cands || score[f][k] < 0) continue;
            t.pitch[f] = (float) (69 + 12 * Math.log(RATE / fine(x, sq, f * HOP + HOP / 2, lag[f][k]) / 440) / Math.log(2));
            t.clear[f] = Math.min(1, score[f][k] + .035f * (float) (Math.log(lag[f][k] / LOW) / Math.log(2)));
        }
        // Voiced specks are clicks and lips.
        for (int f = 0; f < n;) {
            int e = f;
            while (e < n && !Float.isNaN(t.pitch[e])) e++;
            if (e - f < 5) for (int i = f; i < e; i++) t.pitch[i] = Float.NaN;
            f = e + 1;
        }
        // A new start is a short dip in loudness: "la la" and "mm mm" on one breath, or the closed mouth of a "t".
        // The upper partials show it best: they go first when the mouth closes, and the room does not fill them in.
        float[] bright = new float[n], deep = new float[n];
        double y1 = 0, y2 = 0;
        for (int f = 0; f < n; f++) {
            double sum = 1e-10, low = 1e-10;
            for (int i = f * HOP; i < (f + 1) * HOP; i++) { y1 += .3 * (x[i] - y1); y2 += .3 * (y1 - y2); low += y2 * y2 / HOP; }
            deep[f] = (float) (10 * Math.log10(low));
            for (int i = Math.max(1, f * HOP - 60); i < Math.min(x.length, f * HOP + 180); i++) sum += (x[i] - .9 * x[i - 1]) * (x[i] - .9 * x[i - 1]) / 240;
            bright[f] = (float) (10 * Math.log10(sum));
        }
        float[] sort = bright.clone();
        Arrays.sort(sort);
        // Clicks of a metronome fill the dips, but not down where the voice is.
        float[] all = dips(t.db, gate - 8), under = dips(deep, gate - 8), high = dips(bright, n == 0 ? 0 : Math.max(sort[n / 20] + 3, sort[n * 93 / 100] - 35));
        for (int f = 0; f < n; f++) {
            all[f] = Math.max(all[f], under[f]);
            float near = 0;
            for (int i = -2; i <= 2; i++) near = Math.max(near, high[Project.range(f + i, 0, n - 1)]);
            t.rise[f] = all[f] == 0 ? 0 : (float) (.4 * all[f] + .6 * near);
        }
        // A trembling voice dips five or six times a second. Only what goes deeper than that is a new start.
        float[] was = t.rise.clone(), near = new float[128];
        for (int f = 0; f < n; f++) {
            if (was[f] == 0) continue;
            int m = 0;
            for (int i = Math.max(0, f - 50); i <= Math.min(n - 1, f + 50) && m < near.length; i++) if (was[i] > .5f && Math.abs(i - f) > 7 && (i == 0 || was[i] >= was[i - 1]) && (i == n - 1 || was[i] > was[i + 1])) near[m++] = was[i];
            if (m < 4) continue;
            Arrays.sort(near, 0, m);
            t.rise[f] = (float) Math.max(0, was[f] - .5 * Math.min(6, near[m / 2]));
        }
        return t;
    }

    /** How deep each short dip of a line in dB is, seen from both sides. */
    private static float[] dips(float[] db, double floor) {
        int n = db.length;
        float[] d = new float[n], out = new float[n];
        for (int f = 0; f < n; f++) {
            double sum = 0;
            for (int i = -2; i <= 2; i++) sum += Math.max(floor, db[Project.range(f + i, 0, n - 1)]) * (3 - Math.abs(i)) / 9;
            d[f] = (float) sum;
        }
        for (int f = 1; f < n - 1; f++) {
            boolean low = true;
            float left = d[f], right = d[f];
            for (int i = 1; i <= 9; i++) {
                float a = d[Math.max(0, f - i)], b = d[Math.min(n - 1, f + i)];
                if (i < 5 && (a < d[f] || b <= d[f])) low = false;
                left = Math.max(left, a);
                right = Math.max(right, b);
            }
            if (low) out[f] = Math.min(right - d[f], left - d[f] + 4);
        }
        return out;
    }

    /** Short periods are only a few samples long: measure several of them at once. */
    private static double fine(float[] x, double[] sq, int mid, double lag) {
        double at = lag;
        for (int many = 2; many * lag < 110; many *= 2) {
            int near = (int) Math.round(at * many), reach = Math.max(1, (int) (lag * .3));
            double top = -2, l = 0;
            double[] r = new double[2 * reach + 3];
            for (int i = 0; i < r.length; i++) r[i] = match(x, sq, mid, near - reach - 1 + i);
            for (int i = 1; i < r.length - 1; i++) if (r[i] > top && r[i] >= r[i - 1] && r[i] > r[i + 1]) {
                top = r[i];
                l = near - reach - 1 + i + (r[i - 1] - r[i + 1]) / 2 / (r[i - 1] - 2 * r[i] + r[i + 1]);
            }
            if (top < .6) break;
            at = l / many;
        }
        return at;
    }

    private static double match(float[] x, double[] sq, int mid, int l) {
        int a = Math.max(0, mid - (256 + l) / 2), b = Math.min(x.length - l, a + 256);
        if (l < 1 || b <= a) return -1;
        double c = 0;
        for (int i = a; i < b; i++) c += x[i] * x[i + l];
        return 2 * c / (sq[b] - sq[a] + sq[b + l] - sq[a + l] + 1e-9);
    }

    // ---- notes ----

    /** A sung note before it is put on a grid: seconds, exact pitch, loudness, and the key it stands for. */
    private static final class Sung {
        double from, to, pitch, db, clear;
        /** Pitch after the singer's own tuning is taken out. */
        double tuned;
        int key, kind;
    }

    /** Dips in dB: what still counts as the singer's own trembling, how many dB more make a new start certain, and what a note costs. */
    private static final double SOFT = 2.5, HARD = 3.5, COST = 7;
    /** The longest note, in seconds, that may be nothing but a slide between two others, and the seconds over which a singer's tempo wanders. */
    private static final double PASS = .15, WANDER = 3;

    /** Cuts the pitch line into notes: every note costs something, and so does every moment away from its pitch. */
    private static List<Sung> cut(Track t) {
        List<Sung> out = new ArrayList<>();
        int n = t.n;
        for (int a = 0; a < n;) {
            if (Float.isNaN(t.pitch[a])) { a++; continue; }
            int e = a, gap = 0;
            for (int i = a; i < n && gap < 4; i++) if (Float.isNaN(t.pitch[i])) gap++; else { gap = 0; e = i + 1; }
            phrase(t, a, e, out);
            a = e + 1;
        }
        // Loudness of a note counts against its neighbours: echoes of the room and breaths go.
        List<Sung> kept = new ArrayList<>();
        double[] db = new double[out.size()];
        for (int i = 0; i < db.length; i++) db[i] = out.get(i).db;
        Arrays.sort(db);
        double usual = db.length == 0 ? 0 : db[db.length * 2 / 3];
        for (int i = 0; i < out.size(); i++) {
            Sung s = out.get(i);
            double len = s.to - s.from;
            if (len < .055 || s.db < usual - 20 || s.clear < .62 || s.db < usual - 12 && (len < .12 || s.clear < .8)) continue;
            kept.add(s);
        }
        return kept;
    }

    /** A voice that slides from one note to the next passes the keys between them. Those are not sung notes. */
    private static void pass(Track t, List<Sung> l) {
        for (int i = 1; i + 1 < l.size(); i++) {
            Sung a = l.get(i - 1), b = l.get(i), c = l.get(i + 1);
            double len = b.to - b.from;
            if (len > PASS || b.from - a.to > .03 || c.from - b.to > .03) continue;
            boolean between = (b.pitch - a.pitch) * (c.pitch - b.pitch) > 0, same = Math.abs(a.pitch - c.pitch) < .5 && Math.abs(b.pitch - a.pitch) < 1.6;
            if (!between && !(same && len < .6 * PASS) || hit(t, b.from) > SOFT + 1 || hit(t, c.from) > SOFT + 1 && !between) continue;
            double mid = between ? (b.from + b.to) / 2 : b.to;
            a.to = c.from = mid;
            l.remove(i--);
        }
    }

    /** The deepest dip in loudness around a moment. */
    private static float hit(Track t, double at) {
        float hit = 0;
        for (int f = (int) (at / FRAME + .5) - 3, k = 0; k < 7; k++, f++) if (f >= 0 && f < t.n) hit = Math.max(hit, t.rise[f]);
        return hit;
    }

    /** Pieces of one held note, split by a wobble rather than by a new start, become one again. */
    private static void join(Track t, List<Sung> l) {
        for (int i = 1; i < l.size(); i++) {
            Sung a = l.get(i - 1), b = l.get(i);
            if (a.key != b.key || b.from - a.to > .045) continue;
            float hit = hit(t, b.from);
            boolean brief = Math.min(a.to - a.from, b.to - b.from) < .2;
            if (hit > (brief ? 6 : 3)) continue;
            a.to = b.to;
            a.db = Math.max(a.db, b.db);
            l.remove(i--);
        }
    }

    private static void phrase(Track t, int a, int e, List<Sung> out) {
        List<Integer> at = new ArrayList<>();
        List<Double> hit = new ArrayList<>();
        for (int f = a; f <= e; f++) {
            boolean edge = f == a || f == e;
            double on = 0;
            if (!edge) {
                float r = t.rise[f];
                boolean top = r > SOFT; // a dip in loudness
                if (top) on = Math.min(1.5, (r - SOFT) / HARD);
                double step = step(t, f, a, e);
                boolean bend = step > .35;
                for (int k = -2; k <= 2 && bend; k++) if (k != 0 && step(t, f + k, a, e) > step) bend = false;
                if (Float.isNaN(t.pitch[f - 1]) && !Float.isNaN(t.pitch[f])) { on = Math.max(on, .5); bend = true; }
                if (!top && !bend) continue;
            }
            at.add(f);
            hit.add(on);
        }
        int n = at.size();
        double[] cost = new double[n], middle = new double[n];
        int[] from = new int[n];
        float[] v = new float[e - a];
        for (int j = 1; j < n; j++) {
            cost[j] = 1e18;
            double inside = 0;
            for (int i = j - 1; i >= 0; i--) {
                int len = at.get(j) - at.get(i), m = 0;
                if (len > 600 && i < j - 1) break;
                for (int f = at.get(i); f < at.get(j); f++) if (!Float.isNaN(t.pitch[f])) v[m++] = t.pitch[f];
                double c = COST, mid = 0;
                if (m > 0) {
                    Arrays.sort(v, 0, m);
                    mid = v[m / 2];
                    for (int k = 0; k < m; k++) c += Math.max(0, Math.min(2, Math.abs(v[k] - mid)) - .15);
                }
                if (len < 9) c += (9 - len) * 1.2;
                c += inside;
                if (cost[i] + c < cost[j]) { cost[j] = cost[i] + c; from[j] = i; middle[j] = mid; }
                inside += hit.get(i) * 14;
            }
        }
        int first = out.size();
        for (int j = n - 1; j > 0; j = from[j]) {
            int x = at.get(from[j]), y = at.get(j), m = 0;
            Sung s = new Sung();
            // The middle of a note tells its pitch: people slide in and let go.
            double w = 0, clear = 0, loud = -200;
            for (int f = x + (y - x) / 4; f < y - (y - x) / 8; f++) if (!Float.isNaN(t.pitch[f])) { v[m++] = t.pitch[f]; clear += t.clear[f]; }
            for (int f = x; f < y; f++) loud = Math.max(loud, t.db[f]);
            if (m == 0) continue;
            Arrays.sort(v, 0, m);
            for (int k = m / 4; k < m - m / 4; k++) { s.pitch += v[k]; w++; }
            s.pitch /= w;
            s.clear = clear / m;
            s.db = loud;
            // The echo of the room does not make a note longer.
            while (y > x + 6 && t.db[y - 1] < loud - 16) y--;
            s.from = x * FRAME;
            s.to = y * FRAME;
            out.add(first, s);
        }
    }

    /** Size of the pitch step at a frame, in semitones. */
    private static double step(Track t, int f, int a, int e) {
        if (f <= a || f >= e) return 0;
        double l = 0, r = 0;
        int nl = 0, nr = 0;
        for (int k = 1; k <= 5; k++) {
            if (f - k >= a && !Float.isNaN(t.pitch[f - k])) { l += t.pitch[f - k]; nl++; }
            if (f + k - 1 < e && !Float.isNaN(t.pitch[f + k - 1])) { r += t.pitch[f + k - 1]; nr++; }
        }
        return nl == 0 || nr == 0 ? 0 : Math.abs(l / nl - r / nr);
    }

    // ---- key ----

    /** Scales a tune may be in, how much proof each one needs, and how it is weighed. */
    private static final int[] MODES = {4, 1, 7, 3, 8, 2};
    private static final double[] PROOF = {0, .15, 2.4, 2.2, 4, 5};
    /** How much each note of a scale belongs, from the home note up. */
    private static final double[] BELONGS = {5, 2, 3.5, 2, 4.5, 2, 1.5};

    /**
     * Finds the scale, how far the singer is from concert pitch and how they drift, all at once: for every scale the cheapest path of
     * the tuning through the notes, where a note far from the scale costs a lot and a sudden change of tuning too.
     */
    private static void key(List<Sung> l, Tune tune) {
        int n = l.size(), size = 141;
        double unit = .05, least = 1e18, closest = 1e18;
        for (int set = 0; set < 12; set++) {
            double[] cost = new double[size], next = new double[size];
            int[][] from = new int[n][size], key = new int[n][size];
            for (int g = 0; g < size; g++) cost[g] = Math.abs(g - 90) <= 10 ? Math.abs(g - 90) * .1 : 1e9;
            for (int i = 0; i < n; i++) {
                Sung s = l.get(i);
                double dt = i == 0 ? 1 : Math.max(.12, s.from - l.get(i - 1).from), loose = .045 * dt, weight = Math.min(1.2, .5 + (s.to - s.from));
                for (int g = 0; g < size; g++) {
                    double best = 1e18;
                    for (int q = Math.max(0, g - 8); q <= Math.min(size - 1, g + 8); q++) {
                        double c = cost[q] + (i == 0 ? q == g ? 0 : 1e9 : (g - q) * (g - q) * unit * unit / loose);
                        if (c < best) { best = c; from[i][g] = q; }
                    }
                    double p = s.pitch - (g - 90) * unit, here = 1e18;
                    int near = (int) Math.floor(p);
                    for (int k = near - 1; k <= near + 2; k++) {
                        double d = Math.abs(p - k), c = weight * Math.min(d * d / .08, 14) + (Theory.fits(k, set, 4) ? 0 : 3);
                        if (c < here) { here = c; key[i][g] = k; }
                    }
                    next[g] = best + here;
                }
                double[] x = cost; cost = next; next = x;
            }
            int g = 0;
            for (int q = 1; q < size; q++) if (cost[q] < cost[g]) g = q;
            double fit = cost[g];
            if (fit > closest + 9) continue;
            closest = Math.min(closest, fit);
            int[] keys = new int[n];
            double[] off = new double[n];
            for (int i = n - 1; i >= 0; i--) { keys[i] = key[i][g]; off[i] = (g - 90) * unit; g = from[i][g]; }
            // Which note of the scale is home?
            double[] w = new double[12];
            double total = 0;
            for (int i = 0; i < n; i++) {
                double len = Math.min(1, l.get(i).to - l.get(i).from) + .1;
                w[Theory.mod(keys[i], 12)] += len;
                total += len;
            }
            int last = Theory.mod(keys[n - 1], 12), first = Theory.mod(keys[0], 12), lowest = 999;
            for (int k : keys) lowest = Math.min(lowest, k);
            for (int m = 0; m < MODES.length; m++) {
                int scale = MODES[m], home = Theory.mod(set + new int[]{0, 9, 7, 2, 5, 4}[m], 12);
                double belong = 0;
                for (int d = 0; d < 7; d++) belong += w[Theory.mod(home + Theory.SCALES[scale][d], 12)] / total * BELONGS[d];
                double c = fit + PROOF[m] - 3.2 * belong;
                c -= last == home ? 2.2 : last == Theory.mod(home + 7, 12) || last == Theory.mod(home + (Theory.dark(scale) ? 3 : 4), 12) ? .9 : 0;
                c -= first == home ? 1.5 : first == Theory.mod(home + 7, 12) || first == Theory.mod(home + (Theory.dark(scale) ? 3 : 4), 12) ? .6 : 0;
                // A raised seventh is what makes a minor tune minor.
                if (scale == 1 && w[Theory.mod(home + 11, 12)] > 0) c -= 1.6;
                if (c < least) {
                    least = c;
                    tune.key = home;
                    tune.scale = scale;
                    for (int i = 0; i < n; i++) { l.get(i).key = keys[i]; l.get(i).tuned = l.get(i).pitch - off[i]; }
                }
            }
        }
        // A tune with the raised seventh only is in the scale named after it.
        boolean raised = false, plain = false;
        for (Sung s : l) { int d = Theory.mod(s.key - tune.key, 12); raised |= d == 11; plain |= d == 10; }
        if (tune.scale == 1 && raised && !plain) tune.scale = 6;
    }

    // ---- rhythm ----

    /** Where notes land: ticks from the first bar line, negative for a pickup. */
    private static final class Grid {
        int[] at;
        double[] bar;
        double bpm, cost = 1e18, step;
        boolean triple;
    }

    /** One reading of the rhythm so far. */
    private static final class Path {
        int at;
        double time, step, cost;
        Path before;
        Path(int at, double time, double step, double cost, Path before) { this.at = at; this.time = time; this.step = step; this.cost = cost; this.before = before; }
    }

    /** Cost of a gap of so many steps between two notes, for songs, beats, and songs in triplets. */
    private static final double[][] GAP = {{6, 2.7, 1.2, 1.8, 1, 4.5, 2.4, 5.5, 2, 6, 4.3, 6, 3, 6, 4.5, 6, 2.8}, {6, 1.5, 1, 2.4, 1.3, 4.5, 2.6, 5, 2.4, 6, 4, 6, 3.4, 6, 4.5, 6, 3.2},
        {6, 1.8, 2.5, 1.3, 4.2, 5, 2.2, 5.5, 5.5, 3.4, 6, 6, 2.8}};

    /** Tempo, bar line and position of every note together. kind: drum per note (0 kick, 1 snare, 2 hat), or null for a tune. */
    private static Grid rhythm(double[] t, double[] len, int[] kind, int bpm) {
        Grid best = new Grid();
        int n = t.length;
        for (int triple = 0; triple < 2; triple++) {
            double from = bpm > 0 ? bpm * .97 : 62, to = bpm > 0 ? bpm * 1.031 : 178;
            for (double b = from; b <= to; b *= bpm > 0 ? 1.01 : 1.02) {
                double oct = Math.log(b / 112) / Math.log(2), start = triple * 3.5 + (bpm > 0 ? Math.abs(b / bpm - 1) * 40 : oct * oct * 5 + Math.max(0, b - 158) * .25);
                int per = triple > 0 ? 3 : 4, bar = per * 4;
                double[] gap = GAP[triple > 0 ? 2 : kind != null ? 1 : 0];
                List<Path> now = new ArrayList<>();
                for (int s = 0; s < bar; s++) {
                    double c = s == 0 ? 0 : s < per ? 5 : s < bar / 2 ? 3 : 1.6;
                    now.add(new Path(s == 0 ? 0 : s - bar, t[0], 60 / b / per, start + c + place(s, per, len[0], kind == null ? -1 : kind[0]), null));
                }
                for (int i = 1; i < n; i++) {
                    List<Path> next = new ArrayList<>();
                    for (Path p : now) {
                        double span = t[i] - p.time;
                        int mid = (int) Math.round(span / p.step);
                        for (int k = Math.max(1, mid - 1); k <= mid + 1; k++) {
                            double off = span - k * p.step, sd = .026 + .015 * Math.min(4, span), c = p.cost + Math.min(12, off * off / 2 / sd / sd);
                            c += k < gap.length ? gap[k] : k % per == 0 ? 3.5 : 6;
                            int at = p.at + k;
                            // Three and three and two: a note that arrives by a dotted step may sit off the beat.
                            c += place(Theory.mod(at, bar), per, len[i], kind == null ? -1 : kind[i]) * (k == 3 && per == 4 ? .4 : 1);
                            // The person speeds up and slows down a little, and the grid goes with them.
                            double step = p.step + (bpm > 0 ? .03 : .1) * off / k;
                            step = Math.max(60 / b / per * (1 - .1), Math.min(60 / b / per * (1 + .1), step));
                            next.add(new Path(at, p.time + k * p.step + .45 * off, step, c, p));
                        }
                    }
                    Collections.sort(next, new Comparator<Path>() { @Override public int compare(Path x, Path y) { return Double.compare(x.cost, y.cost); } });
                    now = new ArrayList<>();
                    for (Path p : next) {
                        boolean twin = false;
                        for (Path q : now) if (q.at == p.at) { twin = true; break; }
                        if (!twin) now.add(p);
                        if (now.size() >= 32) break;
                    }
                }
                Path top = now.get(0);
                for (Path p : now) if (p.cost < top.cost) top = p;
                if (top.cost >= best.cost) continue;
                best.cost = top.cost;
                best.triple = triple > 0;
                best.at = new int[n];
                best.step = 60 / b / per;
                Path p = top;
                for (int i = n - 1; i >= 0; i--, p = p.before) best.at[i] = p.at * 4 * T / per;
                // The tempo that was really kept, from a straight line through all notes.
                double mx = 0, my = 0, xy = 0, xx = 0;
                for (int i = 0; i < n; i++) { mx += best.at[i] / (double) n; my += t[i] / n; }
                for (int i = 0; i < n; i++) { xy += (best.at[i] - mx) * (t[i] - my); xx += (best.at[i] - mx) * (best.at[i] - mx); }
                best.bpm = xx > 0 && xy > 0 ? 60 / (xy / xx * 4 * T) : b;
            }
        }
        if (bpm > 0) best.bpm = bpm;
        return best;
    }

    /** How odd it is for a note to start at this place in the bar. */
    private static double place(int s, int per, double len, int kind) {
        double c = s == 0 ? 0 : s % (2 * per) == 0 ? .25 : s % per == 0 ? .5 : per == 3 ? 1 : s % 2 == 0 ? .9 : 1.45;
        if (kind == 0) return s == 0 ? 0 : s % per == 0 ? (s % (2 * per) == 0 ? .7 : 1.1) : c * 1.1;
        if (kind == 1) return s % per == 0 && s % (2 * per) != 0 ? 0 : s % per == 0 ? 1.8 : c * 1.4;
        if (kind == 2) return c * .5;
        return c * (.6 + Math.min(2.4, 1.6 * len));
    }

    // ---- listening ----

    /** @param bpm tempo the person heard while recording, or 0 to work it out. */
    static Tune listen(float[] mono, int length, int bpm) {
        Tune tune = new Tune();
        length = Math.min(Math.min(length, mono.length), 40 * Synth.SR);
        if (bpm > 0) tune.bpm = Project.range(bpm, Project.MIN_BPM, Project.MAX_BPM);
        float[] raw = quarter(mono, length), x = clean(raw);
        Track t = track(x);
        tune.line = t.pitch;
        // Silence, or a hiss without a shape.
        if (t.n < 20 || t.top < -66) { Arrays.fill(tune.line, Float.NaN); return tune; }
        List<Sung> l = cut(t);
        double voiced = 0;
        for (Sung s : l) voiced += s.to - s.from;
        boolean taps = l.isEmpty() || voiced < .35;
        if (taps) {
            // Tapping or clicking: only the rhythm counts, all on one note.
            l = hits(mono, length);
            if (l.size() < 3) { Arrays.fill(tune.line, Float.NaN); return tune; }
            for (Sung s : l) s.key = 60;
            tune.key = 0;
        } else {
            pass(t, l);
            key(l, tune);
            join(t, l);
        }
        int n = l.size();
        double[] at = new double[n], len = new double[n];
        for (int i = 0; i < n; i++) { at[i] = l.get(i).from; len[i] = (i + 1 < n ? Math.min(l.get(i + 1).from, l.get(i).to + .1) : l.get(i).to) - at[i]; }
        Grid g = rhythm(at, len, null, bpm);
        // What does not fit into the longest loop at this speed is written half as fast, so that nothing sung is lost.
        if (g.at[n - 1] >= Project.MAX_STEPS * T && g.bpm >= 2 * Project.MIN_BPM && bpm == 0) {
            g.bpm /= 2;
            for (int i = 0; i < n; i++) g.at[i] = Math.floorDiv(g.at[i], 2);
        }
        tune.bpm = Project.range((int) Math.round(g.bpm), Project.MIN_BPM, Project.MAX_BPM);
        double tick = 60 / g.bpm / (4 * T), loud = -200;
        for (Sung s : l) loud = Math.max(loud, s.db);
        List<Project.Note> notes = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Sung s = l.get(i);
            int room = i + 1 < n ? g.at[i + 1] - g.at[i] : 16 * T, unit = g.triple ? 32 : T, d = Math.max(unit, (int) Math.round((s.to - s.from) / tick / unit) * unit);
            if (d > room || room - d <= Math.max(unit, room / 3) && s.to > (i + 1 < n ? l.get(i + 1).from : 0) - .14) d = room;
            if (taps) d = Math.min(d, 2 * T);
            notes.add(new Project.Note(g.at[i], d, Project.range(s.key, 0, 127), Project.range((int) Math.round(92 + (s.db - loud) * 1.7), 50, 95)));
        }
        List<Project.Note> sung = exact(t, l, g, notes, taps);
        tune.match = taps ? 0 : match(t, l, sung);
        int first = sung.get(0).at;
        frame(notes, sung, tune);
        // A whole bar may have been put in front.
        tune.from = l.get(0).from - (first + (g.at[0] < 0 && tune.pickup == 0 ? Project.BAR : 0)) * tick;
        tune.chords = harmony(tune.tidy, tune.steps, tune.key, tune.scale, tune.steps, null);
        double clear = 0, mean = 0;
        for (Sung s : l) { clear += s.clear / n; mean += s.db / n; }
        double quiet = Math.min(1, Math.max(0, (mean - t.floor - 3) / 14));
        double odd = g.cost / n, sure;
        if (taps) sure = .45 * Math.max(.1, Math.min(1, 1.6 - odd / 3));
        else sure = Math.max(0, Math.min(1, (clear - .55) / .33)) * (.35 + .65 * Math.min(1, n / 6.0)) * (.15 + .85 * quiet) * Math.max(.4, Math.min(1, 1.6 - odd / 5));
        tune.sure = (float) sure;
        if (sure < .1) { tune.notes = tune.tidy = new Project.Note[0]; tune.chords = new Project.Chord[0]; }
        return tune;
    }

    /** The notes with the voice's own timing, loudness and slides, in the order of the tidy ones. */
    private static List<Project.Note> exact(Track t, List<Sung> l, Grid g, List<Project.Note> tidy, boolean taps) {
        int n = l.size();
        double tick = 60 / g.bpm / (4 * T);
        double[] off = new double[n];
        for (int i = 0; i < n; i++) off[i] = l.get(i).from / tick - g.at[i];
        // Slowly getting faster or slower goes with the beat. Everything quicker than that is how the tune was sung.
        double[] at = new double[n], slow = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0, w = 0;
            for (int k = 0; k < n; k++) { double d = (l.get(k).from - l.get(i).from) / WANDER, x = Math.exp(-d * d / 2); sum += x * off[k]; w += x; }
            slow[i] = sum / w;
            at[i] = l.get(i).from / tick - slow[i];
        }
        List<Project.Note> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Sung s = l.get(i);
            Project.Note m = tidy.get(i).copy();
            m.at = (int) Math.round(at[i]);
            double end = s.to / tick - slow[i];
            if (i + 1 < n) end = l.get(i + 1).from - s.to < .04 ? at[i + 1] : Math.min(end, at[i + 1]);
            m.len = Math.max(6, (int) Math.round(end) - m.at);
            if (taps) m.len = Math.min(m.len, 2 * T);
            else {
                if (Math.abs(s.tuned - s.key) > .65) m.key = Project.range((int) Math.round(s.tuned), 0, 127);
                m.curve = curve(t, s);
            }
            out.add(m);
        }
        return out;
    }

    /** How much of the voice the notes give back, slides included. */
    private static float match(Track t, List<Sung> l, List<Project.Note> notes) {
        int all = 0, good = 0, i = 0;
        for (int f = 0; f < t.n; f++) {
            if (Float.isNaN(t.pitch[f])) continue;
            all++;
            double x = (f + .5) * FRAME;
            while (i + 1 < l.size() && l.get(i + 1).from <= x) i++;
            Sung s = l.get(i);
            Project.Note m = notes.get(i);
            if (x < s.from || x > s.to + .04) continue;
            double at = Math.min(1, (x - s.from) / (s.to - s.from)) * (m.curve.length - 1);
            int k = Math.min(m.curve.length - 2, (int) at);
            double p = m.key + Project.Note.FINE * (m.curve[k] + (m.curve[k + 1] - m.curve[k]) * (at - k));
            if (Math.abs(t.pitch[f] - (s.pitch - s.tuned) - p) < .5) good++;
        }
        return all == 0 ? 0 : good / (float) all;
    }

    /** Slides, scoops and trembling of a note, around the pitch it settles on. */
    private static byte[] curve(Track t, Sung s) {
        int a = (int) Math.round(s.from / FRAME), n = Math.max(2, (int) Math.round((s.to - s.from) / FRAME));
        float[] v = new float[n];
        float last = Float.NaN;
        for (int i = 0; i < n; i++) {
            float p = a + i < t.n ? t.pitch[a + i] : Float.NaN, d = (float) (p - s.pitch);
            if (d == d && Math.abs(d) < 5) last = d;
            v[i] = last;
        }
        for (int i = n - 1; i >= 0; i--) if (v[i] == v[i]) last = v[i]; else v[i] = last == last ? last : 0;
        byte[] out = new byte[Project.range(n / 2, 2, Project.Note.CURVE)];
        for (int i = 0; i < out.length; i++) {
            int at = Math.round(i * (n - 1f) / (out.length - 1));
            float sum = 0;
            for (int k = -1; k <= 1; k++) sum += v[Project.range(at + k, 0, n - 1)] / 3;
            out[i] = (byte) Project.range(Math.round(sum / Project.Note.FINE), -100, 100);
        }
        return out;
    }

    /** Loop length in whole bars, with a pickup moved to the end of the loop, where it leads back into the start. sung: the same notes as they were sung. */
    private static void frame(List<Project.Note> notes, List<Project.Note> sung, Tune tune) {
        int bar = Project.BAR, pickup = 0, end = 0;
        for (Project.Note n : notes) { if (n.at < 0) pickup = Math.max(pickup, -n.at); else end = Math.max(end, n.at + Math.min(n.len, T)); }
        // A note that only just reaches over the bar line is cut there; a new bar needs a new note.
        int bars = Math.max(1, (end + bar - 1) / bar);
        if (pickup > 0 && (bars * bar - end < pickup || bars > 8)) {
            boolean full = bars == 1 || bars == 2 || bars == 4 || bars >= 8;
            if (full && pickup > bar / 2 || bars >= 8) { for (Project.Note n : notes) n.at += bar; for (Project.Note n : sung) n.at += bar; pickup = 0; }
            bars++;
        }
        bars = bars == 3 ? 4 : bars == 5 ? 6 : bars == 7 ? 8 : Math.min(8, bars);
        tune.steps = bars * 16;
        tune.pickup = pickup;
        for (int i = 0; i < sung.size(); i++) {
            Project.Note n = sung.get(i);
            if (notes.get(i).at < 0) n.at = Math.min(n.at, -1) + bars * bar; else n.at = Math.max(0, n.at);
        }
        for (Project.Note n : notes) if (n.at < 0) n.at += bars * bar;
        tune.tidy = loop(notes, bars * bar);
        tune.notes = sung == notes ? tune.tidy : loop(sung, bars * bar);
    }

    /** One note after the other, none beyond the end. */
    private static Project.Note[] loop(List<Project.Note> notes, int end) {
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : notes) if (n.at < end) l.add(n);
        Collections.sort(l);
        for (int i = 0; i < l.size(); i++) l.get(i).len = Math.max(1, Math.min(l.get(i).len, (i + 1 < l.size() ? l.get(i + 1).at : end) - l.get(i).at));
        return l.toArray(new Project.Note[0]);
    }

    // ---- harmony ----

    /** Cost of moving from one chord to another by the distance of their scale steps, and of each step by itself. */
    private static final double[] MOVE = {.7, .3, .55, 0, .15, .2, .35}, BRIGHT = {0, .5, .9, .1, .1, .2, 1.4}, DARK = {0, 1.5, .4, .25, .5, .15, .2};

    /**
     * Chords for a tune, one or two per bar, by dynamic programming over the chords of the scale.
     * period: steps after which the chords come round, a whole part of the tune. avoid: chords to stay away from, for a second version.
     */
    static Project.Chord[] harmony(Project.Note[] notes, int steps, int key, int scale, int period, Project.Chord[] avoid) {
        int n = period / 8;
        double[][] w = new double[n][12];
        boolean raised = false;
        for (Project.Note m : notes) {
            int pc = Theory.mod(m.key, 12);
            raised |= Theory.mod(pc - key, 12) == 11;
            for (int s = 0; s < n * (steps / period); s++) {
                int over = Math.min(m.at + m.len, (s + 1) * 8 * T) - Math.max(m.at, s * 8 * T);
                if (over > 0) w[s % n][pc] += over / (4.0 * T) * (m.at == s * 8 * T ? 1.6 : m.at % (4 * T) == 0 ? 1.2 : .8);
            }
        }
        List<Project.Chord> pool = new ArrayList<>();
        List<Integer> degree = new ArrayList<>();
        for (int d = 0; d < 7; d++) {
            Project.Chord c = Theory.diatonic(d, 3, key, scale, 8);
            if (scale == 6) c = Theory.diatonic(d, 3, key, d == 4 ? 6 : 1, 8);
            if (c.type == Theory.MAJOR || c.type == Theory.MINOR) { pool.add(c); degree.add(d); }
        }
        if (raised && Theory.dark(scale) && scale != 6) { pool.add(new Project.Chord(Theory.mod(key + 7, 12), Theory.MAJOR, 8)); degree.add(4); }
        int k = pool.size();
        double[] own = Theory.dark(scale) ? DARK : BRIGHT;
        double[][] fit = new double[n][k];
        for (int s = 0; s < n; s++) for (int c = 0; c < k; c++) {
            Project.Chord h = pool.get(c);
            for (int pc = 0; pc < 12; pc++) {
                if (w[s][pc] == 0) continue;
                boolean in = Theory.in(h, pc), rub = Theory.in(h, pc + 11) || Theory.in(h, pc + 1);
                fit[s][c] += w[s][pc] * (in ? Theory.mod(pc - h.root, 12) == 7 ? .12 : 0 : rub ? 1.5 : 1);
            }
            fit[s][c] += own[degree.get(c)] * .6;
            if (avoid != null && Theory.at(avoid, s * 8).root == h.root) fit[s][c] += s % 2 == 0 ? .9 : .5;
        }
        double least = 1e18;
        Project.Note last = notes.length == 0 ? null : notes[notes.length - 1];
        boolean rests = last != null && Theory.mod(last.key - key, 12) == 0 && last.at % (4 * T) == 0; // comes home by itself
        int[] best = new int[n];
        for (int first = 0; first < k; first++) {
            double[] cost = new double[k];
            int[][] from = new int[n][k];
            Arrays.fill(cost, 1e9);
            cost[first] = fit[0][first] + (degree.get(first) == 0 ? 0 : avoid != null ? .4 : 1.4);
            for (int s = 1; s < n; s++) {
                double[] next = new double[k];
                for (int c = 0; c < k; c++) {
                    next[c] = 1e18;
                    for (int q = 0; q < k; q++) {
                        double m = q == c ? s % 2 == 1 ? 0 : MOVE[0] : MOVE[Theory.mod(degree.get(c) - degree.get(q), 7)] + (s % 2 == 1 ? 1.5 : 0);
                        if (cost[q] + m < next[c]) { next[c] = cost[q] + m; from[s][c] = q; }
                    }
                    next[c] += fit[s][c];
                }
                cost = next;
            }
            for (int c = 0; c < k; c++) {
                int d = degree.get(c);
                // The end leads back to the start, or rests at home.
                double end = cost[c] + (n <= 2 ? 0 : d == 4 || d == 3 ? 0 : d == 0 ? rests ? -.9 : .3 : d == 6 && Theory.dark(scale) ? 0 : .6);
                if (end >= least) continue;
                least = end;
                for (int s = n - 1, x = c; s >= 0; x = from[s][x], s--) best[s] = x;
            }
        }
        List<Project.Chord> out = new ArrayList<>();
        for (int s = 0; s < n;) {
            int e = s + 1;
            while (e < n && best[e] == best[s] && e - s < 8) e++;
            Project.Chord c = pool.get(best[s]);
            out.add(new Project.Chord(c.root, c.type, (e - s) * 8));
            s = e;
        }
        return out.toArray(new Project.Chord[0]);
    }

    // ---- beatboxing ----

    private static final int[] BAND = {40, 180, 500, 1500, 4500, 8000, 16000};

    /** Every short sharp sound, with its kind: 0 kick, 1 snare, 2 hat, 3 open hat. */
    private static List<Sung> hits(float[] mono, int length) {
        int size = 512, hop = 240, n = Math.max(0, (length - size) / hop), bands = BAND.length - 1;
        double[][] e = new double[n + 1][bands];
        float[] win = new float[size];
        for (int i = 0; i < size; i++) win[i] = (float) (.5 - .5 * Math.cos(2 * Math.PI * (i + .5) / size));
        // Two frames fit into one transform: one real, one imaginary.
        for (int f = 0; f < n; f += 2) {
            float[] re = new float[size], im = new float[size];
            for (int i = 0; i < size; i++) { re[i] = real(mono[f * hop + i]) * win[i]; im[i] = f + 1 < n ? real(mono[(f + 1) * hop + i]) * win[i] : 0; }
            fft(re, im, false);
            for (int b = 1; b < size / 2; b++) {
                double hz = b * (double) Synth.SR / size;
                int k = 0;
                while (k < bands && hz >= BAND[k + 1]) k++;
                if (k == bands) break;
                float ar = re[b] + re[size - b], ai = im[b] - im[size - b], br = im[b] + im[size - b], bi = re[size - b] - re[b];
                e[f][k] += (ar * ar + ai * ai) / 4;
                e[f + 1][k] += (br * br + bi * bi) / 4;
            }
        }
        double[] floor = new double[bands], peak = new double[n], on = new double[n], clear = new double[n];
        for (int b = 0; b < bands; b++) {
            double[] s = new double[n];
            for (int f = 0; f < n; f++) s[f] = e[f][b];
            Arrays.sort(s);
            floor[b] = n == 0 ? 0 : s[n / 5] + 1e-7;
        }
        double top = 0;
        for (int f = 0; f < n; f++) {
            for (int b = 0; b < bands; b++) {
                clear[f] = Math.max(clear[f], e[f][b] / floor[b] / (b == 0 ? 4 : b == 1 ? 2 : 1));
                e[f][b] = Math.max(0, e[f][b] - 1.5 * floor[b]);
                peak[f] += e[f][b];
                double before = 0;
                for (int k = 2; k <= 4; k++) before = Math.max(before, f - k >= 0 ? e[f - k][b] : 0);
                on[f] += Math.max(0, Math.sqrt(e[f][b]) - Math.sqrt(before) * 1.15);
            }
            top = Math.max(top, on[f]);
        }
        double[] sorted = on.clone();
        Arrays.sort(sorted);
        // One slam against the phone must not hide the rest.
        if (n > 0) top = Math.min(top, 2.2 * sorted[Math.max(0, n - 1 - n / 60)]);
        List<Sung> out = new ArrayList<>();
        double noise = 0;
        for (double f : floor) noise += Math.sqrt(f);
        for (int f = 0, last = -99; f < n; f++) {
            if (on[f] < Math.max(top * .1, noise * .9) || Math.max(clear[f], clear[Math.min(n - 1, f + 1)]) < 12) continue;
            boolean best = true;
            for (int k = Math.max(0, f - 9); k <= Math.min(n - 1, f + 9); k++) if (on[k] > on[f] || on[k] == on[f] && k < f) best = false;
            if (!best || f - last < 14) continue;
            last = f;
            double[] sum = new double[bands];
            int end = f;
            double loud = 0;
            for (int k = Math.max(0, f - 1); k < Math.min(n, f + 12); k++) { for (int b = 0; b < bands; b++) sum[b] += e[k][b]; loud = Math.max(loud, peak[k]); }
            while (end < n - 1 && end - f < 80 && Math.max(peak[end], peak[end + 1]) > loud * .04) end++;
            Sung s = new Sung();
            s.from = f * hop / (double) Synth.SR + .004;
            s.to = s.from + (end - f) * hop / (double) Synth.SR;
            s.db = 10 * Math.log10(loud + 1e-9);
            s.kind = kind(sum, s.to - s.from);
            out.add(s);
        }
        return out;
    }

    /** Where sounds begin in a recording: {seconds, loudness, kind} of each. */
    static double[][] strikes(float[] mono) {
        List<Sung> l = hits(mono, mono.length);
        double[][] a = new double[l.size()][];
        for (int i = 0; i < a.length; i++) a[i] = new double[]{l.get(i).from, l.get(i).db, l.get(i).kind};
        return a;
    }

    private static int kind(double[] e, double len) {
        double all = 1e-12;
        for (double x : e) all += x;
        double low = (e[0] + .6 * e[1]) / all, air = (e[4] + e[5]) / all, body = (e[2] + e[3]) / all;
        if (low > .5 || low > .3 && air < .25 && body < .45) return 0;
        if (air > .62 && low < .12 || e[5] / all > .4 && body < .3 && low < .1) return len > .17 ? 3 : 2;
        return low > body && low > air ? 0 : 1;
    }

    private static Grid grid(List<Sung> l, int bpm) {
        int n = l.size();
        double[] t = new double[n], len = new double[n];
        int[] kind = new int[n];
        for (int i = 0; i < n; i++) { t[i] = l.get(i).from; len[i] = .2; kind[i] = Math.min(2, l.get(i).kind); }
        return rhythm(t, len, kind, bpm);
    }

    /** Tempo of a spoken beat, or 0 when there is none. */
    static int beatBpm(float[] mono, int length) {
        List<Sung> l = hits(mono, Math.min(length, mono.length));
        return l.size() < 3 ? 0 : Project.range((int) Math.round(grid(l, 0).bpm), Project.MIN_BPM, Project.MAX_BPM);
    }

    /** Spoken drums: puh, tss, kah. Returns a clip for the pads of this drum track, without notes when nothing was heard. bpm 0: see {@link #beatBpm}. */
    static Project.Clip beat(float[] mono, int length, int bpm, Project.Track drums) {
        List<Sung> l = hits(mono, Math.min(length, mono.length));
        Project.Clip c = new Project.Clip(16);
        if (l.size() < 2) return c;
        Grid g = grid(l, bpm);
        int[] pad = Maker.pads(drums);
        double loud = -200;
        for (Sung s : l) loud = Math.max(loud, s.db);
        List<Project.Note> notes = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) {
            Sung s = l.get(i);
            int key = s.kind == 0 ? pad[0] : s.kind == 1 ? pad[1] : s.kind == 3 && pad[4] >= 0 ? pad[4] : pad[3];
            notes.add(new Project.Note(g.at[i], T / 2, key, Project.range((int) Math.round(96 + (s.db - loud) * 1.6), 40, 98)));
        }
        Tune t = new Tune();
        frame(notes, new ArrayList<Project.Note>(), t);
        c.steps = t.steps;
        c.set(Arrays.asList(t.tidy));
        for (Project.Note n : c.notes) n.len = T / 2;
        return Maker.tidy(c, true);
    }

    // ---- the song ----

    /** The tune as a clip. by 2 writes it twice as fast, for a song that counts twice as fast, by -2 half as fast. */
    static Project.Clip clip(Tune t, int by) {
        int steps = t.steps;
        boolean slow = by == 2 && steps * 2 > Project.MAX_STEPS; // too long to write out: the clip runs at half speed instead
        if (!slow) steps = by == 2 ? steps * 2 : by == -2 ? steps / 2 : steps;
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : t.notes) {
            Project.Note m = n.copy();
            if (!slow && by == 2) { m.at *= 2; m.len *= 2; }
            if (by == -2) { m.at /= 2; m.len = Math.max(3, m.len / 2); }
            l.add(m);
        }
        Project.Clip c = new Project.Clip(steps);
        if (slow) c.speed = 1;
        c.follow = false; // the person sang exactly this
        c.set(l);
        if (steps < 16) c.resize(16);
        return c;
    }

    /** Chords that fit a clip of {@link #clip}, for as long as it lasts. */
    static Project.Chord[] harmony(Project.Clip c, int key, int scale, Project.Chord[] avoid) {
        boolean slow = c.speed == 1;
        Project.Chord[] h = harmony(c.notes, c.steps, key, scale, slow ? c.steps / 2 : c.steps, avoid);
        return slow ? twice(h) : h;
    }

    /** Sounds that can slide and hold a note like a voice, and sounds that stand out next to them. */
    private static final String[] SINGS = {"Mini Lead", "Flute", "Vocal Lead", "Violin", "Pulse Lead", "Saxophone", "Sine Whistle"},
            RINGS = {"Violin", "FM Bell", "Flute", "Glass Pluck", "Wave Pluck", "Music Box", "Saxophone"};

    /** A second instrument for the tune: another melody track of the song, or a new one. -1 when there is no room. */
    static int partner(Project p, int lead, Random r) {
        for (int i = 0; i < p.tracks.length; i++) if (i != lead && p.tracks[i].role == Project.MELODY) return i;
        Project.Track a = p.tracks[lead], b = p.addTrack(Project.MELODY);
        if (b == null) return -1;
        int k = r.nextInt(RINGS.length);
        if (RINGS[k].equals(a.patch)) k = (k + 1) % RINGS.length;
        Patches.load(b, Patches.find(RINGS[k]));
        b.name = "Second voice";
        System.arraycopy(a.p, Params.PATCH_END, b.p, Params.PATCH_END, Params.PAD - Params.PATCH_END);
        a.p[Params.PAN] = .42f;
        b.p[Params.PAN] = .6f;
        b.p[Params.VOLUME] = a.p[Params.VOLUME] * .9f;
        return p.tracks.length - 1;
    }

    /** Part of the tune for another instrument, an octave away. half: 0 the first, third and so on of its phrases, 1 the others, -1 all of it. */
    static Project.Clip part(Project.Clip tune, int half, boolean octave, int softer) {
        Project.Clip c = tune.copy();
        int up = !octave ? 0 : middle(tune) < 70 ? 12 : -12, turn = 0, since = 0, bar = Math.round(Project.BAR * Project.SPEEDS[tune.speed]), end = 0;
        boolean two = tune.steps * T >= 4 * bar;
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) {
            // A phrase ends where the voice rests, or after two bars.
            boolean rest = n.at - end >= bar / 8 && n.at - since >= (two ? bar : bar / 2), full = n.at - since >= (two ? 2 * bar : bar);
            if (n.at > 0 && (rest || full)) { turn++; since = full ? n.at / bar * bar : n.at; }
            end = n.at + n.len;
            if (half >= 0 && turn % 2 != half) continue;
            n.key = Project.range(n.key + up, 0, 127);
            n.vel = Math.max(1, n.vel - softer);
            l.add(n);
        }
        c.set(l);
        return c;
    }

    /** A whole song around the tune in one of the styles. many: the tune goes from one instrument to another and both play it together. */
    static Project build(Tune t, int style, long seed, boolean many) {
        Project p = Styles.make(style, seed);
        Random r = new Random(seed * 7919L + 13);
        p.title = "Hummed tune";
        if (t.notes.length == 0) return p;
        // Half and double time feel the same to a singer but not to a style.
        double off = Math.log(p.bpm / (double) t.bpm) / Math.log(2);
        int by = Math.abs(off - 1) < .3 && off > .6 ? 2 : Math.abs(off + 1) < .3 && off < -.6 ? -2 : 1;
        p.bpm = Project.range(by == 2 ? t.bpm * 2 : by == -2 ? t.bpm / 2 : t.bpm, Project.MIN_BPM, Project.MAX_BPM);
        p.key = t.key;
        p.scale = t.scale;
        Project.Clip tune = clip(t, by);
        boolean slow = tune.speed == 1;
        Project.Chord[] home = harmony(tune, t.key, t.scale, null), away = harmony(tune, t.key, t.scale, home);
        home = rich(home, tune, p, slow);
        away = rich(away, tune, p, slow);
        for (int s = 0; s < 4; s++) p.scenes[s].chords = (s == 2 ? away : home).clone();

        int lead = -1;
        for (int i = 0; i < p.tracks.length; i++) if (p.tracks[i].role == Project.MELODY && lead < 0) lead = i;
        if (lead < 0) return p;
        Project.Track first = p.tracks[lead];
        Project.Clip[] had = first.clips.clone();
        // The sound's own register comes from what the style played on it.
        double centre = middle(had[3] != null ? had[3] : had[2]), mean = middle(tune);
        int up = (int) Math.round((Math.max(62, Math.min(77, centre)) - mean) / 12) * 12 + 12 * t.up;
        for (Project.Note n : tune.notes) n.key = Project.range(n.key + up, 0, 127);
        // A plucked sound cannot hold or slide a note, so a voice needs one that can.
        if (!Arrays.asList(SINGS).contains(first.patch)) Patches.load(first, Patches.find(SINGS[r.nextInt(SINGS.length)]));
        int other = many ? partner(p, lead, r) : -1;
        Project.Track[] ts = p.tracks;

        float[] energy = {.42f, .62f, .7f, .88f};
        long[] own = new long[ts.length];
        for (int i = 0; i < ts.length; i++) own[i] = r.nextLong();
        for (int s = 0; s < 4; s++) for (int i = 0; i < ts.length; i++) {
            Project.Track track = ts[i];
            Project.Clip old = track.clips[s];
            if (i == lead || i == other || old == null) continue;
            if (track.drums()) { retune(track, old, p.scenes[s].chords); continue; }
            if (track.role == Project.MELODY) { track.clips[s] = null; continue; }
            Project.Clip c;
            if (track.role == Project.BASS && i > 0 && track.name.equals("Sub") && ts[i - 1].role == Project.BASS && ts[i - 1].clips[s] != null) {
                c = ts[i - 1].clips[s].copy();
                c.lanes = new Project.Lane[0];
                for (Project.Note n : c.notes) if (n.key - 12 >= 28) n.key -= 12;
            } else {
                boolean busy = track.role == Project.ARP; // leaves the tune its space
                c = Maker.make(new Random(own[i]), p, i, s, p.style, new Maker.Feel(energy[s], (.12f + energy[s] * .8f) * (s == 0 || busy ? .75f : 1), .25f));
                keep(old, c);
            }
            track.clips[s] = c;
        }
        // Every scene has the whole tune, note for note. Only who plays it changes.
        first.clips[0] = other < 0 ? part(tune, -1, false, 14) : null;
        first.clips[1] = part(tune, -1, false, 6);
        first.clips[2] = other < 0 ? tune.copy() : part(tune, 1, false, 4);
        first.clips[3] = tune.copy();
        if (other >= 0) {
            Project.Track b = ts[other];
            b.clips[0] = part(tune, -1, false, 10);
            b.clips[1] = part(tune, 1, true, 12);
            b.clips[2] = part(tune, -1, false, 2);
            b.clips[3] = part(tune, -1, true, 14);
        }
        int form = p.songBars() <= 60 ? Arranger.SHORT : p.songBars() <= 80 ? Arranger.SONG : Arranger.CLUB;
        Arranger.song(r, p, form);
        whole(p, lead);
        if (other >= 0) whole(p, other);
        return p;
    }

    /** Moves the start of a scene so many whole bars forward, so that what stands at the end of the loop is heard first. */
    static void earlier(Project p, int scene, int bars) {
        for (Project.Track t : p.tracks) {
            if (t.clips[scene] == null) continue;
            Project.Clip c = t.clips[scene].copy();
            int len = c.steps * T, by = Math.round(bars * Project.BAR * Project.SPEEDS[c.speed]);
            for (Project.Note n : c.notes) n.at = (n.at + by) % len;
            Arrays.sort(c.notes);
            for (Project.Lane l : c.lanes) { float[] v = l.v.clone(); for (int s = 0; s < c.steps; s++) l.v[(s + by / T) % c.steps] = v[s]; }
            t.clips[scene] = c;
        }
    }

    /** The same chords, each held twice as long, in pieces of at most four bars. */
    private static Project.Chord[] twice(Project.Chord[] c) {
        List<Project.Chord> l = new ArrayList<>();
        for (Project.Chord x : c) {
            if (x.steps > 32) l.add(new Project.Chord(x.root, x.type, 64));
            l.add(new Project.Chord(x.root, x.type, x.steps > 32 ? 2 * x.steps - 64 : 2 * x.steps));
        }
        return l.toArray(new Project.Chord[0]);
    }

    private static double middle(Project.Clip c) {
        if (c == null || c.notes.length == 0) return 70;
        double sum = 0, w = 0;
        for (Project.Note n : c.notes) { sum += n.key * (double) n.len; w += n.len; }
        return sum / w;
    }

    /** Styles that like bigger chords get them, but only where the tune does not rub against the added note. */
    private static Project.Chord[] rich(Project.Chord[] c, Project.Clip tune, Project p, boolean slow) {
        int s = p.style;
        if (s != Maker.DEEP && s != Maker.LOFI && s != Maker.AMAPIANO && s != Maker.JUNGLE && s != Maker.DNB && s != Maker.GARAGE && s != Maker.AMBIENT && s != Maker.HOUSE && s != Maker.BRAINDANCE) return c;
        Project.Chord[] out = c.clone();
        int from = 0, total = Theory.total(c);
        for (int i = 0; i < c.length; from += c[i++].steps) {
            int seventh = c[i].type == Theory.MAJOR ? Theory.fits(c[i].root + 11, p.key, p.scale) ? 11 : 10 : 10;
            if (!Theory.fits(c[i].root + seventh, p.key, p.scale)) continue;
            boolean rub = false;
            for (Project.Note n : tune.notes) {
                int at = n.at / T * (slow ? 2 : 1) % total, d = Theory.mod(n.key - c[i].root - seventh, 12);
                if (at >= from && at < from + c[i].steps && n.len > T && (d == 1 || d == 11)) rub = true;
            }
            if (!rub) out[i] = new Project.Chord(c[i].root, c[i].type == Theory.MINOR ? Theory.MIN7 : seventh == 11 ? Theory.MAJ7 : Theory.DOM7, c[i].steps);
        }
        return out;
    }

    /** Movements of the controls go over from the old clip to the new one, stretched to its length. */
    private static void keep(Project.Clip old, Project.Clip now) {
        for (Project.Lane a : old.lanes) {
            if (now.lane(a.param) != null) continue;
            Project.Lane b = now.need(a.param);
            b.smooth = a.smooth;
            for (int s = 0; s < now.steps; s++) b.v[s] = a.v[a.smooth ? s * old.steps / now.steps : s % old.steps];
        }
    }

    /** Tuned pads of a beat move to the new chords. */
    private static void retune(Project.Track t, Project.Clip c, Project.Chord[] chords) {
        for (Project.Note n : c.notes) {
            int pad = Drums.note(Math.round(t.p[Params.pad(n.key, Params.P_SOUND)]));
            if (pad >= 0 && !t.patch.equals("Break slices")) n.bend = Theory.mod(Theory.at(chords, n.at / T).root - pad + 5, 12) - 5;
        }
    }

    /** A long tune never comes in half-way: where the timeline let the lead wait, it starts with the section instead. */
    private static void whole(Project p, int lead) {
        Project.Track t = p.tracks[lead];
        for (Project.Block b : t.song.clone()) {
            Project.Clip c = t.clips[b.scene];
            int bars = Math.round(c.steps / Project.SPEEDS[c.speed]) / 16, late = b.shift % Math.max(1, bars), from = b.bar - late;
            if (late == 0 || from < 0) continue;
            boolean free = true;
            for (int k = from; k < b.bar; k++) if (t.at(k) != null) free = false;
            if (!free) continue;
            t.put(from, b.bars + late, b.scene);
            Project.Block[] a = t.song.clone();
            for (int i = 0; i < a.length; i++) if (a[i].bar == from) a[i] = new Project.Block(from, a[i].bars, b.scene, b.shift - late);
            t.song = a;
        }
    }
}
