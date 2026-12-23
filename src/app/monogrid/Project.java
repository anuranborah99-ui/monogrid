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

    static final class Pattern {
        volatile int length = 16;
        final byte[][] vel = new byte[TRACKS][STEPS];
        final byte[][] roll = new byte[TRACKS][STEPS];
        final byte[][] note = new byte[TRACKS][STEPS];
        final byte[][] chance = new byte[TRACKS][STEPS];

        void clearStep(int t, int s) { vel[t][s] = 0; roll[t][s] = 1; note[t][s] = 0; chance[t][s] = 100; }

        void clear() {
            for (int t = 0; t < TRACKS; t++) for (int s = 0; s < STEPS; s++) clearStep(t, s);
        }

        boolean isEmpty() { return isEmpty(0, STEPS); }

        boolean isEmpty(int from, int to) {
            for (byte[] v : vel) for (int s = from; s < to; s++) if (v[s] != 0) return false;
            return true;
        }

        void copyFrom(Pattern o) {
            length = o.length;
            for (int t = 0; t < TRACKS; t++) {
                System.arraycopy(o.vel[t], 0, vel[t], 0, STEPS);
                System.arraycopy(o.roll[t], 0, roll[t], 0, STEPS);
                System.arraycopy(o.note[t], 0, note[t], 0, STEPS);
                System.arraycopy(o.chance[t], 0, chance[t], 0, STEPS);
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
                for (int t = 0; t < TRACKS; t++) {
                    System.arraycopy(vel[t], 0, vel[t], at, 16);
                    System.arraycopy(roll[t], 0, roll[t], at, 16);
                    System.arraycopy(note[t], 0, note[t], at, 16);
                    System.arraycopy(chance[t], 0, chance[t], at, 16);
                }
            }
            length = n;
        }
    }

    volatile int kit;
    volatile int bpm = 120;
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
            o.put("v", 1).put("kit", kit).put("bpm", bpm).put("master", floats(master));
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
                    for (int t = 0; t < TRACKS; t++) {
                        rows.put(hex(p.vel[t])).put(hex(p.roll[t])).put(hex(p.note[t])).put(hex(p.chance[t]));
                    }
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
            for (int t = 0; rows != null && t < TRACKS; t++) {
                unhex(rows.getString(t * 4), p.patterns[i].vel[t], 0, 100);
                unhex(rows.getString(t * 4 + 1), p.patterns[i].roll[t], 1, 4);
                unhex(rows.getString(t * 4 + 2), p.patterns[i].note[t], -12, 12);
                unhex(rows.getString(t * 4 + 3), p.patterns[i].chance[t], 10, 100);
            }
        }
        for (int i = 0; i + 1 < c.length() && p.chain.size() < MAX_CHAIN; i += 2) {
            p.chain.add(new int[]{Math.max(0, Math.min(PATTERNS - 1, c.getInt(i))), Math.max(1, Math.min(8, c.getInt(i + 1)))});
        }
        return p;
    }
}
