package app.monogrid;
import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class FreshTest extends Phone {
  int synth() { for (int i = 0; i < s.project.tracks.length; i++) if (!s.project.tracks[i].drums()) return i; return -1; }
  int notes(int t) { int n = 0; for (Project.Clip c : s.project.tracks[t].clips) if (c != null) n += c.notes.length; return n; }
  @Test public void againAfterUndo() throws Exception {
    launch(); int t = synth(); for (int i = 0; i < Project.SCENES; i++) s.project.tracks[t].clips[i] = null;
    s.engine.launch(t, -1); v.select(t, -1); draw(); v.setRecording(true); run(.6);
    v.press(t, 60, .8f, 0); run(.2); v.lift(t, 60); System.out.println("FRESH take one " + notes(t));
    s.undo(); draw(); run(2.5); assertTrue(v.playing() && v.recorder.on);
    v.press(t, 62, .8f, 0); run(.2); v.lift(t, 62); System.out.println("FRESH take two " + notes(t) + " scene " + s.engine.sceneOf(t));
    assertEquals(1, notes(t));
  }
  @Test public void slidesEatUndo() throws Exception {
    launch(); int t = synth(); Project.Track k = s.project.tracks[t]; k.mods = new Project.Mod[0]; v.select(t, -1); v.go(StudioView.PLAY); draw(); v.setRecording(true); run(.6);
    int before = notes(t); String was = s.project.save(); Hands h = ((PlayScreen) v.pages[StudioView.PLAY]).hands;
    for (int i = 0; i < 62; i++) { Hands.Touch q = h.down(0, Hands.NOTES); h.play(q, new int[]{60 + i % 12}, -1, -1); run(.03); h.slide(q, .3f + i * .005f); run(.03); h.up(0, false); }
    v.setRecording(false); System.out.println("FRESH notes " + before + " -> " + notes(t));
    int n = 0; while (s.canUndo() && n < 200) { s.undo(); n++; } System.out.println("FRESH undos " + n + " notes left " + notes(t));
    assertEquals(was, s.project.save());
  }
}
