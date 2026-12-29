package app.monogrid;

import android.util.Base64;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Reads the files of the free synthesiser Vital, which people share by the thousand: whole sounds (.vital) and wavetables (.vitaltable).
 * The two instruments are built differently, so every control is translated to the nearest one here, and what has no counterpart is listed.
 * Files are untrusted: every number is limited before use and nothing in them names a place on the phone.
 */
final class Vital {
    /** A translated sound. Its own waves and recording still need a place in the library: see {@link #keep}. */
    static final class Sound {
        String name = "Imported sound", author = "", about = "";
        final Project.Track track = new Project.Track(Project.MELODY);
        final Samples.Take[] waves = new Samples.Take[Params.OSCS];
        Samples.Take recording;
        /** What sounds different here, in a few words each. */
        final List<String> left = new ArrayList<>();
    }

    private static final int FRAME = Wavetables.CYCLE, HALF = FRAME / 2;
    /** Positions in one of Vital's wavetables run from 0 to this. */
    private static final double PLACES = 256;

    /** Matched by ear and by measure against the original: how strongly their controls act on ours. */
    static final double[] K = {0.5, 0.7, 0.55, 1, 1, 0.45, 1, 0.5, 1.4, 1.3, 1.1, 1.2, 18};
    private static final int K_COMP = 0, K_PEAK = 1, K_PUSH = 2, K_ROOM = 3, K_ECHO = 4, K_HISS = 5, K_CHORUS = 6, K_TILT = 7, K_ATTACK = 8, K_DRIVE = 9, K_DETUNE = 10, K_SUB = 11, K_DIODE = 12;

    private Vital() {}

    // ---- wavetables ----

    static Samples.Take table(String text) throws IOException {
        try {
            JSONObject o = new JSONObject(text);
            if (!o.has("groups")) throw new IOException("not a wavetable");
            return table(o, o.optString("name", ""));
        } catch (JSONException | RuntimeException | StackOverflowError e) { throw new IOException("broken wavetable", e); }
    }

    /** One source of waves with the changes made to it. */
    private abstract static class Part {
        /** Works on the time or the spectrum of one cycle at a position from 0 to 256. */
        abstract void run(double at, double[] re, double[] im) throws JSONException;

        boolean moves;
    }

    private static Samples.Take table(JSONObject o, String name) throws JSONException, IOException {
        JSONArray groups = o.getJSONArray("groups");
        List<List<Part>> all = new ArrayList<>();
        boolean moves = false;
        for (int g = 0; g < Math.min(groups.length(), 16); g++) {
            JSONArray parts = groups.getJSONObject(g).getJSONArray("components");
            List<Part> list = new ArrayList<>();
            for (int i = 0; i < Math.min(parts.length(), 16); i++) {
                Part p = part(parts.getJSONObject(i));
                if (p == null) continue;
                moves |= p.moves;
                list.add(p);
            }
            if (!list.isEmpty()) all.add(list);
        }
        if (all.isEmpty()) throw new IOException("no waves inside");
        int n = moves ? Wavetables.MOST : 2;
        float[] out = new float[n * FRAME];
        double[] re = new double[FRAME], im = new double[FRAME], sum = new double[FRAME];
        double top = 1e-9;
        for (int f = 0; f < n; f++) {
            Arrays.fill(sum, 0);
            for (List<Part> list : all) {
                Arrays.fill(re, 0);
                for (Part p : list) { Arrays.fill(im, 0); p.run(PLACES * f / (n - 1), re, im); }
                for (int i = 0; i < FRAME; i++) sum[i] += re[i] / all.size();
            }
            for (int i = 0; i < FRAME; i++) {
                double v = sum[i];
                if (!(Math.abs(v) < 1e6)) v = 0;
                out[f * FRAME + i] = (float) v;
                top = Math.max(top, Math.abs(v));
            }
        }
        if (top < 1e-6) throw new IOException("a silent table");
        if (top > 1) for (int i = 0; i < out.length; i++) out[i] /= top;
        return take(name.isEmpty() ? "Imported wave" : name, out);
    }

    /** Wraps cycles that stand one after another. The number of the sound comes from the sound itself, so the same table is never kept twice. */
    static Samples.Take take(String name, float[] cycles) {
        Samples.Take t = new Samples.Take(Library.name(name), cycles, null);
        t.wave = cycles.length / FRAME;
        long h = 1125899906842597L;
        for (float x : cycles) h = h * 1000003 + Math.round(x * 32767);
        t.uid = "wave-" + t.wave + "-" + Long.toHexString(h);
        return t;
    }

    /** A table out of a sound file: cycles of 2048 samples as Serum writes them, or one short cycle of any length. */
    static Samples.Take cycles(byte[] file, String name) throws IOException {
        float[] x = Wav.raw(file);
        int size = x.length < 4096 ? x.length : Wav.cycle(file);
        if (size == 0) size = FRAME;
        int n = Math.max(1, x.length / size);
        // One cycle after another, or fewer, evenly spread, when there are more than fit.
        int keep = n == 1 ? 2 : Math.min(n, Wavetables.MOST);
        float[] out = new float[keep * FRAME];
        double top = 1e-6;
        for (int f = 0; f < keep; f++) {
            int from = (n == 1 ? 0 : (int) Math.round(f * (n - 1.0) / (keep - 1))) * size;
            for (int i = 0; i < FRAME; i++) {
                double at = i * (double) size / FRAME;
                int k = (int) at;
                float a = x[Math.min(x.length - 1, from + k)], b = x[Math.min(x.length - 1, from + (k + 1) % size)];
                out[f * FRAME + i] = (float) (a + (b - a) * (at - k));
                top = Math.max(top, Math.abs(out[f * FRAME + i]));
            }
        }
        if (top < 1e-5) throw new IOException("a silent table");
        if (top > 1) for (int i = 0; i < out.length; i++) out[i] /= top;
        return take(name, out);
    }

    private static Part part(final JSONObject o) throws JSONException {
        String type = o.optString("type");
        JSONArray keys = o.optJSONArray("keyframes");
        int n = keys == null ? 0 : Math.min(keys.length(), 257);
        if (n == 0) return null;
        final JSONObject[] k = new JSONObject[n];
        for (int i = 0; i < n; i++) k[i] = keys.getJSONObject(i);
        Arrays.sort(k, new Comparator<JSONObject>() { @Override public int compare(JSONObject a, JSONObject b) { return Double.compare(a.optDouble("position", 0), b.optDouble("position", 0)); } });
        final double[] places = new double[n];
        for (int i = 0; i < n; i++) places[i] = finite(k[i].optDouble("position", 0), 0);
        Part p;
        switch (type) {
            case "Wave Source": p = waves(o, k, places); break;
            case "Line Source": p = lines(k, places); break;
            case "Audio File Source": p = audio(o, k, places); break;
            case "Phase Shift": case "Frequency Filter": case "Wave Folder": case "Wave Window": case "Wave Warp": p = change(type, o, k, places); break;
            default: return null;
        }
        p.moves |= n > 1;
        return p;
    }

    /** Index of the frame before a position. */
    private static int before(double[] places, double at) {
        int i = 0;
        while (i + 1 < places.length && places[i + 1] <= at) i++;
        return i;
    }

    /** How far between frame i and the next. */
    private static double between(double[] places, int i, double at) {
        if (i + 1 >= places.length || places[i + 1] <= places[i]) return 0;
        return Math.max(0, Math.min(1, (at - places[i]) / (places[i + 1] - places[i])));
    }

    private static Part waves(JSONObject o, JSONObject[] k, final double[] places) {
        final float[][] w = new float[k.length][];
        for (int i = 0; i < k.length; i++) w[i] = floats(k[i].optString("wave_data"), FRAME);
        final int style = o.optInt("interpolation_style", 1), mode = o.optInt("interpolation", 1);
        return new Part() {
            private final double[] ar = new double[FRAME], ai = new double[FRAME];
            @Override void run(double at, double[] re, double[] im) {
                int i = before(places, at), j = Math.min(i + 1, w.length - 1);
                double t = style == 0 ? 0 : between(places, i, at);
                if (t == 0 || mode == 0) { for (int x = 0; x < FRAME; x++) re[x] = w[i][x] + (w[j][x] - w[i][x]) * t; return; }
                // Harmonic by harmonic: size and angle move from one wave to the next.
                for (int x = 0; x < FRAME; x++) { re[x] = w[i][x]; im[x] = 0; ar[x] = w[j][x]; ai[x] = 0; }
                Wavetables.fft(re, im, FRAME);
                Wavetables.fft(ar, ai, FRAME);
                for (int h = 0; h <= HALF; h++) {
                    double a = Math.hypot(re[h], im[h]), b = Math.hypot(ar[h], ai[h]), s = Math.sqrt(a) + (Math.sqrt(b) - Math.sqrt(a)) * t;
                    double pa = a < 1e-9 * FRAME ? Math.atan2(ai[h], ar[h]) : Math.atan2(im[h], re[h]), pb = b < 1e-9 * FRAME ? pa : Math.atan2(ai[h], ar[h]);
                    double turn = pb - pa;
                    turn -= 2 * Math.PI * Math.rint(turn / (2 * Math.PI));
                    re[h] = s * s * Math.cos(pa + turn * t);
                    im[h] = s * s * Math.sin(pa + turn * t);
                }
                back(re, im);
            }
        };
    }

    /** From the lower half of a spectrum back to a wave in re. */
    private static void back(double[] re, double[] im) {
        im[0] = im[HALF] = 0;
        // Swapping the sign of the angles turns the forward transform into the backward one.
        for (int h = 1; h < HALF; h++) { im[h] = -im[h]; re[FRAME - h] = re[h]; im[FRAME - h] = -im[h]; }
        Wavetables.fft(re, im, FRAME);
        for (int i = 0; i < FRAME; i++) re[i] /= FRAME;
    }

    private static Part lines(JSONObject[] k, final double[] places) throws JSONException {
        final double[][] w = new double[k.length][];
        for (int i = 0; i < k.length; i++) {
            w[i] = line(k[i].getJSONObject("line"), FRAME);
            for (int x = 0; x < FRAME; x++) w[i][x] = w[i][x] * 2 - 1;
        }
        return new Part() {
            @Override void run(double at, double[] re, double[] im) {
                int i = before(places, at), j = Math.min(i + 1, w.length - 1);
                double t = between(places, i, at);
                for (int x = 0; x < FRAME; x++) re[x] = w[i][x] + (w[j][x] - w[i][x]) * t;
            }
        };
    }

    /** Values 0 to 1 of a line drawn in Vital, with its curved pieces. */
    static double[] line(JSONObject o, int size) {
        JSONArray xy = o.optJSONArray("points"), powers = o.optJSONArray("powers");
        int n = xy == null ? 0 : Math.min(xy.length() / 2, 256);
        double[] y = new double[size];
        if (n == 0) return y;
        boolean smooth = o.optBoolean("smooth");
        for (int i = 0, k = 0; i < size; i++) {
            double p = i / (double) size;
            while (k + 2 < n && xy.optDouble(2 * k + 2) <= p) k++;
            int m = Math.min(k + 1, n - 1);
            double a = xy.optDouble(2 * k), b = xy.optDouble(2 * m), t = b > a ? Math.max(0, Math.min(1, (p - a) / (b - a))) : 1;
            if (smooth) t = 0.5 - 0.5 * Math.cos(Math.PI * t);
            t = power(t, powers == null ? 0 : finite(powers.optDouble(k, 0), 0));
            double v = 1 - (xy.optDouble(2 * k + 1) + (xy.optDouble(2 * m + 1) - xy.optDouble(2 * k + 1)) * t);
            y[i] = Math.max(0, Math.min(1, finite(v, 0)));
        }
        return y;
    }

    private static double power(double t, double p) {
        p = Math.max(-20, Math.min(20, p));
        return Math.abs(p) < 0.01 ? t : (Math.exp(p * t) - 1) / (Math.exp(p) - 1);
    }

    private static Part audio(JSONObject o, final JSONObject[] k, final double[] places) throws JSONException {
        byte[] b = Base64.decode(o.optString("audio_file"), Base64.DEFAULT);
        final float[] a = new float[Math.max(1, b.length / 2)];
        for (int i = 0; i < b.length / 2; i++) a[i] = (short) (b[2 * i] & 255 | b[2 * i + 1] << 8) / 32768f;
        final double window = Math.max(16, Math.min(1 << 20, finite(o.optDouble("window_size", FRAME), FRAME)));
        final double[] starts = new double[k.length];
        for (int i = 0; i < k.length; i++) starts[i] = finite(k[i].optDouble("start_position", 0), 0);
        Part p = new Part() {
            @Override void run(double at, double[] re, double[] im) {
                int i = before(places, at), j = Math.min(i + 1, places.length - 1);
                double from = starts[i] + (starts[j] - starts[i]) * between(places, i, at);
                // The seam is faded over an eighth, so that the cycle closes.
                int fade = FRAME / 8;
                for (int x = 0; x < FRAME; x++) {
                    double v = sample(a, from + window * x / FRAME);
                    if (x < fade) { double g = x / (double) fade; v = v * g + sample(a, from + window * (x + FRAME) / FRAME) * (1 - g); }
                    re[x] = v;
                }
            }
        };
        p.moves = k.length > 1;
        return p;
    }

    private static double sample(float[] a, double x) {
        if (!(x >= 0) || x >= a.length - 1) return 0;
        int i = (int) x;
        return a[i] + (a[i + 1] - a[i]) * (x - i);
    }

    /** A step that changes the wave before it. */
    private static Part change(final String type, final JSONObject o, final JSONObject[] k, final double[] places) {
        final int style = o.optInt("style", 0);
        return new Part() {
            private int i, j;
            private double t;

            private double value(String name, double otherwise) {
                double a = finite(k[i].optDouble(name, otherwise), otherwise), b = finite(k[j].optDouble(name, otherwise), otherwise);
                return a + (b - a) * t;
            }

            @Override void run(double at, double[] re, double[] im) {
                i = before(places, at);
                j = Math.min(i + 1, places.length - 1);
                t = between(places, i, at);
                switch (type) {
                    case "Wave Folder": {
                        double g = value("fold_boost", 1), top = 1e-9;
                        for (int x = 0; x < FRAME; x++) top = Math.max(top, Math.abs(re[x]));
                        for (int x = 0; x < FRAME; x++) re[x] = top * Math.sin(g * Math.PI / 2 * Math.max(-1, Math.min(1, re[x] / top)));
                        return;
                    }
                    case "Wave Window": {
                        double l = value("left_position", 0), r = value("right_position", 1);
                        for (int x = 0; x < FRAME; x++) {
                            double p = x / (FRAME - 1.0), g = Math.min(l <= 0 ? 1 : Math.min(1, p / l), r >= 1 ? 1 : Math.min(1, (1 - p) / (1 - r)));
                            re[x] *= 0.5 - 0.5 * Math.cos(Math.PI * g);
                        }
                        return;
                    }
                    case "Wave Warp": {
                        double h = value("horizontal_power", 0), q = value("vertical_power", 0);
                        boolean sideX = o.optBoolean("horizontal_asymmetric"), sideY = o.optBoolean("vertical_asymmetric");
                        double[] was = re.clone();
                        for (int x = 0; x < FRAME; x++) {
                            double p = x / (double) FRAME;
                            p = sideX ? power(p, h) : p < 0.5 ? 0.5 * power(2 * p, h) : 1 - 0.5 * power(2 - 2 * p, h);
                            double z = p * FRAME;
                            int c = Math.min(FRAME - 1, (int) z);
                            double v = Math.max(-1, Math.min(1, was[c] + (was[(c + 1) % FRAME] - was[c]) * (z - c)));
                            re[x] = sideY ? power(v * 0.5 + 0.5, q) * 2 - 1 : Math.signum(v) * power(Math.abs(v), q);
                        }
                        return;
                    }
                    default:
                }
                Wavetables.fft(re, im, FRAME);
                if (type.equals("Phase Shift")) {
                    double turn = value("phase", 0), mix = value("mix", 1);
                    for (int h = 1; h < HALF; h++) {
                        double a = style == 2 ? turn * h : style == 1 && h % 2 == 0 || style == 3 && h % 2 == 0 ? -turn * (style == 3 ? h : 1) : style == 3 ? turn * h : turn;
                        double c, s;
                        if (style == 4) { c = Math.hypot(re[h], im[h]); s = 0; double y = s; s = -c; c = y; }
                        else { double x = Math.cos(a), y = -Math.sin(a); c = re[h] * x - im[h] * y; s = re[h] * y + im[h] * x; }
                        re[h] += (c - re[h]) * mix;
                        im[h] += (s - im[h]) * mix;
                    }
                } else {
                    double cut = Math.pow(2, value("cutoff", 4)), soft = Math.max(0.02, Math.min(1, value("shape", 0.5)));
                    double top = 0, now = 0;
                    for (int h = 0; h <= HALF; h++) top = Math.max(top, Math.hypot(re[h], im[h]));
                    for (int h = 0; h <= HALF; h++) {
                        double octaves = Math.log(Math.max(0.5, h) / cut) / Math.log(2) / (4 * soft), g;
                        if (style == 0) g = 0.5 - octaves; else if (style == 2) g = 0.5 + octaves; else if (style == 1) g = 1 - Math.abs(octaves) * 1.5; else g = Math.abs(Math.cos(Math.PI * h / cut));
                        g = Math.max(0, Math.min(1, g));
                        re[h] *= g;
                        im[h] *= g;
                        now = Math.max(now, Math.hypot(re[h], im[h]));
                    }
                    if (o.optBoolean("normalize") && now > 1e-9) for (int h = 0; h <= HALF; h++) { re[h] *= top / now; im[h] *= top / now; }
                }
                back(re, im);
            }
        };
    }

    /** Numbers stored as text. Always n long, silent where the file ends early. */
    private static float[] floats(String s, int n) {
        byte[] b = Base64.decode(s, Base64.DEFAULT);
        float[] x = new float[n];
        for (int i = 0; i < Math.min(n, b.length / 4); i++) {
            float v = Float.intBitsToFloat(b[4 * i] & 255 | (b[4 * i + 1] & 255) << 8 | (b[4 * i + 2] & 255) << 16 | b[4 * i + 3] << 24);
            x[i] = Math.abs(v) < 1e4f ? v : 0;
        }
        return x;
    }

    private static double finite(double v, double otherwise) { return Math.abs(v) < 1e12 ? v : otherwise; }

    // ---- sounds ----

    static Sound sound(String text) throws IOException {
        try {
            JSONObject o = new JSONObject(text);
            if (!o.has("settings")) throw new IOException("not a sound");
            return new Reader(o).read();
        } catch (JSONException | RuntimeException | StackOverflowError e) { throw new IOException("broken sound", e); }
    }

    /** Puts the waves and the recording of a sound into the library, connects them and evens out the loudness. New numbers are added to the list. */
    static void keep(Sound s, Library lib, Collection<Integer> added) throws IOException {
        float[] p = s.track.p.clone();
        for (int o = 0; o < s.waves.length; o++) if (s.waves[o] != null) p[Params.OSC + o * Params.OSC_SIZE + Params.O_TABLE] = keep(s.waves[o], lib, added);
        if (s.recording != null) p[Params.REC + Params.R_SOUND] = keep(s.recording, lib, added);
        s.track.p = p;
        for (int o = 0; o < Params.OSCS; o++) Samples.needWave(Samples.table(s.track, o));
        Samples.need(Samples.of(s.track), true);
        Wavetables.prepare();
        Patches.even(s.track);
    }

    static int keep(Samples.Take t, Library lib, Collection<Integer> added) throws IOException {
        int id = lib.find(t.uid);
        if (id > 0) return id;
        id = lib.add(t);
        if (id == 0) throw new IOException("the library is full");
        added.add(id);
        return id;
    }

    /** One wire before it is known whether it fits. */
    private static final class Wire {
        String from, to;
        double amount;
        boolean both;
    }

    private static final class Reader {
        private final JSONObject file, s;
        private final Sound out = new Sound();
        private final float[] p = Params.fresh();
        private final List<Wire> wires = new ArrayList<>();
        private final List<Project.Mod> mods = new ArrayList<>();
        /** Which of Vital's oscillators plays on each of ours, and the other way round. */
        private final int[] osc = {0, 1, 2}, place = {0, 1, 2};
        /** Evens out how loud the tables are, for each of ours. */
        private final double[] lift = {1, 1, 1};
        /** Filter of theirs on each of ours: 1, 2, or 3 for the one among the effects. 0 is none. */
        private final int[] filter = new int[2];
        private final Map<String, Integer> sources = new HashMap<>();
        private boolean noise;

        Reader(JSONObject o) throws JSONException { file = o; s = o.getJSONObject("settings"); }

        private double get(String name, double otherwise) { return finite(s.optDouble(name, otherwise), otherwise); }

        private boolean on(String name) { return get(name, 0) > 0.5; }

        private void note(String text) { if (!out.left.contains(text)) out.left.add(text); }

        Sound read() throws JSONException, IOException {
            String n = file.optString("preset_name", "");
            if (!n.isEmpty()) out.name = Library.name(n);
            out.author = clean(file.optString("author", ""), 40);
            out.about = clean(file.optString("comments", ""), 200);
            JSONArray ms = s.optJSONArray("modulations");
            for (int i = 0; ms != null && i < Math.min(ms.length(), 64); i++) {
                JSONObject m = ms.optJSONObject(i);
                Wire w = new Wire();
                if (m == null) continue;
                w.from = m.optString("source", "");
                w.to = m.optString("destination", "");
                w.amount = get("modulation_" + (i + 1) + "_amount", 0);
                w.both = on("modulation_" + (i + 1) + "_bipolar");
                if (w.from.isEmpty() || w.to.isEmpty() || on("modulation_" + (i + 1) + "_bypass")) continue;
                wires.add(w);
            }
            depths();
            oscillators();
            below();
            sample();
            filters();
            voices();
            effects();
            envelopes();
            waves();
            connect();
            for (int i = 0; i < Params.PATCH_END; i++) p[i] = Params.clamp(i, p[i]);
            Project.Track t = out.track;
            t.p = p;
            t.mods = mods.toArray(new Project.Mod[0]);
            t.patch = out.name;
            order();
            return out;
        }

        private static String clean(String s, int most) {
            s = s.replaceAll("\\p{Cntrl}+", " ").trim();
            return s.length() > most ? s.substring(0, most).trim() : s;
        }

        /** Wires that move the strength of other wires: here the strength stays where the source rests. */
        private void depths() {
            for (int i = wires.size() - 1; i >= 0; i--) {
                Wire w = wires.get(i);
                if (!w.to.startsWith("modulation_") || !w.to.endsWith("_amount")) continue;
                wires.remove(i);
                double rest = w.from.startsWith("macro_control_") ? get(w.from, 0) : w.from.startsWith("mod_wheel") ? 0 : 0.5, was = get(w.to, 0);
                double now = was + 2 * w.amount * (w.both ? rest - 0.5 : rest);
                try { s.put(w.to, Math.max(-1, Math.min(1, now))); } catch (JSONException e) { continue; }
                if (!w.from.startsWith("macro_control_")) note("wires that move other wires");
            }
            JSONArray ms = s.optJSONArray("modulations");
            // The strengths may just have changed.
            int k = 0;
            for (int i = 0; ms != null && i < Math.min(ms.length(), 64) && k < wires.size(); i++) {
                JSONObject m = ms.optJSONObject(i);
                Wire w = wires.get(k);
                if (m != null && w.from.equals(m.optString("source", "")) && w.to.equals(m.optString("destination", ""))) { w.amount = get("modulation_" + (i + 1) + "_amount", 0); k++; }
            }
        }

        private boolean wired(String to) { for (Wire w : wires) if (w.to.equals(to)) return true; return false; }

        // ---- oscillators ----

        /** The oscillator of theirs that another one listens to, or -1. */
        private int hears(int o) {
            int type = (int) get("osc_" + (o + 1) + "_distortion_type", 0);
            if (type != 7 && type != 8 && type != 10 && type != 11) return -1;
            int first = o == 0 ? 1 : 0, second = o == 2 ? 1 : 2;
            return type == 7 || type == 10 ? first : second;
        }

        private void oscillators() throws JSONException, IOException {
            // Here an oscillator can only listen to the next one, so they may change places.
            int best = -1;
            for (int[] order : new int[][]{{0, 1, 2}, {0, 2, 1}}) {
                int fit = 0;
                for (int i = 0; i < 3; i++) if (on("osc_" + (order[i] + 1) + "_on") && hears(order[i]) == order[(i + 1) % 3]) fit++;
                if (fit > best) { best = fit; System.arraycopy(order, 0, osc, 0, 3); }
            }
            for (int i = 0; i < 3; i++) place[osc[i]] = i;
            JSONArray tables = s.optJSONArray("wavetables");
            for (int i = 0; i < 3; i++) {
                String q = "osc_" + (osc[i] + 1) + "_";
                int at = Params.OSC + i * Params.OSC_SIZE;
                p[at + Params.O_ON] = 0;
                boolean needed = on(q + "on");
                if (!needed) continue;
                p[at + Params.O_ON] = 1;
                JSONObject t = tables == null ? null : tables.optJSONObject(osc[i]);
                if (t == null) { p[at + Params.O_TABLE] = 0; p[at + Params.O_FRAME] = 2 / 3f; }
                else {
                    out.waves[i] = table(t, t.optString("name", "").isEmpty() || t.optString("name").equals("Init") ? out.name + " wave" : t.optString("name"));
                    morph(out.waves[i], q);
                    lift[i] = Math.sqrt(Math.max(0.05, Math.min(1.6, loudest(out.waves[i].l) / 0.6)));
                }
                for (String name : new String[]{"wave_frame", "tune", "unison_detune", "unison_blend", "stereo_spread", "pan", "random_phase", "distortion_amount"}) set(q + name);
                double turn = get(q + "transpose", 0), whole = Math.rint(turn), octave = Math.max(-4, Math.min(4, Math.rint(whole / 12)));
                p[at + Params.O_OCTAVE] = (float) octave;
                p[at + Params.O_SEMI] = (float) (whole - 12 * octave);
                p[at + Params.O_UNISON] = (float) Math.max(1, Math.min(9, get(q + "unison_voices", 1)));
                if (get(q + "stack_style", 0) >= 1 && p[at + Params.O_UNISON] > 1) note("stacked unison");
                p[at + Params.O_WARP] = warp(i);
                if (hiss == osc[i]) { p[at + Params.O_ON] = 0; out.waves[i] = null; noise = true; p[Params.NOISE_COLOUR] = 0.5f; }
                set(q + "level");
                if (get(q + "midi_track", 1) < 0.5) note("an oscillator that ignores the keys");
            }
        }

        /** Loudness of the loudest cycle. */
        private static double loudest(float[] x) {
            double best = 0;
            for (int f = 0; f + FRAME <= x.length; f += FRAME) {
                double e = 0, dc = 0;
                for (int i = 0; i < FRAME; i++) { e += x[f + i] * x[f + i]; dc += x[f + i]; }
                best = Math.max(best, e / FRAME - dc / FRAME * dc / FRAME);
            }
            return Math.sqrt(best);
        }

        /** Spectral changes are worked into the wave itself. */
        private void morph(Samples.Take t, String q) {
            int type = (int) get(q + "spectral_morph_type", 0);
            if (type == 0) return;
            double a = get(q + "spectral_morph_amount", 0.5);
            if (type != 7 && type != 8 && type != 2) { note("a spectral effect"); return; }
            if (wired(q + "spectral_morph_amount")) note("a moving spectral effect");
            double[] re = new double[FRAME], im = new double[FRAME], c = new double[FRAME], d = new double[FRAME];
            for (int f = 0; f + FRAME <= t.l.length; f += FRAME) {
                for (int i = 0; i < FRAME; i++) { re[i] = t.l[f + i]; im[i] = 0; }
                Wavetables.fft(re, im, FRAME);
                if (type == 2) { // the whole spectrum moves up or down
                    double by = Math.pow(2, (0.5 - a) * 6);
                    for (int h = 0; h < HALF; h++) {
                        int from = (int) Math.min(HALF, Math.rint(h * by));
                        c[h] = h > 0 && from < 1 ? 0 : from < HALF ? re[from] : 0;
                        d[h] = h > 0 && from < 1 ? 0 : from < HALF ? im[from] : 0;
                    }
                    System.arraycopy(c, 0, re, 0, HALF);
                    System.arraycopy(d, 0, im, 0, HALF);
                } else {
                    double edge = Math.pow(2, a * 10);
                    for (int h = 0; h <= HALF; h++) {
                        double g = Math.max(0, Math.min(1, type == 7 ? edge - h + 1 : h - edge + 1));
                        re[h] *= g;
                        im[h] *= g;
                    }
                }
                back(re, im);
                for (int i = 0; i < FRAME; i++) t.l[f + i] = (float) Math.max(-1, Math.min(1, re[i]));
            }
            Samples.Take n = take(t.name, t.l);
            t.uid = n.uid;
        }

        private int warp(int i) {
            int o = osc[i], type = (int) get("osc_" + (o + 1) + "_distortion_type", 0);
            double a = get("osc_" + (o + 1) + "_distortion_amount", 0.5);
            switch (type) {
                case 0: return Params.W_NONE;
                case 1: return Params.W_SYNC;
                case 2: return Params.W_FORMANT;
                case 3: return Params.W_QUANTIZE;
                case 4: return Params.W_ASYM;
                case 5: return Params.W_BEND;
                case 6: return Params.W_PWM;
                default:
            }
            int from = hears(o);
            if (from < 0) {
                note("an oscillator shaped by a sample");
                // Ringing with a sample leaves less of the tone. Shaking it with one makes noise of it.
                if (type == 12) lift[i] *= Math.sqrt(1 - 0.94 * Math.max(0, Math.min(1, a)));
                else if (a > 0.4 && hiss < 0 && on("sample_on") && get("sample_level", 0) < 0.15) hiss = o;
                return Params.W_NONE;
            }
            if (place[from] != (i + 1) % 3) { note("oscillators that shape each other"); return type < 9 ? Params.W_FEEDBACK : Params.W_NONE; }
            return type < 9 ? Params.W_FM : Params.W_RING;
        }

        /** The sample player: noise becomes our noise, anything else a recording. */
        private void sample() {
            JSONObject o = s.optJSONObject("sample");
            if (!on("sample_on") || o == null || hiss >= 0) return;
            byte[] b = Base64.decode(o.optString("samples", ""), Base64.DEFAULT);
            int n = Math.min(b.length / 2, 20 * 48000);
            String name = o.optString("name", "Noise");
            if (n < 64) return;
            float[] x = new float[n];
            for (int i = 0; i < n; i++) x[i] = (short) (b[2 * i] & 255 | b[2 * i + 1] << 8) / 32768f;
            double cross = 0, e = 1e-9, step = 0;
            for (int i = 1; i < n; i++) { if (x[i] >= 0 != x[i - 1] >= 0) cross++; e += x[i] * x[i]; step += (x[i] - x[i - 1]) * (x[i] - x[i - 1]); }
            boolean keys = on("sample_keytrack");
            noise = !keys && (n > 20000 && name.toLowerCase(java.util.Locale.ROOT).contains("noise") || n > 40000 && even(x));
            if (noise) {
                // How bright it is: 2 is white, less is darker.
                double bright = step / e;
                p[Params.NOISE_COLOUR] = (float) (bright > 1.2 ? 0.5 : Math.max(0.1, 0.5 + Math.log(Math.max(1e-4, bright) / 2) / Math.log(2) * 0.04));
                p[Params.NOISE_DECAY] = 1;
            } else {
                double rate = Math.max(8000, Math.min(192000, finite(o.optDouble("sample_rate", 44100), 44100)));
                Samples.Take t = new Samples.Take(Library.name(name), Samples.resample(x, rate), null);
                t.root = 60 - get("sample_tune", 0);
                t.loop = on("sample_loop") && t.l.length > 9600;
                long h = n;
                for (int i = 0; i < n; i++) h = h * 1000003 + b[2 * i + 1];
                t.uid = "vital-" + Long.toHexString(h) + (t.loop ? "-loop" : "");
                t.check();
                out.recording = t;
                double turn = Math.rint(get("sample_transpose", 0)), octave = Math.max(-4, Math.min(4, Math.rint(turn / 12)));
                p[Params.REC + Params.R_OCTAVE] = (float) octave;
                t.root = Math.max(0, Math.min(127, t.root - (turn - 12 * octave)));
                if (!keys) note("a sample that ignores the keys");
            }
            set("sample_level");
        }

        /** Does it keep one loudness all the way, like a hiss or a hum? */
        private static boolean even(float[] x) {
            double low = 1e9, high = 0;
            int w = x.length / 12;
            for (int i = 0; i < 12; i++) {
                double e = 0;
                for (int k = i * w; k < (i + 1) * w; k++) e += x[k] * x[k];
                low = Math.min(low, e);
                high = Math.max(high, e);
            }
            return low > high * 0.2;
        }

        // ---- filters ----

        private void filters() {
            boolean one = on("filter_1_on"), two = on("filter_2_on"), three = on("filter_fx_on");
            // Which way the sound goes: 0 and 1 are the filters, 2 both, 3 none.
            double[] through = new double[3];
            double past = 0;
            for (int i = 0; i < 3; i++) if (on("osc_" + (i + 1) + "_on") && i != below) past += feed("osc_" + (i + 1), through);
            if (on("sample_on")) past += feed("sample", through);
            boolean chainTwo = on("filter_2_filter_input"), chainOne = on("filter_1_filter_input");
            if (chainTwo && one) through[1] += through[0];
            if (chainOne && two) through[0] += through[1];
            double all = through[0] + through[1] + past;
            one &= through[0] > 0.15 * all;
            two &= through[1] > 0.15 * all;
            if (past > 0.3 * all && (one || two)) {
                note("a layer beside the filter");
                if (past > 0.6 * all) one = two = false;
            }
            int n = 0;
            if (one) filter[n++] = 1;
            if (two) filter[n++] = 2;
            boolean lid = on("eq_on") && get("eq_high_mode", 0) > 0.5;
            three &= through[2] < 0.5 * (all + through[2]);
            if (three && n < 2) filter[n++] = 3; else if (three) note("a third filter");
            if (lid && n < 2) filter[n] = 4;
            if (chainOne && one && two) { filter[0] = 2; filter[1] = 1; }
            p[Params.F_ROUTE] = one && two && !chainOne && !chainTwo ? 1 : 0;
            for (int f = 0; f < 2; f++) {
                int at = Params.FILTER + f * Params.FILTER_SIZE;
                if (filter[f] == 0) { p[at + Params.F_TYPE] = Params.FT_OFF; continue; }
                String q = name(filter[f]);
                if (filter[f] == 4) { p[at + Params.F_TYPE] = Params.FT_LOW12; p[at + Params.F_ENV] = 0.5f; p[at + Params.F_KEY] = p[at + Params.F_RESONANCE] = 0; set(q + "cutoff"); continue; }
                p[at + Params.F_TYPE] = type(q);
                p[at + Params.F_ENV] = 0.5f;
                for (String x : new String[]{"cutoff", "resonance", "drive", "mix"}) set(q + x);
                p[at + Params.F_KEY] = (float) Math.max(0, Math.min(1, get(q + "keytrack", 0)));
            }
        }

        private static String name(int filter) { return filter == 3 ? "filter_fx_" : filter == 4 ? "eq_high_" : "filter_" + filter + "_"; }

        /** Adds the loudness of a layer to where it goes. Returns what goes past the filters. */
        private double feed(String layer, double[] through) {
            double g = get(layer + "_level", 0.7);
            if (wired(layer + "_level")) g = Math.max(g, 0.5);
            g *= g;
            switch ((int) get(layer + "_destination", 0)) {
                case 0: through[0] += g; return 0;
                case 1: through[1] += g; return 0;
                case 2: through[0] += g; through[1] += g; return 0;
                case 4: through[2] += g; return g;
                default: return g;
            }
        }

        /** The layer that plays as our sub, or -1. */
        private int below = -1;
        /** The oscillator that turned into noise, or -1. */
        private int hiss = -1;

        /** A plain low layer that goes past the filters becomes our sub, which does the same. */
        private void below() {
            boolean filtered = on("filter_1_on") || on("filter_2_on") || on("filter_fx_on");
            for (int o = 0; o < 3 && filtered; o++) {
                String q = "osc_" + (o + 1) + "_";
                double to = get(q + "destination", 0), turn = get(q + "transpose", 0);
                boolean past = to == 4 || to == 3 && !on("filter_fx_on") || to == 0 && !on("filter_1_on") || to == 1 && !on("filter_2_on");
                int i = place[o];
                if (!on(q + "on") || !past || turn > 0 || turn < -36 || turn % 12 != 0 || get(q + "unison_voices", 1) > 1 || get(q + "distortion_type", 0) > 0 || out.waves[i] == null) continue;
                if (wired(q + "wave_frame") || wired(q + "transpose") || wired(q + "tune")) continue;
                boolean heard = false;
                for (int k = 0; k < 3; k++) heard |= k != o && on("osc_" + (k + 1) + "_on") && hears(k) == o;
                int shape = shape(out.waves[i].l, get(q + "wave_frame", 0) / PLACES);
                if (heard || shape < 0) continue;
                below = o;
                p[Params.SUB_SHAPE] = shape;
                p[Params.SUB_OCTAVE] = (float) (turn / 12);
                set(q + "level");
                p[Params.OSC + i * Params.OSC_SIZE + Params.O_ON] = 0;
                out.waves[i] = null;
                return;
            }
        }

        /** 0 sine, 1 triangle, 2 square, 3 saw, or -1 when the cycle at a position is none of these. */
        private static int shape(float[] l, double at) {
            int n = l.length / FRAME, f = (int) Math.max(0, Math.min(n - 1, Math.rint(at * (n - 1))));
            double[] re = new double[FRAME], im = new double[FRAME];
            for (int i = 0; i < FRAME; i++) re[i] = l[f * FRAME + i];
            Wavetables.fft(re, im, FRAME);
            double one = Math.hypot(re[1], im[1]) + 1e-9, two = Math.hypot(re[2], im[2]) / one, three = Math.hypot(re[3], im[3]) / one, rest = 0;
            for (int h = 4; h < 32; h++) rest += Math.hypot(re[h], im[h]) / one;
            if (two < 0.04 && three < 0.04 && rest < 0.2) return 0;
            if (two < 0.04 && Math.abs(three - 0.111) < 0.03) return 1;
            if (two < 0.05 && Math.abs(three - 0.333) < 0.06) return 2;
            return Math.abs(two - 0.5) < 0.07 && Math.abs(three - 0.333) < 0.06 ? 3 : -1;
        }

        private int type(String q) {
            int model = (int) get(q + "model", 0), style = (int) get(q + "style", 0);
            double blend = get(q + "blend", 0);
            boolean steep = style == 1;
            int side = blend < 0.67 ? 0 : blend < 1.34 ? 1 : 2;
            switch (model) {
                case 5: return Params.FT_FORMANT;
                case 6: return style == 0 || style == 1 ? Params.FT_COMB : Params.FT_COMB_NEG;
                case 7: return Params.FT_PHASER;
                default:
            }
            if (model == 4) return Params.FT_LADDER24;
            if (style >= 3) return side == 2 || style == 3 && side == 1 ? Params.FT_NOTCH : Params.FT_BAND;
            steep |= style == 2;
            if (style == 2 && side == 1) return Params.FT_NOTCH;
            if (side == 1) return Params.FT_BAND;
            if (side == 2) return steep ? Params.FT_HIGH24 : Params.FT_HIGH12;
            if (model == 2 || model == 1) return steep ? Params.FT_LADDER24 : Params.FT_LADDER12;
            return steep ? Params.FT_LOW24 : Params.FT_LOW12;
        }

        // ---- voices, envelopes and LFOs ----

        private void voices() {
            int many = (int) get("polyphony", 8);
            p[Params.V_MODE] = many > 1 ? 0 : on("legato") ? 2 : 1;
            p[Params.V_VOICES] = Math.max(1, Math.min(16, many));
            double glide = Math.pow(2, get("portamento_time", -10));
            p[Params.V_GLIDE] = glide < 0.004 ? 0 : Math.min(1, Params.fromGlide(glide * 1000));
            p[Params.V_DRIFT] = 0;
            p[Params.V_VELOCITY] = (float) Math.max(0.3, Math.min(1, get("velocity_track", 0)));
            p[Params.V_PITCH] = (float) Math.max(-24, Math.min(24, Math.rint(get("voice_transpose", 0))));
            p[Params.V_LEVEL] = 0.7f;
            JSONArray names = null;
            String[] m = {"Macro 1", "Macro 2", "Macro 3", "Macro 4"};
            for (int i = 0; i < 4; i++) {
                String n = clean(file.optString("macro" + (i + 1), ""), 20);
                if (!n.isEmpty()) m[i] = n.charAt(0) + n.substring(1).toLowerCase(java.util.Locale.ROOT);
                p[Params.MACRO + i] = (float) get("macro_control_" + (i + 1), 0);
                sources.put("macro_control_" + (i + 1), Project.Mod.MACRO1 + i);
            }
            out.track.macros = m;
        }

        private void envelope(int from, int to) {
            String q = "env_" + from + "_";
            int at = Params.ENV + to * Params.ENV_SIZE;
            boolean amp = from == 1;
            double attack = Math.pow(get(q + "attack", 0.15), 4), sustain = get(q + "sustain", 1);
            p[at + Params.E_ATTACK] = Params.fromMs(attack * 1000 * (amp ? K[K_ATTACK] : 1));
            p[at + Params.E_HOLD] = Params.fromMs(1000 * Math.pow(get(q + "hold", 0), 4));
            p[at + Params.E_DECAY] = Params.fromMs(1000 * Math.pow(get(q + "decay", 1), 4));
            p[at + Params.E_RELEASE] = Params.fromMs(1000 * Math.pow(get(q + "release", 0.55), 4));
            p[at + Params.E_SUSTAIN] = (float) (amp ? sustain * sustain : sustain);
            sources.put("env_" + from, to == 0 ? Project.Mod.ENV1 : to == 1 ? Project.Mod.ENV2 : Project.Mod.ENV3);
        }

        /** How much a source does in this sound. */
        private double weight(String from) {
            double w = 0;
            for (Wire x : wires) if (x.from.equals(from)) w += 0.1 + Math.abs(x.amount) * (x.to.contains("transpose") || x.to.contains("cutoff") || x.to.contains("level") ? 2 : 1);
            return w;
        }

        /** The busiest sources whose name starts like this, best first. */
        private List<String> busiest(String start, int first, int last) {
            List<String> l = new ArrayList<>();
            for (int i = first; i <= last; i++) if (weight(start + i) > 0) l.add(start + i);
            Collections.sort(l, new Comparator<String>() { @Override public int compare(String a, String b) { return Double.compare(weight(b), weight(a)); } });
            return l;
        }

        private void envelopes() {
            envelope(1, 0);
            List<String> l = busiest("env_", 2, 6);
            for (int i = 0; i < l.size(); i++) if (i < 2) envelope(Integer.parseInt(l.get(i).substring(4)), i + 1); else note("more than two extra envelopes");
        }

        private void waves() {
            List<String> l = busiest("lfo_", 1, 8), dice = busiest("random_", 1, 4);
            int k = 0;
            for (String x : l) if (k < Params.LFOS) lfo(x, k++); else note("more than four LFOs");
            for (String x : dice) if (k < Params.LFOS) random(x, k++); else sources.put(x, Project.Mod.RANDOM);
        }

        private static final double[] STEPS = {0, 512, 256, 128, 64, 32, 16, 8, 4, 2, 1, 0.5, 0.25};

        /** Length in sixteenth steps of a time that follows the tempo, or 0 when it runs in seconds. */
        private double steps(String q) {
            int sync = (int) get(q + "sync", 1);
            if (sync < 1 || sync > 3) return 0;
            double x = STEPS[(int) Math.max(1, Math.min(12, get(q + "tempo", 7)))];
            return sync == 2 ? x * 1.5 : sync == 3 ? x * 2 / 3 : x;
        }

        private void rate(String q, int at) {
            double x = steps(q);
            p[at + Params.L_SYNC] = x > 0 ? 1 : 0;
            p[at + Params.L_RATE] = x > 0 ? Params.fromCycle(x) : Math.max(0, Math.min(1, Params.fromRate(Math.pow(2, get(q + "frequency", 1)))));
        }

        private void lfo(String from, int to) {
            int at = Params.LFO + to * Params.LFO_SIZE, type = (int) get(from + "_sync_type", 0);
            p[at + Params.L_SHAPE] = Params.DRAWN;
            rate(from + "_", at);
            p[at + Params.L_MODE] = type == 1 ? 0 : type == 2 || type == 3 ? 2 : 1;
            p[at + Params.L_FADE] = Params.fromMs(1000 * Math.max(0, get(from + "_fade_time", 0)));
            JSONArray all = s.optJSONArray("lfos");
            JSONObject o = all == null ? null : all.optJSONObject(Integer.parseInt(from.substring(4)) - 1);
            float[] d = out.track.drawn[to];
            if (o != null) {
                double[] y = line(o, 32 * Project.DRAW);
                double shift = get(from + "_phase", 0);
                for (int i = 0; i < Project.DRAW; i++) {
                    double sum = 0;
                    // Every point stands for its own small stretch of the line, but never reaches across the ends.
                    for (int k = -8; k < 8; k++) {
                        int spot = Math.max(0, Math.min(y.length - 1, i * (y.length - 1) / (Project.DRAW - 1) + (i == 0 ? 0 : i == Project.DRAW - 1 ? 0 : k)));
                        sum += y[(int) Math.floorMod(Math.round(spot + shift * y.length), (long) y.length)];
                    }
                    d[i] = (float) (sum / 16);
                }
            }
            sources.put(from, Project.Mod.LFO1 + to);
        }

        private void random(String from, int to) {
            int at = Params.LFO + to * Params.LFO_SIZE;
            p[at + Params.L_SHAPE] = (int) get(from + "_style", 0) == 1 ? 5 : 6;
            rate(from + "_", at);
            p[at + Params.L_MODE] = on(from + "_sync_type") ? 0 : 1;
            sources.put(from, -(Project.Mod.LFO1 + to)); // swings both ways
        }

        // ---- effects ----

        private static float mix(double d) {
            d = Math.max(0, Math.min(1, d));
            double t = Math.tan(d * Math.PI / 2);
            return (float) (d <= 0.5 ? t / 2 : 1 - 0.5 / t);
        }

        private void effects() {
            fx(Params.X_DRIVE, "distortion", "distortion_drive", "distortion_mix");
            if (on("distortion_on")) {
                p[Params.fx(Params.X_DRIVE, 1)] = new int[]{0, 1, 3, 3, 4, 5}[(int) Math.max(0, Math.min(5, get("distortion_type", 0)))];
                double push = get("distortion_drive", 0); // below zero it hardly bends anything
                if (push < 0) p[Params.fx(Params.X_DRIVE, 5)] *= Math.pow(10, push / 12);
                if (get("distortion_filter_order", 0) > 0) note("a filter inside the distortion");
            }
            boolean flange = on("flanger_on") && !on("chorus_on");
            fx(Params.X_CHORUS, "chorus", "chorus_dry_wet", "chorus_feedback", "chorus_mod_depth");
            if (flange) {
                fx(Params.X_CHORUS, "flanger", "flanger_dry_wet", "flanger_feedback", "flanger_mod_depth");
                p[Params.fx(Params.X_CHORUS, 1)] = 3;
            } else if (on("flanger_on")) note("a flanger");
            String c = flange ? "flanger_" : "chorus_";
            double x = steps(c);
            p[Params.fx(Params.X_CHORUS, 2)] = Math.max(0, Math.min(1, Params.fromRate(x > 0 ? 8 / x : Math.pow(2, get(c + "frequency", -3)))));
            fx(Params.X_PHASER, "phaser", "phaser_dry_wet", "phaser_feedback", "phaser_mod_depth", "phaser_center");
            x = steps("phaser_");
            p[Params.fx(Params.X_PHASER, 1)] = Math.max(0, Math.min(1, Params.fromRate(x > 0 ? 8 / x : Math.pow(2, get("phaser_frequency", -3)))));
            fx(Params.X_EQ, "eq", "eq_low_gain", "eq_band_gain", "eq_high_gain", "eq_band_cutoff");
            if (on("eq_on")) {
                if (get("eq_low_mode", 0) > 0.5) { p[Params.fx(Params.X_EQ, 5)] = hz(get("eq_low_cutoff", 40)); p[Params.fx(Params.X_EQ, 1)] = 0.5f; }
                if (get("eq_high_mode", 0) > 0.5) p[Params.fx(Params.X_EQ, 4)] = filter[0] == 4 || filter[1] == 4 ? 0.5f : (float) Math.max(0, 0.5 - (126 - get("eq_high_cutoff", 100)) / 60);
            }
            fx(Params.X_COMP, "compressor", "compressor_mix");
            if (on("compressor_on")) {
                p[Params.fx(Params.X_COMP, 1)] = 2;
                p[Params.fx(Params.X_COMP, 5)] = 1;
                int bands = (int) get("compressor_enabled_bands", 0);
                if (bands == 3) p[Params.fx(Params.X_COMP, 1)] = 0;
                else {
                    // Their three bands have their own gain. Here the equaliser after it leans the same way.
                    double low = bands == 2 ? 0 : get("compressor_low_gain", 16.3) - 16.3, mid = get("compressor_band_gain", 11.7) - 11.7, high = bands == 1 ? 0 : get("compressor_high_gain", 16.3) - 16.3;
                    double all = (low + 2 * mid + high) / 4, k = K[K_TILT] * get("compressor_mix", 1) / 30;
                    if (Math.max(Math.abs(low - all), Math.max(Math.abs(mid - all), Math.abs(high - all))) > 3) {
                        int at = Params.fx(Params.X_EQ, 0);
                        p[at] = 1;
                        p[at + 1] += (low - all) * k;
                        p[at + 2] += (mid - all) * k;
                        p[at + 4] += (high - all) * k;
                    }
                }
            }
            fx(Params.X_DELAY, "delay", "delay_dry_wet", "delay_feedback");
            if (on("delay_on")) {
                x = steps("delay_");
                if (x == 0) x = 8 / Math.pow(2, get("delay_frequency", 2)); // seconds, at 120 beats a minute
                int best = 0;
                for (int i = 0; i < Params.DIVISION.length; i++) if (Math.abs(Math.log(Params.DIVISION[i] / x)) < Math.abs(Math.log(Params.DIVISION[best] / x))) best = i;
                p[Params.fx(Params.X_DELAY, 1)] = best;
                p[Params.fx(Params.X_DELAY, 4)] = get("delay_style", 0) >= 2 ? 0 : 2;
            }
            fx(Params.X_REVERB, "reverb", "reverb_dry_wet");
            if (on("reverb_on")) {
                double sec = Math.pow(2, get("reverb_decay_time", 0));
                boolean hall = sec > 2;
                p[Params.fx(Params.X_REVERB, 1)] = hall ? 1 : 0;
                p[Params.fx(Params.X_REVERB, 2)] = (float) Math.min(1, hall ? Math.cbrt((sec - 0.9) / 11) : Math.sqrt(Math.max(0, sec - 0.18) / 1.9));
                p[Params.fx(Params.X_REVERB, 4)] = Params.fromMs(1000 * Math.max(0, Math.min(0.3, get("reverb_delay", 0))));
                double bright = get("reverb_pre_high_cutoff", 110) + get("reverb_high_shelf_gain", -1) * 4;
                p[Params.fx(Params.X_REVERB, 3)] = (float) Math.max(0.1, Math.min(0.9, 0.5 + (bright - 106) / 90));
            }
        }

        private void fx(int module, String name, String... values) {
            boolean on = on(name + "_on");
            p[Params.fx(module, 0)] = on ? 1 : 0;
            if (on) for (String v : values) set(v);
        }

        /** Their nine effects can stand in any order, which is packed into one number. */
        private void order() {
            int code = (int) get("effect_chain_order", 0);
            int[] o = new int[9];
            for (int i = 0; i < 9; i++) o[i] = i;
            for (int i = 0; i < 9; i++) {
                int left = 9 - i, last = left - 1, back = code % left, at = last - back;
                code /= left;
                int v = o[at];
                System.arraycopy(o, at + 1, o, at, last - at);
                o[last] = v;
            }
            // Chorus, compressor, delay, distortion, equaliser, filter, flanger, phaser, reverb.
            int[] ours = {Params.X_CHORUS, Params.X_COMP, Params.X_DELAY, Params.X_DRIVE, Params.X_EQ, -1, on("chorus_on") ? -1 : Params.X_CHORUS, Params.X_PHASER, Params.X_REVERB};
            if (on("flanger_on") && !on("chorus_on")) ours[0] = -1; else ours[6] = -1;
            int[] to = new int[Params.FX_COUNT];
            int n = 0;
            for (int v : o) if (ours[v] >= 0) to[n++] = ours[v];
            to[n] = Params.X_GATE;
            out.track.order = to;
        }

        // ---- one control ----

        private static float hz(double midi) { return Math.max(0, Math.min(1, Params.fromHz(440 * Math.pow(2, (midi - 69) / 12)))); }

        /** Our control for one of theirs, or -1. */
        private int id(String n) {
            if (n.startsWith("osc_") && n.length() > 6) {
                int o = n.charAt(4) - '1';
                if (o < 0 || o > 2 || !on("osc_" + (o + 1) + "_on")) return -1;
                int at = Params.OSC + place[o] * Params.OSC_SIZE;
                if (o == below) return n.endsWith("level") ? Params.SUB_LEVEL : -1;
                if (o == hiss) return n.endsWith("level") ? Params.NOISE_LEVEL : -1;
                switch (n.substring(6)) {
                    case "wave_frame": return at + Params.O_FRAME;
                    case "tune": return at + Params.O_FINE;
                    case "unison_detune": return at + Params.O_DETUNE;
                    case "unison_blend": return at + Params.O_BLEND;
                    case "stereo_spread": return at + Params.O_WIDTH;
                    case "level": return at + Params.O_LEVEL;
                    case "pan": return at + Params.O_PAN;
                    case "random_phase": return at + Params.O_PHASE;
                    case "distortion_amount": return at + Params.O_AMOUNT;
                    default: return -1;
                }
            }
            if (n.equals("sample_level")) return !on("sample_on") || hiss >= 0 ? -1 : noise ? Params.NOISE_LEVEL : Params.REC + Params.R_LEVEL;
            if (n.startsWith("filter_")) for (int f = 0; f < 2; f++) {
                if (filter[f] == 0 || !n.startsWith(name(filter[f]))) continue;
                int at = Params.FILTER + f * Params.FILTER_SIZE;
                switch (n.substring(name(filter[f]).length())) {
                    case "cutoff": case "formant_y": return at + Params.F_CUTOFF;
                    case "resonance": return at + Params.F_RESONANCE;
                    case "drive": return at + Params.F_DRIVE;
                    case "mix": return at + Params.F_MIX;
                    default: return -1;
                }
            }
            boolean flange = on("flanger_on") && !on("chorus_on");
            if (n.startsWith("flanger_") && !flange || n.startsWith("chorus_") && flange) return -1;
            switch (n) {
                case "distortion_drive": return on("distortion_on") ? Params.fx(Params.X_DRIVE, 2) : -1;
                case "distortion_mix": return on("distortion_on") ? Params.fx(Params.X_DRIVE, 5) : -1;
                case "chorus_dry_wet": case "flanger_dry_wet": return Params.fx(Params.X_CHORUS, 5);
                case "chorus_feedback": case "flanger_feedback": return Params.fx(Params.X_CHORUS, 4);
                case "chorus_mod_depth": case "flanger_mod_depth": return Params.fx(Params.X_CHORUS, 3);
                case "phaser_dry_wet": return Params.fx(Params.X_PHASER, 5);
                case "phaser_feedback": return Params.fx(Params.X_PHASER, 3);
                case "phaser_mod_depth": return Params.fx(Params.X_PHASER, 2);
                case "phaser_center": return Params.fx(Params.X_PHASER, 4);
                case "eq_low_gain": return Params.fx(Params.X_EQ, 1);
                case "eq_band_gain": return Params.fx(Params.X_EQ, 2);
                case "eq_band_cutoff": return Params.fx(Params.X_EQ, 3);
                case "eq_high_gain": return Params.fx(Params.X_EQ, 4);
                case "compressor_mix": return on("compressor_on") ? Params.fx(Params.X_COMP, 2) : -1;
                case "delay_dry_wet": return on("delay_on") ? Params.fx(Params.X_DELAY, 5) : -1;
                case "delay_feedback": return Params.fx(Params.X_DELAY, 2);
                case "reverb_dry_wet": return on("reverb_on") ? Params.fx(Params.X_REVERB, 5) : -1;
                case "volume": case "voice_amplitude": return Params.V_LEVEL;
                default:
            }
            return -1;
        }

        /** Lowest and highest value of a control of theirs, which is what a wire at full strength covers. */
        private static double range(String n) {
            if (n.endsWith("wave_frame")) return 256;
            if (n.endsWith("transpose")) return 96;
            if (n.endsWith("_tune") || n.endsWith("_pan") || n.endsWith("_feedback") && !n.startsWith("phaser")) return 2;
            if (n.endsWith("unison_detune")) return 10;
            if (n.endsWith("cutoff") || n.endsWith("phaser_center")) return 128;
            if (n.endsWith("eq_low_gain") || n.endsWith("eq_band_gain") || n.endsWith("eq_high_gain")) return 30;
            if (n.equals("distortion_drive")) return 60;
            if (n.equals("phaser_mod_depth")) return 48;
            if (n.endsWith("_drive")) return 20;
            return 1;
        }

        private static double rest(String n) {
            if (n.endsWith("_level") || n.endsWith("_dry_wet")) return n.startsWith("osc") || n.startsWith("sample") ? 0.70710678 : 0.5;
            if (n.endsWith("unison_detune")) return 4.472136;
            if (n.endsWith("unison_blend")) return 0.8;
            if (n.endsWith("stereo_spread") || n.endsWith("random_phase") || n.endsWith("_mix")) return 1;
            if (n.equals("phaser_mod_depth")) return 24;
            if (n.endsWith("resonance") || n.endsWith("distortion_amount") || n.endsWith("mod_depth") || n.equals("delay_feedback")) return 0.5;
            if (n.endsWith("cutoff") || n.endsWith("phaser_center")) return n.startsWith("filter") ? 60 : 80;
            return 0;
        }

        /** Translates a value of theirs to ours. */
        private double to(String n, double v) {
            if (n.startsWith("osc_")) {
                int o = n.charAt(4) - '1';
                switch (n.substring(6)) {
                    case "wave_frame": return v / PLACES;
                    case "tune": case "pan": return 0.5 + v / 2;
                    case "level": return Math.max(0, v) * (o == below ? K[K_SUB] : lift[place[o]]);
                    case "unison_detune": {
                        double cents = Math.max(1, get("osc_" + (o + 1) + "_detune_range", 2)) * v * Math.abs(v);
                        return Math.min(1, Math.pow(Math.max(0, cents) * K[K_DETUNE] / 100, 1 / 1.7));
                    }
                    case "distortion_amount": return bent(o, v);
                    default: return v;
                }
            }
            if (n.endsWith("cutoff") && n.startsWith("filter") && get(n.replace("cutoff", "model"), 0) == 4) v -= K[K_DIODE]; // their diode filter closes early
            if (n.endsWith("cutoff") || n.equals("phaser_center")) return Params.fromHz(440 * Math.pow(2, (v - 69) / 12));
            if (n.endsWith("formant_y")) return v;
            if (n.equals("sample_level")) return noise ? v * K[K_HISS] : v;
            if (n.equals("distortion_drive")) return v / 30 * K[K_DRIVE];
            if (n.endsWith("_drive")) return v / 20 * K[K_PUSH];
            if (n.endsWith("resonance")) return v * K[K_PEAK];
            if (n.equals("phaser_mod_depth")) return v / 48;
            if (n.startsWith("eq_")) return 0.5 + v / 30;
            if (n.endsWith("_dry_wet")) return Math.min(1, mix(v) * (n.startsWith("reverb") ? K[K_ROOM] : n.startsWith("delay") ? K[K_ECHO] : n.startsWith("chorus") ? K[K_CHORUS] : 1));
            if (n.equals("compressor_mix")) return v * K[K_COMP];
            if (n.endsWith("_feedback")) return Math.abs(v);
            if (n.equals("volume")) return v / 7399;
            return v;
        }

        /** Strength of a warp. Several of theirs rest in the middle. */
        private double bent(int o, double a) {
            switch ((int) get("osc_" + (o + 1) + "_distortion_type", 0)) {
                case 1: return 8 * (a - 0.5) / 3.5;
                case 2: return 8 * (a - 0.5) / 3;
                case 4: return Math.abs(a - 0.5) * 1.3;
                case 5: return Math.abs(a - 0.5) * 1.1;
                case 6: return a / 0.95;
                case 7: case 8: return a * 2.3;
                default: return a;
            }
        }

        private void set(String n) {
            int id = id(n);
            if (id >= 0) p[id] = (float) to(n, get(n, rest(n)));
        }

        // ---- wires ----

        private void add(int source, int target, double amount) {
            if (Math.abs(amount) < 0.0005) return;
            for (Project.Mod m : mods) if (m.source == source && m.target == target) { m.amount = (float) Math.max(-1, Math.min(1, m.amount + amount)); return; }
            mods.add(new Project.Mod(source, target, (float) Math.max(-1, Math.min(1, amount))));
        }

        private void connect() {
            double[] bend = new double[1];
            for (Wire w : wires) wire(w, bend);
            if (bend[0] != 0) p[Params.V_PITCH] += Math.rint(bend[0]);
            // The filter has its own way to the filter envelope, which saves a wire.
            for (int f = 0; f < 2; f++) for (int i = 0; i < mods.size(); i++) {
                Project.Mod m = mods.get(i);
                if (m.source != Project.Mod.ENV2 || m.target != Params.FILTER + f * Params.FILTER_SIZE + Params.F_CUTOFF || Math.abs(m.amount) > 0.8) continue;
                p[m.target - Params.F_CUTOFF + Params.F_ENV] = (float) (0.5 + m.amount * 9.965784 / 16);
                mods.remove(i--);
            }
            if (mods.size() <= Project.MAX_MODS) return;
            note("more than " + Project.MAX_MODS + " wires");
            Collections.sort(mods, new Comparator<Project.Mod>() { @Override public int compare(Project.Mod a, Project.Mod b) { return Float.compare(matter(b), matter(a)); } });
            while (mods.size() > Project.MAX_MODS) {
                Project.Mod m = mods.remove(mods.size() - 1);
                if (m.source >= Project.Mod.MACRO1 && m.source <= Project.Mod.MACRO4 && m.target < Params.PATCH_END)
                    p[m.target] = Params.clamp(m.target, p[m.target] + m.amount * p[Params.MACRO + m.source - Project.Mod.MACRO1] * (Params.HIGH[m.target] - Params.LOW[m.target]));
            }
        }

        private static float matter(Project.Mod m) { return Math.abs(m.amount) * (m.target == Project.Mod.PITCH ? 8 : m.source >= Project.Mod.MACRO1 && m.source <= Project.Mod.MACRO4 ? 0.7f : 1); }

        private void wire(Wire w, double[] bend) {
            Integer known = sources.get(w.from);
            double scale = 1, shift = w.both ? -0.5 : 0;
            int from;
            switch (w.from) {
                case "velocity": from = Project.Mod.VELOCITY; break;
                case "note": from = Project.Mod.KEY; shift += 60 / 128.0; scale = 48 / 128.0; break;
                case "slide": from = Project.Mod.SLIDE; break;
                case "mod_wheel": case "aftertouch": case "pitch_wheel": case "lift": return; // at rest while nothing is connected
                default:
                    if (known == null) return;
                    from = known;
                    if (from < 0) { from = -from; shift += 0.5; scale = 0.5; }
            }
            // The source gives scale * x + shift, x being ours.
            if (w.to.equals("voice_tune")) { add(from, Project.Mod.PITCH, w.amount * 2 * scale / 48); return; }
            if (w.to.endsWith("transpose")) { transpose(w, from, scale, shift, bend); return; }
            if (w.to.startsWith("lfo_") && w.to.endsWith("_frequency")) {
                Integer l = sources.get(w.to.substring(0, 5));
                if (l != null && l > 0) add(from, Params.LFO + (l - Project.Mod.LFO1) * Params.LFO_SIZE + Params.L_RATE, w.amount * scale * 9 / 10.97);
                return;
            }
            int id = id(w.to);
            if (id < 0) return;
            // Curved controls are followed from where they stand to where the wire takes them.
            double base = get(w.to, rest(w.to)), full = w.amount * range(w.to);
            double low = base + full * shift, high = base + full * (shift + scale);
            double a = to(w.to, low), b = to(w.to, high);
            boolean bounded = Params.KIND[id] != Params.HZ;
            if (bounded) { a = Math.max(0, Math.min(1, a)); b = Math.max(0, Math.min(1, b)); }
            p[id] += (float) (a - to(w.to, base));
            add(from, id, b - a);
        }

        /** Pitch wires: when all layers move together the whole voice bends, otherwise one oscillator steps. */
        private void transpose(Wire w, int from, double scale, double shift, double[] bend) {
            double semis = w.amount * 96;
            if (w.to.equals("voice_transpose")) { add(from, Project.Mod.PITCH, semis * scale / 48); bend[0] += semis * shift; return; }
            if (!w.to.startsWith("osc_")) return;
            int o = w.to.charAt(4) - '1';
            if (o < 0 || o > 2 || !on("osc_" + (o + 1) + "_on")) return;
            double same = 0, all = 0;
            boolean first = true;
            for (int i = 0; i < 3; i++) {
                if (!on("osc_" + (i + 1) + "_on")) continue;
                double g = get("osc_" + (i + 1) + "_level", 0.7);
                if (wired("osc_" + (i + 1) + "_level")) g = Math.max(g, 0.5);
                all += g * g;
                for (Wire x : wires) if (x.from.equals(w.from) && x.to.equals("osc_" + (i + 1) + "_transpose") && Math.abs(x.amount - w.amount) < 0.02) { same += g * g; if (i < o) first = false; break; }
            }
            if (same >= 0.5 * all) {
                if (!first) return; // the first of them speaks for all
                add(from, Project.Mod.PITCH, semis * scale / 48);
                bend[0] += semis * shift;
                return;
            }
            int at = Params.OSC + place[o] * Params.OSC_SIZE;
            if (Math.abs(semis * scale) <= 24) add(from, at + Params.O_SEMI, semis * scale / 24); else add(from, at + Params.O_OCTAVE, semis * scale / 12 / 8);
            p[at + Params.O_SEMI] += Math.rint(semis * shift);
        }
    }
}
