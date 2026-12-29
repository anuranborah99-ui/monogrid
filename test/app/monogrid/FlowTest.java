package app.monogrid;
import static org.junit.Assert.*;
import android.view.*; import android.os.SystemClock; import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xhdpi")
public class FlowTest extends Phone {
  static final Class<?> S = SongScreen.class;
  Project p() { return s.project; } SongScreen page() { return (SongScreen) v.pages[0]; }
  Class<?> shell() throws Exception { java.lang.reflect.Field f = StudioView.class.getDeclaredField("shell"); f.setAccessible(true); return f.get(v).getClass(); }
  void sh(int id, int a) throws Exception { tap(shell(), id, a, 0); }
  void settle() throws Exception { for (int i = 0; i < 4; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(60); } draw(); }
  double loud(double sec) { float[] b = new float[512]; double e = 0; int n = 0; for (int i = 0; i < sec * 48000 / 256; i++) { s.engine.render(b, 256); for (float x : b) { assertTrue("finite " + x, Math.abs(x) < 8); e += x * x; n++; } } return Math.sqrt(e / n); }
  void open(int st) throws Exception { launch(); s.setFlag("wallpaper", false); s.create(Styles.make(st, 7)); theme(2); settle(); }
  void ctrl(int code) { long t = SystemClock.uptimeMillis(); v.dispatchKeyEvent(new KeyEvent(t, t, 0, code, 0, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON)); }

  @Test public void noTracks() throws Exception { open(0); sh(6, 0); tap(SongsSheet.class, 1, 0, 0); tap(NewSongSheet.class, 4, 0, 0); assertEquals(2, p().tracks.length);
    for (int i = 0; i < 2; i++) { hold(S, 4, 0, 0); tap(TrackSheet.class, 8, 0, 0); } assertEquals(0, p().tracks.length); wait(5000); draw(); sh(5, 1); draw(); }
  @Test public void noTracks2() throws Exception { open(0); s.create(NewSongSheet.empty()); draw(); v.go(StudioView.TRACK); draw(); for (int i = 0; i < 2; i++) { hold(shell(), 18, 0, 0); tap(TrackSheet.class, 8, 0, 0); } wait(500); draw(); }

  /** Record live runs, another song is opened: is its timeline written over? */
  @Test public void tapeIntoOther() throws Exception { open(0); String other = s.file; String was = p().save(); s.create(Styles.make(6, 3)); settle(); tap(S, 1, 1, 0); tap(S, 14, 1, 0); assertTrue(v.playing()); run(1); wait(5000); draw();
    sh(6, 0); settle(); v.closeSheet(); SongsSheet.open(v, other); draw(); assertEquals(other, s.file); System.out.println("playing after opening " + v.playing() + " same " + was.equals(p().save()));
    double bar = 240.0 / p().bpm; for (int i = 0; i < 60; i++) { run(bar / 10); wait(50); } draw(); shot("flow_tape_other"); System.out.println("changed by tape: " + !was.equals(p().save()) + " undo " + s.canUndo()); assertEquals(was, p().save()); }

  /** Arrange an empty timeline, undo, press play on another page. */
  @Test public void undoArrange() throws Exception { open(0); s.create(NewSongSheet.empty()); draw(); page().act(20); draw(); v.setPlaying(false); assertEquals(0, p().songBars()); tap(S, 1, 1, 0); tap(S, 3, 0, 0); tap(ChoiceSheet.class, 1, 0, 0); assertTrue(p().songBars() > 0); wait(6000); draw(); sh(7, 0); assertEquals(0, p().songBars());
    System.out.println("song mode after undo " + s.engine.song); shot("flow_undo_arrange"); sh(1, 0); System.out.println("song page: playing " + v.playing()); double a = loud(1); draw(); System.out.println("  loud " + a + " playing " + v.playing()); v.setPlaying(false);
    sh(5, 1); sh(1, 0); a = loud(1); draw(); System.out.println("track page: loud " + a + " playing " + v.playing()); shot("flow_undo_arrange2"); assertTrue(a > 0.001); }

  @Test public void keyUndo() throws Exception { open(0); int n = p().tracks.length; v.u.scroll("song grid").y = 999; tap(S, 8, 0, 0); tap(ChoiceSheet.class, 1, 3, 0); assertEquals(n + 1, p().tracks.length); v.open(new ControlSheet(n, Params.VOLUME)); draw(); ctrl(KeyEvent.KEYCODE_Z); draw(); }

  /** Work queue is busy, song A is edited, B is opened and A again. */
  @Test public void staleRead() throws Exception { open(0); String a = s.file; s.create(Styles.make(1, 1)); String b = s.file; settle(); SongsSheet.open(v, a); settle(); final java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1); s.work.execute(new Runnable() { public void run() { try { l.await(); } catch (InterruptedException e) { } } });
    s.snapshot(); p().title = "Edited"; s.touched(); wait(2000); SongsSheet.open(v, b); SongsSheet.open(v, a); String t = p().title; l.countDown(); settle(); wait(2000); settle(); System.out.println("title " + t + ", on disk " + s.read(a).title); assertEquals("Edited", t); }

  @Test public void styles() throws Exception { open(0); String home = s.file; int files = s.songs().size(); sh(6, 0); tap(SongsSheet.class, 1, 0, 0); StringBuilder o = new StringBuilder();
    for (int i = 0; i < 22; i++) { Ui.Hit h = find(NewSongSheet.class, 1, i, 0); for (int y = 0; (h == null || h.bottom - h.t < 40) && y < 1200; y += 60) { v.u.scroll("styles").to(0, y); h = find(NewSongSheet.class, 1, i, 0); } assertNotNull("" + i, h); tapAt(cx(h), cy(h)); assertEquals(i, p().style); assertTrue(v.playing()); settle(); String x = p().save(); assertEquals(x, Project.load(x).save());
      double full = loud(3); o.append(Styles.NAMES[i]).append(String.format(" %.3f", full)); for (int sc = 0; sc < p().sceneCount(); sc++) { s.engine.launchScene(sc); loud(240.0 / p().bpm); double q = loud(1.5); o.append(String.format(" %.3f", q)); if (Session.filled(p(), sc) > 0 && q < .002) o.append("!"); }
      v.setSong(true); double q = loud(2); o.append(String.format(" song %.3f", q)); v.setSong(false); o.append(" tracks " + p().tracks.length + " bars " + p().songBars() + "\n"); if (i == 5) shot("flow_new"); }
    System.out.println(o); assertEquals(files + 1, s.songs().size()); sh(11, 0); draw(); shot("flow_goback"); sh(14, 0); settle(); assertEquals(home, s.file); assertEquals(files, s.songs().size()); }

  @Test public void lessons() throws Exception { open(4); String home = s.file, was = p().save(); int files = s.songs().size(); v.open(new LessonSheet(0)); draw(); StringBuilder o = new StringBuilder();
    for (int n = 0; n < Learn.NAMES.length; n++) { int pages = Learn.PAGES[n].length; for (int g = 0; g < pages; g++) { Learn.Page q = Learn.PAGES[n][g]; o.append(n + "." + g + ":"); loud(1); shot("lesson_" + n + "_" + g);
        if (q.pair != null) for (int k : new int[]{0, 1}) { tap(LessonSheet.class, 1, k, 0); loud(240.0 / p().bpm); o.append(String.format(" %.3f", loud(2))); draw(); }
        if (q.row >= 0) { for (int k : q.goal) tap(LessonSheet.class, 2, k, 0); o.append(String.format(" row %.3f", loud(1))); draw(); shot("lesson_" + n + "_" + g + "s"); }
        if (q.acts != null) for (int k = 0; k < q.acts.length; k++) { tap(LessonSheet.class, 3, k, 0); if (v.topSheet() instanceof ExportSheet) { v.closeSheet(); draw(); } loud(2); draw(); o.append(String.format(" act %.3f", loud(1))); }
        tap(LessonSheet.class, 5, 0, 0); }
      o.append("\n"); assertTrue(Learn.done(v, n)); if (n == 0) shot("lesson_done"); if (n < Learn.NAMES.length - 1) tap(LessonSheet.class, 9, 0, 0); }
    System.out.println(o); shot("lesson_all"); tap(LessonSheet.class, 7, 0, 0); settle(); assertEquals(home, s.file); assertEquals(was, p().save()); assertEquals(files, s.songs().size()); assertFalse(s.engine.song); }
  /** Back and forth inside the lessons. */
  @Test public void lessonBack() throws Exception { open(4); String home = s.file; for (int n = 0; n < Learn.NAMES.length; n++) { v.open(new LessonSheet(n)); wait(400); draw(); shot("back" + n); System.out.println("lesson " + n); for (int g = 1; g < Learn.PAGES[n].length; g++) tap(LessonSheet.class, 5, 0, 0); for (int g = 1; g < Learn.PAGES[n].length; g++) { tap(LessonSheet.class, 4, 0, 0); loud(.3); } v.closeSheet(); draw(); sh(14, 0); settle(); assertEquals("lesson " + n, home, s.file); } }

  @Test public void hum() throws Exception { open(4); Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO); 
    for (int go = 0; go < 6; go++) { boolean beat = go % 2 == 1; Mic.instead = new MonkeyTest.Voice(go == 4 ? 1 : go == 5 ? 3 : 2); v.select(beat ? 0 : 1, 1); v.open(new HumSheet()); HumSheet q = (HumSheet) v.topSheet(); wait(400); draw(); shot("hum_open" + go); System.out.println("open " + q.state); if (beat) tap(HumSheet.class, 1, 1, 0); if (go == 2) { tap(HumSheet.class, 2, 0, 0); shot("hum_setup"); } tap(HumSheet.class, 4, 0, 0); for (int i = 0; i < 400 && (q.state == 1 || q.state == 2); i++) { Thread.sleep(20); wait(20); if (i == 20) shot("hum_take" + go); if (i % 5 == 0) draw(); } System.out.println("hum " + go + " state " + q.state + (q.tune != null ? " notes " + q.tune.notes.length + " bpm " + q.tune.bpm + " key " + HumSheet.keyName(q.tune.key, q.tune.scale) : "")); shot("hum_" + go);
      if (q.state != 3 && q.state != 4) { v.closeSheet(); continue; } tap(HumSheet.class, 7, 0, 0); for (int i = 0; i < 20; i++) { wait(50); loud(.05); draw(); } for (int k : new int[]{9, 8}) if (find(HumSheet.class, k, 0, 0) != null) tap(HumSheet.class, k, 0, 0);
      String was = p().save(), file = s.file; for (int i = 0; i < 300 && q.state == 2; i++) { Thread.sleep(20); wait(20); draw(); } if (go < 2) { tap(HumSheet.class, 14, 0, 0); assertNotEquals(was, p().save()); settle(); s.undo(); assertEquals(was, p().save()); } else { tap(HumSheet.class, 13, 0, 0); for (int i = 0; i < 300 && s.file.equals(file); i++) { Thread.sleep(20); wait(20); draw(); } assertNotEquals(file, s.file); assertTrue(v.playing()); assertTrue(loud(3) > .005); shot("hum_song" + go); v.setPlaying(false); s.open(file); v.setSong(false); draw(); } } }

  @Test public void tour() throws Exception { open(8); sh(17, 0); int n = 0; Set<String> pages = new LinkedHashSet<>(); while (v.tour != null && n++ < 60) { pages.add(v.tab + "." + page().view); if (n % 3 == 0) shot("tour" + n); wait(5000); System.out.println(v.tab + " " + v.u.spots.keySet()); tap(Tour.class, 1, 0, 0); } System.out.println("steps " + n + " " + pages); assertNull(v.tour); assertTrue(n < 40);
    s.create(new Project()); v.go(0); draw(); v.setTips(false); sh(17, 0); draw(); shot("tour_empty"); tap(Tour.class, 1, 0, 0); shot("tour_empty2"); for (int i = 0; i < 12 && v.tour != null; i++) { tap(Tour.class, 1, 0, 0); } assertNull(v.tour); }
}
