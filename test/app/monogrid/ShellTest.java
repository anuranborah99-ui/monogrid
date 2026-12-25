package app.monogrid;
import static org.junit.Assert.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class ShellTest extends Phone {
  @Test public void shell() throws Exception {
    launch(); theme(2); shot("shell"); int bpm = s.project.bpm;
    v.open(new TempoSheet()); shot("shell_tempo"); tap(TempoSheet.class, 2, 1, 0); assertEquals(bpm + 1, s.project.bpm);
    v.closeSheet(); s.undo(); assertEquals(bpm, s.project.bpm); s.redo(); assertEquals(bpm + 1, s.project.bpm);
    v.open(new ControlSheet(1, Params.FILTER + 1)); shot("shell_control"); float was = v.track().p[Params.FILTER + 1];
    turn(1, Params.FILTER + 1, -90, 0); assertNotEquals(was, s.project.tracks[1].p[Params.FILTER + 1], 0.01); v.closeSheet();
    v.setPlaying(true); run(4); draw(); assertTrue(s.engine.outL > 0.01f); shot("shell_play"); v.setPlaying(false);
    s.save(); s.work.submit(new Runnable() { public void run() {} }).get(); assertEquals(s.project.save(), s.read(s.file).save());
  }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void wide() throws Exception { launch(); theme(1); shot("shell_wide"); v.open(new TempoSheet()); shot("shell_wide_tempo"); }
}
