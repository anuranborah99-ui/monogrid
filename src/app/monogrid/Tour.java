package app.monogrid;

import android.graphics.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Explains the page behind it, one thing at a time, with the names of the open song. What is being explained stays lit and can be
 * used; pages mark their places with {@link Ui#spot}. Song, timeline, track and mix follow each other as one tour.
 */
final class Tour extends Screen {
    static final int NEXT = 1, BACK = 2, CLOSE = 3, NOTHING = 4;
    private static final int SCENES = 0, TIMELINE = 1, TRACK = 2, MIX = 3, NOTES = 4, SOUND = 5, PLAY = 6;
    private static final String[] NAMES = {"Scenes", "Timeline", "Track", "Mix", "Notes", "Synth", "Play"};

    private static final class Step {
        final String spot, head, text;
        Step(String spot, String head, String text) { this.spot = spot; this.head = head; this.text = text; }
    }

    /** Page being explained and the step on it. */
    private int page = -1, at;
    private final float[] lit = new float[4];
    private boolean placed;
    /** Where the light came from, when it set out and what it shows. */
    private final float[] from = new float[4];
    private long movedAt;
    private String shown;
    private final Path hole = new Path();

    Tour() { hole.setFillType(Path.FillType.EVEN_ODD); }

    private SongScreen song() { return (SongScreen) v.pages[StudioView.SONG]; }

    private int here() {
        switch (v.tab) {
            case StudioView.SONG: return song().view == SongScreen.TIMELINE ? TIMELINE : SCENES;
            case StudioView.TRACK: return TRACK;
            case StudioView.MIX: return MIX;
            case StudioView.NOTES: return NOTES;
            case StudioView.SOUND: return SOUND;
            default: return PLAY;
        }
    }

    /** The page the tour goes to from here, or -1 when it ends. */
    private int after() {
        if (page == SCENES || page == TIMELINE) return page + 1;
        if (page == SOUND && v.synth()) return MIX;
        if (page != TRACK) return -1;
        for (Project.Track k : v.project().tracks) if (!k.drums()) return SOUND;
        return MIX;
    }

    // ---- what is said ----

    private static String count(int n, String one) { return n + " " + one + (n == 1 ? "" : "s"); }

    /** Some names in a sentence: Drums, Bass and 4 more. */
    private static String list(List<String> l) {
        int show = l.size() <= 4 ? l.size() : 3;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < show; i++) b.append(i == 0 ? "" : i == l.size() - 1 ? " and " : ", ").append(l.get(i));
        if (show < l.size()) b.append(" and ").append(l.size() - show).append(" more");
        return b.toString();
    }

    private List<Step> steps() {
        List<Step> l = new ArrayList<>();
        Project p = v.project();
        if (p.tracks.length == 0) {
            l.add(new Step(null, "An empty song", "Add a track, such as drums, and its first clip is written for you. Or pick a style and start from a finished song."));
            return l;
        }
        Project.Track k = v.track();
        Project.Clip c = v.clip();
        String scene = SongEdit.scene(p, v.scene);
        switch (page) {
            case SCENES: {
                List<String> tracks = new ArrayList<>(), scenes = new ArrayList<>();
                for (Project.Track t : p.tracks) tracks.add(t.name);
                for (int s = 0; s < p.sceneCount(); s++) scenes.add(SongEdit.scene(p, s));
                l.add(new Step("tracks", "Each row is a track", "A track is one player with its own sound. This song has " + count(tracks.size(), "track") + ": " + list(tracks)
                        + ". Tap a name to choose it, and tap it again to open that track."));
                l.add(new Step("clip", "Each box is a clip", (c == null ? "A clip is a short loop that one track plays." : "A clip is a short loop. This one is what " + k.name + " plays in " + scene + ", " + SongEdit.length(c) + " long.")
                        + " The small marks are its notes. Tap a box to hear it, tap it again to change its notes. A plus means nothing is there yet."));
                l.add(new Step("scenes", "Each column is a scene", "A scene is one moment of the song, when all clips below it play together. " + (scenes.isEmpty() ? "" : "Here: " + list(scenes) + ". ")
                        + "Tap a name to hear the whole column. The music changes at the next bar, so it stays in time."));
                l.add(new Step("chords", "Chords keep it in tune", "Every track in a scene follows the chords written here. Tap them to choose others, and the notes of all tracks move along."));
                l.add(new Step("panel", "Change the chosen clip", "New idea writes a fresh clip. The small arrow shows more: Vary changes it a little, Simpler and Busier take notes away or add some, Fill ends it with a run-up and Mangle chops it into something strange. The curved arrow at the top undoes any of it."));
                l.add(new Step("next", "Add more scenes", "Next scene writes what could follow the chosen one: a build, a drop, a break and more. Three or four scenes are enough for a song."));
                l.add(new Step("bar", "What you hear", "The left button plays and stops. The name beside it is what plays now: one scene going round, or the whole song. Tap the name to switch."));
                l.add(new Step("more", "Out into the world", "Behind these dots you export the song as sound, notes or one file, and link other gear under Connections: MIDI keyboards, grooveboxes, a shared clock and other music apps. Feedback is there too, with help when something does not work."));
                l.add(new Step("guide", "Tutorials on and off", "Tap the question mark at any time to turn this tour and all small hints off, and again to bring them back. Hold it to see every help topic."));
                break;
            }
            case TIMELINE:
                l.add(new Step("lanes", "The song from left to right", "Scenes are for trying things out. The timeline is the finished song: the same tracks, with their clips in the order they are heard. Each block has the name of its scene, and its width is how long it plays."));
                l.add(new Step("ruler", "Bars and sections", "The numbers count bars. Tap one, or drag the coloured marker, and the song starts there. Drag across a few others to repeat them. The names above mark sections, such as the intro. Tap a name to play, repeat or rename it."));
                l.add(new Step("arrange", "Let it be arranged", "Arrange for me puts your scenes in an order with a beginning, a high point and an end. You can change all of it afterwards."));
                l.add(new Step("panel", "Or build it yourself", (song().addRow ? "The buttons marked with a plus add a whole scene to the end of the song." : "Add a scene, above the timeline, puts a whole scene at the end of the song.") + " To change just one track, pick one of its clips here and drag over the bars where it should play."));
                l.add(new Step("lanes", "Change a block", "Tap a block to play from it, open, duplicate, split or delete it. Hold it to move it to another place, and drag its right edge to make it longer or shorter. Spread two fingers to see more detail."));
                l.add(new Step("tools", "Tools for the whole song", "Bars adds, removes or repeats a stretch of the song. Curves turns a knob while the song runs, such as a filter that slowly opens. Record live writes down the scenes you start by hand."));
                break;
            case TRACK:
                l.add(new Step("strip", "One track, up close", "This page is about " + k.name + ". Tap another track in this row to go to it. The small bars show who is playing."));
                l.add(new Step("views", "One thing at a time", k.drums() ? "Steps is where you write the beat, Pads is for playing it with your fingers, and Sound changes the drums themselves." : "Notes is where you write, Keys is for playing with your fingers. The sound itself has its own place below, under Synth."));
                l.add(new Step("scene", "Which clip you see", "This is the clip for " + scene + ". Tap the name to go to the same track in another scene."));
                l.add(new Step("notes", "Its notes", k.drums() ? "These are the sixteen steps of a bar for the drum you chose below. Tap a step to add a hit, tap it again to remove it, or slide over several. Slide up or down on a hit to make it louder or softer. All bars changes every bar at once."
                        : "Higher is a higher note, wider is a longer one. Tap an empty place to add a note, tap a note twice to remove it, and drag it to move it. Only notes that fit the song are shown."));
                l.add(new Step("ideas", "Ideas for this clip", "New idea writes the clip anew while it plays, and undo brings the old one back. The arrow next to it opens a row with more, such as " + (k.drums() ? "simpler, busier or a fill, or tapping the beat yourself" : "simpler, busier, or humming the tune yourself") + "."));
                if (v.u.spots.containsKey("sound")) l.add(new Step("sound", "Its sound", (k.patch.isEmpty() ? "" : "It is called " + k.patch + ". ") + "The arrows step through others like it, and a tap on the name shows them all. " + (k.drums() ? "The knobs change the drum you touched last." : "The dice makes a new one, and the arrows at the end open the synth.")));
                if (v.u.spots.containsKey("keys")) l.add(new Step("keys", "Play it yourself", k.drums() ? "Tap a pad to hear a drum and to choose it for the steps. The small bars on it show what it plays. Tap along with the music too. If you like what you played, press Keep that and it becomes the clip." : "Every key fits the song, so play along freely. If you like it, press Keep that and it becomes the clip. Chords and Flow are even easier ways to play."));
                l.add(new Step("zoom", "More room, more tools", "These arrows open the notes over the whole page, with every tool for them. The arrow at the top left brings you back."));
                break;
            case MIX:
                l.add(new Step("strips", "How loud each track is", "One strip for each track. The slider sets its loudness, and the bars beside it show what comes out. Mute silences a track, Solo lets you hear it alone. Tap a name twice to open that track."));
                l.add(new Step("modes", "Three views of the mix", "Tracks has a strip for each track. Master works on the whole song at once. Balance shows the tracks as dots on a stage: closer is louder, and left or right is where you hear it."));
                l.add(new Step("pairs", "More for each strip", "These buttons change which two knobs the strips show: echo and reverb for space, pump to make room for the kick, filter and width for the tone."));
                break;
            case NOTES:
                l.add(new Step("grid", "All notes of this clip", k.drums() ? "Tap a square to add or remove a hit. Hold a hit to give it a chance, quick repeats or a small shift in time. Spread two fingers to zoom."
                        : "Tap to add a note and tap it twice to remove it. Drag it to move it, or drag its right end to make it longer. Hold a note for its loudness, chance and slide. Spread two fingers to zoom."));
                l.add(new Step("chips", "Tools for the grid", "Length makes the clip longer or shorter. Snap decides how exactly notes land on the beat. View shows more or fewer steps at once. Tools has the big changes, such as speed or reverse."));
                l.add(new Step("lane", "Loudness and movement", "Drag over these bars to make single notes louder or softer. Tap the name above them to draw how a knob moves during the clip instead."));
                break;
            case SOUND:
                if (!k.drums()) l.add(new Step("strip", "The synth", "A place of its own, where sounds are built. This row shows every track that has a synth. Tap one to work on it."));
                l.add(new Step("name", "The sound of " + k.name, "Tap the name for the whole library, or step through it with the arrows. Import, in that library, opens " + (k.drums() ? "your own drum samples and ZIP packs" : "presets and wavetables you downloaded") + ". The dice makes a new sound, and the disk saves yours."));
                l.add(new Step("tabs", k.drums() ? "Parts of the kit" : "Parts of the synth", k.drums() ? "Pads sets the sound, tuning and length of each drum. The others add effects to the whole kit."
                        : "Start with the first one, it has the most useful knobs. The others go deeper: oscillators make the raw tone, filters darken it, envelopes shape it over time, LFOs keep it moving and effects finish it."));
                l.add(k.drums() ? new Step(null, "Your own sounds", "Hold a pad below to put a recording on it: a note of a synth, a clip, the microphone or a sound file.")
                        : new Step("recording", "Turn it into a recording", "Record this sound keeps this sound, or the whole clip, as a recording. Trim it and play it from a drum pad or over the keys of another track."));
                if (!k.drums()) l.add(new Step("play", "Hear what you do", "These keys play the sound at any time, also while the song runs."));
                l.add(new Step(null, "Hold to learn more", "Hold any knob or slider to read what it does. Tap it twice to set it back."));
                break;
            default:
                l.add(new Step("modes", "Ways to play", k.drums() ? "Pads plays the drums with your fingers. Levels puts one drum on all eight pads, by loudness or by pitch. Mute silences single drums, and Erase takes out hits while you hold a pad. Effects bends the whole song while you hold a button. Repeat, below or beside, plays a held pad again and again in time." : "Keys is a keyboard with only fitting notes. Chords plays a whole chord with one finger. Flow plays by itself while you slide. Effects bends the whole song while you hold a button."));
                l.add(new Step("bar", "Keep what you play", "Press the red dot to record into the clip. If you forgot, press Keep that when it shows up, and the last notes you played are kept."));
        }
        return l;
    }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        int now = here();
        if (now != page) { page = now; at = 0; placed = false; }
        List<Step> all = steps();
        at = Math.min(at, all.size() - 1);
        Step s = all.get(at);
        float[] want = s.spot == null ? null : u.spots.get(s.spot);
        float[] q = null;
        float w = v.getWidth() / v.scale(), h = v.getHeight() / v.scale();
        if (want != null) {
            q = new float[]{Math.max(l + 3, want[0] - 3), Math.max(t, want[1] - 3), Math.min(r - 3, want[2] + 3), Math.min(b, want[3] + 3)};
            if (!s.text.equals(shown)) { shown = s.text; System.arraycopy(placed ? lit : q, 0, from, 0, 4); movedAt = u.now; }
            float e = 1 - Math.min(1, (u.now - movedAt) / 220f);
            e = 1 - e * e * e;
            for (int i = 0; i < 4; i++) lit[i] = from[i] + (q[i] - from[i]) * e;
            placed = true;
            if (e < 1) v.postInvalidateOnAnimation();
        } else placed = false;
        hole.rewind();
        hole.setFillType(Path.FillType.EVEN_ODD);
        hole.addRect(0, 0, w, h, Path.Direction.CW);
        if (placed) hole.addRoundRect(lit[0], lit[1], lit[2], lit[3], 12, 12, Path.Direction.CW);
        u.fill.setColor(Look.fade(0xFF000000, 0.56f));
        u.c.drawPath(hole, u.fill);
        if (placed) {
            u.outline(lit[0], lit[1], lit[2], lit[3], 12, u.k.primary, 2);
            u.hit(NOTHING, 0, 0, 0, 0, w, q[1]);
            u.hit(NOTHING, 1, 0, 0, q[3], w, h);
            u.hit(NOTHING, 2, 0, 0, q[1], q[0], q[3]);
            u.hit(NOTHING, 3, 0, q[2], q[1], w, q[3]);
        } else u.hit(NOTHING, 0, 0, 0, 0, w, h);
        card(u, s, all.size(), want, l, t, r, b);
    }

    private void card(Ui u, Step s, int n, float[] spot, float l, float t, float r, float b) {
        boolean low = b - t < 440, last = at == n - 1;
        float w = Math.min(r - l - 24, low ? 340 : 440);
        if (low && spot != null) w = Math.min(w, Math.max(260, Math.max(spot[0] - l, r - spot[2]) - 24));
        float tall = 40 + u.wrap(s.text, w - 32, Ui.BODY).size() * 20 + 60, x = l + (r - l - w) / 2, y;
        if (spot == null) y = t + (b - t - tall) / 2;
        else if (b - spot[3] >= tall + 20) y = spot[3] + 12;
        else if (spot[1] - t >= tall + 20) y = spot[1] - 12 - tall;
        else if (low) { x = spot[0] - l > r - spot[2] ? Math.max(l + 12, spot[0] - 12 - w) : Math.min(r - 12 - w, spot[2] + 12); y = Math.max(t + 6, Math.min(b - tall - 6, spot[1])); }
        else y = b - spot[3] > spot[1] - t ? b - tall - 12 : t + 12;
        u.round(x, y, x + w, y + tall, 20, u.k.high);
        u.spot("card", x, y, x + w, y + tall);
        u.hit(NOTHING, 9, 0, x, y, x + w, y + tall);
        u.text(s.head, x + 16, y + 24, Ui.SUBHEAD, u.k.on, Ui.LEFT, w - 68);
        u.iconButton(CLOSE, 0, x + w - 24, y + 24, "close", false, true);
        u.paragraph(s.text, x + 16, y + 42, w - 32, Ui.BODY, u.k.soft);
        float q = y + tall - 48;
        String next = !last ? "Next" : after() >= 0 && v.project().tracks.length > 0 ? "Next: " + NAMES[after()] : "Done";
        float nw = u.width(next, Ui.LABEL) + 36;
        u.button(NEXT, 0, x + w - 14 - nw, q, x + w - 14, q + 38, next, null, Ui.FILLED, true);
        if (at > 0) u.button(BACK, 0, x + w - 22 - nw - 68, q, x + w - 22 - nw, q + 38, "Back", null, Ui.PLAIN, true);
        String count = (at + 1) + " of " + n, whole = (page == SOUND && !v.synth() ? "Kit" : NAMES[page]) + ", " + count;
        float room = w - 32 - nw - (at > 0 ? 76 : 8);
        u.text(u.width(whole, Ui.NOTE) > room ? count : whole, x + 16, q + 19, Ui.NOTE, u.k.faint, Ui.LEFT);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == CLOSE) v.endTour();
        else if (id == BACK) at = Math.max(0, at - 1);
        else if (id == NEXT) {
            if (at < steps().size() - 1) at++;
            else if (v.project().tracks.length == 0) v.endTour(); // nothing to show yet
            else if (page == SCENES) { song().view = SongScreen.TIMELINE; song().calm(); }
            else if (page == TIMELINE) v.go(StudioView.TRACK);
            else if (after() == SOUND) v.openSynth();
            else if (after() == MIX) v.go(StudioView.MIX);
            else v.endTour();
        }
        v.invalidate();
    }
}
