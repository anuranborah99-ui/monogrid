package app.monogrid;

/** The step that brings a song furthest: parts first, then scenes, then the whole song. Shown next to the grid. */
final class NextStep {
    private NextStep() {}

    /** The first ones are the roles of {@link Project}: a track of that role is missing. */
    static final int STYLE = 10, CLIP = 11, SCENES = 12, ARRANGE = 13, EXPORT = 14;

    static int of(StudioView v) {
        Project p = v.project();
        if (p.tracks.length == 0) return STYLE;
        int filled = 0;
        for (int s = 0; s < Project.SCENES; s++) if (Session.filled(p, s) > 0) filled++;
        if (v.clip() == null && (filled == 0 || v.scene < p.sceneCount() && Session.filled(p, v.scene) == 0)) return CLIP;
        if (p.tracks.length < Project.MAX_TRACKS) for (int role : new int[]{Project.DRUMS, Project.BASS, Project.CHORDS, Project.MELODY}) {
            boolean has = false;
            for (Project.Track t : p.tracks) has |= t.role == role;
            if (!has) return role;
        }
        return filled < 3 ? SCENES : p.songBars() == 0 ? ARRANGE : EXPORT;
    }

    static String name(int n) {
        switch (n) {
            case Project.DRUMS: return "Add drums";
            case Project.BASS: return "Add a bass";
            case Project.CHORDS: return "Add chords";
            case Project.MELODY: return "Add a melody";
            case STYLE: return "Pick a style";
            case CLIP: return "Fill this scene";
            case SCENES: return "Make another scene";
            case ARRANGE: return "Arrange the song";
            default: return "Export the song";
        }
    }

    static String icon(int n) { return n < 6 ? SongScreen.ROLE_ICONS[n] : n == EXPORT ? "share" : n == SCENES ? "plus" : "magic"; }

    static void go(StudioView v, int n) {
        SongScreen s = (SongScreen) v.pages[StudioView.SONG];
        if (n < 6) s.addRole(n);
        else if (n == STYLE) v.open(new NewSongSheet());
        else if (n == CLIP) s.act(SongScreen.MAKE_ALL);
        else if (n == SCENES) s.next();
        else if (n == ARRANGE) s.arrange();
        else v.open(new ExportSheet());
    }
}
