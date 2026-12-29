package app.monogrid;
import static org.junit.Assert.*;
import android.graphics.*; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

/** Opens every page in windows from a cover screen to a desktop monitor and looks for text that collides, is cut off or runs out of the window, and for things too small to touch. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36)
public class SizesTest extends Phone {
  static final class Word { String s; RectF box = new RectF(), seen = new RectF(); float size; }
  /** Notes where every text lands, in window pixels. */
  static final class Reader extends Canvas {
    final List<Word> words = new ArrayList<>(); final Matrix m = new Matrix();
    Reader(Bitmap b) { super(b); }
    @Override public void drawText(String s, float x, float y, Paint p) {
      super.drawText(s, x, y, p); if (s.trim().isEmpty() || Color.alpha(p.getColor()) < 40) return;
      Word w = new Word(); w.s = s; float z = p.getTextSize(); getMatrix(m); w.box.set(x, y - z * .72f, x + p.measureText(s), y + z * .02f); Rect c = getClipBounds(); w.seen.set(w.box);
      if (!w.seen.intersect(c.left, c.top, c.right, c.bottom)) return; m.mapRect(w.box); m.mapRect(w.seen); w.size = m.mapRadius(z); words.add(w); }
  }
  String size; final Map<String, Integer> found = new LinkedHashMap<>(); boolean hasShort;
  void bad(String page, String what) { String k = size + " " + page + ": " + what; found.merge(k, 1, Integer::sum); }
  void look(String page) throws Exception {
    shot("z_" + size + "_" + page); float d = v.getResources().getDisplayMetrics().density, W = v.getWidth(), H = v.getHeight(), k = v.scale(); Reader c = new Reader(Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888)); v.draw(c);
    int from = 0; String title = v.topSheet() == null ? null : v.topSheet().title(); if (title != null) for (int i = 0; i < c.words.size(); i++) if (c.words.get(i).s.equals(title)) from = i;
    if (page.equals("tour")) for (int i = 0; i < c.words.size(); i++) if (c.words.get(i).s.contains(", 1 of ")) { from = i; float[] q = v.u.spots.get("card"); RectF card = new RectF(q[0] * k, q[1] * k, q[2] * k, q[3] * k); while (from > 0 && card.contains(c.words.get(from - 1).box)) from--; }
    List<Word> l = c.words.subList(from, c.words.size());
    for (int i = 0; i < l.size(); i++) { Word a = l.get(i); boolean slides = false, slidesY = false;
      for (Ui.Hit h : v.u.hits) if (h.scroll != null && a.seen.centerX() >= h.l * k && a.seen.centerX() <= h.r * k && a.seen.centerY() >= h.t * k && a.seen.centerY() <= h.bottom * k) { slides |= h.scroll.maxX > 0; slidesY |= h.scroll.maxY > 0; }
      if (!slides && (a.box.left < a.seen.left - 2 || a.box.right > a.seen.right + 2)) bad(page, "cut sideways: " + a.s);
      if (!slides && !slidesY && (a.box.top < a.seen.top - 2 || a.box.bottom > a.seen.bottom + 2)) bad(page, "cut in height: " + a.s);
      if (a.s.endsWith("\u2026")) bad(page, "shortened: " + a.s);
      if (a.size / d < 10.5f) bad(page, "tiny " + Math.round(a.size / d * 10) / 10f + ": " + a.s);
      for (int j = 0; j < i; j++) { RectF x = new RectF(a.seen); if (x.intersect(l.get(j).seen) && x.width() > 1.5f * d && x.height() > 1.5f * d) bad(page, "collides: " + l.get(j).s + " | " + a.s); } }
    for (Ui.Hit h : v.u.hits) if (h.scroll == null && !(h.drag) && h.param < 0 && h.screen != null) { float w = (h.r - h.l) * k / d, q = (h.bottom - h.t) * k / d; boolean edge = false; for (Ui.Hit s : v.u.hits) if (s.scroll != null && (h.l <= s.l + 1 || h.r >= s.r - 1 || h.t <= s.t + 1 || h.bottom >= s.bottom - 1)) edge = true;
      if (!edge && (w < 28 || q < 28)) bad(page, "small target " + h.screen.getClass().getSimpleName() + " " + h.id + ": " + Math.round(w) + " x " + Math.round(q)); }
  }
  SoundScreen sound() { return (SoundScreen) v.pages[StudioView.SOUND]; } MixScreen mix() { return (MixScreen) v.pages[StudioView.MIX]; }
  void all(int w, int h, String dens) throws Exception {
    size = w + "x" + h; RuntimeEnvironment.setQualifiers("sw" + Math.min(w, h) + "dp-w" + w + "dp-h" + h + "dp-" + (w > h ? "land" : "port") + "-" + dens);
    launch(); theme(2); s.create(Styles.make(3, 5)); s.setFlag("wallpaper", false); draw(); wait(5000); v.select(1, 3); v.setPlaying(true); run(3.4); draw();
    look("song"); tab(StudioView.TRACK); look("bass"); v.select(0, 3); look("drums"); tab(StudioView.NOTES); look("dnotes"); v.select(1, 3); look("notes"); tab(StudioView.SOUND);
    for (int i = 0; i < 7; i++) { sound().show(i); draw(); look("sound" + i); }
    v.select(0, 3); draw(); look("dsound"); v.select(2, 3); tab(StudioView.PLAY); PlayScreen p = (PlayScreen) v.pages[StudioView.PLAY]; for (int i : new int[] {0, 1, 2, 4}) { v.select(2, 3); draw(); p.setMode(i); draw(); look("play" + i); } p.setMode(0); v.select(0, 3); draw(); look("dplay");
    tab(StudioView.MIX); for (int i = 0; i < 3; i++) { mix().mode = i; look("mix" + i); }
    tab(StudioView.SONG); v.setSong(true); ((SongScreen) v.pages[0]).view = 1; run(18); draw(); look("timeline"); v.setSong(false); ((SongScreen) v.pages[0]).view = 0; run(1);
    Screen[] sheets = {new NewSongSheet(), new MoreSheet(), new ConnectSheet(), new ExportSheet(), new RecordSheet(-1), new SongsSheet(), new TempoSheet(), new TrackSheet(1), new SoundSheet(), new HelpSheet("song"), new SettingsSheet(), new ColourSheet(), new LessonsSheet(), new HumSheet(), new WaveSheet(0), pack()};
    for (Screen q : sheets) { v.open(q); draw(); wait(400); look("s_" + q.getClass().getSimpleName()); v.closeSheets(); }
    v.startTour(); look("tour"); v.endTour(); v.open(new LessonSheet(4)); draw(); run(1); look("lesson"); v.closeSheets();
    Stage g = new Stage(); v.fill(g); for (int k = 0; k < 20; k++) { run(.03); wait(30); draw(); } look("stage");
    StringBuilder b = new StringBuilder(); for (Map.Entry<String, Integer> e : found.entrySet()) b.append(e.getKey()).append(e.getValue() > 1 ? " (x" + e.getValue() + ")" : "").append('\n');
    java.nio.file.Files.write(java.nio.file.Paths.get("out/sizes_" + size + ".txt"), b.toString().getBytes("UTF-8")); System.out.println(size + ": " + found.size()); }
  @Test public void cover() throws Exception { all(280, 653, "xhdpi"); }
  @Test public void small() throws Exception { all(320, 569, "xhdpi"); }
  @Test public void phone() throws Exception { all(360, 780, "xhdpi"); }
  @Test public void big() throws Exception { all(448, 998, "hdpi"); }
  @Test public void phoneSide() throws Exception { all(780, 360, "hdpi"); }
  @Test public void smallSide() throws Exception { all(569, 320, "hdpi"); }
  @Test public void half() throws Exception { all(360, 380, "xhdpi"); }
  @Test public void fold() throws Exception { all(673, 841, "hdpi"); }
  @Test public void foldSide() throws Exception { all(841, 673, "hdpi"); }
  @Test public void square() throws Exception { all(712, 700, "hdpi"); }
  @Test public void tablet() throws Exception { all(800, 1280, "mdpi"); }
  @Test public void tabletSide() throws Exception { all(1280, 800, "mdpi"); }
  @Test public void tabletHalf() throws Exception { all(630, 760, "hdpi"); }
  @Test public void little() throws Exception { all(600, 960, "hdpi"); }
  @Test public void ultra() throws Exception { all(1480, 924, "mdpi"); }
  @Test public void desktop() throws Exception { all(1920, 1000, "mdpi"); }
  void window(int w, int h) { v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); draw(); }
  /** Folding, turning and splitting while music plays and a finger holds a key. */
  @Test public void folding() throws Exception {
    RuntimeEnvironment.setQualifiers("sw360dp-w360dp-h780dp-port-xhdpi"); launch(); s.create(Styles.make(3, 5)); wait(5000); v.select(1, 3); tab(StudioView.PLAY); v.setPlaying(true); run(1);
    PlayScreen p = (PlayScreen) v.pages[StudioView.PLAY]; p.setMode(PlayScreen.KEYS); draw(); Ui.Hit k = need(PlayScreen.class, PlayScreen.KEY, 0, 0); float phone = v.scale(); ev(0, cx(k), cy(k)); draw(); assertFalse(p.hands.touches.isEmpty());
    window(1346, 1682); assertTrue("no key hangs", p.hands.touches.isEmpty()); assertTrue("bigger on the open fold", v.scale() > phone * 1.1f); assertTrue(v.playing()); assertEquals(StudioView.PLAY, v.tab); assertEquals(1, v.track); ev(1, cx(k), cy(k)); run(.2);
    int[][] all = {{1682, 1346}, {720, 760}, {1560, 720}, {560, 1306}, {2560, 1600}, {720, 1560}}; for (int[] a : all) { window(a[0], a[1]); for (int i : new int[] {0, 5, 1, 2, 3, 4}) { tab(i); run(.05); draw(); } v.open(new SettingsSheet()); draw(); v.closeSheets(); }
    assertTrue(v.playing()); assertEquals(phone, v.scale(), .001f); s.prefs.edit().putInt("size", 3).apply(); v.fit(); draw(); assertTrue(v.scale() > phone * 1.05f); s.prefs.edit().putInt("size", 1).apply();
  }
  @Test public void zoomLimits() {
    for (int w = 240; w < 2600; w += 37) for (int h = 240; h < 2600; h += 41) for (float f : new float[] {.85f, 1, 1.3f, 2}) for (int i = 0; i < 4; i++) { float k = StudioView.zoom(w, h, f, i); assertTrue(k >= .859f && k <= 3.1f); if (h >= w && w >= 312) assertTrue(w / k >= 311); }
    assertEquals(1, StudioView.zoom(360, 780, 1, 1), .001f); assertTrue(StudioView.zoom(800, 1280, 1, 1) > 1.2f); assertTrue(StudioView.zoom(360, 780, 1.3f, 1) > 1.1f);
  }
  static PackSheet pack() throws Exception { Pack p = new Pack(); java.io.File f = java.io.File.createTempFile("pack", ".wav"); f.deleteOnExit(); for (String n : new String[]{"Kick deep.wav", "Kick hard.wav", "Snare 1.wav", "Clap with a rather long name from a pack 01.wav", "Closed hat.wav", "Open hat.wav", "Conga.wav", "Growl bass.vital", "Glass.vitaltable"}) p.add(f, n, -1); p.name = "Drums and basses"; return new PackSheet(p); }
}
