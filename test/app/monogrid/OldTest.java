package app.monogrid;
import static org.junit.Assert.*;
import android.os.SystemClock; import android.view.*;
import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class OldTest extends Phone {
  PlayScreen play; static final Class<?> P = PlayScreen.class;
  void begin() throws Exception { launch(); tab(StudioView.PLAY); play = (PlayScreen) v.pages[StudioView.PLAY]; draw(); }
  void synth(int role) { for (int t = 0; t < s.project.tracks.length; t++) if (s.project.tracks[t].role == role) { v.select(t, -1); draw(); draw(); return; } fail(); }
  void mode(int m) { play.setMode(m); draw(); draw(); }
  float macro() { return v.track().p[Params.MACRO]; }
  void live(int ms) { float[] b = new float[96]; long from = SystemClock.uptimeMillis(), last = from, now; for (int i = 0; (now = SystemClock.uptimeMillis()) < from + ms; i++) { for (; last < now; last++) s.engine.render(b, 48); wait(1); if (i % 40 == 0) draw(); } }

  /** Undo after a change made while a latched phrase bends the first macro. */
  @Test public void bentUndo() throws Exception { begin(); synth(Project.MELODY); mode(PlayScreen.FLOW); play.hands.setHold(true); float was = macro();
    Ui.Hit h = need(P, PlayScreen.PHRASE, 0, 0); ev(0, cx(h), h.t + 60); wait(30); ev(1, cx(h), h.t + 60); draw(); System.out.println("macro " + was + " bent " + macro());
    v.s.snapshot(); v.project().bpm++; s.touched(); s.undo(); draw(); draw(); assertEquals(0, play.hands.count()); assertEquals("macro after undo", was, macro(), 1e-3); }
  @Test public void bentSave() throws Exception { begin(); synth(Project.MELODY); mode(PlayScreen.FLOW); play.hands.setHold(true); float was = macro();
    Ui.Hit h = need(P, PlayScreen.PHRASE, 0, 0); ev(0, cx(h), h.t + 60); wait(30); ev(1, cx(h), h.t + 60); draw(); int t = v.track; ctl.pause().stop(); s.work.submit(new Runnable() { public void run() {} }).get();
    assertEquals("macro in the file", was, s.read(s.file).tracks[t].p[Params.MACRO], 1e-3); }
  /** Another sound, or a macro turned by hand, while a latched phrase plays. */
  @Test public void bentPatch() throws Exception { begin(); synth(Project.MELODY); mode(PlayScreen.FLOW); play.hands.setHold(true); float was = macro();
    Ui.Hit h = need(P, PlayScreen.PHRASE, 0, 0); ev(0, cx(h), h.t + 60); wait(30); ev(1, cx(h), h.t + 60); draw(); s.snapshot(); v.setParam(v.track, Params.MACRO, 0.111f); play.hands.setHold(false); draw(); assertEquals("turned macro", 0.111f, macro(), 1e-3); }
  @Test public void bentPatchLoad() throws Exception { begin(); synth(Project.MELODY); mode(PlayScreen.FLOW); play.hands.setHold(true);
    Ui.Hit h = need(P, PlayScreen.PHRASE, 0, 0); ev(0, cx(h), h.t + 60); wait(30); ev(1, cx(h), h.t + 60); draw(); int n = Patches.find("Wobble"); Project.Track z = new Project.Track(v.track().role); Patches.load(z, n); Patches.load(v.track(), n); play.hands.setHold(false); draw(); assertEquals("macro of the new sound", z.p[Params.MACRO], macro(), 1e-3); }

  /** Record, undo the take, record again without leaving record, undo again. */
  @Test public void takes() throws Exception { begin(); synth(Project.MELODY); mode(0); v.track().clips[v.scene] = new Project.Clip(16); s.snapshot(); v.project().bpm = 97; s.touched(); String start = s.project.save();
    s.engine.launchScene(v.scene); v.setRecording(true); live(300); Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); ev(0, k.l + 20, k.bottom - 20); live(200); ev(1, k.l + 20, k.bottom - 20); assertEquals(1, v.clip().notes.length);
    s.undo(); draw(); assertEquals(0, v.clip().notes.length); assertEquals(97, v.project().bpm); live(300); assertTrue(v.recorder.on && v.playing());
    ev(0, k.l + 20, k.bottom - 20); live(200); ev(1, k.l + 20, k.bottom - 20); assertEquals(1, v.clip().notes.length); s.undo(); draw(); System.out.println("notes " + v.clip().notes.length + " bpm " + v.project().bpm); assertEquals(97, v.project().bpm); assertEquals(start, s.project.save()); }

  /** Recording while the song plays and this track has nothing at that place. */
  @Test public void songRecord() throws Exception { begin(); synth(Project.MELODY); mode(0); int t = v.track; Project.Track x = v.track(); for (Project.Track q : s.project.tracks) { q.song = new Project.Block[0]; if (q != x) q.put(0, 8, 0); } x.clips[v.scene] = null; s.engine.song = true; v.setRecording(true); live(300); assertTrue(v.playing());
    Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); for (int i = 0; i < 3; i++) { ev(0, k.l + 20, k.bottom - 20); live(200); ev(1, k.l + 20, k.bottom - 20); live(100); } Project.Clip c = v.clip(); System.out.println("clip " + (c == null ? "none" : c.notes.length + " notes") + " blocks " + x.song.length); assertTrue(c != null && c.notes.length == 3); }

  /** Undo by keyboard with the sheet of a control open on a track that goes away. */
  @Test public void controlSheetUndo() throws Exception { begin(); s.snapshot(); Project.Track t = v.project().addTrack(Project.MELODY); Patches.load(t, 3); int n = v.project().tracks.length - 1; v.select(n, -1); v.go(StudioView.SOUND); draw(); draw(); hold(null, -2, Params.MACRO, n); assertTrue(v.topSheet() instanceof ControlSheet);
    long m = SystemClock.uptimeMillis(); v.dispatchKeyEvent(new KeyEvent(m, m, 0, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON)); draw(); }
  @Test public void trackSheetUndo() throws Exception { begin(); s.snapshot(); v.project().addTrack(Project.MELODY); int n = v.project().tracks.length - 1; v.select(n, -1); draw(); v.open(new TrackSheet(n)); draw();
    long m = SystemClock.uptimeMillis(); v.dispatchKeyEvent(new KeyEvent(m, m, 0, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON)); draw(); }
  /** Automate from the mixer shows the lane of the right track. */
  @Test public void automateFromMix() throws Exception { begin(); v.select(0, -1); int n = -1; for (int t = 1; t < v.project().tracks.length; t++) if (v.project().tracks[t].clips[v.scene] != null) { n = t; break; } tab(StudioView.MIX); draw(); Ui.Hit h = null; for (Ui.Hit x : v.u.hits) if (x.param == Params.VOLUME && x.track == n) h = x; assertNotNull(h);
    ev(0, cx(h), cy(h)); wait(600); ev(1, cx(h), cy(h)); wait(300); draw(); tap(ControlSheet.class, 2, 0, 0); wait(300); assertEquals(StudioView.NOTES, v.tab); assertNotNull(v.project().tracks[n].clips[v.scene].lane(Params.VOLUME)); assertEquals("track on the page", n, v.track); }

  /** The app goes away and comes back with a key held, with a latched note. */
  @Test public void away() throws Exception { begin(); synth(Project.MELODY); mode(0); Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); ev(0, k.l + 20, k.bottom - 20); run(0.1); assertEquals(1, play.hands.count()); ctl.pause().stop(); wait(100); ctl.start().resume(); draw(); draw(); System.out.println("held after coming back, no cancel: " + play.hands.count() + " touches " + play.hands.touches.size()); }
  @Test public void awayLatched() throws Exception { begin(); synth(Project.MELODY); mode(0); play.hands.setHold(true); Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); ev(0, k.l + 20, k.bottom - 20); ev(1, k.l + 20, k.bottom - 20); run(0.1); assertEquals(1, play.hands.count()); ctl.pause().stop(); wait(100); ctl.start().resume(); draw(); draw(); assertEquals("latched note after coming back", 0, play.hands.count()); }
  @Test public void cancelLatches() throws Exception { begin(); synth(Project.MELODY); mode(0); play.hands.setHold(true); Ui.Hit k = need(P, PlayScreen.KEY, 0, 0); ev(0, k.l + 20, k.bottom - 20); run(0.1); ev(3, k.l + 20, k.bottom - 20); assertEquals("a cancelled touch stays latched", 0, play.hands.count()); }

  @Test public void longName() throws Exception { begin(); synth(Project.MELODY); StringBuilder b = new StringBuilder(); for (int i = 0; i < 40; i++) b.append('\u97f3'); s.keepSound(v.track(), b.toString()); assertEquals(1, s.mySounds().size()); }
  /** The removed track's key is still held on the Sound page while recording. */
  @Test public void removedWhileHeld() throws Exception { begin(); s.snapshot(); Project.Track t = v.project().addTrack(Project.MELODY); Patches.load(t, 3); t.clips[v.scene] = new Project.Clip(16); int n = v.project().tracks.length - 1; v.select(n, -1); v.go(StudioView.SOUND); draw(); draw(); s.engine.launchScene(v.scene); v.setRecording(true); live(300); Ui.Hit k = need(SoundScreen.class, SoundScreen.T_KEY, 0, 0); ev(0, k.l + 20, cy(k)); live(50); s.undo(); draw(); assertTrue(v.project().tracks.length <= n); ev(1, k.l + 20, cy(k)); draw(); }

  @Test public void ownSound() throws Exception { begin(); synth(Project.MELODY); Patches.load(v.track(), Patches.find("Wobble")); Project.Track k = v.track(); k.p[Params.FILTER + 1] = 0.123f; k.drawn[2][5] = 0.77f; k.macros[1] = "Mine"; k.mods[0].amount = -0.4321f; k.order = new int[]{7, 6, 5, 4, 3, 2, 1, 0}; String a = Project.sound(k).put("patch", "").toString(); s.keepSound(k, "A/b: \u00e4 .\u00df"); assertEquals("[A/b: \u00e4 .\u00df]", s.mySounds().toString()); Patches.load(k, 5); k.p[Params.VOLUME] = 0.31f; assertTrue(s.loadSound(k, "A/b: \u00e4 .\u00df")); assertEquals(a, Project.sound(k).put("patch", "").toString()); assertEquals(0.31f, k.p[Params.VOLUME], 0); }
}
