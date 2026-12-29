package app.monogrid;
import static org.junit.Assert.*;
import android.os.SystemClock; import android.view.MotionEvent;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

/** The Song page with real taps and drags. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class SongTest extends Phone {
  static final int VIEW = 1, NEXT = 2, ARRANGE = 3, TRACK = 4, SCENE = 5, CHORDS = 6, CELL = 7, ADD = 8, ACT = 9, LANES = 10, RULER = 11, MARK = 12, BRUSH = 13, TOOL = 14, DRAW = 15, FRESH = 17, STOP = 18;
  static final Class<?> S = SongScreen.class;
  SongScreen page() { return (SongScreen) v.pages[StudioView.SONG]; }
  Project p() { return s.project; }
  void open(int theme) throws Exception { launch(); s.setFlag("wallpaper", false); s.create(Styles.make(0, 7)); theme(theme); draw(); }
  String notes(int t, int sc) throws Exception { return Project.clip(p().tracks[t].clips[sc]).toString(); }
  /** Taps a chip, scrolling its row if it is out of sight. */
  void act(int a) { Ui.Hit h = find(S, ACT, a, 0); for (String n : new String[]{"song acts", "song empty", "song block", "song curve"}) for (int x = 0; h == null && x < 900; x += 90) { v.u.scroll(n).x = x; h = find(S, ACT, a, 0); } assertNotNull("chip " + a, h); tapAt(cx(h), cy(h)); }
  void pinch(float x, float y, float from, float to) { float d = v.scale(); long t = SystemClock.uptimeMillis();
    MotionEvent.PointerProperties[] pp = {new MotionEvent.PointerProperties(), new MotionEvent.PointerProperties()}; pp[0].id = 0; pp[1].id = 1;
    for (int i = -2; i <= 12; i++) { float w = from + (to - from) * Math.max(0, Math.min(10, i)) / 10f; MotionEvent.PointerCoords[] c = {new MotionEvent.PointerCoords(), new MotionEvent.PointerCoords()};
      c[0].x = (x - w / 2) * d; c[1].x = (x + w / 2) * d; c[0].y = c[1].y = y * d; int n = i == -2 || i == 12 ? 1 : 2, act = i == -2 ? 0 : i == -1 ? 5 | 1 << 8 : i == 11 ? 6 | 1 << 8 : i == 12 ? 1 : 2;
      MotionEvent e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), act, n, pp, c, 0, 0, 1, 1, 0, 0, 0, 0); v.dispatchTouchEvent(e); e.recycle(); wait(16); } draw(); }

  @Test public void scenes() throws Exception {
    open(2); assertEquals("Groove", p().scenes[1].name); shot("song_scenes");
    tap(S, CELL, 1, 1); assertTrue(v.playing()); assertEquals(1, v.track); assertEquals(1, v.scene); assertEquals(1, s.engine.sceneOf(1));
    run(1); tap(S, SCENE, 3, 0); assertEquals(3, s.engine.queuedOf(1)); shot("song_queued"); run(2.5); assertEquals(3, s.engine.sceneOf(1)); shot("song_play");
    tap(S, CELL, 1, 3); assertEquals(StudioView.TRACK, v.tab); assertTrue(v.back()); draw(); act(9);
    assertEquals(-1, s.engine.queuedOf(1)); run(2.2); assertEquals(-1, s.engine.sceneOf(1)); s.engine.launch(1, 3); draw(); run(2.2); assertEquals(3, s.engine.sceneOf(1));
    for (int a : new int[]{1, 2, 3, 4, 5, 6}) { String was = notes(1, 3); page().act(a); draw(); assertNotEquals("idea " + a, was, notes(1, 3)); s.undo(); assertEquals(was, notes(1, 3)); }
    page().act(8); draw(); assertNull(p().tracks[1].clips[3]); shot("song_empty_cell"); wait(5000); act(20); assertNotNull(p().tracks[1].clips[3]); s.undo(); s.undo(); assertNotNull(p().tracks[1].clips[3]);
    int bars = p().tracks.length; hold(S, TRACK, 1, 0); shot("song_track"); tap(TrackSheet.class, 4, 0, 0); assertTrue(p().tracks[1].mute); draw(); tap(TrackSheet.class, 8, 0, 0); assertEquals(bars - 1, p().tracks.length); s.undo(); assertEquals(bars, p().tracks.length);
    hold(S, CELL, 0, 2); shot("song_clip"); tap(ClipSheet.class, 1, 3, 0); assertEquals(128, p().tracks[0].clips[2].steps); v.closeSheet();
    hold(S, SCENE, 1, 0); shot("song_scene"); tap(SceneSheet.class, 3, 0, 0); assertEquals("Groove 2", p().scenes[2].name); assertEquals("Lift", p().scenes[3].name); s.undo(); assertEquals("Lift", p().scenes[2].name);
    v.setPlaying(false);
  }

  @Test public void grows() throws Exception {
    open(1); int n = p().tracks.length, sc = p().sceneCount(); shot("song_scenes_light");
    v.u.scroll("song grid").y = 999; tap(S, ADD, 0, 0); shot("song_roles"); tap(ChoiceSheet.class, 1, 3, 0); assertEquals(n + 1, p().tracks.length); assertEquals("Melody", p().tracks[n].name); assertNotNull(p().tracks[n].clips[0]); assertTrue(v.playing()); shot("song_added");
    s.undo(); assertEquals(n, p().tracks.length); v.u.scroll("song grid").y = 0; wait(5000);
    v.select(0, 1); tap(S, NEXT, 0, 0); shot("song_next"); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(sc + 1, p().sceneCount()); assertEquals("Build", p().scenes[2].name); assertEquals("Lift", p().scenes[3].name); assertEquals(2, v.scene); run(2.5); assertEquals(2, s.engine.sceneOf(0));
    page().act(7); draw(); shot("song_copy"); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(0, v.scene); wait(5000);
    v.setPlaying(false); v.u.scroll("song grid").x = 0; tap(S, CHORDS, 1, 0); shot("song_chords_light"); String was = notes(2, 1);
    tap(ChordSheet.class, 5, 2, 0); tap(ChordSheet.class, 6, 3, 0); Project.Chord c = p().scenes[1].chords[0]; assertEquals(Theory.diatonic(3, 5, p().key, p().scale, c.steps).type, c.type); assertNotEquals(was, notes(2, 1));
    tap(ChordSheet.class, 2, 2, 0); assertEquals(32, p().scenes[1].chords[0].steps); int k = p().scenes[1].chords.length; tap(ChordSheet.class, 3, 0, 0); assertEquals(k + 1, p().scenes[1].chords.length); shot("song_chords2");
    tap(ChordSheet.class, 7, 0, 0); for (int i = 0; i < 4; i++) s.undo(); assertEquals(was, notes(2, 1)); v.closeSheet();
  }

  @Test public void timeline() throws Exception {
    open(2); tap(S, VIEW, 1, 0); shot("song_time"); assertTrue(s.engine.song);
    tap(S, ARRANGE, 0, 0); shot("song_forms"); tap(ChoiceSheet.class, 1, 0, 0); assertTrue(s.engine.song); assertTrue(p().marks.length > 3); int bars = p().songBars(); wait(5000); shot("song_arranged");
    tap(S, TOOL, 0, 0); assertTrue(v.playing()); run(9); draw(); wait(3000); for (int i = 0; i < 40; i++) { wait(16); draw(); } shot("song_time_play"); v.setPlaying(false);
    Ui.Hit h = need(S, LANES, 0, 0); float bw = 0; page().draw(v.u, 0, 0, 0, 0); draw();
    java.lang.reflect.Field f = SongScreen.class.getDeclaredField("barW"), g = SongScreen.class.getDeclaredField("at"); f.setAccessible(true); g.setAccessible(true); Ui.Scroll at = (Ui.Scroll) g.get(page()); at.to(0, 0); bw = f.getFloat(page()); draw();
    // Paint three bars on the bass at bar 3 with scene 1.
    tap(S, TRACK, 1, 0); assertEquals(1, v.track); String before = p().save(); tap(S, BRUSH, 1, 0); float y = h.t + 60;
    drag(h.l + bw * 2.5f, y, bw * 2, 0); Project.Block b = p().tracks[1].at(2); assertEquals(1, b.scene); assertEquals(1, p().tracks[1].at(4).scene); shot("song_brush"); s.undo(); assertEquals(before, p().save());
    tap(S, BRUSH, -1, 0); drag(h.l + bw * 0.5f, h.t + 20, bw * 5, 0); assertNull(p().tracks[0].at(3)); s.undo(); assertEquals(before, p().save()); tap(S, BRUSH, -1, 0);
    // Select, duplicate, split, resize, move, delete.
    for (Project.Track t : p().tracks) t.song = new Project.Block[0]; p().tracks[1].put(2, 4, 1); p().tracks[1].put(8, 4, 2); draw();
    tapAt(h.l + bw * 3.5f, y); shot("song_block"); assertEquals(1, v.scene); act(31); assertEquals(12, p().tracks[1].at(13).bar); s.undo();
    tapAt(h.l + bw * 3.5f, y); if (find(S, ACT, 32, 0) == null) tapAt(h.l + bw * 3.5f, y); act(32); assertEquals("cut where it was tapped", 3, p().tracks[1].at(4).bar); assertEquals(1, p().tracks[1].at(4).shift); s.undo(); assertEquals(2, p().tracks[1].at(4).bar);
    tapAt(h.l + bw * 30, y); tapAt(h.l + bw * 3.5f, y); drag(h.l + bw * 6 - 4, y, bw * 1, 0); assertEquals(5, p().tracks[1].at(3).bars); s.undo();
    ev(0, h.l + bw * 3.5f, y); wait(600); for (int i = 1; i <= 10; i++) { ev(2, h.l + bw * (3.5f + 0.6f * i), y); wait(10); } shot("song_lift"); ev(1, h.l + bw * 9.5f, y); wait(300); assertEquals(8, p().tracks[1].at(9).bar); assertNull(p().tracks[1].at(3)); s.undo(); assertNotNull(p().tracks[1].at(3));
    // Zoom, scroll, ruler.
    pinch(h.l + 130, y, 60, 180); assertTrue(f.getFloat(page()) > bw * 2); shot("song_zoomed"); pinch(h.l + 130, y, 180, 60); at.to(0, 0); draw(); bw = f.getFloat(page()); drag(h.l + 200, y, -120, 0); assertTrue(at.x > 80); for (int i = 0; i < 60; i++) { wait(30); draw(); } at.to(0, 0); draw();
    Ui.Hit r = need(S, RULER, 0, 0); tapAt(r.l + bw * 4.5f, r.bottom - 10); assertEquals(4, s.engine.startBar);
    drag(r.l + bw * 2.5f, r.bottom - 10, bw * 3, 0); assertEquals(2, s.engine.loopFrom); assertEquals(6, s.engine.loopTo); shot("song_loop");
    int n = p().songBars(); tap(S, TOOL, 3, 0); shot("song_bars"); tap(BarsSheet.class, 1, SongEdit.GAP, 0); assertEquals(n + 4, p().songBars()); assertNull(p().tracks[1].at(3)); s.undo(); assertEquals(n, p().songBars());
    tap(S, TOOL, 3, 0); tap(BarsSheet.class, 1, SongEdit.CUT, 0); assertEquals(n - 4, p().songBars()); s.undo(); tap(S, TOOL, 3, 0); tap(BarsSheet.class, 1, SongEdit.REPEAT, 0); assertEquals(n, p().tracks[1].at(6).bar + 6);
  }

  @Test public void curves() throws Exception {
    open(1); tap(S, VIEW, 1, 0); wait(300); shot("song_time_light"); p().curves = new Project.Curve[0]; tap(S, TOOL, 2, 0); shot("song_curve_list"); tap(ChoiceSheet.class, 1, 1, 0);
    Ui.Hit h = need(S, DRAW, 0, 0); drag(h.l + 20, h.bottom - 12, 200, -50); assertEquals(1, p().curves.length); assertEquals(Params.M_FILTER, p().curves[0].param); float[] c = p().curves[0].v; int n = 0; for (float x : c) if (x == x) n++; assertTrue("beats " + n, n > 20); shot("song_curve");
    act(41); drag(h.l + 60, cy(h), 60, 0); int m = 0; for (float x : p().curves[0].v) if (x == x) m++; assertTrue(m < n); s.undo(); act(42); assertEquals(0, p().curves.length); s.undo(); assertEquals(1, p().curves.length); act(43);
    tap(S, MARK, 0, 0); shot("song_mark"); tap(ChoiceSheet.class, 1, 1, 0); assertTrue(s.engine.loopTo > 0);
  }

  @Test public void live() throws Exception {
    open(2); for (Project.Track t : p().tracks) t.song = new Project.Block[0]; p().marks = new Project.Mark[0]; p().curves = new Project.Curve[0]; tap(S, VIEW, 1, 0); shot("song_time_empty"); tap(S, FRESH, 0, 0); shot("song_hand"); tap(S, TOOL, 1, 0); assertTrue(v.playing()); wait(5000);
    double bar = 240.0 / p().bpm; for (int i = 0; i < 20; i++) { run(bar / 10); wait(50); } tap(S, SCENE, 1, 0); shot("song_tape"); for (int i = 0; i < 28; i++) { run(bar / 10); wait(50); }
    tap(S, STOP, 0, 0); int t = 1; assertTrue(p().songBars() >= 4); assertEquals(1, p().tracks[t].at(p().songBars() - 1).scene); shot("song_taped"); v.setPlaying(false); s.undo(); assertEquals(0, p().songBars());
    s.create(new Project()); draw(); shot("song_nothing"); tap(S, FRESH, 0, 0); tap(ChoiceSheet.class, 1, 2, 0); assertTrue(p().tracks.length > 3);
    s.create(new Project()); draw(); tap(S, ADD, 0, 0); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(1, p().tracks.length); assertNotNull(p().tracks[0].clips[0]); wait(5000); shot("song_first");
  }

  void around(String n, int theme) throws Exception {
    open(theme); v.select(1, 1); shot(n + "_scenes"); v.select(1, 4); shot(n + "_cell"); tap(S, VIEW, 1, 0); wait(300); shot(n + "_time"); Ui.Hit h = need(S, LANES, 0, 0); Project.Block b = p().tracks[0].song[0]; tapAt(h.l + 4 + 18 * b.bar, h.t + 15); shot(n + "_block");
    if (find(S, TOOL, 2, 0) == null) v.u.scroll("song tools").to(120, 0); tap(S, TOOL, 2, 0); tap(ChoiceSheet.class, 1, 0, 0); shot(n + "_curve"); v.open(new ChordSheet(1)); shot(n + "_chords"); v.closeSheet(); v.open(new TrackSheet(1)); shot(n + "_track"); v.closeSheet(); act(43); s.create(new Project()); draw(); shot(n + "_nothing");
  }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void land() throws Exception { around("songland", 2); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void small() throws Exception { around("songsmall", 2); }
  @Test @Config(qualifiers = "w800dp-h1100dp-port-xhdpi") public void tablet() throws Exception { around("songtab", 1); }
  void shell(int id, int a) { Ui.Hit h = null; draw(); for (Ui.Hit x : v.u.hits) if (x.id == id && x.a == a && x.screen.getClass().getName().contains("StudioView$")) h = x; assertNotNull("shell " + id + "/" + a, h); tapAt(cx(h), cy(h)); }
  /** The song starts wherever it was touched, and goes on where it stopped. */
  @Test public void startAnywhere() throws Exception {
    launch(); theme(2); s.create(Styles.make(3, 5)); draw(); wait(5000); tap(S, VIEW, 1, 0); assertTrue(p().songBars() > 12); java.lang.reflect.Field f = SongScreen.class.getDeclaredField("barW"); f.setAccessible(true); float bw = f.getFloat(page()); Ui.Hit r = need(S, RULER, 0, 0);
    tapAt(r.l + bw * 5.5f, r.bottom - 10); assertEquals(5, s.engine.startBar); shot("start_marker"); shell(1, 0); run(.2); draw(); double at = s.engine.tickAt(Long.MAX_VALUE); assertTrue("" + at, at >= 5 * Project.BAR && at < 6 * Project.BAR); run(5); draw(); int bar = (int) (v.tick() / Project.BAR); assertTrue(bar > 5);
    shell(1, 0); assertFalse(v.playing()); assertEquals("goes on here", bar, s.engine.startBar, 1); tap(S, TOOL, 7, 0); assertEquals(0, s.engine.startBar); assertNull(find(S, TOOL, 7, 0));
    drag(r.l + 3, r.bottom - 10, bw * 4.2f, 0); assertEquals("the marker follows the finger", 4, s.engine.startBar); assertEquals(0, s.engine.loopTo);
    Ui.Hit h = need(S, 10, 0, 0); tapAt(h.l + bw * 9.5f, h.t + 20); assertEquals(9, s.engine.startBar); act(34); assertTrue(v.playing()); run(.2); draw(); Project.Block b = p().tracks[0].at(9); assertEquals(b.bar, s.engine.startBar); shot("start_block"); v.setPlaying(false);
  }
}
