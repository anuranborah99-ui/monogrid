package app.monogrid;
import static org.junit.Assert.*;
import android.os.SystemClock; import android.view.MotionEvent;
import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class PlayTest extends Phone {
  static final Class<?> P = PlayScreen.class, H = HumSheet.class;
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
  void pick(int i) { ((ChoiceSheet) v.topSheet()).tap(1, i, 0, 0, 0); draw(); }

  @Test public void keys() throws Exception {
    begin(2); mode(0); assertFalse(v.track().drums()); Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); float w = (k.r - k.l) / 7;
    put(0, k.l + w * 0.5f, k.bottom - 20); assertEquals(1, held()); put(1, k.l + w * 2.5f, k.bottom - 20); put(2, k.l + w * 4.5f, k.bottom - 20); assertEquals(3, held());
    move(1, k.l + w * 3.5f, k.bottom - 20); assertEquals("slid on", 3, held()); shot("play_keys_held"); lift(1); assertEquals(2, held()); lift(0); lift(2); assertEquals(0, held());
    // Two fingers on one key: it sounds until the last one leaves.
    put(0, k.l + 10, k.bottom - 20); put(1, k.l + 14, k.bottom - 30); assertEquals(1, held()); lift(0); assertEquals(1, held()); lift(1); assertEquals(0, held());
    // Sliding bends the macro and brings it back.
    float was = v.track().p[Params.MACRO]; put(0, k.l + 10, k.bottom - 20); move(0, k.l + 10, k.bottom - 90); assertNotEquals(was, v.track().push, 0.05); assertEquals(1, held()); lift(0); assertTrue(Float.isNaN(v.track().push)); assertEquals(was, v.track().p[Params.MACRO], 0);
    // Nothing sticks.
    put(0, k.l + 10, k.bottom - 20); cancel(); assertEquals(0, held());
    put(0, k.l + 10, k.bottom - 20); play.setMode(PlayScreen.FLOW); assertEquals(0, held()); move(0, k.l + 90, k.bottom - 20); lift(0); assertEquals(0, held()); play.setMode(0); draw();
    put(0, k.l + 10, k.bottom - 20); v.go(StudioView.MIX); assertEquals(0, held()); lift(0); tab(StudioView.PLAY); assertEquals(0, held());
    put(0, k.l + 10, k.bottom - 20); int t = v.track; v.select(t == 1 ? 2 : 1, -1); draw(); assertEquals(0, held()); lift(0);
    play.hands.setHold(true); draw(); put(0, k.l + 10, k.bottom - 20); lift(0); assertEquals("latched", 1, held()); put(0, k.l + w * 2.5f, k.bottom - 20); lift(0); assertEquals(1, held()); play.hands.setHold(false); assertEquals(0, held());
    for (int l = 0; l < 4; l++) { play.layout = l; shot("play_layout" + l); }
    // Black keys lie on top.
    k = need(P, PlayScreen.KEY, 0, 0); put(0, k.l + (k.r - k.l) / 8, k.t + 20); forget(); lift(0); assertEquals(0, held());
    v.setPlaying(true); play.layout = 0; live(1500); shot("play_keys_playing"); v.setPlaying(false);
  }

  @Test public void arpeggio() throws Exception {
    begin(2); mode(0); play.hands.setArp(1); play.hands.rate = 1; s.project.master[Params.M_SWING] = 0; int bpm = s.project.bpm = 120;
    Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); float w = (k.r - k.l) / 7; forget();
    put(0, k.l + w * 0.5f, k.bottom - 20); put(1, k.l + w * 2.5f, k.bottom - 20); live(2100); List<double[]> l = log(); assertTrue("" + l.size(), l.size() >= 16 && l.size() <= 18);
    for (int i = 0; i < l.size(); i++) assertEquals("stopped, note " + i, i * 125, l.get(i)[0] - l.get(0)[0], 18);
    assertNotEquals(l.get(1)[1], l.get(2)[1], 0.1); lift(0); lift(1); assertEquals(0, held()); live(100); forget();
    v.setPlaying(true); live(700); put(0, k.l + w * 0.5f, k.bottom - 20); put(1, k.l + w * 2.5f, k.bottom - 20); live(3000); lift(0); lift(1); assertEquals(0, held()); l = log(); assertTrue("" + l.size(), l.size() >= 22);
    for (double[] n : l) { double off = n[4] % 24; assertTrue("on the grid: " + n[4], off < 3 || off > 23); }
    play.hands.rate = 3; play.hands.setHold(true); put(0, k.l + w * 0.5f, k.bottom - 20); lift(0); live(500); assertTrue(play.hands.busy()); v.setPlaying(false); draw(); live(60); assertFalse("stop ends latched notes", play.hands.busy()); assertEquals(0, held());
    shot("play_arp"); v.setPlaying(true); live(400); put(0, k.l + w * 0.5f, k.bottom - 20); v.setPlaying(false); live(300); assertTrue(play.hands.busy()); lift(0); play.hands.setHold(false); live(20); assertEquals(0, held());
  }

  @Test public void chords() throws Exception {
    begin(2); mode(1); assertEquals(Project.CHORDS, v.track().role); Ui.Hit c = need(P, PlayScreen.CHORD, 0, 0); put(0, c); assertTrue(held() >= 3); move(0, cx(c), cy(c) - 35);
    assertEquals(3, play.hands.touches.get(0).rich); shot("play_chords_held"); lift(0); assertEquals(0, held()); play.bass = true; put(0, c); boolean low = false; for (int k = 28; k < 48; k++) for (int t = 0; t < s.project.tracks.length; t++) low |= s.project.tracks[t].role == Project.BASS && play.hands.sounding(t, k); assertTrue(low); lift(0); assertEquals(0, held()); play.bass = false;
    play.hands.strum = 3; put(0, c); assertEquals(1, held()); live(400); assertTrue(held() >= 3); lift(0); assertEquals(0, held()); put(0, c); lift(0); live(300); assertEquals("strum was cut short", 0, held()); play.hands.strum = 0;
    for (int m = 0; m < 5; m++) { play.voicing = m; for (int r = 0; r < 6; r++) { play.rich = r; for (int i = 0; i < 8; i++) { Ui.Hit h = need(P, PlayScreen.CHORD, i, 0); put(0, h); assertTrue(held() >= 3); lift(0); } } } play.voicing = 0; play.rich = 2; assertEquals(0, held());
    // Writing chords into the scene.
    Project.Chord[] was = s.project.scenes[v.scene].chords; String before = s.project.save(); tap(P, PlayScreen.WRITE, 0, 0); int[] order = {0, 5, 3, 4}; for (int i : order) { put(0, need(P, PlayScreen.CHORD, i, 0)); wait(60); lift(0); wait(60); }
    assertEquals(4, play.writing.size()); shot("play_chords_write"); tap(P, PlayScreen.USE, 0, 0); Project.Chord[] now = s.project.scenes[v.scene].chords; assertEquals(4, now.length); assertTrue(Theory.total(now) % 16 == 0); assertEquals(s.project.key, now[0].root); assertNull(play.writing);
    s.undo(); assertEquals(before, s.project.save());
    for (int n = 2; n <= 8; n++) for (int total : new int[]{0, 32, 64, 128}) { int sum = 0; for (int x : PlayScreen.lengths(n, total)) { assertTrue(x >= 4); sum += x; } assertTrue(n + ": " + sum, sum == 32 || sum == 64 || sum == 128); }
    v.setPlaying(true); live(2500); shot("play_chords_playing"); v.setPlaying(false);
  }

  @Test public void flow() throws Exception {
    begin(2); mode(2); Ui.Hit h = need(P, PlayScreen.PHRASE, 0, 0); s.project.bpm = 120;
    for (int rh = 0; rh < 5; rh++) { play.hands.rhythm = rh; forget(); put(0, cx(h), cy(h)); live(2000); lift(0); assertEquals(0, held()); int n = log().size(); int[] want = {4, 8, 16, 9, 32}; assertEquals("rhythm " + rh, want[rh], n, 2);
      for (double[] k : log()) assertTrue("in key", fitsAny((int) k[1])); }
    v.setPlaying(true); live(500); play.hands.rhythm = 2; forget(); put(0, h.l + 40, cy(h)); for (int i = 0; i < 40; i++) { move(0, h.l + 40 + i * 6, cy(h) - i * 2); live(100); }
    for (double[] k : log()) assertTrue("sits: " + k[1], fitsAny((int) k[1])); put(1, h.r - 60, cy(h) + 60); live(400); shot("play_flow_held"); lift(0); lift(1); assertEquals(0, held());
    play.hands.setHold(true); put(0, cx(h), cy(h)); lift(0); live(300); assertTrue(play.hands.busy()); v.go(StudioView.SONG); assertFalse(play.hands.busy()); assertEquals(0, held()); v.setPlaying(false);
  }
  boolean fitsAny(int key) { if (Theory.fits(key, s.project.key, Theory.parent(s.project.scale))) return true; for (Project.Chord c : s.project.scenes[v.scene].chords) if (Theory.in(c, key)) return true; return false; }

  @Test public void pads() throws Exception {
    begin(2); mode(3); assertTrue(v.track().drums()); s.project.bpm = 120; forget(); for (int i = 0; i < 8; i++) { put(i, need(P, PlayScreen.PAD, i, 0)); } live(60); shot("play_pads_hit"); for (int i = 0; i < 8; i++) lift(i); assertEquals(8, log().size()); assertNull(find(P, PlayScreen.REPEAT, 1, 0)); tap(P, PlayScreen.RATES, 0, 0); forget();
    put(0, need(P, PlayScreen.PAD, 3, 0)); wait(100); put(1, need(P, PlayScreen.REPEAT, 1, 0)); live(1000); lift(1); int n = log().size(); assertEquals(9, n, 1.1); live(300); assertEquals("stops with the second finger", n, log().size()); lift(0); assertEquals(0, held());
    tap(P, PlayScreen.LATCH, 0, 0); put(0, need(P, PlayScreen.REPEAT, 5, 0)); lift(0); assertEquals(Hands.RUSH, play.hands.repeat); forget(); put(0, need(P, PlayScreen.PAD, 1, 0)); live(2000); lift(0); assertEquals("rush gets faster", 8 + 8 + 16, log().size(), 3); live(100); assertEquals(0, held()); shot("play_pads_latch");
    // Keep what was played.
    int filled = 0; for (Project.Clip c : v.track().clips) if (c != null) filled++; String before = s.project.save(); int sc = v.scene; tap(P, PlayScreen.KEEP, 0, 0); int now = 0; for (Project.Clip c : v.track().clips) if (c != null) now++;
    assertEquals(filled + 1, now); assertTrue(v.track().clips[v.scene].notes.length > 10); shot("play_kept"); assertNull(find(P, PlayScreen.KEEP, 0, 0)); s.undo(); assertEquals(before, s.project.save());
  }

  @Test public void effects() throws Exception {
    begin(2); mode(4); Ui.Hit f = need(P, PlayScreen.FX, 8, 0); put(0, f); assertEquals(1 << 8, s.engine.punch.live); move(0, cx(f) + 60, cy(f) - 30); assertTrue(s.engine.punch.x > 0.7f && s.engine.punch.y > 0.6f); put(1, need(P, PlayScreen.FX, 14, 0)); assertEquals(1 << 8 | 1 << 14, s.engine.punch.live); shot("play_effects_held"); lift(0); lift(1); assertEquals(0, s.engine.punch.live);
    tap(P, PlayScreen.FX_LATCH, 0, 0); put(0, need(P, PlayScreen.FX, 12, 0)); lift(0); assertEquals(1 << 12, s.engine.punch.live); mode(0); assertEquals("latched effects stay between modes", 1 << 12, s.engine.punch.live); mode(4); put(0, need(P, PlayScreen.FX, 12, 0)); lift(0); assertEquals(0, s.engine.punch.live);
    put(0, need(P, PlayScreen.FX, 3, 0)); lift(0); v.go(StudioView.SONG); assertEquals(0, s.engine.punch.live); tab(StudioView.PLAY); Ui.Hit x = need(P, PlayScreen.XY, 0, 0); put(0, x); assertEquals(1 << 3, s.engine.punch.live); lift(0); assertEquals(0, s.engine.punch.live); put(0, x); cancel(); assertEquals(0, s.engine.punch.live);
  }

  @Test public void recording() throws Exception {
    begin(2); mode(0); v.scene = 0; for (int i = 0; i < Project.SCENES; i++) if (v.track().clips[i] == null) { v.scene = i; break; }
    v.setRecording(true); live(200); Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); put(0, k.l + 10, k.bottom - 20); live(300); lift(0); live(2500); assertNotNull(v.track().clips[v.scene]); put(0, k.l + 10, k.bottom - 20); live(300); lift(0); assertTrue(1 <= v.track().clips[v.scene].notes.length); v.setPlaying(false);
  }

  /** A hum with a few overtones, note after note. */
  static float[] hum(int[] keys, double beat, double before) { int n = (int) ((keys.length * beat + before + 0.3) * 48000); float[] x = new float[n]; Random r = new Random(4); double ph = 0; for (int i = 0; i < n; i++) { double t = i / 48000.0 - before; int k = (int) Math.floor(t / beat); double in = t - k * beat; x[i] = (float) (r.nextGaussian() * 0.0006); if (t < 0 || k >= keys.length) continue; double e = Math.min(1, in / 0.03) * Math.min(1, Math.max(0, (beat * 0.88 - in) / 0.04)); ph += 440 * Math.pow(2, (keys[k] - 69) / 12.0) / 48000; x[i] += e * 0.22 * (Math.sin(ph * 6.2832) + 0.5 * Math.sin(ph * 12.566) + 0.25 * Math.sin(ph * 18.85)); } return x; }
  static float[] beatbox(double step, int bars) { String g = "k.h.s.h.k.k.s.h."; int n = (int) ((bars * 16 * step + 0.4) * 48000); float[] x = new float[n]; Random r = new Random(3); for (int b = 0; b < bars * 16; b++) { char c = g.charAt(b % 16); int at = (int) (b * step * 48000); double lp = 0, last = 0; for (int i = 0; i < 7000 && at + i < n && c != '.'; i++) { double t = i / 48000.0, w = r.nextGaussian(); if (c == 'k') x[at + i] += 0.7 * Math.exp(-t * 28) * Math.sin(6.2832 * (55 * t + 4 * (1 - Math.exp(-t * 40)))); else if (c == 's') { lp += (w - lp) * 0.35; x[at + i] += 0.35 * Math.exp(-t * 26) * lp + 0.12 * Math.exp(-t * 30) * Math.sin(6.2832 * 210 * t); } else { x[at + i] += 0.13 * Math.exp(-t * 60) * (w - last); last = w; } } } return x; }
  static class Fake extends Mic { final float[] x; volatile int at; final boolean opens; Fake(float[] x, boolean opens) { this.x = x; this.opens = opens; }
    public boolean open() { return opens; } public void close() {}
    public int read(float[] b, int n) { if (at >= x.length) { try { Thread.sleep(5); } catch (InterruptedException e) { } Arrays.fill(b, 0, n, 0); return n; } int k = Math.min(n, x.length - at); System.arraycopy(x, at, b, 0, k); at += k; return k; } }
  void until(HumSheet h, int state) throws Exception { for (int i = 0; i < 600 && h.state != state; i++) { Thread.sleep(20); wait(20); draw(); } assertEquals(state, h.state); }
  HumSheet record(float[] x, boolean drums, int bpm) throws Exception {
    if (!(v.topSheet() instanceof HumSheet)) { v.open(new HumSheet()); wait(320); draw(); } HumSheet h = (HumSheet) v.topSheet(); if (h.state != 0) tap(H, HumSheet.AGAIN, 0, 0); h.beat = drums; h.follow = bpm > 0; if (bpm > 0) h.bpm = bpm;
    Fake f = new Fake(x, true); Mic.instead = f; tap(H, HumSheet.START, 0, 0); assertEquals(HumSheet.RECORD, h.state); for (int i = 0; i < 400 && f.at < x.length; i++) Thread.sleep(10); assertFalse(v.playing()); wait(50); draw(); if (!drums) shot(v.wide() ? "hum_record_wide" : bpm > 0 ? "hum_record_count" : "hum_record"); tap(H, HumSheet.STOP, 0, 0); return h; }

  @Test public void humming() throws Exception {
    begin(2); shadowOf(); { v.open(new HumSheet()); wait(320); draw(); } shot("hum_setup"); tap(H, HumSheet.FOLLOW, 0, 0); shot("hum_setup_tempo"); tap(H, HumSheet.FOLLOW, 0, 0);
    int[] tune = {60, 60, 67, 67, 69, 69, 67, 67, 65, 65, 64, 64, 62, 62, 60, 60}; HumSheet h = record(hum(tune, 0.5, 0.2), false, 0); until(h, HumSheet.TUNE); assertTrue("" + h.tune.notes.length, h.tune.notes.length >= 13); assertEquals(0, h.tune.key); shot("hum_tune");
    int bpm = h.tune.bpm; tap(H, HumSheet.HALF, 0, 0); assertEquals(Math.round(bpm / 2f), h.tune.bpm); tap(H, HumSheet.DOUBLE, 0, 0); assertEquals(bpm, h.tune.bpm, 1); tap(H, HumSheet.UP, 1, 0); tap(H, HumSheet.UP, -1, 0);
    tap(H, HumSheet.HEAR, 0, 0); live(600); assertTrue(s.engine.outL > 0.01f); shot("hum_hear"); tap(H, HumSheet.HEAR, 0, 0); tap(H, HumSheet.KEY, 0, 0); shot("hum_keys"); pick(1); assertSame(h, v.topSheet());
    String before = s.project.save(); int sc = v.scene; tap(H, HumSheet.HERE, 0, 0); assertNull(v.topSheet()); assertEquals(Project.MELODY, v.track().role); assertTrue(v.track().clips[sc].notes.length >= 13); assertNotEquals(before, s.project.save()); shot("hum_here"); s.undo(); assertEquals(before, s.project.save());
    // With counts: only what follows them is used.
    h = record(hum(tune, 0.6, 4 * 0.6), false, 100); until(h, HumSheet.TUNE); assertEquals(100, h.tune.bpm); assertTrue(h.tune.notes.length >= 13); tap(H, HumSheet.STYLE, 0, 0); pick(6); String file = s.file; tap(H, HumSheet.BUILD, 0, 0); for (int i = 0; i < 300 && file.equals(s.file); i++) { Thread.sleep(20); wait(20); }
    assertNotEquals(file, s.file); assertNull(v.topSheet()); assertTrue(v.playing()); assertTrue(s.project.songBars() > 8); assertEquals(6, s.project.style); live(500); v.setPlaying(false);
  }
  void shadowOf() { Shadows.shadowOf(ctl.get()).grantPermissions(android.Manifest.permission.RECORD_AUDIO); }

  @Test public void beatboxing() throws Exception {
    begin(2); shadowOf(); HumSheet h = record(beatbox(0.125, 2), true, 0); until(h, HumSheet.BEAT); assertTrue(h.hits.notes.length >= 12); shot("hum_beat"); String before = s.project.save(); tap(H, HumSheet.HERE, 0, 0); assertTrue(v.track().drums()); assertTrue(v.track().clips[v.scene].notes.length >= 12); s.undo(); assertEquals(before, s.project.save());
    h = record(beatbox(0.125, 2), true, 120); until(h, HumSheet.BEAT); String file = s.file; tap(H, HumSheet.BUILD, 0, 0); for (int i = 0; i < 300 && file.equals(s.file); i++) { Thread.sleep(20); wait(20); } assertNotEquals(file, s.file); assertEquals(120, s.project.bpm); v.setPlaying(false);
  }

  @Test public void humFails() throws Exception {
    begin(2); { v.open(new HumSheet()); wait(320); draw(); } HumSheet h = (HumSheet) v.topSheet(); Mic.instead = new Fake(new float[0], false); tap(H, HumSheet.START, 0, 0); assertEquals("waits for permission", HumSheet.SETUP, h.state);
    ctl.get().onRequestPermissionsResult(1, new String[]{"x"}, new int[]{-1}); shot("hum_refused"); shadowOf(); tap(H, HumSheet.START, 0, 0); until(h, HumSheet.SORRY); shot("hum_busy");
    float[] hiss = new float[48000 * 3]; Random r = new Random(1); for (int i = 0; i < hiss.length; i++) hiss[i] = (float) r.nextGaussian() * 0.001f; h = record(hiss, false, 0); until(h, HumSheet.SORRY); shot("hum_nothing");
    // Closing while recording ends it.
    Mic.instead = new Fake(hiss, true); tap(H, HumSheet.AGAIN, 0, 0); tap(H, HumSheet.START, 0, 0); v.closeSheet(); Thread.sleep(100); wait(100); for (Thread t : Thread.getAllStackTraces().keySet()) assertFalse(t.getName().equals("hum") && t.isAlive());
  }

  void all(String n) throws Exception { play.hands.arp = 1; for (int m = 0; m < 5; m++) { mode(m); shot("play_" + m + "_" + n); } }
  @Test public void look() throws Exception { begin(2); all("dark"); theme(1); all("light"); v.setPlaying(true); live(900); mode(3); shot("play_pads_playing"); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void wide() throws Exception { begin(2); all("wide"); mode(0); play.layout = 3; shot("play_piano_wide"); shadowOf(); { v.open(new HumSheet()); wait(320); draw(); } shot("hum_wide"); HumSheet h = record(hum(new int[]{60, 62, 64, 65, 67, 65, 64, 62}, 0.5, 0.2), false, 0); shot("hum_work_wide"); until(h, HumSheet.TUNE); shot("hum_tune_wide"); tap(H, HumSheet.STYLE, 0, 0); pick(3); need(H, HumSheet.BUILD, 0, 0); h = record(beatbox(0.125, 2), true, 0); until(h, HumSheet.BEAT); shot("hum_beat_wide"); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void small() throws Exception { begin(1); all("small"); shadowOf(); HumSheet h = record(hum(new int[]{60, 62, 64, 65, 67, 65, 64, 62}, 0.5, 0.2), false, 0); until(h, HumSheet.TUNE); shot("hum_tune_small"); }
  @Test @Config(qualifiers = "w900dp-h1200dp-port-xhdpi") public void tablet() throws Exception { begin(1); all("tablet"); }

  void visuals(String n) throws Exception { v.fill(new Stage()); draw(); Stage g = (Stage) v.full; v.setPlaying(true); live(3300); for (int i = 0; i < 5; i++) { g.pick(i); live(350); shot("stage_" + i + "_" + n); } }
  @Test public void stage() throws Exception {
    begin(2); visuals("dark"); Stage g = (Stage) v.full; live(5500); assertNull("controls hide", find(Stage.class, Stage.CLOSE, 0, 0)); g.pick(0); shot("stage_quiet"); tapAt(180, 60); need(Stage.class, Stage.CLOSE, 0, 0); drag(300, 200, -150, 0); assertEquals(1, g.style); drag(100, 200, 150, 0); assertEquals(0, g.style); tap(Stage.class, Stage.ROW, 0, 0); shot("stage_focus"); tap(Stage.class, Stage.PLAY, 0, 0); assertFalse(v.playing()); shot("stage_stopped"); tap(Stage.class, Stage.CLOSE, 0, 0); assertNull(v.full);
  }
  @Test public void stageLight() throws Exception { begin(1); visuals("light"); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void stageWide() throws Exception { begin(2); visuals("wide"); }
}
