package app.monogrid;
import static org.junit.Assert.*;
import android.app.AlertDialog; import android.os.SystemClock; import android.view.*;
import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-mdpi")
public class MonkeyTest extends Phone {
  Random r; final ArrayDeque<String> trail = new ArrayDeque<>(); final Map<String, Integer> found = new LinkedHashMap<>(); final Map<String, String> detail = new LinkedHashMap<>(); final Set<String> seen = new TreeSet<>(); int step; String act = ""; ArrayDeque<String> undo;
  volatile Throwable elsewhere; volatile boolean racing;
  void note(String k, String d) { found.merge(k, 1, Integer::sum); if (!detail.containsKey(k)) detail.put(k, "step " + step + "\n  " + d + "\n  trail: " + String.join("\n         ", trail)); }
  static String trace(Throwable e) { StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w)); StringBuilder b = new StringBuilder(); int n = 0; for (String l : w.toString().split("\n")) if (!l.contains("org.junit") && !l.contains("robolectric") && n++ < 14) b.append(l.trim()).append(" < "); return b.toString(); }
  static String key(Throwable e) { while (e.getCause() != null && e instanceof RuntimeException && e.getStackTrace().length > 0 && !own(e)) e = e.getCause(); for (StackTraceElement s : e.getStackTrace()) if (s.getClassName().startsWith("app.monogrid") && !s.getClassName().contains("Monkey") && !s.getClassName().contains("Phone")) return e.getClass().getSimpleName() + " " + s; return e.toString(); }
  static boolean own(Throwable e) { for (StackTraceElement s : e.getStackTrace()) if (s.getClassName().startsWith("app.monogrid")) return true; return false; }
  String where() { Screen t = v.topSheet(); return (v.full != null ? "full " + v.full.getClass().getSimpleName() : t != null ? t.getClass().getSimpleName() + "[" + t.title() + "]" : "page" + v.tab + (v.tab == 0 ? "." + ((SongScreen) v.pages[0]).view : "")) + (v.tour != null ? "+tour" : "") + (v.playing() ? " >" : ""); }
  void pointer(int a, float x, float y) { ev(a, x, y); }
  void two(float x, float y, float x2, float y2, float dx, float dy) { float d = v.scale(); long t = SystemClock.uptimeMillis(); MotionEvent.PointerProperties[] pp = {new MotionEvent.PointerProperties(), new MotionEvent.PointerProperties()}; pp[0].id = 0; pp[1].id = 1;
    for (int i = -2; i <= 8; i++) { float w = Math.max(0, Math.min(6, i)) / 6f; MotionEvent.PointerCoords[] c = {new MotionEvent.PointerCoords(), new MotionEvent.PointerCoords()}; c[0].x = (x + dx * w) * d; c[0].y = (y + dy * w) * d; c[1].x = (x2 - dx * w) * d; c[1].y = (y2 - dy * w) * d;
      int n = i == -2 || i == 8 ? 1 : 2, a = i == -2 ? 0 : i == -1 ? 5 | 1 << 8 : i == 7 ? 6 | 1 << 8 : i == 8 ? 1 : 2; MotionEvent e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), a, n, pp, c, 0, 0, 1, 1, 0, 0, 0, 0); v.dispatchTouchEvent(e); e.recycle(); wait(r.nextInt(3) == 0 ? 60 : 12); if (r.nextInt(4) == 0) draw(); } }
  void press(int code, int meta) { long t = SystemClock.uptimeMillis(); v.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta)); }
  void sound(double sec) { if (racing) return; float[] b = new float[512]; for (int i = 0; i < sec * 48000 / 256; i++) { float top = s.engine.render(b, 256); for (float x : b) if (!(Math.abs(x) < 8)) { note("sound not finite or huge " + x, where()); return; } } }
  boolean keys = true;

  void one() throws Exception {
    draw(); List<Ui.Hit> l = new ArrayList<>(v.u.hits); String at = where(); seen.add(at.replaceAll("\\[.*", "").replace(" >", ""));
    int q = r.nextInt(100); Ui.Hit h = null;
    if (!l.isEmpty()) { h = l.get(r.nextInt(l.size())); for (int k = 0; k < 6 && (h.scroll != null || h.id == 12 && r.nextInt(8) > 0 || h.id == 11 && r.nextInt(3) > 0); k++) h = l.get(r.nextInt(l.size())); }
    if (h == null) { note("nothing to touch", at); return; }
    float x = h.l + (h.r - h.l) * (.1f + .8f * r.nextFloat()), y = h.t + (h.bottom - h.t) * (.1f + .8f * r.nextFloat());
    if (r.nextInt(3) == 0) { x = cx(h); y = cy(h); }
    String w = h.screen == null ? "?" : h.screen.getClass().getSimpleName() + (h.screen.getClass().getSimpleName().isEmpty() ? "shell" : ""), id = w + " " + h.id + "/" + h.a + "/" + h.b + (h.param >= 0 ? " param" + h.param + " t" + h.track : "") + " @" + Math.round(x) + "," + Math.round(y);
    if (q < 55) { act = "tap " + id; ev(0, x, y); wait(20 + r.nextInt(60)); if (r.nextInt(3) == 0) draw(); ev(1, x, y); wait(r.nextInt(4) == 0 ? 0 : 60 + r.nextInt(500)); }
    else if (q < 62) { act = "double " + id; for (int i = 0; i < 2; i++) { ev(0, x, y); wait(30); ev(1, x, y); wait(60); if (r.nextBoolean()) draw(); } }
    else if (q < 72) { act = "hold " + id; ev(0, x, y); wait(500); draw(); if (r.nextInt(3) == 0) for (int i = 0; i < 6; i++) { ev(2, x + i * 15, y); wait(15); } ev(1, x, y); wait(100); }
    else if (q < 88) { act = "drag " + id; float dx = r.nextInt(300) - 150, dy = r.nextInt(300) - 150; if (r.nextInt(2) == 0) dy /= 8; ev(0, x, y); for (int i = 1; i <= 8; i++) { wait(12); ev(2, x + dx * i / 8, y + dy * i / 8); if (r.nextInt(4) == 0) draw(); if (r.nextInt(12) == 0) sound(.02); } if (r.nextInt(12) == 0) ev(3, x + dx, y + dy); else ev(1, x + dx, y + dy); wait(50); }
    else if (q < 92) { act = "two fingers " + id; two(x, y, r.nextFloat() * v.getWidth() / v.scale(), r.nextFloat() * v.getHeight() / v.scale(), r.nextInt(200) - 100, r.nextInt(100) - 50); }
    else if (q < 95 && keys) { int[][] c = {{KeyEvent.KEYCODE_SPACE, 0}, {KeyEvent.KEYCODE_ESCAPE, 0}, {KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON}, {KeyEvent.KEYCODE_Y, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON}, {KeyEvent.KEYCODE_1, 0}, {KeyEvent.KEYCODE_2, 0}, {KeyEvent.KEYCODE_3, 0}}; int[] k = c[r.nextInt(c.length)]; act = "key " + KeyEvent.keyCodeToString(k[0]); press(k[0], k[1]); }
    else if (q < 97) { act = "back"; v.back(); }
    else { act = "undo"; for (int i = r.nextInt(3); i >= 0; i--) { if (r.nextInt(3) > 0) s.undo(); else s.redo(); draw(); } }
    dialogs(); if (r.nextInt(3) == 0) wait(r.nextInt(900)); if (!racing) sound(r.nextInt(8) == 0 ? 1 : .06);
  }
  void dialogs() { AlertDialog d = ShadowAlertDialog.getLatestAlertDialog(); if (d == null || !d.isShowing()) return; act += " + dialog"; android.widget.EditText t = edit(d.getWindow().getDecorView()); String[] say = {"", " ", "Tune 1", "\u00e4\u00f6\u00fc \"quote\" \\ / <b>", "\uD83C\uDFB5\uD83C\uDFB5 very long name that goes on and on and on for ever", "Drums"}; if (t != null) t.setText(say[r.nextInt(say.length)]); d.getButton(r.nextInt(4) > 0 ? AlertDialog.BUTTON_POSITIVE : AlertDialog.BUTTON_NEGATIVE).performClick(); wait(20); if (d.isShowing()) d.dismiss(); }
  android.widget.EditText edit(View x) { if (x instanceof android.widget.EditText) return (android.widget.EditText) x; if (x instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) x).getChildCount(); i++) { android.widget.EditText e = edit(((ViewGroup) x).getChildAt(i)); if (e != null) return e; } return null; }

  void check() throws Exception {
    String now = s.project.save(); Project p = Project.load(now); String again = p.save(); if (!now.equals(again)) note("saved song differs after loading", diff(now, again));
    if (s.canUndo()) { s.undo(); String u = s.project.save(); s.redo(); String b = s.project.save(); if (!u.equals(now) && !b.equals(now)) note("undo then redo differs", diff(now, b)); draw(); }
    for (Project.Track t : s.project.tracks) { int end = 0; for (Project.Block b : t.song) { if (b.bar < end || b.bars < 1 || b.bar + b.bars > Project.MAX_BARS) note("blocks overlap or leave the song", t.name + " " + b.bar + "+" + b.bars); end = b.bar + b.bars; } for (int c = 0; c < 16; c++) if (t.clips[c] != null) for (Project.Note n : t.clips[c].notes) if (n.at < 0 || n.len < 1 || n.key < 0 || n.key > 127 || t.drums() && n.key > 7) note("bad note", t.name + " at " + n.at + " len " + n.len + " key " + n.key); }
  }
  static String diff(String a, String b) { int i = 0; while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) i++; return a.substring(Math.max(0, i - 120), Math.min(a.length(), i + 80)) + "\n   <> " + b.substring(Math.max(0, i - 120), Math.min(b.length(), i + 80)); }
  void leave() throws Exception { // every sheet must have a way out that can be touched
    for (int i = 0; i < 12 && (v.topSheet() != null || v.full != null); i++) { String at = where(); wait(300); draw(); Ui.Hit c = null;
      if (v.topSheet() != null) { Screen was = v.topSheet(); for (Ui.Hit h : v.u.hits) if (h.id == 11 && h.screen.getClass().getSimpleName().isEmpty()) c = h; if (c == null) { note("no close button", at); v.closeSheet(); continue; } if (cy(c) < 0 || cy(c) > v.getHeight() / v.scale()) note("close button out of sight", at); tapAt(cx(c), cy(c)); if (v.topSheet() == was) { note("close button does nothing", at); v.closeSheet(); } }
      else { v.back(); if (v.full != null) { note("full page stays", at); v.full = null; } } } }

  static final class Voice extends Mic { int at; final int kind; Voice(int k) { kind = k; } boolean open() { return kind != 3; } void close() {}
    int read(float[] x, int n) { try { Thread.sleep(1); } catch (InterruptedException e) { return 0; } if (at > 48000 * 6 && kind == 2) return -1; int[] k = {60, 62, 64, 67, 64, 62, 60, 55}; for (int i = 0; i < n; i++, at++) { int q = at / 24000; double f = 440 * Math.pow(2, (k[q % 8] - 69) / 12.0), e = Math.min(1, Math.min(at % 24000, Math.max(0, 20000 - at % 24000)) / 1000.0); x[i] = kind == 1 ? 0 : (float) (.3 * e * (Math.sin(2 * Math.PI * f * at / 48000) + .3 * Math.sin(4 * Math.PI * f * at / 48000))); } return n; } }

  @SuppressWarnings("unchecked") void monkey(int seed, boolean race) throws Exception {
    r = new Random(seed); Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { public void uncaughtException(Thread t, Throwable e) { elsewhere = e; } });
    launch(); Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO); Mic.instead = new Voice(0); s.setFlag("wallpaper", false); java.lang.reflect.Field f = Session.class.getDeclaredField("undo"); f.setAccessible(true); undo = (ArrayDeque<String>) f.get(s);
    v.random.setSeed(seed); s.create(Styles.make(seed % 22, seed)); draw(); wait(300); Thread audio = null; racing = race;
    if (race) { audio = new Thread("fake audio") { public void run() { float[] b = new float[384]; while (racing) { try { s.engine.render(b, 192); for (float x : b) if (!(Math.abs(x) < 8)) { elsewhere = new RuntimeException("sound " + x); break; } } catch (Throwable e) { elsewhere = e; } try { Thread.sleep(1); } catch (InterruptedException e) { return; } } } }; audio.start(); }
    long end = System.nanoTime() + 140000000000L; Class<?>[] open = {NewSongSheet.class, SongsSheet.class, MoreSheet.class, HumSheet.class, LessonsSheet.class, SettingsSheet.class, ExportSheet.class, TempoSheet.class};
    for (step = 0; System.nanoTime() < end && step < 30000; step++) {
      try {
        if (step % 70 == 69) { leave(); check(); if (v.tour != null && r.nextBoolean()) v.endTour(); if (r.nextInt(2) == 0) v.go(0); else if (r.nextInt(3) == 0) v.go(r.nextInt(6)); int k = r.nextInt(18); act = "direct " + k; if (k < open.length) { java.lang.reflect.Constructor<?> c = open[k].getDeclaredConstructor(); c.setAccessible(true); Mic.instead = new Voice(r.nextInt(4)); v.open((Screen) c.newInstance()); } else if (k == 8) v.open(new LessonSheet(r.nextInt(10))); else if (k == 9) v.fill(new Stage()); else if (k == 10) v.startTour(); else if (k == 11) s.create(NewSongSheet.empty()); else if (k == 12) s.create(Styles.make(r.nextInt(22), r.nextInt())); else if (k < 16) { v.go(0); ((SongScreen) v.pages[0]).view = 1; } }
        else { String before = s.project.save(), file = s.file; Screen top = v.topSheet(); String was = where(); Set<String> stack = new HashSet<>(undo);
          one(); String now = s.project.save();
          if (!before.equals(now) && file.equals(s.file) && !act.startsWith("undo") && !act.startsWith("key") && !act.contains("PlayScreen") && !was.startsWith("page2")) { boolean ok = undo.contains(before) || stack.contains(now) || taped(); if (!ok && !was.startsWith("SoundSheet")) note("cannot be undone: " + was.replaceAll("\\[.*\\]", "").replace(" >", "") + ": " + act.replaceAll("@.*", ""), diff(before, now)); } }
        if (elsewhere != null) { Throwable e = elsewhere; elsewhere = null; note("background " + key(e), trace(e)); }
      } catch (Throwable e) { note(key(e), act + "\n  " + trace(e)); try { v.closeSheets(); v.full = null; draw(); } catch (Throwable x) { note("still broken " + key(x), act); s.create(Styles.make(r.nextInt(22), 3)); } }
      trail.addLast(act + "  -> " + where()); if (trail.size() > 14) trail.removeFirst();
    }
    racing = false; if (audio != null) audio.join(3000); new File("out").mkdirs(); StringBuilder b = new StringBuilder("seed " + seed + " steps " + step + "\nseen " + seen + "\n"); for (String k : found.keySet()) b.append("#").append(found.get(k)).append(" ").append(k).append("\n  ").append(detail.get(k)).append("\n\n");
    try (Writer w = new OutputStreamWriter(new FileOutputStream("out/monkey" + seed + (race ? "r" : "") + ".txt"), "UTF-8")) { w.write(b.toString()); } System.out.println("seed " + seed + " steps " + step + " places " + seen.size()); for (String k : found.keySet()) System.out.println("  " + found.get(k) + " " + k);
  }
  boolean taped() throws Exception { java.lang.reflect.Field f = SongScreen.class.getDeclaredField("taping"); f.setAccessible(true); return f.getBoolean(v.pages[0]) || v.recorder.on; }
  @Test public void a1() throws Exception { monkey(1, false); }
  @Test public void a2() throws Exception { monkey(2, false); }
  @Test public void a3() throws Exception { monkey(3, false); }
  @Test public void a4() throws Exception { monkey(4, true); }
  @Test public void a5() throws Exception { monkey(5, true); }
  @Test public void a6() throws Exception { keys = false; monkey(6, false); }
  @Test public void a7() throws Exception { keys = false; monkey(7, false); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-mdpi") public void b1() throws Exception { monkey(11, false); }
  @Test @Config(qualifiers = "w360dp-h400dp-port-mdpi") public void b2() throws Exception { monkey(12, false); }
  @Test @Config(qualifiers = "w900dp-h1200dp-port-mdpi") public void b3() throws Exception { monkey(13, false); }
}
