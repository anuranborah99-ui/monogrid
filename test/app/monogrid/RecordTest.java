package app.monogrid;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The pages for recordings, used the way a finger would. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class RecordTest extends Phone {
  static final Class<?> R = RecordSheet.class, T = TrimSheet.class;

  /** Lets background work and what it posts finish. */
  void settle() throws Exception { for (int i = 0; i < 4; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(60); } draw(); }

  int synth() { for (int i = 0; i < s.project.tracks.length; i++) if (!s.project.tracks[i].drums()) return i; return -1; }
  int drums() { for (int i = 0; i < s.project.tracks.length; i++) if (s.project.tracks[i].drums()) return i; return -1; }

  @Test public void noteToKeysAndPad() throws Exception {
    launch(); v.select(synth(), -1); v.go(StudioView.TRACK); settle();
    if (!v.ideas()) v.flipIdeas(); draw(); v.u.scroll("track ideas").maxX = 2000; v.u.scroll("track ideas").to(2000, 0); draw();
    tap(SongScreen.class, 9, SongScreen.TAKE, 0);
    assertTrue(v.topSheet() instanceof RecordSheet); shot("rec_sheet");
    tap(R, RecordSheet.KEY, 1, 0); tap(R, RecordSheet.HOLD, 0, 0); tap(R, RecordSheet.NOTE, 0, 0); settle();
    assertTrue(v.topSheet() instanceof TrimSheet); TrimSheet q = (TrimSheet) v.topSheet(); shot("rec_trim");
    assertEquals(1, s.library.list().size());
    int tracks = s.project.tracks.length;
    tap(T, TrimSheet.KEYS, 0, 0); assertTrue(v.topSheet() instanceof ChoiceSheet); shot("rec_keys_where"); tap(ChoiceSheet.class, 1, 0, 0); settle();
    assertEquals(tracks + 1, s.project.tracks.length); assertEquals(q.id, Samples.of(v.track())); assertNull(v.topSheet());
    s.engine.press(v.track, 60, 1, 0); s.engine.peakL[v.track] = 0; run(.3); assertTrue(s.engine.peakL[v.track] > .02f); shot("rec_track");
    v.go(StudioView.SOUND); settle(); v.u.scroll("sound 0").maxY = 3000; v.u.scroll("sound 0").to(0, 460); shot("rec_sound");
    tap(SoundScreen.class, 60, 3, 0); settle(); assertTrue(v.topSheet() instanceof TrimSheet);
    // The other way: onto a pad.
    tap(T, TrimSheet.PAD, 0, 0); shot("rec_pad_which"); tap(ChoiceSheet.class, 1, 4, 0); settle();
    assertEquals(q.id, Drums.on(s.project.tracks[drums()], 4)); assertEquals(drums(), v.track); shot("rec_pad"); assertNotNull(Drums.get(q.id));
    s.undo(); assertNotEquals(q.id, Drums.on(s.project.tracks[drums()], 4));
    v.go(StudioView.PLAY); draw(); s.redo(); shot("rec_pads_page"); v.go(StudioView.NOTES); shot("rec_notes_page"); v.go(StudioView.SOUND); shot("rec_drum_sound"); v.go(StudioView.SONG); draw();
    v.fill(new Stage()); draw(); v.closeSheet();
  }

  @Test public void editing() throws Exception {
    launch(); v.select(synth(), -1); v.open(new RecordSheet(-1)); wait(300); draw(); tap(R, RecordSheet.CLIP, 0, 0); settle();
    TrimSheet q = (TrimSheet) v.topSheet(); assertTrue(q.take.loop); shot("rec_clip");
    int start = q.take.start, end = q.take.end;
    Ui.Hit w = need(T, TrimSheet.WAVE, 0, 0);
    drag(w.l + 12, w.t + 40, 60, 0); assertTrue(q.take.start > start + 1000); assertEquals(end, q.take.end); assertNotNull(s.engine.audition); run(.1); assertTrue(s.engine.audition.at > q.take.start);
    drag(w.r - 14, w.t + 40, -50, 0); assertTrue(q.take.end < end); assertTrue(q.take.loopTo <= q.take.end && q.take.loopFrom >= q.take.start);
    tap(T, TrimSheet.PLAY, 0, 0); run(.05); assertNull(s.engine.audition); tap(T, TrimSheet.PLAY, 0, 0); assertNotNull(s.engine.audition);
    float first = q.take.l[1000]; int n = q.take.l.length; tap(T, TrimSheet.REVERSE, 0, 0); assertEquals(first, q.take.l[n - 1001], 0);
    tap(T, TrimSheet.LOOP, 0, 0); assertFalse(q.take.loop); tap(T, TrimSheet.LOOP, 0, 0); assertTrue(q.take.loop);
    double root = q.take.root; tap(T, TrimSheet.ROOT, 1, 0); assertEquals(Math.rint(root) + 1, q.take.root, 0); shot("rec_edited");
    v.closeSheet(); settle(); Samples.Take z = s.library.read(q.id); assertEquals(q.take.start, z.start); assertEquals(q.take.root, z.root, 0); assertEquals(first, z.l[n - 1001], 1e-6);
    RecordSheet.edit(v, q.id); settle(); v.u.scroll("trim acts").maxX = 900; v.u.scroll("trim acts").to(900, 0); draw(); tap(T, TrimSheet.DELETE, 0, 0); assertEquals(0, s.library.list().size()); shot("rec_deleted");
    tap(null, 14, 0, 0); assertEquals(1, s.library.list().size());
  }

  @Test public void live() throws Exception {
    launch(); v.select(synth(), -1); v.open(new RecordSheet(-1)); wait(300); draw(); tap(R, RecordSheet.LIVE, 0, 0); assertTrue(v.taping()); assertNull(v.topSheet()); shot("rec_live0");
    v.press(v.track, 60, 1, 0); run(1); shot("rec_live"); v.lift(v.track, 60); run(1); tap(null, 21, 0, 0); settle(); assertFalse(v.taping());
    TrimSheet q = (TrimSheet) v.topSheet(); assertTrue(q.take.end - q.take.start > 24000); v.closeSheets();
    v.open(new RecordSheet(-1)); wait(300); draw(); v.u.scroll("record from").maxX = 2000; v.u.scroll("record from").to(2000, 0); draw(); tap(R, RecordSheet.FROM, -1, 0); shot("rec_everything"); tap(R, RecordSheet.LIVE, 0, 0);
    v.setPlaying(true); run(61); draw(); assertFalse(v.taping()); settle(); q = (TrimSheet) v.topSheet(); assertNotNull(q.take.r); assertTrue(q.take.l.length > 59 * 48000);
    v.closeSheets(); v.startTape(v.track, -1); v.s.project.tracks[v.track].mute = true; run(.5); v.stopTape(); settle(); assertNull(v.topSheet()); shot("rec_nothing");
  }

  @Test public void microphone() throws Exception {
    launch(); final float[] x = new float[48000]; for (int i = 0; i < x.length; i++) x[i] = i < 9000 ? 0 : (float) (.3 * Math.sin(i * 2 * Math.PI * 220 / 48000));
    Mic.instead = new Mic() { int at; boolean open() { return true; } int read(float[] b, int n) { try { Thread.sleep(1); } catch (InterruptedException e) { } n = Math.min(n, x.length - at); System.arraycopy(x, at, b, 0, n); at += n; return n; } void close() {} };
    org.robolectric.Shadows.shadowOf(ctl.get()).grantPermissions("android.permission.RECORD_AUDIO");
    v.select(drums(), -1); v.open(new PadSheet(3)); wait(300); draw(); shot("rec_padsheet"); tap(PadSheet.class, PadSheet.RECORD, 0, 0); shot("rec_from_pad"); tap(R, RecordSheet.MIC, 0, 0); draw(); shot("rec_mic");
    for (int i = 0; i < 100 && !(v.topSheet() instanceof TrimSheet); i++) { Thread.sleep(20); settle(); }
    TrimSheet q = (TrimSheet) v.topSheet(); assertEquals(57, q.take.root, .05); assertTrue(q.take.start > 8000); shot("rec_mic_trim");
    tap(T, TrimSheet.PAD, 0, 0); settle(); assertEquals(q.id, Drums.on(v.track(), 3)); assertNull(v.topSheet());
    Mic.instead = null;
    v.open(new PadSheet(3)); wait(300); draw(); shot("rec_padsheet2");
  }
}
