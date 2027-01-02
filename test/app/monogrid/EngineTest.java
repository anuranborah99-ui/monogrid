package app.monogrid;
import static org.junit.Assert.*;
import org.junit.*;
import org.json.*;

/** Clock, clips, song, saving and old beats, without a screen. */
public class EngineTest {
  static final float[] BUF = new float[512];
  @BeforeClass public static void tables() { Wavetables.prepare(); }
  static Project blank(int steps) { Project p = new Project(); p.master[Params.M_SWING] = 0; Project.Track t = p.addTrack(Project.DRUMS); Drums.load(t, 0); for (int d = 0; d < 8; d++) Drums.need((int) t.p[Params.pad(d, 0)]); t.clips[0] = new Project.Clip(steps); return p; }
  static double rms(Engine e, double sec) { double x = 0; int n = (int) (sec * 48000 / 256); for (int i = 0; i < n; i++) { e.render(BUF, 256); for (float v : BUF) { assertTrue(v == v && Math.abs(v) <= 1); x += v * v; } } return Math.sqrt(x / (n * 512.0)); }
  /** First loud frame. */
  static int onset(Engine e, int max) { for (int f = 0; f < max; f += 256) { e.render(BUF, 256); for (int i = 0; i < 256; i++) if (Math.abs(BUF[i * 2]) > 0.02f) return f + i; } return -1; }

  @Test public void hitsLandOnTime() {
    for (int at : new int[]{0, 37, 24 * 5, 24 * 15 + 23}) { Project p = blank(16); p.tracks[0].clips[0].add(new Project.Note(at, 24, 0, 100)); Engine e = new Engine(p, 1); e.launchScene(0); e.start(); assertEquals(at / Engine.perFrame(120), onset(e, 200000), 70); }
  }
  @Test public void swingChanceTurns() {
    Project p = blank(16); p.master[Params.M_SWING] = 1; p.tracks[0].clips[0].add(new Project.Note(24, 24, 0, 100)); Engine e = new Engine(p, 1); e.launchScene(0); e.start(); assertEquals(36 / Engine.perFrame(120), onset(e, 90000), 70);
    p = blank(16); Project.Note n = new Project.Note(0, 24, 0, 100); n.of = 2; n.turn = 2; p.tracks[0].clips[0].add(n); e = new Engine(p, 1); e.launchScene(0); e.start(); assertEquals(96000, onset(e, 200000), 90);
    p = blank(16); n = new Project.Note(0, 24, 0, 100); n.chance = 0; p.tracks[0].clips[0].add(n); e = new Engine(p, 1); e.launchScene(0); e.start(); assertEquals(-1, onset(e, 200000));
  }
  @Test public void queuedClipStartsOnTheBar() {
    Project p = blank(16); p.tracks[0].clips[1] = new Project.Clip(16); p.tracks[0].clips[1].add(new Project.Note(0, 24, 0, 100)); Engine e = new Engine(p, 1); e.launchScene(0); e.start(); e.render(new float[2000], 1000); e.launch(0, 1); assertEquals(1, e.queuedOf(0)); assertEquals(96000 - 1000, onset(e, 200000), 120); assertEquals(1, e.sceneOf(0));
  }
  @Test public void songPlaysBlocksAndEnds() {
    Project p = blank(16); p.tracks[0].clips[0].add(new Project.Note(0, 24, 0, 100)); p.tracks[0].put(1, 1, 0); assertEquals(2, p.songBars()); Engine e = new Engine(p, 1); e.song = true; e.loop = false; e.start(); assertEquals(96000, onset(e, 200000), 90); rms(e, 4); assertTrue(e.ended); assertFalse(e.isPlaying());
    e = new Engine(p, 1); e.song = true; e.loop = true; e.start(); rms(e, 9); assertTrue(e.isPlaying());
    p.tracks[0].put(0, 4, 0); p.tracks[0].put(1, 1, -1); assertEquals(2, p.tracks[0].song.length); assertEquals(2, p.tracks[0].song[1].shift);
  }
  @Test public void renamedSoundsAreStillFound() throws Exception {
    for (String[] n : new String[][] {{"Vangelis Brass", "Swelling Brass"}, {"Ambient Works", "Bedroom Tape"}}) {
      assertTrue(Patches.find(n[1]) > 0); assertEquals(Patches.find(n[1]), Patches.find(n[0]));
      Project p = blank(16); Project.Track t = p.addTrack(Project.CHORDS); Patches.load(t, Patches.find(n[0])); assertEquals(n[1], t.patch);
      JSONObject o = Project.sound(t).put("patch", n[0]); t.patch = ""; Project.sound(o, t); assertEquals(n[1], t.patch);
    }
  }
  @Test public void notesEndAndStopHushes() {
    Project p = blank(16); Project.Track t = p.addTrack(Project.BASS); Patches.load(t, Patches.find("Warm Pad")); t.clips[0] = new Project.Clip(16); t.clips[0].add(new Project.Note(0, 380, 57, 90)); Engine e = new Engine(p, 1); e.launchScene(0); e.start(); assertTrue(rms(e, 1) > 0.005); e.stop(); rms(e, 14); assertTrue(rms(e, .5) < 0.0005);
    e.press(1, 60, .8f, 0); assertTrue(rms(e, 1) > 0.005); e.lift(1, 60); rms(e, 14); assertTrue(rms(e, .5) < 0.0005);
  }
  @Test public void lanesAndCurvesMoveControls() {
    Project p = blank(16); Project.Track t = p.addTrack(Project.BASS); Patches.load(t, Patches.find("Warm Pad")); t.clips[0] = new Project.Clip(32); t.clips[0].add(new Project.Note(0, 760, 57, 90));
    Project.Lane l = t.clips[0].need(Params.VOLUME); for (int i = 16; i < 32; i++) l.v[i] = 0; Engine e = new Engine(p, 1); e.launchScene(0); e.start(); rms(e, 1); double a = rms(e, .9); rms(e, .6); double b = rms(e, 1); assertTrue(a + " " + b, b < a * .25);
    t.clips[0].dropLane(Params.VOLUME); t.put(0, 2, 0); p.curves = new Project.Curve[]{new Project.Curve(1, Params.VOLUME, new float[]{.7f, .7f, .7f, .7f, 0, 0, 0, 0})}; e = new Engine(p, 1); e.song = true; e.start(); rms(e, 1); a = rms(e, .4); rms(e, 1.2); b = rms(e, 1); assertTrue(a + " " + b, b < a * .25);
  }
  @Test public void sameWithHelpers() throws Exception {
    Project p = Project.load(Styles.make(0, 3).save()); for (Project.Track t : p.tracks) if (t.drums()) for (int d = 0; d < 8; d++) Drums.need((int) t.p[Params.pad(d, 0)]);
    Engine a = new Engine(p, 5), b = new Engine(Project.load(p.save()), 5); b.pool = new Pool(2, null); a.song = b.song = true; a.start(); b.start(); float[] x = new float[384], y = new float[384];
    for (int i = 0; i < 3000; i++) { a.render(x, 192); b.render(y, 192); assertArrayEquals(x, y, 1e-6f); } b.pool.quit();
  }
  @Test public void everyStyleSavesTheSame() throws Exception { for (int i = 0; i < Styles.NAMES.length; i++) { String s = Styles.make(i, 9).save(); assertEquals(s, Project.load(s).save()); } }
  @Test public void oldBeats() throws Exception {
    for (String f : new String[]{"v1.json", "v2.json"}) { String s = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("test/old/" + f)), "UTF-8"); Project p = Project.load(s); assertTrue(p.tracks.length > 0 && p.tracks[0].drums() && p.tracks[0].clips[0].notes.length > 4);
      for (int d = 0; d < 8; d++) Drums.need((int) p.tracks[0].p[Params.pad(d, 0)]); Engine e = new Engine(p, 1); e.launchScene(0); e.start(); assertTrue(rms(e, 2) > 0.02); String n = p.save(); assertEquals(n, Project.load(n).save()); }
  }
  @Test public void wavAndMidi() throws Exception {
    Project p = Styles.make(5, 2); for (Project.Track t : p.tracks) if (t.drums()) for (int d = 0; d < 8; d++) Drums.need((int) t.p[Params.pad(d, 0)]);
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); int scene = 1; assertTrue(Wav.write(p, scene, 1, -1, o, null)); int frames = (int) Math.round(p.sceneSteps(scene) * 24 / Engine.perFrame(p.bpm)) + 144000; assertEquals(44 + frames * 6, o.size());
    java.io.InputStream in = new java.io.ByteArrayInputStream(Midi.write(p, -1)); javax.sound.midi.Sequence q = javax.sound.midi.MidiSystem.getSequence(in); assertEquals(p.tracks.length + 1, q.getTracks().length); assertTrue(q.getTickLength() > 96 * 4 * 8);
  }
}
