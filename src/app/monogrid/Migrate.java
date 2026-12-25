package app.monogrid;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Turns beats saved by versions 1 and 2 into tracks, scenes and a song. */
final class Migrate {
    private static final int STEPS = 64, LANES = 7;
    /** Old scale numbers to new ones. */
    private static final int[] SCALE = {0, 1, 4, 3, 2, 5};
    private static final String[] KITS = {"Techno", "Dubstep", "Industrial", "Synthwave", "Trap"};
    private static final int[] KIT_KEY = {9, 5, 9, 9, 5};
    /** Closest new sound for each old instrument, by preset, and what it is for. */
    private static final String[][] SOUND = {null, {"Donk"}, null,
        {"Acid Saw", "Acid Saw", "Acid Saw", "Acid Square", "Acid Scream"}, {"Mini Bass", "Mini Lead", "Mini Growl", "Rubber Bass", "Clean Sub"},
        {"Jump Brass", "Warm Pad", "String Machine", "House Stab", "Sync Lead"}, {"Tine Piano", "Glass Pluck", "Solid FM Bass", "FM Bell", "Marimba"},
        {"Jazz Organ", "Gospel Organ", "House Organ", "Reed Piano", "Rock Organ"}, {"Nylon Guitar", "Harp", "Steel Guitar", "Kalimba", "Koto"},
        {"Vibraphone", "Crystal", "Marimba", "Gong", "Music Box"}, {"Choir", "Deep Drone", "Vocal Lead", "Breath Pad", "Choir"},
        {"Warm Pad", "Machine Room", "Aurora", "Dark Cloud", "Swarm"}, {"Pulse Chip", "Chip Lead", "Chip Arp", "SID Pad", "Laser"}};
    private static final int[] ROLE = {0, Project.BASS, 0, Project.BASS, Project.BASS, Project.CHORDS, Project.CHORDS, Project.CHORDS, Project.MELODY,
        Project.MELODY, Project.TEXTURE, Project.TEXTURE, Project.MELODY};
    private static final int[] BASE = {0, 24, 0, 24, 24, 48, 48, 48, 48, 60, 48, 36, 48};
    private static final int[][] CHORD = {{0}, {0, 4}, {0, 2, 4}, {0, 2, 4, 6}, {0, 2, 6, 8}, {-7, 0, 2, 4}};

    private Migrate() {}

    static Project old(JSONObject o) throws JSONException {
        Project p = new Project();
        int kit = Project.range(o.optInt("kit"), 0, 4);
        p.title = KITS[kit] + " beat";
        p.style = kit;
        p.bpm = Project.range(o.getInt("bpm"), Project.MIN_BPM, Project.MAX_BPM);
        p.scale = SCALE[Project.range(o.optInt("scale", 1), 0, 5)];
        p.key = Project.range(o.optInt("key", KIT_KEY[kit]), 0, 11);
        float[] m = floats(o.getJSONArray("master"), 8);
        p.master[Params.M_SWING] = m[1];
        p.master[Params.M_FILTER] = m[2];
        p.master[Params.M_DRIVE] = m[3];
        p.master[Params.M_PUMP] = m[4];
        p.master[Params.M_ECHO_REPEAT] = m[6];
        p.master[Params.M_ROOM_SIZE] = m[7];
        JSONArray ts = o.getJSONArray("tracks"), ps = o.getJSONArray("patterns"), chain = o.getJSONArray("chain");
        boolean first = o.getInt("v") == 1;

        Project.Track drums = p.addTrack(Project.DRUMS);
        for (int i = 0; i < Drums.KITS.length; i++) if (Drums.KITS[i].equals(KITS[kit])) Drums.load(drums, i);
        Project.Track[] into = new Project.Track[8];
        int[] engine = new int[8], arp = new int[8], chord = new int[8];
        for (int t = 0; t < 8; t++) {
            JSONObject j = ts.getJSONObject(t);
            float[] f = floats(j.getJSONArray("p"), 8); // volume, pitch, decay, pan, filter, drive, echo, reverb
            int e = engine[t] = Project.range(j.optInt("e", 0), 0, SOUND.length - 1);
            chord[t] = Project.range(j.optInt("c", 0), 0, CHORD.length - 1);
            boolean mute = j.optBoolean("m");
            if (SOUND[e] == null) {
                into[t] = drums;
                drums.p[Params.pad(t, Params.P_LEVEL)] = mute ? 0 : f[0];
                drums.p[Params.pad(t, Params.P_TUNE)] = f[1];
                drums.p[Params.pad(t, Params.P_DECAY)] = f[2];
                drums.p[Params.pad(t, Params.P_PAN)] = f[3];
                drums.p[Params.pad(t, Params.P_FILTER)] = f[4];
                drums.p[Params.pad(t, Params.P_DRIVE)] = f[5];
                drums.p[Params.pad(t, Params.P_SEND)] = f[7];
                continue;
            }
            Project.Track k = into[t] = p.addTrack(ROLE[e]);
            Patches.load(k, Patches.find(SOUND[e][Math.min(SOUND[e].length - 1, Math.max(0, j.optInt("k")))]));
            k.name = k.patch;
            k.mute = mute;
            k.p[Params.VOLUME] = f[0];
            k.p[Params.PAN] = f[3];
            k.p[Params.SWEEP] = f[4];
            k.p[Params.SEND_DELAY] = f[6];
            k.p[Params.SEND_REVERB] = f[7];
            k.p[Params.DUCK] = 0.6f;
        }
        for (int s = 0; s < Math.min(8, ps.length()); s++) {
            JSONObject j = ps.getJSONObject(s);
            JSONArray rows = j.optJSONArray("rows");
            if (rows == null) continue;
            int steps = Project.range(j.getInt("len") / 16, 1, 4) * 16, lanes = first ? 4 : Math.min(LANES, rows.length() / 8);
            p.scenes[s].name = "" + (char) ('A' + s);
            for (int t = 0; t < 8; t++) {
                byte[][] d = new byte[LANES][];
                for (int k = 0; k < lanes; k++) d[k] = unhex(rows.getString(first ? t * 4 + k : k * 8 + t));
                Project.Clip c = into[t].clips[s];
                if (c == null) c = new Project.Clip(steps);
                boolean any = false;
                for (int i = 0; i < steps; i++) {
                    if (d[0][i] <= 0) continue;
                    any = true;
                    int shift = lanes > 4 ? d[4][i] * Project.TICKS / 100 : 0, len = lanes > 5 ? Math.max(1, d[5][i]) : 1;
                    int[] deg = SOUND[engine[t]] == null || engine[t] == 1 ? CHORD[0] : CHORD[chord[t]];
                    for (int g : deg) {
                        int key = SOUND[engine[t]] == null ? t : BASE[engine[t]] + p.key + d[2][i] + step(g, d[2][i], p.scale);
                        Project.Note n = new Project.Note(Math.max(0, i * Project.TICKS + shift), len * Project.TICKS, Project.range(key, 0, 127),
                                Project.range(d[0][i], 1, 100));
                        n.roll = Project.range(d[1][i], 1, 4);
                        n.chance = Project.range(d[3][i], 1, 100);
                        if (SOUND[engine[t]] == null) n.bend = Project.range(d[2][i], -24, 24);
                        c.add(n);
                    }
                }
                if (any) into[t].clips[s] = c;
            }
        }
        int bar = 0;
        for (int i = 0; i + 1 < chain.length() && bar < Project.MAX_BARS - 32; i += 2) {
            int s = Project.range(chain.getInt(i), 0, 7), bars = Project.range(chain.getInt(i + 1), 1, 8) * p.sceneSteps(s) / 16;
            for (Project.Track t : p.tracks) if (t.clips[s] != null) t.put(bar, bars, s);
            bar += bars;
        }
        return p;
    }

    /** Semitones up a scale from a note, for stacking chords. */
    private static int step(int degrees, int note, int scale) {
        int[] s = Theory.SCALES[scale == 0 || scale == 5 ? 1 : scale];
        int in = Math.floorMod(note, 12), at = 0;
        while (at + 1 < s.length && s[at + 1] <= in) at++;
        int d = at + degrees;
        return Math.floorDiv(d, s.length) * 12 + s[Math.floorMod(d, s.length)] - s[at];
    }

    private static float[] floats(JSONArray a, int n) {
        float[] f = new float[n];
        for (int i = 0; i < n; i++) f[i] = (float) Math.max(0, Math.min(1, a.optDouble(i, 0.5)));
        return f;
    }

    private static byte[] unhex(String s) {
        byte[] b = new byte[STEPS];
        for (int i = 0; i < STEPS && i * 2 + 1 < s.length(); i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return b;
    }
}
