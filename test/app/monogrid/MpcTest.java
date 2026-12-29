package app.monogrid;
import static org.junit.Assert.*;
import android.os.SystemClock; import android.view.MotionEvent;
import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

/** Ways of working known from sampling grooveboxes: levels, full level, mutes, erasing while it plays, chopping. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class MpcTest extends Phone {
  static final Class<?> P = PlayScreen.class;
  PlayScreen play; final TreeMap<Integer, float[]> down = new TreeMap<>(); long since;

  void begin(int theme) throws Exception { launch(); theme(theme); s.prefs.edit().putInt("play.arp", 0).apply(); tab(StudioView.PLAY); play = (PlayScreen) v.pages[StudioView.PLAY]; }
  /** Raw event with every finger that is down. */
  void send(int action, int id) {
    float d = v.scale(); int n = down.size(), at = 0, i = 0;
    MotionEvent.PointerProperties[] pp = new MotionEvent.PointerProperties[n]; MotionEvent.PointerCoords[] pc = new MotionEvent.PointerCoords[n];
    for (Map.Entry<Integer, float[]> e : down.entrySet()) { pp[i] = new MotionEvent.PointerProperties(); pp[i].id = e.getKey(); pc[i] = new MotionEvent.PointerCoords(); pc[i].x = e.getValue()[0] * d; pc[i].y = e.getValue()[1] * d; if (e.getKey() == id) at = i; i++; }
    MotionEvent e = MotionEvent.obtain(since, SystemClock.uptimeMillis(), action | at << 8, n, pp, pc, 0, 0, 1, 1, 0, 0, 0, 0); v.dispatchTouchEvent(e); e.recycle(); }
  void put(int id, float x, float y) { boolean first = down.isEmpty(); if (first) since = SystemClock.uptimeMillis(); down.put(id, new float[]{x, y}); send(first ? 0 : 5, id); }
  void put(int id, Ui.Hit h) { put(id, cx(h), cy(h)); }
  void move(int id, float x, float y) { down.put(id, new float[]{x, y}); send(2, id); }
  void lift(int id) { send(down.size() == 1 ? 1 : 6, id); down.remove(id); }
  void cancel() { send(3, down.firstKey()); down.clear(); }
  /** Lets the screen's time and the sound run together. */
  void live(int ms) { float[] b = new float[96]; long from = SystemClock.uptimeMillis(), last = from, now; for (int i = 0; (now = SystemClock.uptimeMillis()) < from + ms; i++) { for (; last < now; last++) s.engine.render(b, 48); wait(1); if (i % 40 == 0) draw(); } }
  int held() { return play.hands.count(); }
  /** Places in ticks and keys of what was played, from the recorder's memory. */
  List<double[]> log() throws Exception { java.lang.reflect.Field f = Recorder.class.getDeclaredField("log"); f.setAccessible(true); List<double[]> l = new ArrayList<>();
    for (Object o : (List<?>) f.get(v.recorder)) { double[] r = new double[5]; String[] n = {"down", "key", "track", "up", "at"}; for (int i = 0; i < 5; i++) { java.lang.reflect.Field g = o.getClass().getDeclaredField(n[i]); g.setAccessible(true); r[i] = ((Number) g.get(o)).doubleValue(); } l.add(r); } return l; }
  void forget() throws Exception { java.lang.reflect.Field f = Recorder.class.getDeclaredField("log"); f.setAccessible(true); ((List<?>) f.get(v.recorder)).clear(); }
  void mode(int m) { if (find(P, PlayScreen.MODE, m, 0) != null) tap(P, PlayScreen.MODE, m, 0); else { play.setMode(m); draw(); } assertEquals(m, play.mode); }
  static int count(Project.Clip c, int key) { int k = 0; for (Project.Note n : c.notes) if (n.key == key) k++; return k; }
  void pads(int m) throws Exception { begin(2); v.select(0, 3); tab(StudioView.TRACK); assertTrue(v.track().drums()); tap(P, PlayScreen.MODE, m, 0); assertEquals(m, play.mode); }

  @Test public void levels() throws Exception {
    pads(PlayScreen.LEVELS); play.hands.release(); ((NotesScreen) v.pages[StudioView.NOTES]).row = 2; forget(); shot("mpc_levels");
    for (int i = 0; i < 8; i++) { put(0, need(P, PlayScreen.LEVEL, i, 0)); live(40); lift(0); live(40); } assertEquals(8, log().size()); for (double[] x : log()) assertEquals(2, (int) x[1]);
    tap(P, PlayScreen.SPREAD, 1, 0); shot("mpc_pitch"); Project.Clip c = v.clip(); c.steps = 32; c.set(new ArrayList<Project.Note>()); s.touched();
    s.engine.launchScene(3); v.setRecording(true); live(500); put(0, need(P, PlayScreen.LEVEL, 7, 0)); live(80); lift(0); live(100); v.setRecording(false); v.setPlaying(false);
    c = v.clip(); assertEquals(1, c.notes.length); assertEquals("an octave up is written down", 12, c.notes[0].bend); assertEquals(2, c.notes[0].key);
    tap(P, PlayScreen.SOUND, 0, 0); shot("mpc_which"); tap(ChoiceSheet.class, 1, 5, 0); assertEquals(5, ((NotesScreen) v.pages[StudioView.NOTES]).row);
    v.select(1, 3); draw(); assertFalse(PlayScreen.drumMode(play.mode));
  }
  @Test public void fullLevel() throws Exception {
    begin(2); mode(3); float w = 0; draw(); tap(P, PlayScreen.FULL, 0, 0); assertTrue(play.full);
    Ui.Hit h = need(P, PlayScreen.PAD, 1, 0); put(0, cx(h), h.t + 3); assertEquals(1f, play.hands.by(0).vel, 0); lift(0); shot("mpc_full");
  }
  @Test public void mutes() throws Exception {
    pads(PlayScreen.MUTES); Project.Clip c = v.clip(); List<Project.Note> l = new ArrayList<>(); for (int i = 0; i < 4; i++) { l.add(new Project.Note(i * 96, 24, 0, 100)); l.add(new Project.Note(i * 96 + 48, 24, 3, 100)); } c.steps = 16; c.set(l); s.touched();
    tap(P, PlayScreen.SILENCE, 0, 0); assertEquals(1, v.track().off); shot("mpc_mutes"); assertEquals(1, Project.load(s.project.save()).tracks[0].off); assertEquals(1, s.copy().tracks[0].off);
    for (int t = 1; t < s.project.tracks.length; t++) s.project.tracks[t].mute = true; float[] peak = s.engine.padPeaks(0); v.setPlaying(true); run(.3); Arrays.fill(peak, 0); run(2); assertEquals("muted", 0, peak[0], 1e-4); assertTrue(peak[3] > .01);
    tap(P, PlayScreen.SILENCE, 0, 0); assertEquals(0, v.track().off); run(2); assertTrue(peak[0] > .01); s.undo(); assertEquals(1, v.track().off); s.undo(); assertEquals(0, v.track().off);
  }
  @Test public void erase() throws Exception {
    pads(PlayScreen.ERASE); Project.Clip c = v.clip(); List<Project.Note> l = new ArrayList<>(); for (int i = 0; i < 32; i++) { l.add(new Project.Note(i * 24, 24, 3, 90)); l.add(new Project.Note(i * 24, 24, 1, 90)); } c.steps = 32; c.set(l); s.touched(); s.project.bpm = 120;
    s.engine.launchScene(3); v.setPlaying(true); live(700); put(0, need(P, PlayScreen.WIPE, 3, 0)); live(500); shot("mpc_erase"); lift(0); live(200); assertEquals(3, v.scene); c = v.clip(); int left = count(c, 3); assertEquals("half a second is four steps", 28, left, 1.1); assertEquals("others stay", 32, count(c, 1)); live(600); assertEquals("nothing after letting go", left, count(v.clip(), 3));
    s.undo(); assertEquals("one undo", 32, count(v.clip(), 3)); put(0, need(P, PlayScreen.WIPE, 3, 0)); live(4600); lift(0); assertEquals("a whole round, over the end", 0, count(v.clip(), 3)); assertEquals(32, count(v.clip(), 1));
    v.setPlaying(false); tap(P, PlayScreen.WIPE, 1, 0); assertEquals("stopped: the whole row", 0, count(v.clip(), 1)); s.undo(); assertEquals(32, count(v.clip(), 1));
  }
  /** Four clear hits in two seconds. */
  static Samples.Take loop() { float[] x = new float[96000]; Random r = new Random(1); for (int k = 0; k < 4; k++) for (int i = 0; i < 9000; i++) x[k * 24000 + i + 200] += (float) ((r.nextFloat() - .5) * Math.exp(-i / 1500.0) * 1.2 + .4 * Math.sin(i * .02 * (k + 1)) * Math.exp(-i / 3000.0)); return new Samples.Take("Old break", x, x.clone()); }
  void ready() throws Exception { for (int i = 0; i < 200; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(5); } draw(); }
  @Test public void chop() throws Exception {
    begin(2); s.project.bpm = 120; int tracks = s.project.tracks.length, own = s.library.list().size(); Samples.Take t = loop(); ChopSheet c = new ChopSheet(t); v.open(c); ready(); shot("chop"); assertEquals(4, c.cuts.length); for (int i = 1; i < 4; i++) assertEquals(i * 24000 + 200, c.cuts[i], 700);
    Ui.Hit w = need(ChopSheet.class, ChopSheet.WAVE, 0, 0); tapAt(w.l + (w.r - w.l) * .6f, w.t + 40); assertNotNull(s.engine.audition); drag(w.l + 8 + 8 + (w.r - w.l - 32) * .25f, w.bottom - 20, 20, 0); assertTrue(c.cuts[1] > 27000);
    tap(ChopSheet.class, ChopSheet.HOW, 1, 0); assertEquals(8, c.cuts.length); shot("chop_equal"); tap(ChopSheet.class, ChopSheet.HOW, 0, 0); assertEquals(4, c.cuts.length);
    tap(ChopSheet.class, ChopSheet.NEW, 0, 0); ready(); assertNull(v.topSheet()); assertEquals(tracks + 1, s.project.tracks.length); assertEquals(own + 4, s.library.list().size()); assertEquals(StudioView.TRACK, v.tab); Project.Clip k = v.clip(); assertEquals(16, k.steps); assertEquals(4, k.notes.length); for (int i = 0; i < 4; i++) { assertEquals(i, k.notes[i].key); assertEquals(i * 96, k.notes[i].at); } shot("chop_done");
    int a = Drums.on(v.track(), 0), b = Drums.on(v.track(), 1); assertTrue(Samples.is(a)); assertTrue("slices silence each other", Drums.cuts(a, b)); assertFalse(Drums.cuts(a, 0)); assertNotNull(Drums.get(a)); assertTrue(Library.json(s.library.read(a)).getInt("set") != 0);
    s.undo(); assertEquals(tracks, s.project.tracks.length); for (int bpm : new int[]{60, 90, 120, 174}) { Project.Clip q = ChopSheet.line(new int[]{0, 100, 48000}, 0, 96000, bpm); assertTrue(q.steps % 16 == 0); assertEquals(3, q.notes.length); assertEquals(1, q.notes[1].at / 24); }
  }
}
