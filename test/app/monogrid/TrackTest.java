package app.monogrid;
import static org.junit.Assert.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

/** The page that joins notes, sound and playing, and the way between all pages. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class TrackTest extends Phone {
  static final Class<?> T = TrackScreen.class;
  void shell(int id, int a) { Ui.Hit h = null; draw(); for (Ui.Hit x : v.u.hits) if (x.id == id && x.a == a && x.screen.getClass().getName().contains("StudioView$")) h = x; assertNotNull("shell " + id + "/" + a, h); tapAt(cx(h), cy(h)); }
  void open(int theme) throws Exception { launch(); theme(theme); s.create(Styles.make(1, 5)); s.prefs.edit().putInt("play.arp", 0).apply(); draw(); }

  @Test public void flow() throws Exception {
    open(2); assertEquals(StudioView.SONG, v.tab);
    tap(SongScreen.class, 7, 1, 1); assertTrue(v.playing()); assertEquals(StudioView.SONG, v.tab); tap(SongScreen.class, 7, 1, 1); assertEquals(StudioView.TRACK, v.tab); assertEquals(1, v.track); assertEquals(1, v.scene); run(1); shot("track_bass");
    // The same track on every part, one step back at a time.
    tap(T, TrackScreen.ZOOM, StudioView.NOTES, 0); assertEquals(StudioView.NOTES, v.tab); shot("track_notes"); assertTrue(v.back()); assertEquals(StudioView.TRACK, v.tab);
    tap(T, TrackScreen.ZOOM, StudioView.SOUND, 0); shot("track_sound"); shell(20, 0); assertEquals(StudioView.TRACK, v.tab);
    tap(T, TrackScreen.ZOOM, StudioView.PLAY, 0); shot("track_play"); shell(5, 1); assertEquals(StudioView.TRACK, v.tab);
    shell(18, 0); assertEquals(0, v.track); shot("track_drums"); shell(18, 0); assertTrue(v.topSheet() instanceof TrackSheet); v.closeSheet();
    shell(5, 0); assertEquals(StudioView.SONG, v.tab); assertFalse(v.back());
    shell(5, 2); assertEquals(StudioView.MIX, v.tab); tap(MixScreen.class, 3, 2, 0); tap(MixScreen.class, 3, 2, 0); assertEquals(StudioView.TRACK, v.tab); assertEquals(2, v.track);
    // Choosing a scene is hearing it.
    tap(T, TrackScreen.SCENE, 0, 0); shot("track_scenes"); tap(ChoiceSheet.class, 1, 3, 0); assertEquals(3, v.scene); assertEquals(3, s.engine.queuedOf(2)); run(3); assertEquals(3, s.engine.sceneOf(2)); v.setPlaying(false);
  }

  @Test public void together() throws Exception {
    open(2); v.select(0, 1); tab(StudioView.TRACK);
    // A pad sounds, and the knobs and the grid turn to it.
    Ui.Hit h = need(PlayScreen.class, PlayScreen.PAD, 2, 0); tapAt(cx(h), cy(h)); assertEquals(2, ((NotesScreen) v.pages[StudioView.NOTES]).row);
    float was = v.track().p[Params.pad(2, Params.P_TUNE)]; turn(0, Params.pad(2, Params.P_TUNE), 0, -40); assertTrue(v.track().p[Params.pad(2, Params.P_TUNE)] > was);
    // Edit in the small grid.
    int n = v.clip().notes.length; Ui.Hit g = need(NotesScreen.class, NotesScreen.GRID, 0, 0); tapAt(g.l + 5, g.t + 5); assertNotEquals(n, v.clip().notes.length);
    // Another sound and back.
    String kit = v.track().patch; tap(T, TrackScreen.STEP, 1, 0); assertNotEquals(kit, v.track().patch); s.undo(); assertEquals(kit, v.track().patch); wait(5000);
    // Play, then keep it.
    v.setPlaying(true); run(1); draw(); for (int i = 0; i < 4; i++) { h = need(PlayScreen.class, PlayScreen.PAD, i, 0); tapAt(cx(h), cy(h)); run(.3); } shot("track_keep"); tap(T, TrackScreen.KEEP, 0, 0); assertTrue(s.canUndo()); v.setPlaying(false); wait(5000);
    for (int t = 0; t < s.project.tracks.length; t++) { v.select(t, 3); shot("track_all" + t); }
    v.select(1, 3); draw(); h = need(PlayScreen.class, PlayScreen.KEY, 0, 0); ev(0, cx(h), cy(h)); assertTrue(((PlayScreen) v.pages[StudioView.PLAY]).hands.count() > 0); shot("track_key"); ev(1, cx(h), cy(h));
    for (int m : new int[]{1, 2, 4}) { tap(PlayScreen.class, PlayScreen.MODE, m, 0); shot("track_mode" + m); }
    v.track().clips[3] = null; draw(); shot("track_empty"); tap(NotesScreen.class, NotesScreen.MAKE, 0, 0); assertNotNull(v.clip());
  }

  @Test public void ideas() throws Exception {
    open(2); shell(17, 0); shot("ideas"); String was = s.project.save(); tap(IdeasSheet.class, IdeasSheet.PART, 0, 0); assertNotEquals(was, s.project.save()); assertTrue(v.topSheet() instanceof IdeasSheet); shot("ideas_used"); s.undo(); assertEquals(was, s.project.save());
    v.closeSheets(); v.setPlaying(false); s.create(new Project()); draw(); assertEquals(IdeasSheet.STYLE, IdeasSheet.next(v));
    v.pages[0].tap(0, 0, 0, 0, 0); ((SongScreen) v.pages[0]).addRole(0); draw(); int[] want = {1, 2, 3, IdeasSheet.SCENES};
    for (int w : want) { assertEquals(w, IdeasSheet.next(v)); shell(17, 0); if (w == 2) shot("ideas_grow"); tap(IdeasSheet.class, IdeasSheet.NEXT, w, 0); }
    tap(ChoiceSheet.class, 1, 0, 0); shell(17, 0); tap(IdeasSheet.class, IdeasSheet.NEXT, IdeasSheet.SCENES, 0); tap(ChoiceSheet.class, 1, 1, 0); assertEquals(3, s.project.sceneCount());
    tab(StudioView.TRACK); shell(17, 0); tap(IdeasSheet.class, IdeasSheet.NEXT, IdeasSheet.ARRANGE, 0); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(StudioView.SONG, v.tab); assertTrue(s.project.songBars() > 0); assertEquals(IdeasSheet.EXPORT, IdeasSheet.next(v)); shot("ideas_song");
  }

  void around(String n, int theme) throws Exception { open(theme); shot(n + "_song"); tab(StudioView.TRACK); for (int t = 0; t < 3; t++) { v.select(t, 3); shot(n + "_" + t); } tab(StudioView.SOUND); shot(n + "_sound"); tab(StudioView.PLAY); shot(n + "_play"); tab(StudioView.NOTES); shot(n + "_notes"); v.open(new IdeasSheet()); shot(n + "_ideas"); }
  @Test public void light() throws Exception { around("tracklight", 1); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void land() throws Exception { around("trackland", 2); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void small() throws Exception { around("tracksmall", 2); }
  @Test @Config(qualifiers = "w800dp-h1100dp-port-xhdpi") public void tablet() throws Exception { around("tracktab", 1); }
}
