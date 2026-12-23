package app.monogrid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything that is saved: patterns, mixer, master effects and the song chain. */
final class Project {
    static final int TRACKS = 8, STEPS = 64, PATTERNS = 8, MAX_CHAIN = 16;
    static final int VOL = 0, PITCH = 1, DECAY = 2, PAN = 3, FILTER = 4, DRIVE = 5, DELAY = 6, REVERB = 7;
    static final int M_VOL = 0, M_SWING = 1, M_FILTER = 2, M_DRIVE = 3, M_DUCK = 4, M_TIME = 5, M_FEEDBACK = 6, M_SIZE = 7;
    static final int MIN_BPM = 50, MAX_BPM = 220;

    static final int VEL = 0, ROLL = 1, NOTE = 2, CHANCE = 3, TIME = 4;
    /** What an empty step holds, and the allowed range, for each lane above. */
    private static final int[] REST = {0, 1, 0, 100, 0}, LOW = {0, 1, -12, 10, -40}, HIGH = {100, 4, 12, 100, 40};

    static final class Pattern {
        volatile int length = 16;
        /** [lane][track][step]. Time is a shift in percent of a step, negative for early. */
        final byte[][][] data = new byte[5][TRACKS][STEPS];
        final byte[][] vel = data[VEL], roll = data[ROLL], note = data[NOTE], chance = data[CHANCE], time = data[TIME];

        void clearStep(int t, int s) { for (int k = 0; k < data.length; k++) data[k][t][s] = (byte) REST[k]; }

        void clear() {
            for (int t = 0; t < TRACKS; t++) for (int s = 0; s < STEPS; s++) clearStep(t, s);
        }

        void copyStep(int t, int from, int to) { for (byte[][] d : data) d[t][to] = d[t][from]; }

        boolean same(Pattern o) {
            if (length != o.length) return false;
            for (int k = 0; k < data.length; k++) {
                for (int t = 0; t < TRACKS; t++) if (!java.util.Arrays.equals(data[k][t], o.data[k][t])) return false;
            }
            return true;
        }

        /** Rotates one track by a step, within the pattern length. */
        void nudge(int t, int by) {
            int n = length;
            for (byte[][] d : data) {
                byte[] old = d[t].clone();
                for (int s = 0; s < n; s++) d[t][((s + by) % n + n) % n] = old[s];
            }
        }

        /** Small random level and timing differences, like a person playing. Main beats move least. */
        void humanise(int t, java.util.Random r) {
            for (int s = 0; s < length; s++) {
                if (vel[t][s] == 0) continue;
                int loose = s % 4 == 0 ? 4 : 10;
                vel[t][s] = (byte) Math.max(15, Math.min(100, vel[t][s] + r.nextInt(loose * 2 + 1) - loose));
                time[t][s] = (byte) (r.nextInt(loose * 2 + 1) - loose);
            }
        }

        boolean isEmpty() { return isEmpty(0, STEPS); }

        boolean isEmpty(int from, int to) {
            for (byte[] v : vel) for (int s = from; s < to; s++) if (v[s] != 0) return false;
            return true;
        }

        void copyFrom(Pattern o) {
            length = o.length;
            for (int k = 0; k < data.length; k++) {
                for (int t = 0; t < TRACKS; t++) System.arraycopy(o.data[k][t], 0, data[k][t], 0, STEPS);
            }
        }

        /** Spreads hits as evenly as possible over 16 steps, then repeats that over the whole pattern. */
        void euclid(int t, int hits, int shift) {
            for (int s = 0; s < STEPS; s++) {
                int i = ((s - shift) % 16 + 16) % 16;
                clearStep(t, s);
                if (s < length && i * hits % 16 < hits) vel[t][s] = (byte) (s % 4 == 0 ? 95 : 72);
            }
        }

        /** Small random changes to one track: moves, ghosts, rolls and level shifts. Beats 1 and 3 stay put. */
        void vary(int t, java.util.Random r) {
            for (int n = Math.max(2, length / 8); n > 0; n--) {
                int s = r.nextInt(length);
                if (s % 8 == 0) continue;
                if (vel[t][s] == 0) {
                    vel[t][s] = (byte) (35 + r.nextInt(45));
                    note[t][s] = note[t][s / 4 * 4];
                } else {
                    switch (r.nextInt(4)) {
                        case 0: roll[t][s] = (byte) (2 + r.nextInt(2)); break;
                        case 1: vel[t][s] = (byte) (40 + r.nextInt(61)); break;
                        case 2: chance[t][s] = (byte) (40 + 10 * r.nextInt(5)); break;
                        default: clearStep(t, s);
                    }
                }
            }
        }

        /** Longer patterns start as a repeat of page 1, so extending never leaves a silent gap. */
        void setLength(int n) {
            for (int page = length / 16; page < n / 16; page++) {
                int at = page * 16;
                if (!isEmpty(at, at + 16)) continue;
                for (byte[][] d : data) for (byte[] row : d) System.arraycopy(row, 0, row, at, 16);
            }
            length = n;
        }
    }

    volatile int kit;
    volatile int bpm = 120;
    /** Index into {@link Generator#SCALES}. */
    volatile int scale = 1;
    final Pattern[] patterns = new Pattern[PATTERNS];
    final float[][] track = new float[TRACKS][8];
    final boolean[] mute = new boolean[TRACKS], solo = new boolean[TRACKS];
    float[] master = new float[8];
    /** Song entries as {pattern, repeats}. The audio thread reads this too. */
    final List<int[]> chain = Collections.synchronizedList(new ArrayList<int[]>());

    Project() {
        for (int i = 0; i < PATTERNS; i++) { patterns[i] = new Pattern(); patterns[i].clear(); }
    }

    boolean audible(int t) {
        if (mute[t]) return false;
        for (boolean s : solo) if (s) return solo[t];
        return true;
    }

    int[] chainAt(int i) {
        synchronized (chain) { return i >= 0 && i < chain.size() ? chain.get(i) : null; }
    }

    /** Song length in steps, counting repeats. */
    int songSteps() {
        int n = 0;
        synchronized (chain) { for (int[] c : chain) n += patterns[c[0]].length * c[1]; }
        return n;
    }

    // ---- saving ----

    private static String hex(byte[] b) {
        String d = "0123456789abcdef";
        StringBuilder s = new StringBuilder(b.length * 2);
        for (byte v : b) s.append(d.charAt(v >> 4 & 15)).append(d.charAt(v & 15));
        return s.toString();
    }

    private static void unhex(String s, byte[] into, int lo, int hi) {
        for (int i = 0; i < into.length && i * 2 + 1 < s.length(); i++) {
            into[i] = (byte) Math.max(lo, Math.min(hi, (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16)));
        }
    }

    private static JSONArray floats(float[] f) throws JSONException {
        JSONArray a = new JSONArray();
        for (float v : f) a.put(Math.round(v * 1000) / 1000.0);
        return a;
    }

    private static void floats(JSONArray a, float[] into) {
        for (int i = 0; i < into.length; i++) into[i] = (float) Math.max(0, Math.min(1, a.optDouble(i, into[i])));
    }

    String save() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 2).put("scale", scale).put("kit", kit).put("bpm", bpm).put("master", floats(master));
            JSONArray ts = new JSONArray();
            for (int t = 0; t < TRACKS; t++) {
                ts.put(new JSONObject().put("p", floats(track[t])).put("m", mute[t]).put("s", solo[t]));
            }
            o.put("tracks", ts);
            JSONArray ps = new JSONArray();
            for (Pattern p : patterns) {
                JSONObject j = new JSONObject().put("len", p.length);
                if (!p.isEmpty()) {
                    JSONArray rows = new JSONArray();
                    for (byte[][] d : p.data) for (byte[] row : d) rows.put(hex(row));
                    j.put("rows", rows);
                }
                ps.put(j);
            }
            o.put("patterns", ps);
            JSONArray c = new JSONArray();
            synchronized (chain) { for (int[] e : chain) c.put(e[0]).put(e[1]); }
            return o.put("chain", c).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static Project load(String s) throws JSONException {
        JSONObject o = new JSONObject(s);
        Project p = Kits.blank(Math.max(0, Math.min(Kits.COUNT - 1, o.getInt("kit"))));
        p.bpm = Math.max(MIN_BPM, Math.min(MAX_BPM, o.getInt("bpm")));
        p.scale = Math.max(0, Math.min(Generator.SCALES.length - 1, o.optInt("scale", 1)));
        floats(o.getJSONArray("master"), p.master);
        JSONArray ts = o.getJSONArray("tracks"), ps = o.getJSONArray("patterns"), c = o.getJSONArray("chain");
        for (int t = 0; t < TRACKS; t++) {
            JSONObject j = ts.getJSONObject(t);
            floats(j.getJSONArray("p"), p.track[t]);
            p.mute[t] = j.optBoolean("m");
            p.solo[t] = j.optBoolean("s");
        }
        for (int i = 0; i < PATTERNS; i++) {
            JSONObject j = ps.getJSONObject(i);
            p.patterns[i].length = Math.max(1, Math.min(4, j.getInt("len") / 16)) * 16;
            JSONArray rows = j.optJSONArray("rows");
            if (rows == null) continue;
            boolean old = o.getInt("v") == 1; // version 1 stored rows by track and had no timing lane
            for (int t = 0; t < TRACKS; t++) {
                for (int k = 0; k < (old ? 4 : 5); k++) {
                    unhex(rows.getString(old ? t * 4 + k : k * TRACKS + t), p.patterns[i].data[k][t], LOW[k], HIGH[k]);
                }
            }
        }
        for (int i = 0; i + 1 < c.length() && p.chain.size() < MAX_CHAIN; i += 2) {
            p.chain.add(new int[]{Math.max(0, Math.min(PATTERNS - 1, c.getInt(i))), Math.max(1, Math.min(8, c.getInt(i + 1)))});
        }
        return p;
    }
}
