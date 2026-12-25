package app.monogrid;
import static org.junit.Assert.*;
import android.graphics.*; import android.os.SystemClock; import android.view.*;
import java.io.*; import java.util.concurrent.TimeUnit;
import org.robolectric.*; import org.robolectric.android.controller.ActivityController; import org.robolectric.shadows.ShadowLooper;

/** Drives the real app in a simulated phone. Subclass it, annotate like UiTest, call launch() first. */
public abstract class Phone {
  ActivityController<MainActivity> ctl; StudioView v; Session s; Bitmap bmp; long t0;
  void launch() throws Exception { Wavetables.prepare(); RuntimeEnvironment.getApplication().getSharedPreferences("monogrid", 0).edit().putBoolean("welcomed3", true).putBoolean("toured", true).commit();
    ctl = Robolectric.buildActivity(MainActivity.class).setup();
    v = (StudioView) ((ViewGroup) ctl.get().findViewById(android.R.id.content)).getChildAt(0); s = v.s;
    java.lang.reflect.Field f = MainActivity.class.getDeclaredField("audio"); f.setAccessible(true); AudioOut a = (AudioOut) f.get(ctl.get()); a.quit(); a.join(2000); s.engine.live = false; draw(); }
  void draw() { if (bmp == null || bmp.getWidth() != v.getWidth() || bmp.getHeight() != v.getHeight()) bmp = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(bmp)); }
  /** Saves out/shots/n.png. Lets animations finish first. */
  void shot(String n) throws Exception { wait(400); for (int i = 0; i < 2; i++) draw(); new File("out/shots").mkdirs(); try (OutputStream o = new FileOutputStream("out/shots/" + n + ".png")) { bmp.compress(Bitmap.CompressFormat.PNG, 100, o); } }
  void wait(int ms) { ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS); }
  /** Renders sound as if the audio thread ran. */
  void run(double sec) { float[] b = new float[512]; for (int i = 0; i < sec * 48000 / 256; i++) s.engine.render(b, 256); }
  void theme(int n) { s.prefs.edit().putInt("theme", n).apply(); s.setFlag("wallpaper", false); draw(); }
  /** Topmost touch box with this id and numbers on a screen (null: any). */
  Ui.Hit find(Class<?> screen, int id, int a, int b) { draw(); for (int i = v.u.hits.size() - 1; i >= 0; i--) { Ui.Hit h = v.u.hits.get(i); if (h.id == id && h.a == a && h.b == b && h.scroll == null && (screen == null || screen.isInstance(h.screen))) return h; } return null; }
  Ui.Hit need(Class<?> c, int id, int a, int b) { Ui.Hit h = find(c, id, a, b); assertNotNull("nothing to touch: " + c + " " + id + "/" + a + "/" + b, h); return h; }
  float cx(Ui.Hit h) { return (h.l + h.r) / 2; } float cy(Ui.Hit h) { return (h.t + h.bottom) / 2; }
  /** Raw event in dp. a: 0 down, 1 up, 2 move. */
  void ev(int a, float x, float y) { float d = v.getResources().getDisplayMetrics().density; if (a == 0) t0 = SystemClock.uptimeMillis(); MotionEvent e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x * d, y * d, 0); v.dispatchTouchEvent(e); e.recycle(); }
  void tapAt(float x, float y) { ev(0, x, y); wait(40); ev(1, x, y); wait(320); draw(); }
  void tap(Class<?> c, int id, int a, int b) { Ui.Hit h = need(c, id, a, b); tapAt(cx(h), cy(h)); }
  void hold(Class<?> c, int id, int a, int b) { Ui.Hit h = need(c, id, a, b); ev(0, cx(h), cy(h)); wait(600); ev(1, cx(h), cy(h)); wait(300); draw(); }
  void drag(float x, float y, float dx, float dy) { ev(0, x, y); for (int i = 1; i <= 20; i++) { wait(8); ev(2, x + dx * i / 20, y + dy * i / 20); } ev(1, x + dx, y + dy); wait(320); draw(); }
  void drag(Class<?> c, int id, int a, int b, float dx, float dy) { Ui.Hit h = need(c, id, a, b); drag(cx(h), cy(h), dx, dy); }
  /** Drags a track control by its number. */
  void turn(int track, int param, float dx, float dy) { drag(null, -2, param, track, dx, dy); }
  void tab(int i) { v.go(i); draw(); }
}
