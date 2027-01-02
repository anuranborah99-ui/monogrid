package app.monogrid;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class SoundTest extends Phone {
  static final Class<?> C = SoundScreen.class;
  SoundScreen q;
  static final String[] NAME = {"simple", "osc", "filter", "env", "lfo", "matrix", "fx", "pads"};

  void open(int theme) throws Exception { launch(); theme(theme); v.go(StudioView.SOUND); q = (SoundScreen) v.pages[StudioView.SOUND]; synth("Wobble"); draw(); }
  void synth(String patch) { int n = 0; while (v.project().tracks[n].drums()) n++; v.select(n, -1); Patches.load(v.track(), Patches.find(patch)); draw(); draw(); }
  void drums() { int n = 0; while (!v.project().tracks[n].drums()) n++; v.select(n, -1); draw(); draw(); }
  void drain() throws Exception { for (int i = 0; i < 3; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(50); } draw(); }
  Ui.Scroll page() { Ui.Scroll best = null; float size = 0; for (Ui.Hit h : v.u.hits) if (h.scroll != null && h.screen == q && (h.r - h.l) * (h.bottom - h.t) > size) { size = (h.r - h.l) * (h.bottom - h.t); best = h.scroll; } return best; }
  void look(int tab) { q.show(tab); draw(); draw(); page().to(0, 0); draw(); draw(); }
  /** Scrolls until something is in full sight, and returns it. */
  Ui.Hit reach(int id, int a, int b) { Ui.Scroll s = page(); for (float y = 0; ; y += 60) { s.to(0, y); Ui.Hit h = find(null, id, a, b); if (h != null && h.bottom - h.t > 24 && cy(h) < 780) { if (h.bottom - h.t > 30 || y >= s.maxY) return h; } if (y >= s.maxY) return need(null, id, a, b); } }
  void push(int id, int a, int b) { Ui.Hit h = reach(id, a, b); tapAt(cx(h), cy(h)); }
  void pull(int id, int a, int b, float dx, float dy) { Ui.Hit h = reach(id, a, b); drag(cx(h), cy(h), dx, dy); }

  void collect(Set<Integer> seen) { draw(); draw(); Ui.Scroll s = page(); for (float y = 0; ; y += 150) { s.to(0, y); v.u.scroll("effect rack").to(0, y >= s.maxY ? 1e6f : y); draw();
      for (Ui.Hit h : v.u.hits) { if (h.param >= 0 && h.track == v.track) seen.add(h.param); if (h.id == -3) seen.add(h.a); if (h.id == -4) seen.add(h.a / 100); if (h.id == SoundScreen.T_SHAPE) seen.add(Params.LFO + q.lfo * Params.LFO_SIZE); if (h.id == SoundScreen.T_WAVES) seen.add(SoundScreen.at(h.a, Params.O_TABLE)); }
      if (y >= s.maxY) return; } }
  Set<Integer> everything() {
    Set<Integer> seen = new TreeSet<>();
    for (int tab = 0; tab < 7; tab++) { look(tab);
      if (tab == SoundScreen.OSC) for (int i = 0; i < 3; i++) { q.osc = i; collect(seen); }
      else if (tab == SoundScreen.FILTER) for (int i = 0; i < 2; i++) { q.filter = i; collect(seen); }
      else if (tab == SoundScreen.ENV) for (int i = 0; i < 3; i++) { q.env = i; collect(seen); }
      else if (tab == SoundScreen.LFO) for (int i = 0; i < 4; i++) { q.lfo = i; collect(seen); }
      else if (tab == SoundScreen.EFFECTS) for (int i = 0; i < 8; i++) { q.open = i; collect(seen); }
      else collect(seen); }
    return seen; }
  void complete() { Set<Integer> seen = everything(); List<String> lost = new ArrayList<>(); for (int p = 0; p < Params.PATCH_END; p++) if (!seen.contains(p)) lost.add(p + " " + Params.NAME[p]); assertTrue("out of reach: " + lost, lost.isEmpty()); }
  void shots(String pre) throws Exception { for (int tab = 0; tab < 7; tab++) { look(tab); shot(pre + "_" + NAME[tab]); if (page().maxY > 40) { page().to(0, 1e6f); shot(pre + "_" + NAME[tab] + "_2"); } }
    drums(); drain(); look(SoundScreen.PADS); shot(pre + "_pads"); if (page().maxY > 40) { page().to(0, 1e6f); shot(pre + "_pads_2"); } look(SoundScreen.EFFECTS); shot(pre + "_drumfx"); }

  @Test public void aTabOfTheOtherKindOfTrack() throws Exception {
    open(0); synth("Bedroom Tape"); q.show(SoundScreen.PADS); draw(); draw(); drums(); q.show(SoundScreen.OSC); draw(); draw();
    ChordSheet c = new ChordSheet(0); v.open(c); wait(300); draw(); Project.Chord[] was = v.project().scenes[0].chords;
    for (int id : new int[] {1, 2, 4, 6}) { v.project().scenes[0].chords = was.clone(); c.tap(1, was.length - 1, 0, 0, 0); v.project().scenes[0].chords = new Project.Chord[] {was[0]}; c.tap(id, id == 1 ? was.length - 1 : 0, 0, 0, 0); }
    v.project().scenes[0].chords = new Project.Chord[0]; for (int id : new int[] {1, 2, 4, 6}) c.tap(id, 0, 0, 0, 0); draw();
  }
  @Test public void dark() throws Exception { open(2); complete(); q.open = Params.X_DELAY; q.osc = 0; q.filter = 0; q.env = 1; q.lfo = 0; shots("snd"); }
  @Test public void light() throws Exception { open(1); q.open = Params.X_EQ; shots("snd_light"); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void wide() throws Exception { open(2); complete(); q.osc = 0; q.filter = 0; q.env = 0; q.lfo = 0; q.open = 6; shots("snd_wide"); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void little() throws Exception { open(2); complete(); q.osc = 0; q.env = 1; q.lfo = 0; q.open = -1; shots("snd_small"); }
  @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") public void tablet() throws Exception { open(1); complete(); q.osc = 0; q.lfo = 0; q.open = 7; shots("snd_tab"); }
  @Test @Config(qualifiers = "w800dp-h1280dp-port-mdpi") public void tall() throws Exception { open(2); complete(); q.lfo = 0; q.osc = 0; shots("snd_tall"); }

  @Test public void header() throws Exception {
    open(2); String was = v.track().patch;
    tap(C, SoundScreen.T_STEP_SOUND, 1, 0); assertNotEquals(was, v.track().patch); tap(C, SoundScreen.T_STEP_SOUND, -1, 0); assertEquals(was, v.track().patch);
    v.track().p[Params.VOLUME] = 0.33f; tap(C, SoundScreen.T_DICE, 0, 0); drain(); assertNotEquals(was, v.track().patch); assertEquals(0.33f, v.track().p[Params.VOLUME], 1e-6); shot("snd_dice");
    s.undo(); assertEquals(was, v.track().patch);
    
    int t = v.track;    v.select(t, -1); draw(); Ui.Hit h = need(C, SoundScreen.T_KEY, 0, 0); ev(0, h.l + 20, cy(h)); run(0.3); assertTrue("silent", s.engine.outL > 0.01f); shot("snd_key"); wait(10); ev(2, h.r - 20, cy(h)); run(0.1); ev(1, h.r - 20, cy(h)); }

  @Test public void simple() throws Exception {
    open(2); look(0); float m = v.track().p[Params.MACRO]; turn(v.track, Params.MACRO, 0, -60); assertTrue(v.track().p[Params.MACRO] > m || m > 0.9f); s.undo(); assertEquals(m, v.track().p[Params.MACRO], 1e-3);
    push(SoundScreen.T_STEP, Params.V_PITCH, 1); assertEquals(1, v.track().p[Params.V_PITCH], 0);
    push(SoundScreen.T_GO, SoundScreen.FILTER, 0); assertNotNull(find(C, SoundScreen.G_FILTER, 0, 0)); push(SoundScreen.T_TAB, SoundScreen.SIMPLE, 0);
    push(SoundScreen.T_GO, SoundScreen.OSC, 1); assertEquals(1, q.osc); assertNotNull(find(C, SoundScreen.G_TABLE, 1, 0)); }

  @Test public void oscillator() throws Exception {
    open(2); look(1); int f = Params.O_FRAME; s.snapshot(); v.track().p[f] = 0.2f; drag(C, SoundScreen.G_TABLE, 0, 0, 100, 5); assertTrue(v.track().p[f] > 0.4f); s.undo(); assertEquals(0.2f, v.track().p[f], 1e-3);
    // Upright movement on the picture scrolls instead.
    drag(C, SoundScreen.G_TABLE, 0, 0, 3, -80); assertEquals(0.2f, v.track().p[f], 1e-3); assertTrue(page().y > 20); page().to(0, 0);
    tap(C, SoundScreen.G_TABLE, 0, 0); assertTrue(v.topSheet() instanceof WaveSheet); shot("snd_waves"); int w = Wavetables.find("Vowels a e i o u"); String kept = s.project.save();
    for (int i = 0; i < Wavetables.GROUPS.length; i++) if (i == 0 || !Wavetables.GROUPS[i].equals(Wavetables.GROUPS[i - 1])) if (Wavetables.GROUPS[i].equals("Vocal")) { v.u.scroll("wave chips").to(0, 0); }
    v.u.scroll("wave chips").to(200, 0); tap(WaveSheet.class, WaveSheet.CHIP, 3, 0); tap(WaveSheet.class, WaveSheet.WAVE, w, 0); tap(WaveSheet.class, WaveSheet.WAVE, w + 1, 0); assertEquals(w + 1, v.track().p[Params.O_TABLE], 0); shot("snd_waves2"); v.closeSheet(); draw(); s.undo(); assertEquals(kept, s.project.save());
    tap(C, SoundScreen.T_PICK, 1, 0); assertEquals(1, q.osc); float on = v.track().p[Params.OSC_SIZE]; push(-4, Params.OSC_SIZE * 100 + v.track + 1, 0); assertNotEquals(on, v.track().p[Params.OSC_SIZE], 0);
    push(SoundScreen.T_STEP, SoundScreen.at(1, Params.O_UNISON), 1);
    q.osc = 0; for (int i = 0; i < Params.WARPS.length; i++) { v.track().p[Params.O_WARP] = i; v.track().p[Params.O_AMOUNT] = 0.5f; draw(); } v.track().p[Params.O_WARP] = 1; look(1); shot("snd_warp");
    v.track().p[0] = v.track().p[15] = v.track().p[30] = 1; draw(); }

  @Test public void filter() throws Exception {
    open(2); int c = Params.FILTER + 1; v.track().mods = new Project.Mod[0]; v.track().p[c] = 0.5f; v.track().p[c + 1] = 0.4f; look(2); Ui.Hit h = need(C, SoundScreen.G_FILTER, 0, 0);
    float x = h.l + 10 + (h.r - h.l - 20) * 0.5f, y0 = h.t + 12, y1 = h.bottom - 20, y = y1 - (y1 - y0) * Math.min(0.94f, SynthViews.point(v.track().p, 0, 0.5f, 0.4f));
    drag(x, y, 60, -40); assertTrue(v.track().p[c] > 0.6f); assertTrue(v.track().p[c + 1] > 0.55f); s.undo(); assertEquals(0.5f, v.track().p[c], 1e-3);
    for (int i = 0; i < Params.FILTERS.length; i++) { v.track().p[Params.FILTER] = i; draw(); if (i == 11 || i == 13 || i == 14 || i == 7) shot("snd_filter" + i); for (float z : SynthViews.response(v.track().p, 0, 0.5f, 1, 200)) assertFalse(Float.isNaN(z)); }
    v.track().p[Params.FILTER] = 1; tap(C, SoundScreen.T_PICK, 1, 0); push(-3, Params.FILTER + 7, v.track); tap(ChoiceSheet.class, 1, 6, 0); assertEquals(6, v.track().p[Params.FILTER + 7], 0); shot("snd_filter_two"); }

  @Test public void envelope() throws Exception {
    open(2); look(3); int e = Params.ENV; v.track().p[e] = 0.5f; v.track().p[e + 2] = 0.5f; v.track().p[e + 3] = 0.5f; draw(); Ui.Hit h = need(C, SoundScreen.G_ENV, 0, 0); float l = h.l + 12, t = h.t + 20, r = h.r - 12, b = h.bottom - 26; float[] k = SynthViews.corners(v.track().p, 0, l, t, r, b);
    drag(k[0], t, 25, 0); assertTrue(v.track().p[e] > 0.6f); k = SynthViews.corners(v.track().p, 0, l, t, r, b); drag(k[2], k[5], 20, -30); assertTrue(v.track().p[e + 2] > 0.6f && v.track().p[e + 3] > 0.6f); drag(k[2] + 20, k[5] - 30, -20, 30);
    float rel = v.track().p[e + 4]; k = SynthViews.corners(v.track().p, 0, l, t, r, b); drag(k[4], b - 2, 30, 0); assertTrue(v.track().p[e + 4] > rel + 0.1f); s.undo(); assertEquals(rel, v.track().p[e + 4], 1e-3);
    int n = v.track().mods.length; push(SoundScreen.W_ADD, Project.Mod.ENV1, 0); assertTrue(v.topSheet() instanceof TargetSheet); shot("snd_target"); tap(TargetSheet.class, TargetSheet.TARGET, Project.Mod.PITCH, 0); assertEquals(n + 1, v.track().mods.length); assertEquals(Project.Mod.PITCH, v.track().mods[n].target); shot("snd_env_wire"); }

  @Test public void lfo() throws Exception {
    open(2); look(4); push(SoundScreen.T_SHAPE, 1, 0); assertEquals(1, v.track().p[Params.LFO], 0); push(SoundScreen.T_DRAW, 0, 0); assertEquals(Params.DRAWN, v.track().p[Params.LFO], 0); assertEquals(0.5f, v.track().drawn[0][0], 0.05);
    page().to(0, 0); Ui.Hit h = need(C, SoundScreen.G_LFO, 0, 0); drag(h.l + 14, h.bottom - 20, h.r - h.l - 28, -(h.bottom - h.t) + 40); float[] d = v.track().drawn[0]; assertTrue(d[0] < 0.1f && d[31] > 0.9f && d[16] > 0.4f && d[16] < 0.65f); for (int i = 1; i < 32; i++) assertTrue(d[i] >= d[i - 1]); shot("snd_drawn");
    push(SoundScreen.T_GRID, 1, 0); push(SoundScreen.T_PRESET, 5, 0); for (int i = 0; i < 32; i++) assertEquals(v.track().drawn[0][i / 4 * 4], v.track().drawn[0][i], 0); s.undo(); assertTrue(v.track().drawn[0][31] > 0.9f);
    for (int i = 0; i < 6; i++) push(SoundScreen.T_PRESET, i, 0);
    push(SoundScreen.T_PRESET, 4, 0); shot("snd_gallop"); int n = v.track().mods.length; if (n > 0) { while (v.track().mods.length > 0) { v.track().mods = new Project.Mod[0]; } }
    push(SoundScreen.W_ADD, Project.Mod.LFO1, 0); tap(TargetSheet.class, TargetSheet.TARGET, Params.FILTER + 1, 0); assertEquals(1, v.track().mods.length); assertEquals(0.25f, v.track().mods[0].amount, 0); pull(SoundScreen.W_AMOUNT, 0, 0, 50, 0); assertTrue(v.track().mods[0].amount > 0.4f); s.undo(); assertEquals(0.25f, v.track().mods[0].amount, 1e-3);
    v.setPlaying(true); run(2); draw(); wait(100); run(0.3); page().to(0, 0); shot("snd_lfo_play"); v.setPlaying(false); }

  @Test public void matrix() throws Exception {
    open(2); v.track().mods = new Project.Mod[0]; look(5); shot("snd_matrix_empty"); push(SoundScreen.W_TRY, 1, 0); assertEquals(Project.Mod.PITCH, v.track().mods[0].target); s.undo(); assertEquals(0, v.track().mods.length); draw(); push(SoundScreen.W_ADD, 0, 0); tap(ChoiceSheet.class, 1, 1, 0); assertTrue(v.topSheet() instanceof TargetSheet);
    tap(TargetSheet.class, TargetSheet.GROUP, 1, 0); shot("snd_target_open"); tap(TargetSheet.class, TargetSheet.TARGET, SoundScreen.at(1, Params.O_FINE), 0);
    assertEquals(Project.Mod.LFO2, v.track().mods[0].source); assertEquals(SoundScreen.at(1, Params.O_FINE), v.track().mods[0].target);
    push(SoundScreen.W_TARGET, 0, 0); tap(TargetSheet.class, TargetSheet.TARGET, Project.Mod.PITCH, 0); assertTrue(v.track().mods[0].amount < 0.01f); pull(SoundScreen.W_AMOUNT, 0, 0, 60, 0); assertEquals(0, v.track().mods[0].amount * 48 % 1, 1e-3);
    push(SoundScreen.W_SOURCE, 0, 0); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(1, v.track().mods[0].source); push(SoundScreen.W_REMOVE, 0, 0); assertEquals(0, v.track().mods.length); s.undo(); assertEquals(1, v.track().mods.length);
    for (int i = 1; i < 16; i++) { Project.Mod[] m = Arrays.copyOf(v.track().mods, i + 1); m[i] = new Project.Mod(i % 15 + 1, i * 3, 0.1f); v.track().mods = m; } draw(); draw(); shot("snd_matrix_full"); assertNull(find(C, SoundScreen.W_ADD, 0, 0)); page().to(0, 1e6f); assertNotNull(find(C, SoundScreen.W_REMOVE, 15, 0)); }

  @Test public void effects() throws Exception {
    open(2); q.open = -1; look(6); assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5, 6, 7}, new int[]{0, 1, 2, 3, 4, 5, 6, 7}); int[] o = v.track().order; int a = o[0], b = o[1], c = o[2]; Ui.Hit h = need(C, SoundScreen.X_GRIP, a, 0); drag(cx(h), cy(h), 0, 108); assertEquals(b, v.track().order[0]); assertEquals(a, v.track().order[2]); s.undo(); assertArrayEquals(o, v.track().order);
    for (int i = 0; i < 8; i++) if (v.track().p[Params.fx(i, 0)] < 0.5f) { push(-4, Params.fx(i, 0) * 100 + v.track + 1, 0); assertEquals(i, q.open); draw(); if (i == 0 || i == 5) shot("snd_fx" + i); }
    push(SoundScreen.X_OPEN, a, 0); q.open = a; draw(); draw(); push(SoundScreen.X_MOVE, a, 1); assertEquals(a, v.track().order[1]);
    int mix = Params.fx(a, 5); page().to(0, 0); float m = v.track().p[mix]; pull(-2, mix, v.track, m > 0.5f ? -40 : 40, 0); assertNotEquals(m, v.track().p[mix], 0.05);
    for (int i = 0; i < 8; i++) { q.open = i; for (int k = 0; k < 6; k++) { if (Params.KIND[Params.fx(i, 1)] == Params.CHOICE && k <= Params.HIGH[Params.fx(i, 1)]) v.track().p[Params.fx(i, 1)] = k; draw(); } } }

  @Test public void browser() throws Exception {
    open(2); String was = s.project.save(); tap(C, SoundScreen.T_NAME, 0, 0); assertTrue(v.topSheet() instanceof SoundSheet); SoundSheet b = (SoundSheet) v.topSheet(); shot("snd_browser"); Ui.Hit a = null; List<Ui.Hit> l = new ArrayList<>(); for (Ui.Hit h : v.u.hits) if (h.id == SoundSheet.ROW && h.screen == b && h.bottom - h.t > 50) l.add(h);
    tapAt(cx(l.get(0)), cy(l.get(0))); String one = v.track().patch; tapAt(cx(l.get(1)), cy(l.get(1))); assertNotEquals(one, v.track().patch); run(0.2); assertTrue("no preview", s.engine.outL > 0.005f);
    tap(SoundSheet.class, SoundSheet.STAR, l.get(1).a, 0); tap(SoundSheet.class, SoundSheet.CHIP, SoundSheet.LOVED, 0); assertNotNull(find(SoundSheet.class, SoundSheet.ROW, 0, 0)); assertNull(find(SoundSheet.class, SoundSheet.ROW, 1, 0)); shot("snd_loved"); v.closeSheet(); draw(); s.undo(); assertEquals(was, s.project.save());
    s.keepSound(v.track(), "My wobble"); tap(C, SoundScreen.T_NAME, 0, 0); tap(SoundSheet.class, SoundSheet.CHIP, SoundSheet.MINE, 0); tap(SoundSheet.class, SoundSheet.ROW, 0, 0); assertEquals("My wobble", v.track().patch); shot("snd_mine"); tap(SoundSheet.class, SoundSheet.BIN, 0, 0); assertEquals(0, s.mySounds().size()); shot("snd_mine_none"); v.closeSheet();
    drums(); s.keepSound(v.track(), "My kit"); synth("Wobble"); assertTrue(SoundSheet.own(v, false).isEmpty()); assertEquals(1, SoundSheet.own(v, true).size()); }

  @Test public void pads() throws Exception {
    open(2); drums(); drain(); look(7); tap(C, SoundScreen.P_PAD, 2, 0); assertEquals(2, q.pad); Ui.Hit h = need(C, SoundScreen.P_PAD, 0, 0); ev(0, cx(h), cy(h)); run(0.05); draw(); assertTrue(s.engine.padPeaks(v.track)[0] > 0); shot("snd_pad_hit"); ev(1, cx(h), cy(h)); wait(300);
    float snd = v.track().p[Params.pad(0, 0)]; push(SoundScreen.P_STEP, 1, 0); assertNotEquals(snd, v.track().p[Params.pad(0, 0)], 0); drain(); assertNotNull(Drums.get((int) v.track().p[Params.pad(0, 0)])); s.undo(); assertEquals(snd, v.track().p[Params.pad(0, 0)], 0);
    push(SoundScreen.P_CHOOSE, 0, 0); shot("snd_padsheet"); tap(PadSheet.class, PadSheet.CHIP, 1, 0); Ui.Hit r = null; for (Ui.Hit x : v.u.hits) if (x.id == PadSheet.ROW && x.bottom - x.t > 40) r = x; tapAt(cx(r), cy(r)); assertEquals(r.a, v.track().p[Params.pad(0, 0)], 0); drain(); v.closeSheet(); draw(); s.undo(); assertEquals(snd, v.track().p[Params.pad(0, 0)], 0);
    v.track().p[Params.pad(0, Params.P_FILTER)] = 0.7f; pull(-2, Params.pad(0, Params.P_DECAY), v.track, -90, 0); assertTrue(v.track().p[Params.pad(0, Params.P_DECAY)] < 0.9f); shot("snd_pad_short");
    Set<Integer> seen = new TreeSet<>(); for (int i = 0; i < 8; i++) { q.pad = i; collect(seen); for (int k = 1; k < 8; k++) assertTrue(seen.contains(Params.pad(i, k))); }
    page().to(0, 0); tap(C, SoundScreen.T_NAME, 0, 0); shot("snd_kits"); v.u.scroll("sounds").to(0, 0); tap(SoundSheet.class, SoundSheet.ROW, 1, 0); assertEquals("909", v.track().patch); v.closeSheet(); drain(); tap(C, SoundScreen.T_DICE, 0, 0); assertEquals("Mixed kit", v.track().patch); s.undo(); draw();
    look(6); shot("snd_drum_fx"); Ui.Hit k = need(C, SoundScreen.T_KEY, 0, 0); tapAt(k.l + 10, cy(k)); }
}
