package app.monogrid;

import static org.junit.Assert.*;

import android.net.Uri;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** MIDI, clocks and files, with made-up devices. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class LinkTest extends Phone {
  void settle() throws Exception { for (int i = 0; i < 4; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(60); } draw(); }

  static byte[] b(int... x) { byte[] r = new byte[x.length]; for (int i = 0; i < r.length; i++) r[i] = (byte) x[i]; return r; }

  @Test public void parser() {
    final StringBuilder o = new StringBuilder();
    MidiParser p = new MidiParser(new MidiParser.Listener() {
      public void note(int c, int k, int v, long at) { o.append("n" + c + "," + k + "," + v + " "); }
      public void control(int c, int n, int v) { o.append("c" + c + "," + n + "," + v + " "); }
      public void bend(int c, int a) { o.append("b" + a + " "); }
      public void clock(long at) { o.append("k "); } public void start() { o.append("S "); } public void resume() { o.append("R "); } public void stop() { o.append("X "); }
      public void position(int s) { o.append("p" + s + " "); } });
    byte[] m = b(0x90, 60, 100, 62, 0xF8, 90, 60, 0, 0xF0, 1, 2, 0xF8, 3, 0xF7, 5, 6, 0xC1, 4, 0xB2, 7, 127, 0xE0, 0, 64, 0xE0, 127, 127, 0xF2, 1, 1, 0xFA, 0xFB, 0xFC, 0x81, 60, 9);
    String want = "n0,60,100 k n0,62,90 n0,60,0 k c2,7,127 b0 b8191 p129 S R X n1,60,0 ";
    p.take(m, 0, m.length, 0); assertEquals(want, o.toString());
    o.setLength(0); for (int i = 0; i < m.length; i++) p.take(m, i, 1, 0); assertEquals(want, o.toString());
    Random r = new Random(1); byte[] junk = new byte[100000]; r.nextBytes(junk); p.take(junk, 0, junk.length, 0); p.take(junk, -5, 1 << 30, 0);
  }

  @Test public void clockTempo() {
    Random r = new Random(2); double t = 1e9; MidiClock c = new MidiClock(); c.place(0);
    for (int i = 0; i < 96; i++) { c.tick((long) (t + r.nextGaussian() * 1e6), true); t += 60e9 / 137 / 24; }
    assertEquals(137, c.tempo(), .7); assertEquals(95 * 16 / 4, c.position() / 1, 95 * 16); assertEquals(95 * MidiClock.STEP, c.position(), 0);
    assertFalse(c.silent((long) t)); assertTrue(c.silent((long) t + 2000000000L));
  }

  @Test public void outAndFollow() throws Exception {
    Wavetables.prepare(); Project p = Styles.make(3, 5); Samples.need(p); Engine e = new Engine(p, 1); e.launchScene(1); Engine.Outbox o = e.outbox = new Engine.Outbox();
    float[] f = new float[128]; e.start(); long[] m = new long[5]; int clocks = 0, starts = 0, stops = 0; long first = -1, last = 0; int[] on = new int[Project.MAX_TRACKS], off = new int[Project.MAX_TRACKS];
    Map<Long, Integer> open = new HashMap<>(); long before = 0;
    int blocks = (int) (8 * 48000 / 64); for (int i = 0; i < blocks + 200; i++) { if (i == blocks) e.stop(); e.render(f, 64); while (o.next(m)) {
      if (m[1] == 1) { if (first < 0) first = m[0]; last = m[0]; clocks++; } else if (m[1] == 2) starts++; else if (m[1] == 3) stops++; else if (m[1] == 0) {
        int t = (int) m[2]; if (m[3] < 0) { for (Iterator<Long> it = open.keySet().iterator(); it.hasNext(); ) if (it.next() >> 8 == t) it.remove(); continue; }
        assertTrue(m[4] >= 0 && m[4] < 128 && m[3] < 128); if (p.tracks[t].drums()) { assertTrue(m[4] > 0); on[t]++; } else { long k = t << 8 | m[3]; Integer n = open.get(k); if (m[4] > 0) { on[t]++; open.put(k, n == null ? 1 : n + 1); } else if (n != null) { if (n == 1) open.remove(k); else open.put(k, n - 1); } } } } }
    assertEquals(1, starts); assertEquals(1, stops); assertEquals(p.bpm, (clocks - 1) * 60.0 / 24 / ((last - first) / 48000.0), .05);
    int sounding = 0; for (int n : on) if (n > 0) sounding++; assertTrue(sounding > 2); assertTrue("hanging " + open, open.isEmpty());
    // The tempo of another device, and a place to start from.
    e.outbox = null; e.follow = 90; e.startTick = 200; e.start(); long from = e.framesRendered(); for (int i = 0; i < 1500; i++) e.render(f, 64);
    assertEquals(200 + 1500 * 64 / 48000.0 * 90 / 60 * 96, e.tickAt(e.framesRendered()), 3);
    // Sync pulse: two a beat on the left.
    e.live = true; e.pulse = 2; e.stop(); e.start(); int ups = 0; float was = 0; for (int i = 0; i < 48000 * 4 / 64; i++) { e.render(f, 64); for (int k = 0; k < 64; k++) { if (f[2 * k] > .5f && was <= .5f) ups++; was = f[2 * k]; } } assertEquals(12, ups, 1);
  }

  @Test public void devicePlays() throws Exception {
    launch(); MidiLink l = v.midi; assertNotNull(l); v.select(1, -1); MidiLink.In in = l.new In(); long now = System.nanoTime();
    int t = 1; in.onSend(b(0x90, 60, 127), 0, 3, now); run(.2); assertTrue(s.engine.peakL[t] + s.engine.peakR[t] > .001f); in.onSend(b(0x80, 60, 0), 0, 3, now); wait(30); draw();
    for (int i = 0; i < 128; i++) { in.onSend(b(0xB0, i, 90), 0, 3, now); wait(5); } draw(); assertEquals(90 / 127f, s.project.tracks[t].p[Params.VOLUME], .01);
    s.undo();
    // A knob is chosen for a control, also one of the master.
    l.learn(new StudioView.Pick() { public void picked(int i) { v.midi.assign(i, MidiLink.MASTER + Params.M_DRIVE); } }); in.onSend(b(0xB0, 21, 5), 0, 3, now); wait(10); assertEquals(21, l.knob(MidiLink.MASTER + Params.M_DRIVE)); in.onSend(b(0xB0, 21, 127), 0, 3, now); wait(10); assertEquals(1, s.project.master[Params.M_DRIVE], 0);
    // Pedal and channels.
    s.setFlag(MidiLink.CHANNELS, true); l.settings(); in.onSend(b(0x99, 36, 100, 38, 100, 42, 80, 51, 80), 0, 9, now); run(.05); in.onSend(b(0x9F, 60, 100), 0, 3, now); in.onSend(b(0xB1, 64, 127, 0x91, 64, 100, 0x81, 64, 0, 0xB1, 64, 0), 0, 12, now); run(.1); wait(20); draw();
    // A device leads.
    s.setFlag(MidiLink.CLOCK_IN, true); l.settings(); now = System.nanoTime(); for (int i = 0; i < 60; i++) in.onSend(b(0xF8), 0, 1, now - (long) ((60 - i) * 60e9 / 100 / 24));
    assertEquals(100, l.following(), 1); draw(); in.onSend(b(0xF2, 32, 0, 0xFB), 0, 4, now); wait(30); s.engine.render(new float[128], 64); assertTrue(v.playing()); assertEquals(32 * Project.TICKS, s.engine.tickAt(s.engine.framesRendered()), 6); shot("link_follow"); in.onSend(b(0xFC), 0, 1, now); wait(30); assertFalse(v.playing());
    l.sleep(true); in.onSend(b(0xFA), 0, 1, now); wait(30); assertFalse(v.playing());
  }

  @Test public void sheet() throws Exception {
    launch(); v.open(new MoreSheet()); wait(300); draw(); shot("link_more"); tap(MoreSheet.class, 1, 1, 0); assertTrue(v.topSheet() instanceof ConnectSheet); shot("link_sheet");
    v.midi.door(new android.media.midi.MidiReceiver() { public void onSend(byte[] m, int o, int c, long at) {} }); wait(50);
    for (int i = 1; i < 5; i++) tap(ConnectSheet.class, i, 0, 0);
    assertTrue(s.flag(MidiLink.NOTES_OUT, false)); assertTrue(s.flag(MidiLink.CLOCK_OUT, false)); assertFalse(s.flag(MidiLink.CLOCK_IN, false)); shot("link_sheet_on");
    tap(ConnectSheet.class, 5, 0, 0); shot("link_pulse"); tap(ChoiceSheet.class, 1, 2, 0); assertEquals(2, s.engine.pulse); s.engine.pulse = 0;
    v.u.scroll("sheet Connections").to(0, 2000); draw(); shot("link_sheet_end"); v.open(new HelpSheet("connect")); wait(300); shot("link_help"); v.open(new HelpSheet("record")); wait(300); shot("rec_help"); v.closeSheets(); v.midi.door(null);
    v.open(new ExportSheet()); wait(300); shot("link_export"); tap(ExportSheet.class, 3, 4, 0); shot("link_export_song"); v.closeSheets(); v.open(new SongsSheet()); wait(300); shot("link_songs"); v.closeSheets();
    v.midi.door(new android.media.midi.MidiReceiver() { public void onSend(byte[] m, int o, int c, long at) {} }); wait(50); v.open(new ControlSheet(1, Params.VOLUME)); wait(300); shot("link_knob"); v.closeSheets();
  }

  static Samples.Take tone(double hz) { float[] x = new float[24000]; for (int i = 0; i < x.length; i++) x[i] = (float) Math.sin(i * 2 * Math.PI * hz / 48000) * .5f; return new Samples.Take("Tone " + hz, x, null); }

  @Test public void songFile() throws Exception {
    launch(); int a = s.library.add(tone(300)), c = s.library.add(tone(500)); assertTrue(a > 0 && c > 0);
    Project p = s.copy(); int d = 0; while (!p.tracks[d].drums()) d++; int t = 0; while (p.tracks[t].drums()) t++;
    p.tracks[d].p[Params.pad(3, Params.P_SOUND)] = a; p.tracks[t].p[Params.REC + Params.R_SOUND] = c; String uid = s.library.find(c).uid;
    ByteArrayOutputStream o = new ByteArrayOutputStream(); SongFile.write(p, s.library, o); byte[] z = o.toByteArray();
    // Back on the same phone: nothing is stored twice.
    Project q = SongFile.any(new ByteArrayInputStream(z), s.library); assertEquals(p.save(), q.save()); assertEquals(2, s.library.list().size());
    // On another phone the numbers differ, and still fit.
    File dir = new File(s.context.getCacheDir(), "other"); Library other = new Library(dir); other.add(tone(100)); other.add(tone(200)); other.add(tone(250));
    q = SongFile.any(new ByteArrayInputStream(z), other); assertEquals(5, other.list().size()); assertEquals(uid, other.find(Samples.of(q.tracks[t])).uid); assertNotEquals(c, Samples.of(q.tracks[t])); assertEquals("Tone 300.0", other.find(Drums.on(q.tracks[d], 3)).name);
    // Through the app.
    Uri u = Uri.parse("content://test/one"); Shadows.shadowOf(s.context.getContentResolver()).registerInputStream(u, new ByteArrayInputStream(z)); s.save(); settle(); int songs = s.songs().size(); Imports.open(v, u, "application/octet-stream"); settle(); assertEquals(songs + 1, s.songs().size()); shot("link_opened");
    Imports.open(v, Uri.parse("file:///etc/hosts"), "audio/midi"); settle(); assertEquals(songs + 1, s.songs().size());
    // Broken files end in a message, never in a crash.
    Random r = new Random(4); int fine = 0; for (int i = 0; i < 300; i++) { byte[] x = z.clone(); if (i % 3 == 0) x = Arrays.copyOf(x, r.nextInt(x.length)); else for (int k = 0; k < 1 + i % 9; k++) x[r.nextInt(Math.min(x.length, i % 2 == 0 ? 400 : x.length))] = (byte) r.nextInt(); try { SongFile.any(new ByteArrayInputStream(x), other); fine++; } catch (IOException e) { } } System.out.println("read anyway: " + fine);
    byte[] x = p.save().getBytes("UTF-8"); for (int i = 0; i < 400; i++) { byte[] y = x.clone(); for (int k = 0; k < 1 + i % 5; k++) y[r.nextInt(y.length)] = (byte) (32 + r.nextInt(90)); try { Project w = SongFile.any(new ByteArrayInputStream(y), other); Engine e = new Engine(w, 1); e.launchScene(0); e.start(); for (int k = 0; k < 20; k++) e.render(new float[256], 128); } catch (IOException e) { } }
  }

  @Test public void midiFile() throws Exception {
    launch(); for (int st = 0; st < Styles.NAMES.length; st += 3) { Project p = Styles.make(st, 9); byte[] m = Midi.write(p, -1); Project q = MidiFile.read(m); assertEquals(p.bpm, q.bpm); if (Math.abs(q.songBars() - p.songBars()) > 1 || missing(p, q) > 5) for (int i = 0; i < p.tracks.length; i++) { System.out.println(p.tracks[i].name + " drums " + p.tracks[i].drums() + " song " + p.tracks[i].song.length); for (int c = 0; c < 16; c++) if (p.tracks[i].clips[c] != null) System.out.print(p.tracks[i].clips[c].steps + "/" + p.tracks[i].clips[c].speed + "/" + p.tracks[i].clips[c].notes.length + " "); System.out.println(); } System.out.println(p.songBars() + " " + q.songBars()); for (Project.Track k : q.tracks) { int n = 0; for (Project.Clip c : k.clips) if (c != null) n++; System.out.println(k.name + " clips " + n + " blocks " + k.song.length); } assertTrue(q.tracks.length >= 2); assertTrue(Math.abs(q.songBars() - p.songBars()) <= 1); q = Project.load(q.save());
      int notes = 0; for (Project.Track k : q.tracks) for (Project.Clip c : k.clips) if (c != null) notes += c.notes.length; assertTrue(notes > 20); System.out.println(Styles.NAMES[st] + " " + p.tracks.length + " to " + q.tracks.length + " tracks, bars " + p.songBars() + " " + q.songBars() + ", key " + p.key + " " + q.key + ", missing " + missing(p, q)); }
    byte[] m = Midi.write(Styles.make(3, 9), -1); Uri u = Uri.parse("content://test/two"); Shadows.shadowOf(s.context.getContentResolver()).registerInputStream(u, new ByteArrayInputStream(m)); Imports.open(v, u, "audio/midi"); settle(); assertEquals(MidiFile.TITLE, s.project.title); shot("link_midi_song"); ((SongScreen) v.pages[0]).view = SongScreen.TIMELINE; draw(); shot("link_midi_timeline");
    Random r = new Random(5); for (int i = 0; i < 3000; i++) { byte[] x = m.clone(); if (i % 4 == 0) x = Arrays.copyOf(x, r.nextInt(x.length)); else for (int k = 0; k < 1 + i % 20; k++) x[r.nextInt(Math.min(x.length, i % 3 == 0 ? 60 : x.length))] = (byte) r.nextInt(); try { MidiFile.read(x).save(); } catch (IOException e) { } }
  }

  /** Notes of the song that the read one does not play at the same time and pitch, in percent. */
  static int missing(Project p, Project q) { Set<String> a = heard(p), b = heard(q); int n = 0; for (String x : a) if (!b.contains(x)) n++; return 100 * n / Math.max(1, a.size()); }
  static Set<String> heard(Project p) { Set<String> r = new HashSet<>(); for (Project.Track k : p.tracks) if (!k.drums()) for (Project.Block b : k.song) { Project.Clip c = k.clips[b.scene]; if (c == null) continue; for (int at = 0; at < b.bars * Project.BAR; at += c.steps * Project.TICKS) for (Project.Note n : c.notes) if (n.chance >= 100 && at + n.at < b.bars * Project.BAR) r.add((b.bar * Project.BAR + at + n.at) + ":" + n.key); } return r; }

  @Test public void exports() throws Exception {
    launch(); Project p = s.copy(); final long[] n = {0}; assertTrue(Wav.render(p, 1, 1, -1, new Wav.Sink() { public void write(float[] x, int k) { n[0] += k; } }, null)); assertTrue(n[0] > 48000 * 3);
    ByteArrayOutputStream o = new ByteArrayOutputStream(); assertTrue(Wav.write(p, 1, 1, -1, o, null)); assertEquals(44 + n[0] * 6, o.size()); Samples.Take t = Wav.read(new ByteArrayInputStream(o.toByteArray())); assertEquals(n[0], t.l.length);
  }
}
