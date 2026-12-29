package app.monogrid;
import static org.junit.Assert.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

/** The page that joins notes, sound and playing, and the way between all pages. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class TrackTest extends Phone {
  static final Class<?> T = TrackScreen.class;
  void shell(int id, int a) { Ui.Hit h = null; draw(); for (Ui.Hit x : v.u.hits) if (x.id == id && x.a == a && x.screen.getClass().getName().contains("StudioView$")) h = x; assertNotNull("shell " + id + "/" + a, h); tapAt(cx(h), cy(h)); }
  void open(int theme) throws Exception { launch(); theme(theme); s.create(Styles.make(1, 5)); s.prefs.edit().putInt("play.arp", 0).apply(); draw(); }

  /** The synth is a place of its own: it leaves out drums, plays, and finds its way from any track. */
  @Test public void synth() throws Exception {
    open(2); v.select(0, 1); assertTrue(v.track().drums()); shell(5, 2); assertEquals(StudioView.SOUND, v.tab); assertTrue(v.synth()); assertFalse(v.track().drums()); assertNull(find(null, 18, 0, 0)); shot("synth_dark");
    Ui.Hit k = need(SoundScreen.class, 7, 0, 0); ev(0, cx(k), cy(k)); wait(50); assertTrue(peak() > 0.01f); ev(1, cx(k), cy(k)); wait(50);
    int a = SoundScreen.key(v, 0); tap(SoundScreen.class, SoundScreen.T_OCTAVE, 1, 0); assertEquals(a + 12, SoundScreen.key(v, 0));
    assertTrue(v.back()); assertEquals(StudioView.SONG, v.tab);
    v.select(2, 1); shell(5, 2); assertEquals(2, v.track); v.select(0, 1); assertFalse(v.synth()); draw(); shot("synth_kit"); assertTrue(v.back()); assertEquals(StudioView.TRACK, v.tab); shell(5, 2); assertEquals(2, v.track);
    Project p = new Project(); p.addTrack(0); s.create(p); v.go(StudioView.SONG); draw(); shell(5, 2); assertEquals(StudioView.SONG, v.tab); assertNotNull(v.topSheet());
  }
  float peak() { float[] b = new float[512]; float m = 0; for (int i = 0; i < 40; i++) { s.engine.render(b, 256); for (float x : b) m = Math.max(m, Math.abs(x)); } return m; }
  @Test public void flow() throws Exception {
    open(2); assertEquals(StudioView.SONG, v.tab);
    tap(SongScreen.class, 7, 1, 1); assertTrue(v.playing()); assertEquals(StudioView.SONG, v.tab); tap(SongScreen.class, 7, 1, 1); assertEquals(StudioView.TRACK, v.tab); assertEquals(1, v.track); assertEquals(1, v.scene); run(1); shot("track_bass");
    // The same track on every part, one step back at a time.
    tap(T, TrackScreen.ZOOM, StudioView.NOTES, 0); assertEquals(StudioView.NOTES, v.tab); shot("track_notes"); assertTrue(v.back()); assertEquals(StudioView.TRACK, v.tab);
    tap(T, TrackScreen.ZOOM, StudioView.SOUND, 0); shot("track_sound"); assertTrue(v.synth()); assertTrue(v.back()); assertEquals(StudioView.TRACK, v.tab);
    shell(22, StudioView.PLAY); assertEquals(StudioView.PLAY, v.tab); shot("track_play"); shell(22, StudioView.TRACK); assertEquals(StudioView.TRACK, v.tab); shell(22, StudioView.PLAY); shell(5, 1); assertEquals(StudioView.TRACK, v.tab);
    shell(18, 0); assertEquals(0, v.track); shot("track_drums"); shell(18, 0); assertTrue(v.topSheet() instanceof TrackSheet); v.closeSheet();
    shell(5, 0); assertEquals(StudioView.SONG, v.tab); assertFalse(v.back());
    shell(5, 3); assertEquals(StudioView.MIX, v.tab); tap(MixScreen.class, 3, 2, 0); tap(MixScreen.class, 3, 2, 0); assertEquals(StudioView.TRACK, v.tab); assertEquals(2, v.track);
    // Choosing a scene is hearing it.
    tap(T, TrackScreen.SCENE, 0, 0); shot("track_scenes"); tap(ChoiceSheet.class, 1, 3, 0); assertEquals(3, v.scene); assertEquals(3, s.engine.queuedOf(2)); run(3); assertEquals(3, s.engine.sceneOf(2)); v.setPlaying(false);
  }

  static int on(Project.Clip c, int key) { int bits = 0; for (Project.Note n : c.notes) if (n.key == key) bits |= 1 << n.at / 24 % 16; return bits; }
  static int count(Project.Clip c, int key) { int k = 0; for (Project.Note n : c.notes) if (n.key == key) k++; return k; }
  /** The large steps: one tap for all bars or for one, sliding, loudness, ready patterns, and undo. */
  @Test public void largeSteps() throws Exception {
    open(2); v.select(0, 3); tab(StudioView.TRACK); final Class<?> P = StepsPart.class; Project.Clip c = v.clip(); c.steps = 64; c.set(new java.util.ArrayList<Project.Note>()); s.touched(); draw();
    Ui.Hit h = need(PlayScreen.class, PlayScreen.PAD, 1, 0); tapAt(cx(h), cy(h)); h = need(P, StepsPart.STEP, 0, 0); float w = (h.r - h.l) / 8, tall = 2 * (cy(h) - h.t), y1 = h.t + tall * .25f, y2 = h.t + tall * .75f;
    tapAt(h.l + w * .5f, y1); assertEquals(4, count(c, 1)); assertEquals(1, on(c, 1)); tapAt(h.l + w * .5f, y1); assertEquals(0, count(c, 1));
    tap(P, StepsPart.BAR, 2, 0); tapAt(h.l + w * 2.5f, y2); assertEquals(1, count(c, 1)); assertEquals((32 + 10) * 24, c.notes[0].at); shot("steps_bar"); tap(P, StepsPart.BAR, -1, 0); shot("steps_some"); tapAt(h.l + w * 2.5f, y2); assertEquals("the others join", 4, count(c, 1));
    drag(h.l + w * .5f, y1, w * 3, 0); assertEquals(0x40F, on(c, 1)); s.undo(); assertEquals("one undo for the whole slide", 0x400, on(v.clip(), 1)); c = v.clip();
    int vel = c.notes[0].vel; drag(h.l + w * 2.5f, y2, 0, 40); assertTrue(c.notes[0].vel < vel); assertEquals(4, count(c, 1));
    tap(P, StepsPart.QUICK, 0, 0); shot("steps_quick"); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(0x1111, on(v.clip(), 1)); assertEquals(16, count(v.clip(), 1)); shot("steps_beat");
    c.steps = 20; draw(); tap(P, StepsPart.BAR, 1, 0); int n = c.notes.length; tapAt(h.l + w * 6.5f, y1); assertEquals("nothing beyond the end", n, c.notes.length);
  }
  /** The question mark turns tour and hints on and off, also in the middle of the tour. */
  @Test public void tips() throws Exception {
    open(2); assertFalse(v.tips()); shell(17, 0); assertNotNull(v.tour); assertTrue(v.tips()); shot("tips_tour"); shell(17, 0); assertNull(v.tour); assertFalse(v.tips()); shell(17, 0); tap(Tour.class, Tour.CLOSE, 0, 0); assertTrue("hints stay", v.tips()); shot("tips_on"); shell(17, 0); assertFalse(v.tips());
    hold(null, 17, 0, 0); assertTrue(v.topSheet() instanceof HelpTopics);
  }
  @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi") public void together() throws Exception {
    open(2); v.select(0, 1); tab(StudioView.TRACK);
    // A pad sounds, and the knobs and the grid turn to it.
    Ui.Hit h = need(PlayScreen.class, PlayScreen.PAD, 2, 0); tapAt(cx(h), cy(h)); assertEquals(2, ((NotesScreen) v.pages[StudioView.NOTES]).row);
    float was = v.track().p[Params.pad(2, Params.P_TUNE)]; turn(0, Params.pad(2, Params.P_TUNE), 0, -40); assertTrue(v.track().p[Params.pad(2, Params.P_TUNE)] > was);
    // Edit in the small grid.
    int n = v.clip().notes.length; NotesScreen q = (NotesScreen) v.pages[StudioView.NOTES]; float[] g = v.u.spots.get("notes"); tapAt(g[0] + 130, g[1] + 150); assertNotEquals(n, v.clip().notes.length);
    // Another sound and back.
    String kit = v.track().patch; tap(T, TrackScreen.STEP, 1, 0); assertNotEquals(kit, v.track().patch); s.undo(); assertEquals(kit, v.track().patch); wait(5000);
    // Play, then keep it.
    v.setPlaying(true); run(1); draw(); for (int i = 0; i < 4; i++) { h = need(PlayScreen.class, PlayScreen.PAD, i, 0); tapAt(cx(h), cy(h)); run(.3); } shot("track_keep"); tap(T, TrackScreen.KEEP, 0, 0); assertTrue(s.canUndo()); v.setPlaying(false); wait(5000);
    for (int t = 0; t < s.project.tracks.length; t++) { v.select(t, 3); shot("track_all" + t); }
    v.select(1, 3); draw(); h = need(PlayScreen.class, PlayScreen.KEY, 0, 0); ev(0, cx(h), cy(h)); assertTrue(((PlayScreen) v.pages[StudioView.PLAY]).hands.count() > 0); shot("track_key"); ev(1, cx(h), cy(h));
    for (int m : new int[]{1, 2, 4}) { tap(PlayScreen.class, PlayScreen.MODE, m, 0); shot("track_mode" + m); }
    v.track().clips[3] = null; draw(); shot("track_empty"); tap(NotesScreen.class, NotesScreen.MAKE, 0, 0); assertNotNull(v.clip());
  }

  static final Class<?> S = SongScreen.class; static final int STEP = 19;
  @Test public void steps() throws Exception {
    open(2); tab(StudioView.TRACK); String was = s.project.save(); tap(T, TrackScreen.IDEA, 0, 0); assertNotEquals(was, s.project.save()); assertEquals(StudioView.TRACK, v.tab); s.undo(); assertEquals(was, s.project.save());
    v.select(1, 3); draw(); assertNull(find(S, 9, SongScreen.VARY, 0)); tap(T, TrackScreen.IDEAS, 0, 0); assertTrue(v.ideas()); v.u.scroll("track ideas").to(900, 0); shot("steps_row"); tap(S, 9, SongScreen.CHORD, 0); assertTrue(v.topSheet() instanceof ChordSheet); v.closeSheets(); tap(S, 9, SongScreen.HUM, 0); assertTrue(v.topSheet() instanceof HumSheet); v.closeSheets(); tap(T, TrackScreen.IDEAS, 0, 0); assertNull(find(S, 9, SongScreen.VARY, 0));
    v.setTips(true); tab(StudioView.SONG); v.setPlaying(false); s.create(new Project()); draw(); assertEquals(NextStep.STYLE, NextStep.of(v)); ((SongScreen) v.pages[0]).addRole(0); wait(5000); draw();
    for (int w : new int[]{1, 2, 3}) { assertEquals(w, NextStep.of(v)); if (w == 2) shot("steps_grow"); tap(S, STEP, w, 0); wait(5000); }
    for (int i = 0; i < 2; i++) { tap(S, STEP, NextStep.SCENES, 0); tap(ChoiceSheet.class, 1, i, 0); wait(5000); } assertEquals(3, s.project.sceneCount()); assertEquals(NextStep.ARRANGE, NextStep.of(v));
    // By hand: scenes one after another.
    SongScreen g = (SongScreen) v.pages[0]; tap(S, 1, 1, 0); shot("steps_time"); tap(S, 17, 0, 0); shot("steps_hand"); tap(S, 20, 0, 0); int n = s.project.songBars(); assertTrue(n >= 4); wait(5000); tap(S, 20, 1, 0); tap(S, 20, 1, 0); assertTrue(s.project.songBars() >= n + 8); assertEquals(2, s.project.marks.length); assertEquals(1, s.project.tracks[0].at(n).scene); wait(5000); shot("steps_added"); s.undo(); s.undo(); assertEquals(n, s.project.songBars());
    assertEquals(NextStep.EXPORT, NextStep.of(v)); shell(10, 0); shot("steps_hear"); tap(ChoiceSheet.class, 1, 0, 0); assertFalse(s.engine.song);
  }

  void look(String n) throws Exception { String page = ""; for (int i = 0; i < 45 && v.tour != null; i++) { shot(n + (i < 10 ? "0" : "") + i); tap(Tour.class, Tour.NEXT, 0, 0); } assertNull(v.tour); assertTrue(s.flag("toured", false)); }
  void tour(String n, int theme) throws Exception { open(theme); v.select(1, 1); s.setFlag("toured", false); Learn.welcome(v); assertNotNull(v.tour); look(n); assertEquals(StudioView.MIX, v.tab); }
  @Test public void tours() throws Exception { tour("tour_", 2);
    for (int p : new int[]{StudioView.NOTES, StudioView.SOUND, StudioView.PLAY}) { tab(p); v.setTips(false); shell(17, 0); assertNotNull(v.tour); look("tourp" + p + "_"); assertEquals(p == StudioView.SOUND ? StudioView.MIX : p, v.tab); }
    // What is lit can be used, and the tour follows.
    tab(StudioView.SONG); ((SongScreen) v.pages[0]).view = 0; draw(); v.startTour(); tap(Tour.class, Tour.NEXT, 0, 0); tap(S, 7, 1, 1); assertEquals(StudioView.TRACK, v.tab); assertNotNull(v.tour); shot("tour_follow"); assertTrue(v.back()); assertNull(v.tour); assertEquals(StudioView.TRACK, v.tab);
    v.open(new HelpTopics()); shot("help_topics"); v.open(new HelpSheet("song")); shot("help_song"); v.closeSheet(); tap(HelpTopics.class, 2, 0, 0); assertNotNull(v.tour); v.endTour();
  }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void tourLand() throws Exception { tour("tourland_", 1); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void tourSmall() throws Exception { tour("toursmall_", 1); tab(StudioView.SONG); ((SongScreen) v.pages[0]).view = 1; shot("small_time"); int n = s.project.songBars(); tap(S, 14, 6, 0); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(n + 4, s.project.songBars()); }

  void around(String n, int theme) throws Exception { open(theme); shot(n + "_song"); tab(StudioView.TRACK); for (int t = 0; t < 3; t++) { v.select(t, 3); shot(n + "_" + t); } tab(StudioView.SOUND); shot(n + "_sound"); tab(StudioView.PLAY); shot(n + "_play"); tab(StudioView.NOTES); shot(n + "_notes"); }
  @Test public void light() throws Exception { around("tracklight", 1); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void land() throws Exception { around("trackland", 2); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void small() throws Exception { around("tracksmall", 2); }
  @Test @Config(qualifiers = "w800dp-h1100dp-port-xhdpi") public void tablet() throws Exception { around("tracktab", 1); }
}
