package app.monogrid;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class NotesTest extends Phone {
  static final Class<?> N = NotesScreen.class;
  NotesScreen n;
  void open(boolean dark, int role) throws Exception { launch(); theme(dark ? 2 : 1); tab(StudioView.NOTES); n = (NotesScreen) v.pages[StudioView.NOTES]; role(role); }
  void role(int role) { for (int t = 0; t < s.project.tracks.length; t++) if (s.project.tracks[t].role == role) { v.select(t, -1); break; } draw(); }
  int count() { return v.clip().notes.length; }
  float px(double step) { return n.gl + (float) (step - n.sx) * n.stepW; }
  float py(int row) { return n.gt + (row + .5f) * n.rowH - n.sy; }
  void blank(int steps) { v.s.snapshot(); v.track().clips[v.scene] = new Project.Clip(steps); draw(); draw(); }
  Project.Note at(int tick, int key) { for (Project.Note x : v.clip().notes) if (x.at == tick && x.key == key) return x; return null; }
  void slide(Class<?> c, int i, float dx) { Ui.Hit h = need(c, NotesForm.SLIDE, i, 0); drag(cx(h), h.t + 30, dx, 0); }

  @Test public void drums() throws Exception {
    open(true, Project.DRUMS); shot("notes_drums");
    blank(16); shot("notes_drums_blank");
    tapAt(px(4.5), py(1)); assertNotNull(at(96, 1)); assertEquals(1, count());
    tapAt(px(4.5), py(1)); assertEquals(0, count()); s.undo(); draw(); assertEquals(1, count());
    drag(px(0.5), py(3), n.stepW * 9, 0); assertEquals(11, count()); assertNotNull(at(9 * 24, 3)); // paint
    s.undo(); draw(); assertEquals(1, count()); s.redo(); draw();
    drag(px(9.5), py(3), -n.stepW * 4, 3); assertEquals(6, count()); // erase
    int vel = at(96, 1).vel; drag(px(4.5), py(1), 1, -20); assertTrue(at(96, 1).vel > vel); assertEquals(6, count()); // louder
    drag(px(4.5), py(1), 0, 70); assertTrue(at(96, 1).vel < 50);
    // Truthful timing
    v.clip().add(new Project.Note(8 * 24 + 9, 24, 0, 100)); Project.Note roll = new Project.Note(12 * 24, 24, 1, 95); roll.roll = 4; roll.ramp = 70; v.clip().add(roll);
    Project.Note r2 = new Project.Note(14 * 24, 24, 0, 70); r2.of = 4; r2.turn = 2; r2.bend = 5; v.clip().add(r2); Project.Note r3 = new Project.Note(2 * 24, 24, 4, 90); r3.chance = 40; v.clip().add(r3);
    shot("notes_drums_marks");
    ev(0, px(6.5), py(5)); wait(60); ev(2, px(6.5) + 30, py(5)); draw(); shot("notes_drums_paint"); ev(1, px(6.5) + 30, py(5)); wait(300);
    // Lane sets loudness of the touched row
    tapAt(px(0.5), py(3)); tapAt(px(0.5), py(3)); draw();
    tapAt(px(1.5), n.lt + 10); assertTrue(at(24, 3).vel > 80); drag(px(0.5), n.lt + 6, n.stepW * 3, 40); assertTrue(at(72, 3).vel < 60);
    // Note sheet
    Ui.Hit g = need(N, NotesScreen.GRID, 0, 0); ev(0, px(12.5), py(1)); wait(600); ev(1, px(12.5), py(1)); wait(300); draw();
    assertTrue(v.topSheet() instanceof NoteSheet); shot("notes_sheet_hit");
    slide(NoteSheet.class, 3, 60); assertTrue(at(288, 1).roll > 4); slide(NoteSheet.class, 2, -100); assertTrue(at(288, 1).chance < 80);
    v.closeSheet();
    // Pad sheet
    hold(N, NotesScreen.NAMES, 0, 0); assertTrue(v.topSheet() instanceof NotesPadSheet); shot("notes_sheet_pad");
    v.u.scroll("sheet Drum sound").to(0, 1000); draw(); shot("notes_sheet_pad2"); int before = count(); slide(NotesPadSheet.class, 0, 60); assertNotEquals(before, count());
    v.u.scroll("sheet Drum sound").to(0, 0); draw(); tap(NotesPadSheet.class, 1, 0, 0); shot("notes_sheet_sounds");
    Ui.Hit h = null; draw(); for (Ui.Hit x : v.u.hits) if (x.screen instanceof NotesSoundSheet && x.id == 1 && x.bottom - x.t > 30) h = x; tapAt(cx(h), cy(h)); v.closeSheets();
    // 128 steps and zoom
    blank(128); v.clip().set(Arrays.asList(Maker.make(new Random(3), s.project, v.track, v.scene, 0, new Maker.Feel()).notes)); Project.Clip c = v.clip(); c.steps = 16; c.resize(128); draw(); shot("notes_drums_long");
    drag(N, NotesScreen.VIEW, 0, 0, 80, 0); assertTrue(n.sx > 60); tap(N, NotesScreen.CHIP, NotesScreen.C_VIEW, 0); assertEquals(32, n.seen, 0); shot("notes_drums_32");
    // Playing and follow
    n.sx = 0; v.setPlaying(true); run(9); wait(2000); draw(); draw(); shot("notes_drums_play"); assertTrue("follows " + n.sx, n.sx > 0); v.setPlaying(false);
  }

  @Test public void roll() throws Exception {
    open(true, Project.CHORDS); shot("notes_roll"); role(Project.BASS); shot("notes_roll_bass"); role(Project.MELODY); shot("notes_roll_melody");
    blank(32); shot("notes_roll_blank");
    float x = px(4.5), y = n.gt + n.rowH * 5.5f; int key = n.rows[n.rowAt(y)];
    tapAt(x, y); assertEquals(1, count()); Project.Note a = v.clip().notes[0]; assertEquals(key, a.key); assertEquals(96, a.at); wait(400);
    // Move three rows up and four steps later
    int r = n.rowAt(y); drag(px(4.4), y, n.stepW * 4, -n.rowH * 3); a = v.clip().notes[0]; assertEquals(192, a.at); assertEquals(n.rows[r - 3], a.key); assertEquals(1, count());
    s.undo(); draw(); assertEquals(96, v.clip().notes[0].at); s.redo(); draw(); a = v.clip().notes[0];
    // Longer
    int len = a.len; drag(px((a.at + a.len) / 24.0) - 3, py(n.rowAt(y) - 3), n.stepW * 3, 0); a = v.clip().notes[0]; assertEquals(len + 72, a.len); assertEquals(192, a.at);
    // Next note is as long as the last one
    tapAt(px(0.5), y); assertEquals(2, count()); assertEquals(len + 72, at(0, key).len); wait(400);
    // Double tap deletes
    ev(0, px(1), y); wait(30); ev(1, px(1), y); wait(60); ev(0, px(1), y); wait(30); ev(1, px(1), y); wait(300); draw(); assertEquals(1, count());
    s.undo(); draw(); assertEquals(2, count()); wait(400);
    // Select with a box, copy, octave, delete
    tap(N, NotesScreen.CHIP, NotesScreen.C_SELECT, 0); drag(px(0.1), y + n.rowH * 2.2f, n.stepW * 13, -n.rowH * 7); assertEquals(2, n.sel.size()); shot("notes_roll_select");
    int k0 = n.sel.get(0).key; tap(N, NotesScreen.CHIP, NotesScreen.C_COPY, 0); assertEquals(4, count()); v.u.scroll("notes chips selected").to(200, 0); draw();
    tap(N, NotesScreen.CHIP, NotesScreen.C_UP, 0); assertEquals(k0 + 12, n.sel.get(0).key); draw(); shot("notes_roll_octave");
    v.u.scroll("notes chips selected").to(0, 0); draw(); tap(N, NotesScreen.CHIP, NotesScreen.C_DELETE, 0); assertEquals(2, count()); wait(5000);
    tap(N, NotesScreen.CHIP, NotesScreen.C_SELECT, 0); assertFalse(n.selecting);
    // Holding an empty place draws a box, and adds nothing
    ev(0, px(12.5), n.gb - 20); wait(600); ev(2, px(12.4), n.gb - 40); ev(1, px(12.4), n.gb - 40); wait(300); draw(); assertEquals(2, count());
    ev(0, px(12.5), n.gb - 20); wait(600); ev(1, px(12.5), n.gb - 20); wait(300); draw(); assertEquals(2, count());
    // Pan and pinch
    float sy = n.sy; drag(px(10.5), n.gb - 60, 0, -50); assertTrue(n.sy > sy + 30); assertEquals(2, count());
    float seen = n.cols; pinch(); assertTrue(n.cols < seen); assertEquals(2, count());
    // All keys, hold a note
    v.u.scroll("notes chips").to(400, 0); draw(); tap(N, NotesScreen.CHIP, NotesScreen.C_KEYS, 0); assertTrue(n.allKeys); n.shown(); shot("notes_roll_all");
    n.seen = 16; draw(); a = v.clip().notes[0]; int row = 0; for (int i = 0; i < n.rows.length; i++) if (n.rows[i] == a.key) row = i; n.sy = row * n.rowH - 80; n.sx = 0; draw();
    ev(0, px(a.at / 24.0 + .4), py(row)); wait(600); ev(1, px(a.at / 24.0 + .4), py(row)); wait(300); draw(); assertTrue(v.topSheet() instanceof NoteSheet);
    tap(NoteSheet.class, 2, 3, 0); assertEquals(4, v.clip().notes[0].of); shot("notes_sheet_note"); slide(NoteSheet.class, 0, -60); assertTrue(v.clip().notes[0].vel < 80);
    v.closeSheet(); v.project().scenes[v.scene].chords = new Project.Chord[0]; n.allKeys = false; s.project.scale = 0; draw(); draw(); shot("notes_roll_nochords");
  }

  void pinch() { float d = v.getResources().getDisplayMetrics().density, x = (n.gl + n.gr) / 2, y = (n.gt + n.gb) / 2; long t = android.os.SystemClock.uptimeMillis();
    two(android.view.MotionEvent.ACTION_DOWN, t, 1, x - 30, x + 30, y, d); two(android.view.MotionEvent.ACTION_POINTER_DOWN | 1 << 8, t, 2, x - 30, x + 30, y, d);
    for (int i = 1; i < 12; i++) { wait(10); two(android.view.MotionEvent.ACTION_MOVE, t, 2, x - 30 - i * 4, x + 30 + i * 4, y, d); }
    two(android.view.MotionEvent.ACTION_POINTER_UP | 1 << 8, t, 2, x - 74, x + 74, y, d); two(android.view.MotionEvent.ACTION_UP, t, 1, x - 74, x + 74, y, d); wait(300); draw(); }
  void two(int act, long t, int cnt, float xa, float xb, float y, float d) {
    android.view.MotionEvent.PointerProperties[] p = {new android.view.MotionEvent.PointerProperties(), new android.view.MotionEvent.PointerProperties()}; p[0].id = 0; p[1].id = 1;
    android.view.MotionEvent.PointerCoords[] c = {new android.view.MotionEvent.PointerCoords(), new android.view.MotionEvent.PointerCoords()}; c[0].x = xa * d; c[1].x = xb * d; c[0].y = c[1].y = y * d;
    android.view.MotionEvent e = android.view.MotionEvent.obtain(t, android.os.SystemClock.uptimeMillis(), act, cnt, p, c, 0, 0, 1, 1, 0, 0, 0, 0); v.dispatchTouchEvent(e); e.recycle(); }

  @Test public void lanes() throws Exception {
    open(true, Project.BASS); int cut = Params.FILTER + Params.F_CUTOFF;
    tap(N, NotesScreen.LANE_PICK, 0, 0); shot("notes_sheet_lanes"); tap(NotesLaneSheet.class, 2, 1, 0); shot("notes_sheet_lanes_filter"); tap(NotesLaneSheet.class, 1, cut, 0); assertEquals(cut, n.lane);
    v.clip().dropLane(cut); draw(); shot("notes_lane_empty");
    ev(0, px(0.5), n.lb - 6); for (int i = 0; i <= 20; i++) { wait(8); ev(2, px(0.5 + i * .7), n.lb - 6 - i * 2.4f); } draw(); shot("notes_lane_draw"); ev(1, px(14.5), n.lt + 10); wait(300); draw();
    Project.Lane l = v.clip().lane(cut); assertNotNull(l); for (int i = 1; i <= 14; i++) assertTrue("step " + i, l.v[i] >= l.v[i - 1]); assertTrue(Float.isNaN(l.v[15]));
    tap(N, NotesScreen.LANE_SMOOTH, 0, 0); assertTrue(v.clip().lane(cut).smooth); shot("notes_lane_smooth");
    tap(N, NotesScreen.LANE_CLEAR, 0, 0); assertNull(v.clip().lane(cut)); s.undo(); draw(); assertNotNull(v.clip().lane(cut));
    float y = (n.lt + n.lb) / 2; ev(0, px(3.5), y); wait(30); ev(1, px(3.5), y); wait(50); ev(0, px(3.5), y); wait(30); ev(1, px(3.5), y); wait(300); draw(); assertTrue(Float.isNaN(v.clip().lane(cut).v[3]));
    tap(N, NotesScreen.LANE_OPEN, 0, 0); shot("notes_lane_closed"); assertEquals(n.lt, n.lb, 0); n.showLane(Params.VOLUME); draw(); assertTrue(n.lb > n.lt);
    role(Project.DRUMS); n.showLane(Params.pad(2, Params.P_FILTER)); draw(); assertTrue(n.lane >= Params.PAD); role(Project.BASS); assertEquals(-1, n.lane);
  }

  @Test public void tools() throws Exception {
    open(true, Project.BASS); Class<?> t = NotesToolsSheet.class;
    tap(N, NotesScreen.TOOLS, 0, 0); shot("notes_tools"); slide(t, 0, 30); assertTrue(n.feel.energy > .6f);
    String was = s.project.save(); tap(t, 2, 0, 0); assertNotEquals(was, s.project.save()); s.undo(); draw(); assertEquals(was, s.project.save()); wait(5000);
    tap(t, 3, 0, 0); assertNotEquals(was, s.project.save()); wait(5000); v.u.scroll("tools 0").to(0, 300); draw(); shot("notes_tools_b"); tap(t, 5, 0, 0); assertEquals(16, v.clip().steps); assertTrue(count() > 4); wait(5000);
    v.u.scroll("tools 0").to(0, 1000); draw(); tap(t, 6, 0, 0); wait(5000);
    tap(t, 1, 1, 0); shot("notes_tools_length"); int st = v.clip().steps; tap(t, 8, 0, 0); assertEquals(st * 2, v.clip().steps); tap(t, 7, 0, 0); assertEquals(st, v.clip().steps); tap(t, 9, -1, 0); assertEquals(st - 1, v.clip().steps);
    int notes = count(); slide(t, 10, -80); assertTrue(v.clip().steps < st); s.undo(); draw(); assertEquals(st - 1, v.clip().steps); tap(t, 12, 1, 0); tap(t, 12, -1, 0); assertEquals(notes, count());
    tap(t, 10, 0, 0); tap(ChoiceSheet.class, 1, 5, 0); assertEquals(5, v.clip().speed);
    tap(t, 1, 2, 0); shot("notes_tools_notes"); tap(t, 13, 4, 0); assertEquals(48, n.snap); tap(t, 14, 0, 0); for (Project.Note x : v.clip().notes) if (x.at < v.clip().steps * 24) assertEquals(0, x.at % 48); wait(5000);
    v.u.scroll("tools 2").to(0, 1000); draw(); shot("notes_tools_notes2"); int k = v.clip().notes[0].key; tap(t, 16, 1, 0); assertEquals(k + 12, v.clip().notes[0].key); tap(t, 17, 0, 0); assertFalse(v.clip().follow);
    tap(t, 18, 0, 0); assertEquals(0, count()); s.undo(); assertTrue(count() > 0); v.closeSheets(); n.snap = 24;
    // Nothing there
    v.track().clips[v.scene] = null; draw(); shot("notes_empty"); tap(N, NotesScreen.MAKE, 0, 0); assertTrue(count() > 0); wait(5000);
    role(Project.DRUMS); v.track().clips[v.scene] = null; draw(); shot("notes_empty_drums"); tap(N, NotesScreen.BEAT, 0, 0);
    for (int i = 0; i < 8; i++) { Ui.Hit h = need(NotesBeatSheet.class, 1, i % 4 == 0 ? 0 : i % 4 == 2 ? 1 : 2, 0); ev(0, cx(h), cy(h)); wait(40); ev(1, cx(h), cy(h)); wait(230); } shot("notes_tapbeat");
    tap(NotesBeatSheet.class, 2, 0, 0); assertEquals(8, count()); for (int i = 0; i < 8; i++) assertEquals(i * 48, v.clip().notes[i].at);
  }

  void states(String p) throws Exception {
    role(Project.DRUMS); shot(p + "_drums"); role(Project.CHORDS); shot(p + "_roll"); role(Project.BASS); n.showLane(Params.FILTER + 1); Project.Lane l = v.clip().need(n.lane); l.smooth = true; for (int i = 0; i < 128; i++) l.v[i] = .5f + .3f * (float) Math.sin(i * .4); shot(p + "_lane");
    v.open(new NotesToolsSheet(0)); shot(p + "_tools"); v.closeSheet(); v.open(new NoteSheet(new ArrayList<Project.Note>(Arrays.asList(v.clip().notes[0])))); shot(p + "_note"); v.closeSheet();
    role(Project.DRUMS); v.open(new NotesPadSheet(1)); shot(p + "_pad"); v.closeSheet(); v.track().clips[v.scene] = null; draw(); shot(p + "_empty"); }
  @Test public void light() throws Exception { open(false, Project.DRUMS); states("notes_light"); }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void wide() throws Exception { open(true, Project.DRUMS); states("notes_wide"); role(Project.CHORDS); n.laneOpen = false; shot("notes_wide_closed"); }
  @Test @Config(qualifiers = "w320dp-h568dp-port-xhdpi") public void small() throws Exception { open(true, Project.DRUMS); states("notes_small"); }
  @Test @Config(qualifiers = "w800dp-h1200dp-port-xhdpi") public void tablet() throws Exception { open(false, Project.DRUMS); states("notes_tablet"); }
}
