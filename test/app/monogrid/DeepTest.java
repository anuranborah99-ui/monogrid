package app.monogrid;
import static org.junit.Assert.*;
import android.graphics.*; import android.view.*; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36)
public class DeepTest extends Phone {
  static final class Word { String s; RectF box = new RectF(), seen = new RectF(); float size; int color; boolean gone; int alpha; }
  static final class Reader extends Canvas {
    final List<Word> words = new ArrayList<>(); final Matrix m = new Matrix();
    Reader(Bitmap b) { super(b); }
    @Override public void drawText(String s, float x, float y, Paint p) {
      super.drawText(s, x, y, p); if (s.trim().isEmpty() || Color.alpha(p.getColor()) < 40) return;
      Word w = new Word(); w.s = s; w.color = p.getColor(); float z = p.getTextSize(); getMatrix(m); w.box.set(x, y - z * .72f, x + p.measureText(s), y + z * .02f); Rect c = getClipBounds(); w.seen.set(w.box);
      if (!w.seen.intersect(c.left, c.top, c.right, c.bottom)) { w.gone = true; w.seen.set(w.box); }
      m.mapRect(w.box); m.mapRect(w.seen); w.size = m.mapRadius(z); words.add(w); }
  }
  String size; final Map<String, Integer> found = new LinkedHashMap<>(); float iT, iB, iL, iR;
  void bad(String page, String what) { found.merge(size + " " + page + ": " + what, 1, Integer::sum); }
  static double lum(int c) { double[] q = {Color.red(c) / 255., Color.green(c) / 255., Color.blue(c) / 255.}; for (int i = 0; i < 3; i++) q[i] = q[i] <= .03928 ? q[i] / 12.92 : Math.pow((q[i] + .055) / 1.055, 2.4); return .2126 * q[0] + .7152 * q[1] + .0722 * q[2]; }
  static double ratio(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); }
  void insets(float l, float t, float r, float b) throws Exception { float d = v.getResources().getDisplayMetrics().density; java.lang.reflect.Field f = StudioView.class.getDeclaredField("inset"); f.setAccessible(true); int[] q = (int[]) f.get(v); q[0] = Math.round(l * d); q[1] = Math.round(t * d); q[2] = Math.round(r * d); q[3] = Math.round(b * d); iL = l; iT = t; iR = r; iB = b; v.fit(); draw(); }
  @SuppressWarnings("unchecked") Map<String, Ui.Scroll> scrolls() { try { java.lang.reflect.Field f = Ui.class.getDeclaredField("scrolls"); f.setAccessible(true); return (Map<String, Ui.Scroll>) f.get(v.u); } catch (Exception e) { throw new RuntimeException(e); } }
  void end(boolean max) { draw(); Set<Ui.Scroll> now = new HashSet<>(); for (Ui.Hit h : v.u.hits) if (h.scroll != null) now.add(h.scroll); for (Ui.Scroll q : now) q.to(max ? 1e6f : 0, max ? 1e6f : 0); draw(); }
  boolean endOf;
  void look(String page) throws Exception {
    one(page); boolean more = false; Screen top = v.topSheet() != null ? v.topSheet() : v.full != null ? v.full : v.pages[v.tab]; for (Ui.Hit h : v.u.hits) if (h.scroll != null && h.scroll.maxY > 1 && h.screen == top) more = true;
    if (more && v.tour == null) { end(true); endOf = true; one(page + "_end"); endOf = false; end(false); } }
  void one(String page) throws Exception {
    shot("d_" + size + "_" + page); float d = v.getResources().getDisplayMetrics().density, W = v.getWidth(), H = v.getHeight(), k = v.scale(); Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); Reader c = new Reader(b); v.draw(c);
    int from = 0; String title = v.topSheet() == null ? null : v.topSheet().title(); if (title != null) for (int i = 0; i < c.words.size(); i++) if (c.words.get(i).s.equals(title)) from = i;
    if (v.tour != null) for (int i = 0; i < c.words.size(); i++) if (c.words.get(i).s.matches(".*, \\d+ of \\d+")) { from = i; float[] q = v.u.spots.get("card"); RectF card = new RectF(q[0] * k, q[1] * k, q[2] * k, q[3] * k); while (from > 0 && card.contains(c.words.get(from - 1).box)) from--;
      if (q[3] * k > H - iB * d + 1) bad(page, "TOUR CARD below the window by " + (q[3] * k - H + iB * d) / d + " dp"); if (q[1] < 0) bad(page, "TOUR CARD above the window"); }
    List<Word> l = c.words.subList(from, c.words.size());
    for (int i = 0; i < l.size(); i++) { Word a = l.get(i); boolean slides = false, slidesY = false;
      for (Ui.Hit h : v.u.hits) if (h.scroll != null && a.seen.centerY() >= h.t * k && a.seen.centerY() <= h.bottom * k) { slides |= h.scroll.maxX > 0; }
      for (Ui.Hit h : v.u.hits) if (h.scroll != null && a.seen.centerX() >= h.l * k && a.seen.centerX() <= h.r * k) slidesY |= h.scroll.maxY > 0;
      if (a.gone) { if (!slides && a.box.left >= W - 2) bad(page, "BEYOND THE SIDE: " + a.s); if (a.box.top >= H - iB * d - 2 && (!slidesY || endOf) && !slides) bad(page, "NEVER SEEN, below: " + a.s); continue; }
      if (!slides && (a.box.left < a.seen.left - 2 || a.box.right > a.seen.right + 2 || a.box.right > W + 1)) bad(page, "cut sideways: " + a.s);
      if (!slides && (!slidesY || endOf && a.box.bottom > a.seen.bottom + 2) && (a.box.top < a.seen.top - 2 || a.box.bottom > a.seen.bottom + 2)) bad(page, "cut in height: " + a.s);
      if (!slidesY && a.box.bottom > H - iB * d + 1) bad(page, "under the system bar: " + a.s);
      if (a.s.endsWith("\u2026")) bad(page, "shortened: " + a.s);
      if (a.s.contains("\u2014") || a.s.contains("\u2013")) bad(page, "DASH: " + a.s);
      for (int j = 0; j < i; j++) { if (l.get(j).gone) continue; RectF x = new RectF(a.seen); if (x.intersect(l.get(j).seen) && x.width() > 1.5f * d && x.height() > 1.5f * d) bad(page, "collides: " + l.get(j).s + " | " + a.s); }
      Map<Integer, Integer> col = new HashMap<>(); for (int y = (int) Math.max(0, a.seen.top - 2); y < Math.min(H, a.seen.bottom + 2); y++) for (int x = (int) Math.max(0, a.seen.left - 2); x < Math.min(W, a.seen.right + 2); x += 2) col.merge(b.getPixel(x, y), 1, Integer::sum);
      int back = 0, n = -1; for (Map.Entry<Integer, Integer> e : col.entrySet()) if (e.getValue() > n) { n = e.getValue(); back = e.getKey(); } double q = ratio(a.color, back); if (n > 0 && q < 4 && Color.alpha(a.color) > 250) bad("contrast", String.format("%.1f ", q) + a.s + " (" + page + ")"); }
    for (Ui.Hit h : v.u.hits) if (h.scroll == null && !(h.drag) && h.param < 0 && h.screen != null && h.screen != (Object) null) { float w = (h.r - h.l) * k / d, q = (h.bottom - h.t) * k / d; boolean edge = false; for (Ui.Hit s : v.u.hits) if (s.scroll != null && (h.l <= s.l + 1 || h.r >= s.r - 1 || h.t <= s.t + 1 || h.bottom >= s.bottom - 1)) edge = true;
      if (!edge && (w < 32 || q < 32)) bad("targets", h.screen.getClass().getSimpleName() + " id " + h.id + " " + Math.round(w) + " x " + Math.round(q) + " (" + page + ")"); }
  }
  SoundScreen sound() { return (SoundScreen) v.pages[StudioView.SOUND]; } MixScreen mix() { return (MixScreen) v.pages[StudioView.MIX]; } PlayScreen play() { return (PlayScreen) v.pages[StudioView.PLAY]; } SongScreen song() { return (SongScreen) v.pages[0]; }
  void begin(int w, int h, String dens, int theme, float font, int big) throws Exception {
    size = w + "x" + h + (theme == 1 ? "L" : "") + (font > 1 ? "f" + font : "") + (big > 1 ? "big" : "");
    RuntimeEnvironment.setQualifiers("sw" + Math.min(w, h) + "dp-w" + w + "dp-h" + h + "dp-" + (w > h ? "land" : "port") + "-" + dens); RuntimeEnvironment.setFontScale(font);
    launch(); theme(theme); s.create(Styles.make(3, 5)); s.setFlag("wallpaper", false); s.prefs.edit().putInt("size", big).commit(); v.fit(); draw(); wait(5000);
    if (w > h && h < 500) insets(36, 0, 0, 24); else insets(0, h < 500 ? 0 : 36, 0, 24); System.out.println(size + " scale " + v.scale() / v.getResources().getDisplayMetrics().density + " units " + v.getWidth() / v.scale() + " x " + v.getHeight() / v.scale() + " low " + v.low() + " wide " + v.wide());
    v.select(1, 3); v.setPlaying(true); run(3.4); draw(); }
  void pages() throws Exception {
    song().view = 0; tab(StudioView.SONG); look("song"); tab(StudioView.TRACK); look("bass"); v.select(0, 3); look("drums"); tab(StudioView.NOTES); look("dnotes"); v.select(1, 3); look("notes"); tab(StudioView.SOUND);
    for (int i = 0; i < 7; i++) { sound().show(i); draw(); look("sound" + i); }
    v.select(0, 3); draw(); for (int i = 0; i < 4; i++) { try { sound().show(i); draw(); } catch (RuntimeException e) { break; } look("dsound" + i); } sound().show(0);
    tab(StudioView.PLAY); for (int i = 0; i < 5; i++) { v.select(2, 3); draw(); play().setMode(i); draw(); look("play" + i); } play().setMode(0); v.select(0, 3); draw(); look("dplay");
    tab(StudioView.MIX); for (int i = 0; i < 3; i++) { mix().mode = i; look("mix" + i); } mix().mode = 0;
    tab(StudioView.SONG); v.setSong(true); song().view = 1; run(18); draw(); look("timeline"); v.setSong(false); song().view = 0; run(1); Stage g = new Stage(); v.fill(g); for (int k = 0; k < 10; k++) { run(.03); wait(30); draw(); } look("stage"); v.closeSheet(); }
  void sheet(Screen q, String n) throws Exception { v.open(q); draw(); wait(400); end(false); look("s_" + n); }
  void shut() { v.closeSheets(); draw(); }
  static void set(Object o, String n, Object x) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); f.set(o, x); }
  static Object get(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  Samples.Take tone(String name, double hz) { float[] f = new float[48000]; for (int i = 0; i < f.length; i++) f[i] = (float) (.8 * Math.sin(2 * Math.PI * hz * i / 48000) * (1 - i / 60000.)); Samples.Take t = new Samples.Take(name, f, null); t.root = 69.3; t.loop = true; t.loopFrom = 20000; t.loopTo = 40000; return t; }
  @SuppressWarnings("unchecked") void device(String name) throws Exception { Class<?> c = Class.forName("app.monogrid.MidiLink$Peer"); java.lang.reflect.Constructor<?> k = c.getDeclaredConstructor(); k.setAccessible(true); Object p = k.newInstance(); set(p, "name", name); set(p, "device", org.robolectric.shadow.api.Shadow.newInstanceOf(android.media.midi.MidiDevice.class)); Map<Integer, Object> m = (Map<Integer, Object>) get(v.midi, "peers"); m.put(m.size() + 900, p); }
  void sheets() throws Exception {
    tab(StudioView.SONG); for (String q : new String[] {"Upright bass in the hallway of my house", "Rain"}) s.library.add(tone(q, 440));
    s.project.title = "A really long song name for a quiet evening"; sheet(new ConnectSheet(), "connect"); shut(); if (v.midi == null) v.midi = new MidiLink(v.getContext(), v, null); 
    try { device("Arturia KeyLab Essential 61 mk3"); device("Novation Launchkey"); assertTrue(v.midi.connected()); sheet(new ConnectSheet(), "connect2"); shut(); } catch (Throwable e) { System.out.println("device " + e); }
    v.select(1, 3); sheet(new ControlSheet(1, (Params.FILTER + 1)), "control"); if (v.midi.connected()) { v.midi.learn(new StudioView.Pick() { public void picked(int i) {} }); look("s_control_learn"); } shut(); sheet(new ControlSheet(-1, 0), "control_master"); shut();
    s.project.tracks[1].clips[3].need((Params.FILTER + 1)); v.midi.assign(74, (Params.FILTER + 1)); sheet(new ControlSheet(1, (Params.FILTER + 1)), "control_auto"); shut();
    ExportSheet x = new ExportSheet(); sheet(x, "export"); set(x, "scene", true); look("s_export_scene"); set(x, "started", true); s.exportMessage = "Saved in Music, folder Monogrid"; look("s_export_done"); s.exportProgress = .4f; look("s_export_run"); s.exportProgress = -1; shut();
    sheet(new RecordSheet(-1), "record"); shut(); RecordSheet r = new RecordSheet(2); v.open(r); draw(); Class<?> k = Class.forName("app.monogrid.RecordSheet$Take"); java.lang.reflect.Constructor<?> n = k.getDeclaredConstructors()[0]; n.setAccessible(true); Object q = n.newInstance(r, null); set(r, "take", q); look("s_record_mic"); set(r, "take", null); set(r, "working", true); look("s_record_working"); shut();
    sheet(new TrimSheet(500, tone("Upright bass in the hallway of my house", 440), -1), "trim"); shut(); sheet(new TrimSheet(500, tone("Rain", 440), 3), "trim_pad"); shut();
    v.select(0, 3); sheet(new PadSheet(2), "pad"); shut(); PadSheet p = new PadSheet(2); v.open(p); set(p, "kind", 8); java.lang.reflect.Method f = PadSheet.class.getDeclaredMethod("fill"); f.setAccessible(true); f.invoke(p); look("s_pad_own"); shut(); v.select(1, 3);
    for (int i = 0; i < 3; i++) { Project z = Styles.make(i, 5); z.title = i == 0 ? "Another long name that goes on and on forever" : "Song " + i; s.create(z); } wait(3000); sheet(new SongsSheet(), "songs"); shut(); v.select(1, 0);
    Screen[] all = {new MoreSheet(), new NewSongSheet(), new SettingsSheet(), new SettingsSheet.TuningSheet(), new AboutSheet(), new HelpTopics(), new HelpSheet("connect"), new HelpSheet("record"), new TempoSheet(), new TrackSheet(1), new SceneSheet(1), new ClipSheet(1, 0), new ChordSheet(0), new BarsSheet(0, 3), new SoundSheet(), new WaveSheet(0), new NotesLaneSheet(), new NotesBeatSheet(), new NotesToolsSheet(0), new NotesToolsSheet(1), new HumSheet(), new LessonsSheet(), new LessonSheet(0), new WelcomeSheet(), new DeleteSheet("A really long song name for a quiet evening", null)};
    for (Screen z : all) { try { sheet(z, z.getClass().getSimpleName()); } catch (Exception e) { System.out.println(z + " " + e); } shut(); } 
    s.create(Styles.make(3, 5)); wait(3000); draw(); for (int i = 0; i < 16; i++) if (s.project.tracks[1].clips[i] != null) { v.select(1, i); break; } if (v.clip() != null) { List<Project.Note> l = new ArrayList<>(); l.add(v.clip().notes[0]); sheet(new NoteSheet(l), "NoteSheet"); shut(); } v.select(0, 0); if (v.track().drums()) { sheet(new NotesPadSheet(1), "NotesPad"); shut(); }
    v.select(1, 0); tab(StudioView.TRACK); v.startTape(1, -1); look("taping"); tab(StudioView.SONG); look("taping_song"); set(v, "tape", null); s.engine.tape = null; }
  void tours() throws Exception {
    s.project.title = "Song"; for (int t = 0; t < 2; t++) { v.select(t, 3); int[] go = {0, 0, 5, 4, 1, 3, 2}; for (int i = 0; i < 7; i++) { if (t == 1 && (i == 0 || i == 1 || i == 3)) continue; song().view = i == 1 ? 1 : 0; tab(go[i]); v.startTour(); draw(); 
      for (int q = 0; q < 9; q++) { wait(300); one("tour" + t + i + q); Ui.Hit nx = find(Tour.class, Tour.NEXT, 0, 0); if (nx == null) { bad("tour" + t + i + q, "NO NEXT BUTTON"); break; } if (cy(nx) * v.scale() > v.getHeight() - 2) bad("tour" + t + i + q, "NEXT OUT OF WINDOW"); int at = (Integer) get(v.tour, "at"); java.lang.reflect.Method m = Tour.class.getDeclaredMethod("steps"); m.setAccessible(true); if (at + 1 >= ((List<?>) m.invoke(v.tour)).size()) break; v.tour.tap(Tour.NEXT, 0, 0, 0, 0); draw(); assertEquals(at + 1, get(v.tour, "at")); }
      v.endTour(); } } }
  void all(int w, int h, String dens, int theme, float font, int big) throws Exception { begin(w, h, dens, theme, font, big); pages(); tours(); sheets();
    StringBuilder b = new StringBuilder(); for (Map.Entry<String, Integer> e : found.entrySet()) b.append(e.getKey()).append(e.getValue() > 1 ? " (x" + e.getValue() + ")" : "").append('\n'); java.nio.file.Files.write(java.nio.file.Paths.get("out/deep_" + size + ".txt"), b.toString().getBytes("UTF-8")); System.out.println(size + ": " + found.size()); }
  @Test public void phone() throws Exception { all(360, 780, "xhdpi", 2, 1, 1); }
  @Test public void phoneL() throws Exception { all(360, 780, "xhdpi", 1, 1, 1); }
  @Test public void phone13() throws Exception { all(360, 780, "xhdpi", 1, 1.3f, 1); }
  @Test public void phone20() throws Exception { all(360, 780, "xhdpi", 1, 2f, 1); }
  @Test public void phoneBig() throws Exception { all(360, 780, "xhdpi", 2, 1, 3); }
  @Test public void small() throws Exception { all(320, 569, "xhdpi", 1, 1, 1); }
  @Test public void side() throws Exception { all(780, 360, "xhdpi", 2, 1, 1); }
  @Test public void side20() throws Exception { all(780, 360, "xhdpi", 1, 2, 3); }
  @Test public void half() throws Exception { all(360, 380, "xhdpi", 1, 1, 1); }
  @Test public void half20() throws Exception { all(360, 380, "xhdpi", 2, 2, 3); }
  @Test public void fold() throws Exception { all(673, 841, "hdpi", 1, 1, 1); }
  @Test public void fold20() throws Exception { all(673, 841, "hdpi", 2, 2, 3); }
  @Test public void tablet() throws Exception { all(800, 1280, "mdpi", 1, 1, 1); }
  @Test public void tabletSide() throws Exception { all(1280, 800, "mdpi", 1, 1.3f, 3); }
  @Test public void foldSide20() throws Exception { all(841, 673, "hdpi", 1, 2, 3); }
}
