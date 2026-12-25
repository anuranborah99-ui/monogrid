package app.monogrid;
import static org.junit.Assert.*;
import android.os.SystemClock; import android.view.*;
import java.lang.reflect.Field; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class FingerMonkeyTest extends Phone {
  final TreeMap<Integer, float[]> down = new TreeMap<>(); long since; PlayScreen play; final ArrayDeque<String> trace = new ArrayDeque<>();
  static final List<Throwable> bad = Collections.synchronizedList(new ArrayList<Throwable>());
  void say(String s) { trace.add(s); if (trace.size() > 45) trace.poll(); }
  void send(int action, int id) { float d = v.scale(); int n = down.size(), at = 0, i = 0;
    MotionEvent.PointerProperties[] pp = new MotionEvent.PointerProperties[n]; MotionEvent.PointerCoords[] pc = new MotionEvent.PointerCoords[n];
    for (Map.Entry<Integer, float[]> e : down.entrySet()) { pp[i] = new MotionEvent.PointerProperties(); pp[i].id = e.getKey(); pc[i] = new MotionEvent.PointerCoords(); pc[i].x = e.getValue()[0] * d; pc[i].y = e.getValue()[1] * d; if (e.getKey() == id) at = i; i++; }
    MotionEvent e = MotionEvent.obtain(since, SystemClock.uptimeMillis(), action | at << 8, n, pp, pc, 0, 0, 1, 1, 0, 0, 0, 0); v.dispatchTouchEvent(e); e.recycle(); }
  void put(int id, float x, float y) { boolean first = down.isEmpty(); if (first) since = SystemClock.uptimeMillis(); down.put(id, new float[]{x, y}); send(first ? 0 : 5, id); }
  void move(int id, float x, float y) { down.put(id, new float[]{x, y}); send(2, id); }
  void lift(int id) { send(down.size() == 1 ? 1 : 6, id); down.remove(id); }
  void cancel() { if (down.isEmpty()) return; send(3, down.firstKey()); down.clear(); }
  static Object get(Object o, String n) throws Exception { Class<?> c = o.getClass(); Field f = c.getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  List<String> gates() throws Exception { List<String> l = new ArrayList<>(); Object[] ps = (Object[]) get(s.engine, "players"); for (int t = 0; t < ps.length; t++) for (Object o : (Object[]) get(get(ps[t], "synth"), "voices")) if ((Boolean) get(o, "on") && (Boolean) get(o, "gate")) l.add(t + ":" + (((Integer) get(o, "id")) & 0xFFFFFF)); return l; }
  int fingers() throws Exception { int n = 0; for (Object o : (Object[]) get(v, "fingers")) if (o != null) n++; return n; }
  void key(int code, int meta) { long t = SystemClock.uptimeMillis(); v.dispatchKeyEvent(new KeyEvent(t, t, 0, code, 0, meta)); v.dispatchKeyEvent(new KeyEvent(t, t, 1, code, 0, meta)); }
  void begin() throws Exception { Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { public void uncaughtException(Thread t, Throwable e) { bad.add(e); } }); launch(); s.engine.pool = null; v.go(StudioView.PLAY); draw(); play = (PlayScreen) v.pages[StudioView.PLAY]; }

  void settle(String where) throws Exception {
    if (new Random().nextBoolean()) cancel(); else while (!down.isEmpty()) lift(down.lastKey());
    wait(20); draw(); assertEquals(where + " fingers", 0, fingers()); 
    assertEquals(where + " touches " + trace, 0, play.hands.touches.size() - strip());
    v.setPlaying(false); play.hands.setHold(false); draw(); wait(2600); draw(); run(0.05); wait(600); run(0.05); draw();
    assertEquals(where + " held " + trace, 0, play.hands.count()); assertEquals(where + " gates " + trace, "[]", gates().toString());
    assertFalse("clock", play.hands.busy());
    for (int f : (int[]) get(v.pages[StudioView.SOUND], "held")) assertEquals(-1, f);
    assertEquals("notes page count", 0, get(v.pages[StudioView.NOTES], "count"));
    if (!play.latchFx) assertEquals("punch " + trace, play.latched, s.engine.punch.live);
    String a = s.project.save(); assertEquals(a, Project.load(a).save());
    if (!bad.isEmpty()) { for (Throwable t : bad) t.printStackTrace(System.out); fail("background"); } }
  int strip() { int n = 0; for (Hands.Touch t : play.hands.touches) if (t.finger == 99) n++; return n; }

  void monkey(long seed, int rounds) throws Exception {
    Random r = new Random(seed); int[] pages = {StudioView.TRACK, StudioView.NOTES, StudioView.PLAY, StudioView.SOUND, StudioView.PLAY, StudioView.TRACK};
    for (int q = 0; q < rounds; q++) { try (java.io.FileWriter w = new java.io.FileWriter("out/mk.log", true)) { w.write("seed " + seed + " round " + q + " " + System.currentTimeMillis() / 1000 + "\n"); }
      trace.clear(); if (r.nextInt(3) > 0) v.closeSheets(); if (v.full != null) v.closeSheet(); if (v.topSheet() == null) { v.go(pages[r.nextInt(pages.length)]); if (r.nextInt(3) == 0) v.select(r.nextInt(s.project.tracks.length), -1); }
      wait(300); draw(); say("page " + v.tab + " track " + v.track + " mode " + play.mode);
      try { for (int i = 0; i < 40; i++) { int k = r.nextInt(100);
        if (k < 30 && down.size() < 6) { int id = 0; while (down.containsKey(id)) id++; float x, y; List<Ui.Hit> h = v.u.hits; Ui.Hit c = h.get(r.nextInt(h.size())); x = c.l + r.nextFloat() * (c.r - c.l); y = c.t + r.nextFloat() * (c.bottom - c.t); say("down " + id + " " + c.id + "/" + c.a + "/" + c.b + " " + c.screen.getClass().getSimpleName()); put(id, x, y); }
        else if (k < 55 && !down.isEmpty()) { Integer[] ids = down.keySet().toArray(new Integer[0]); int id = ids[r.nextInt(ids.length)]; float[] p = down.get(id); float x = p[0], y = p[1], dx = (r.nextFloat() - .5f) * 90, dy = (r.nextFloat() - .5f) * 90; say("move " + id); for (int m = 0; m < 3; m++) { x += dx; y += dy; move(id, x, y); wait(8); } }
        else if (k < 77 && !down.isEmpty()) { Integer[] ids = down.keySet().toArray(new Integer[0]); int id = ids[r.nextInt(ids.length)]; say("up " + id); lift(id); }
        else if (k < 79) { say("cancel"); cancel(); }
        else if (k < 80) { int[] c = {KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3}; int code = c[r.nextInt(5)]; say("key " + code); key(code, 0); }
        else if (k < 83) { say("undo/redo"); key(r.nextInt(3) == 0 ? KeyEvent.KEYCODE_Y : KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON); }
        else if (k < 85) { say("rec"); v.setRecording(!v.recorder.on); }
        else if (k < 88) { say("play"); v.setPlaying(!v.playing()); }
        else if (k < 90) { say("long"); wait(450); }
        else { wait(r.nextInt(60)); run(0.03); }
        if (r.nextInt(3) == 0) draw(); }
      settle("seed " + seed + " round " + q); } catch (Throwable t) { System.out.println("seed " + seed + " round " + q + " " + t + "\n  " + trace); StackTraceElement[] e = t.getStackTrace(); int n = 0; for (StackTraceElement x : e) if (x.getClassName().startsWith("app.") && n++ < 6) System.out.println("    " + x);
        bugs++; if (bugs > 6) throw new AssertionError(t); bad.clear(); try { cancel(); } catch (Throwable z) { down.clear(); } v.closeSheets(); play.hands.release(); play.latched = 0; play.hidden(); for (int i = 0; i < 12; i++) ((Object[]) get(v, "fingers"))[i] = null; v.pages[StudioView.SOUND].hidden(); v.pages[StudioView.NOTES].shown(); s.undo(); run(0.1); } }
    assertEquals("problems", 0, bugs); }
  int bugs;
  @Test public void e() throws Exception { begin(); monkey(11, 250); }
  @Test public void f() throws Exception { begin(); monkey(12, 250); }
  @Test public void g() throws Exception { begin(); monkey(13, 250); }
  @Test public void h() throws Exception { begin(); monkey(14, 250); }
  @Test public void i() throws Exception { begin(); monkey(15, 250); }
  @Test public void a() throws Exception { begin(); monkey(1, 110); }
  @Test public void b() throws Exception { begin(); monkey(2, 110); }
  @Test public void c() throws Exception { begin(); monkey(3, 110); }
  @Test public void d() throws Exception { begin(); monkey(4, 110); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void wide() throws Exception { begin(); monkey(5, 110); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void small() throws Exception { begin(); monkey(6, 110); }
}
