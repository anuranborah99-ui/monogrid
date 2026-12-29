package app.monogrid;

import java.util.ArrayList;
import java.util.List;

/**
 * Remembers everything played on keys and pads. While recording, notes go straight into the clip that is playing;
 * otherwise the last minute can still be kept afterwards.
 */
final class Recorder {
    /** Snap for recorded notes, in ticks. 0 keeps the exact timing. */
    int snap = Project.TICKS;
    boolean on;

    private static final class Played {
        int track, key, vel, bend;
        long down, up;       // milliseconds
        double at = -1, end; // clip ticks while playing
        Project.Clip clip;
        Project song;
    }

    private final List<Played> held = new ArrayList<>(), log = new ArrayList<>();
    private final StudioView v;

    Recorder(StudioView v) { this.v = v; }

    /** bend: pitch of a drum hit in semitones. */
    void down(int track, int key, float vel, int bend) {
        Played n = new Played();
        n.track = track;
        n.key = key;
        n.bend = bend;
        n.song = v.project();
        n.vel = Project.range(Math.round(vel * 100), 1, 100);
        n.down = android.os.SystemClock.uptimeMillis();
        if (v.s.engine.isPlaying()) {
            Project.Track t = v.project().tracks[track];
            int scene = v.s.engine.sceneOf(track);
            if (on && !v.s.engine.song && scene >= 0 && t.clips[scene] == null) scene = -1; // its clip was undone
            if (on && scene < 0) { // nothing plays here yet: record a new clip in the selected scene
                scene = v.scene;
                if (t.clips[scene] == null) {
                    keep();
                    t.clips[scene] = new Project.Clip(Math.max(16, Math.min(64, Theory.total(v.project().scenes[scene].chords))));
                }
                if (v.s.engine.song) { // a gap in the timeline: the clip gets a place there
                    int bar = Math.min(Project.MAX_BARS - 1, (int) (Math.max(0, v.tick()) / Project.BAR)), end = Math.min(Project.MAX_BARS, bar + Math.max(1, t.clips[scene].steps / 16));
                    for (Project.Block b : t.song) if (b.bar > bar) end = Math.min(end, b.bar);
                    if (t.at(bar) == null) { keep(); t.put(bar, end - bar, scene); }
                } else v.s.engine.launchNow(track, scene, v.tick());
            }
            n.at = v.s.engine.clipTick(track, v.tick());
            if (on && scene >= 0) n.clip = t.clips[scene];
        }
        held.add(n);
        while (log.size() > 2000) log.remove(0);
        log.add(n);
    }

    void up(int track, int key) {
        for (int i = held.size() - 1; i >= 0; i--) {
            Played n = held.get(i);
            if (n.track != track || n.key != key) continue;
            held.remove(i);
            n.up = android.os.SystemClock.uptimeMillis();
            if (n.clip == null || n.at < 0 || n.song != v.project()) return; // undone meanwhile
            double perMs = v.s.engine.tempo() * 4 * Project.TICKS / 60000.0 * Project.SPEEDS[n.clip.speed];
            int total = n.clip.steps * Project.TICKS, at = snapped(n.at) % total;
            boolean drums = v.project().tracks[track].drums();
            int len = drums ? Project.TICKS : Math.max(Project.TICKS / 2, snap > 0 ? Math.max(snap, snapped((n.up - n.down) * perMs)) : (int) ((n.up - n.down) * perMs));
            keep();
            Project.Note made = new Project.Note(at, Math.min(len, total), key, n.vel);
            made.bend = n.bend;
            n.clip.add(made);
            v.s.touched();
            return;
        }
    }

    private boolean kept;
    /** The song the last step to undo was taken of. An undone take is followed by a new one. */
    private Project of;

    /** Starts a take: everything recorded until recording stops is one undo step. */
    void take() { kept = false; }

    /** Makes the step to undo of this take, once. */
    void keep() {
        if (!kept || of != v.project()) v.s.snapshot();
        kept = true;
        of = v.project();
    }

    private int snapped(double ticks) { return snap == 0 ? (int) Math.max(0, ticks) : (int) Math.round(ticks / snap) * snap; }

    /** True when something was played on this track in the last minute. */
    boolean hasLast(int track) {
        long now = android.os.SystemClock.uptimeMillis();
        for (int i = log.size() - 1; i >= 0; i--) if (log.get(i).track == track && log.get(i).up > 0 && now - log.get(i).down < 60000) return true;
        return false;
    }

    /** Makes a clip from what was played last, without having pressed record. Null when there is nothing. */
    Project.Clip keepLast(int track) {
        List<Played> l = new ArrayList<>();
        long next = android.os.SystemClock.uptimeMillis();
        for (int i = log.size() - 1; i >= 0; i--) {
            Played n = log.get(i);
            if (n.track != track || n.up == 0) continue;
            if (!l.isEmpty() && next - n.down > 4000 || l.isEmpty() && next - n.down > 60000) break; // a long pause ends the phrase
            l.add(0, n);
            next = n.down;
        }
        if (l.isEmpty()) return null;
        Project p = v.project();
        double perMs = v.s.engine.tempo() * 4 * Project.TICKS / 60000.0;
        boolean live = l.get(0).at >= 0;
        double lead = live ? l.get(0).at % Project.BAR : 0;
        Played z = l.get(l.size() - 1);
        double span = lead + (z.up - l.get(0).down) * perMs;
        int bars = 1;
        while (bars < 8 && bars * Project.BAR < span - Project.TICKS) bars *= 2;
        Project.Clip c = new Project.Clip(bars * 16);
        List<Project.Note> out = new ArrayList<>();
        for (Played n : l) {
            int at = snapped(lead + (n.down - l.get(0).down) * perMs) % (bars * Project.BAR);
            int len = p.tracks[track].drums() ? Project.TICKS : Math.max(Project.TICKS / 2, snapped((n.up - n.down) * perMs));
            Project.Note made = new Project.Note(at, Math.min(len, bars * Project.BAR), n.key, n.vel);
            made.bend = n.bend;
            out.add(made);
        }
        c.set(out);
        log.removeAll(l);
        return c;
    }
}
