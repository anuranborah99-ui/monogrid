package app.monogrid;
import static org.junit.Assert.*;
import android.net.Uri; import java.io.*; import java.util.*; import java.util.zip.*; import java.nio.charset.StandardCharsets;
import org.json.*; import org.junit.Test; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class FilesTest extends Phone {
  static void say(String x) { System.out.println(x); }
  void go() throws Exception { launch(); s.engine.pool = null; }
  void settle() throws Exception { for (int i = 0; i < 4; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(60); } }
  static String top(Throwable t) { StringBuilder b = new StringBuilder(t.toString()); if (b.length() > 160) b.setLength(160); int n = 0; for (StackTraceElement e : t.getStackTrace()) if (e.getClassName().startsWith("app.monogrid") && n++ < 4) b.append(" < ").append(e.getFileName()).append(":").append(e.getLineNumber()); return b.toString(); }
  static JSONObject song() throws Exception { Project p = Styles.make(3, 5); return new JSONObject(p.save()); }
  /** Uses a song everywhere. Returns what went wrong. */
  String use(Project p, boolean deep) {
    String at = "bring"; v.closeSheets(); long t0 = System.nanoTime(); StringBuilder slow = new StringBuilder();
    try { SongsSheet.bring(v, p, null, false); settle();
      Class<?>[] sheets = {ExportSheet.class, SongsSheet.class, MoreSheet.class, TempoSheet.class};
      for (int pg = 0; pg < StudioView.PAGES; pg++) for (int view = 0; view < (pg == 0 ? 2 : 1); view++) { at = "page" + pg + "/" + view; if (pg == 0) ((SongScreen) v.pages[0]).view = view; v.go(pg); wait(400); for (int t = 0; t < (deep ? p.tracks.length : 1); t++) { v.select(t, -1); long a = System.nanoTime(); draw(); long ms = (System.nanoTime() - a) / 1000000; if (ms > 700) slow.append(" slow " + at + " " + ms + "ms"); } }
      if (deep) { Screen[] l = {new ExportSheet(), new SongsSheet(), new RecordSheet(-1), new SceneSheet(0), new ClipSheet(0, 0), new ChordSheet(0), new TrackSheet(0)}; for (Screen q : l) { at = q.getClass().getSimpleName(); v.open(q); wait(300); draw(); v.closeSheets(); wait(300); } }
      for (int m = 0; m < 2; m++) { at = "play" + m; Engine g = new Engine(p, 3); g.adopt(p, 0); g.song = m == 1; g.start(); long pa = System.nanoTime(); for (int k = 0; k < 150; k++) { float[] f = new float[256]; float pk = g.render(f, 128); for (float x : f) if (x != x) throw new RuntimeException("NaN sound"); } if (System.nanoTime() - pa > 2e9) slow.append(" slow " + at + " " + (System.nanoTime() - pa) / 1000000); draw(); }
      at = "midi"; long a = System.nanoTime(); Midi.write(p, -1); Midi.write(p, 0); long ms = (System.nanoTime() - a) / 1000000; if (ms > 1000) slow.append(" slow midi " + ms);
      at = "save"; a = System.nanoTime(); String x = p.save(); String y = Project.load(x).save(); ms = (System.nanoTime() - a) / 1000000; if (ms > 1000) slow.append(" slow save " + ms); if (!x.equals(y)) slow.append(" NOT STABLE");
      Engine e = new Engine(p, 1); at = "silent"; e.launchScene(0); e.start(); float top = 0; for (int k = 0; k < 400; k++) top = Math.max(top, e.render(new float[256], 128)); if (top < 1e-4) slow.append(" SILENT"); 
    } catch (Throwable t) { return at + ": " + top(t) + slow; } finally { say("   took " + (System.nanoTime() - t0) / 1000000 + " ms"); }
    return slow.length() == 0 ? null : slow.toString();
  }
  void tryIt(String name, JSONObject o) { tryIt(name, o.toString()); }
  void tryIt(String name, String o) { try { String r; Project p; try { p = SongFile.any(new ByteArrayInputStream(o.getBytes("UTF-8")), s.library); } catch (IOException e) { say(name + ": refused " + e.getCause()); return; } catch (Throwable t) { say(name + ": READ " + top(t)); return; } r = use(p, true); say(name + ": " + (r == null ? "fine" : r)); s.project = Styles.make(1, 1); v.closeSheets(); s.engine.adopt(s.project, 0); v.select(0, 0); } catch (Throwable t) { say(name + ": HARNESS " + top(t)); } }

  @Test public void odd() throws Exception { go(); JSONObject o;
    tryIt("plain", song());
    o = song(); o.put("tracks", new JSONArray()); tryIt("no tracks", o);
    o = song(); { JSONArray q = new JSONArray(); for (int i = 0; i < 12; i++) q.put("NaN"); o.put("tuning", q); } tryIt("nan tuning", o);
    o = song(); JSONArray n = new JSONArray(); for (int i = 0; i < 16; i++) n.put("NaN"); o.put("master", n); tryIt("nan master", o);
    o = song(); for (int t = 0; t < o.getJSONArray("tracks").length(); t++) { n = new JSONArray(); for (int i = 0; i < 400; i++) n.put("NaN"); o.getJSONArray("tracks").getJSONObject(t).getJSONObject("sound").put("p", n); } tryIt("nan sound", o);
    o = song(); for (int t = 0; t < o.getJSONArray("tracks").length(); t++) { n = new JSONArray(); for (int i = 0; i < 400; i++) n.put("NaN"); o.getJSONArray("tracks").getJSONObject(t).put("mix", n); } tryIt("nan mix", o);
    o = song(); for (int t = 0; t < o.getJSONArray("tracks").length(); t++) { n = new JSONArray(); for (int i = 0; i < 400; i++) n.put("NaN"); o.getJSONArray("tracks").getJSONObject(t).getJSONObject("sound").put("pads", n); } tryIt("nan pads", o);
    for (double big : new double[]{1e30, 3, -7}) for (int t = -5; t < 3; t += 1) { o = song(); JSONArray cv = new JSONArray(); int count = t < 0 ? Params.MASTER_COUNT : Params.COUNT; for (int p = 0; p < count; p++) { JSONArray w = new JSONArray(); for (int i = 0; i < 40; i++) w.put(big); cv.put(new JSONObject().put("t", t).put("p", p).put("v", w)); } o.put("curves", cv); tryIt("curves " + big + " t" + t, o); if (t == -5) t = -2; }
  }
  @Test public void odd2() throws Exception { go(); JSONObject o; JSONArray n;
    for (int shift : new int[]{Integer.MAX_VALUE, 1 << 30, 5600000, 400000}) { o = song(); for (int t = 0; t < o.getJSONArray("tracks").length(); t++) { o.getJSONArray("tracks").getJSONObject(t).put("song", new JSONArray().put(0).put(8).put(0).put(shift)); } tryIt("shift " + shift, o); }
  }
  @Test public void chords() throws Exception { go(); JSONObject o; JSONArray n;
    o = song(); n = new JSONArray(); for (int i = 0; i < 5000; i++) n.put(1).put(1).put(64); for (int i = 0; i < 16; i++) o.getJSONArray("scenes").getJSONObject(i).put("chords", n); tryIt("5000 chords", o);
  }
  @Test public void marks() throws Exception { go(); JSONObject o; JSONArray n;
    o = song(); n = new JSONArray(); for (int i = 0; i < 3000; i++) n.put(new JSONObject().put("bar", i * 77777 - 5).put("name", "Mark " + i)); o.put("marks", n); tryIt("marks", o);
  }
  @Test public void odd3() throws Exception { go(); JSONObject o; JSONArray n;
    char[] c = new char[5000]; Arrays.fill(c, 'W'); o = song(); o.put("title", new String(c)); tryIt("long title", o);
    o = song(); o.getJSONArray("tracks").getJSONObject(1).put("name", new String(c)); tryIt("long track", o);
    o = song(); o.getJSONArray("tracks").getJSONObject(1).getJSONObject("sound").put("patch", new String(c)).put("macros", new JSONArray().put(new String(c))); tryIt("long patch", o);
    o = song(); o.put("title", ""); tryIt("empty title", o);
    c = new char[2000000]; Arrays.fill(c, '['); tryIt("nested", "{\"v\":4,\"x\":" + new String(c)); }

  void hand(byte[] z, String type) throws Exception { Uri u = Uri.parse("content://test/" + System.nanoTime()); Shadows.shadowOf(s.context.getContentResolver()).registerInputStream(u, new ByteArrayInputStream(z)); Imports.open(v, u, type); settle(); }
  @Test public void brick() throws Exception { launch(); s.engine.pool = null; JSONObject o = song(); o.put("tracks", new JSONArray()); String a = "ok";
    try { hand(o.toString().getBytes("UTF-8"), "application/octet-stream"); draw(); } catch (Throwable t) { a = top(t); } say("import no tracks: " + a); s.work.submit(new Runnable() { public void run() {} }).get(); wait(50);
    say("open is now " + s.prefs.getString("open", "") + " tracks " + s.project.tracks.length); bmp = null; a = "ok"; try { launch(); for (int i = 0; i < 6; i++) { tab(i); wait(300); } } catch (Throwable t) { a = top(t); } say("next start: " + a); }
  static Samples.Take tone(double hz) { float[] x = new float[24000]; for (int i = 0; i < x.length; i++) x[i] = (float) Math.sin(i * 2 * Math.PI * hz / 48000) * .5f; return new Samples.Take("Tone " + hz, x, null); }
  static byte[] zip(Object... x) throws Exception { ByteArrayOutputStream o = new ByteArrayOutputStream(); ZipOutputStream z = new ZipOutputStream(o); for (int i = 0; i < x.length; i += 2) { z.putNextEntry(new ZipEntry((String) x[i])); z.write((byte[]) x[i + 1]); } z.finish(); return o.toByteArray(); }
  static byte[] wav(int frames, int seed) throws Exception { Samples.Take t = new Samples.Take("x", new float[frames], null); Random r = new Random(seed); for (int i = 0; i < frames; i++) t.l[i] = r.nextFloat() - .5f; ByteArrayOutputStream o = new ByteArrayOutputStream(); Wav.write(t, o); return o.toByteArray(); }
  static byte[] silence(int sec) throws Exception { ByteArrayOutputStream o = new ByteArrayOutputStream(); Wav.write(new Samples.Take("x", new float[48000 * sec], new float[48000 * sec]), o); return o.toByteArray(); }
  static long size(File f) { long n = 0; File[] l = f.listFiles(); if (l != null) for (File x : l) n += size(x); return n + f.length(); }
  @Test public void leftBehind() throws Exception { launch(); File dir = new File(s.context.getFilesDir(), "samples"); List<Object> l = new ArrayList<>(); byte[] w = silence(60);
    for (int i = 0; i < 12; i++) { l.add((500 + i) + ".wav"); l.add(w); } l.add("song.json"); l.add("{broken".getBytes()); byte[] z = zip(l.toArray()); long t0 = System.nanoTime();
    hand(z, "application/octet-stream"); say("file " + z.length + " bytes, refused, left " + s.library.list().size() + " recordings, " + size(dir) + " bytes, " + (System.nanoTime() - t0) / 1000000 + " ms, songs " + s.songs().size());
    // numbers used up
    l.clear(); w = wav(100, 1); for (int i = 0; i < 193; i++) { l.add((500 + i) + ".wav"); l.add(w); } l.add("song.json"); l.add("{broken".getBytes()); z = zip(l.toArray()); int k = 0; for (; k < 60; k++) { try { SongFile.any(new ByteArrayInputStream(z), s.library); } catch (IOException e) { } if (s.library.add(new Samples.Take("mine", new float[1000], null)) == 0) break; }
    say("after " + (k + 1) + " files of " + z.length + " bytes no recording can be made any more: " + s.library.add(new Samples.Take("mine", new float[1000], null))); List<Library.Item> it = new ArrayList<>(s.library.list()); for (Library.Item i : it) s.library.remove(i.id); s.library.tidy(); say("after deleting all " + it.size() + ": " + s.library.add(new Samples.Take("mine", new float[1000], null))); }
  @Test public void nested() throws Exception { launch(); final Throwable[] e = {null}; Thread t = new Thread() { public void run() { char[] c = new char[2000000]; Arrays.fill(c, '['); try { SongFile.any(new ByteArrayInputStream(("{\"v\":4,\"x\":" + new String(c)).getBytes()), s.library); } catch (Throwable x) { e[0] = x; } } }; t.start(); t.join(); say("nested: " + e[0].getClass()); }
  @Test public void roundTrips() throws Exception { launch(); for (int st = 0; st < Styles.NAMES.length; st++) { Project p = Styles.make(st, 77); int id = s.library.add(tone(100 + st)); for (Project.Track t : p.tracks) if (t.drums()) t.p[Params.pad(2, 0)] = id; else { t.p[Params.REC] = id; t.p[Params.REC + 1] = .33f; } ByteArrayOutputStream o = new ByteArrayOutputStream(); SongFile.write(p, s.library, o); Project q = SongFile.any(new ByteArrayInputStream(o.toByteArray()), s.library); if (!p.save().equals(q.save())) say(Styles.NAMES[st] + " differs"); }
    say("round trips done, library " + s.library.list().size());
    // Changed after the export
    Samples.Take a = tone(440); a.root = 69; int id = s.library.add(a); Project p = Styles.make(1, 1); for (Project.Track t : p.tracks) if (!t.drums()) t.p[Params.REC] = id; ByteArrayOutputStream o = new ByteArrayOutputStream(); SongFile.write(p, s.library, o); Samples.Take b = s.library.read(id); b.start = 9000; b.root = 50; Samples.reverse(b); s.library.change(id, b, true); Project q = SongFile.any(new ByteArrayInputStream(o.toByteArray()), s.library); int now = 0; for (Project.Track t : q.tracks) if (!t.drums()) now = Samples.of(t); Samples.Take c = s.library.read(now); say("backup had root 69 start 0; after import id " + id + "->" + now + " root " + c.root + " start " + c.start + " end " + c.end);
    // Taken out of the list, still in the song
    s.library.remove(id); o = new ByteArrayOutputStream(); SongFile.write(q, s.library, o); int n = s.library.list().size(); SongFile.any(new ByteArrayInputStream(o.toByteArray()), s.library); SongFile.any(new ByteArrayInputStream(o.toByteArray()), s.library); say("removed one imported twice: " + (s.library.list().size() - n) + " new"); }
  @Test public void loudWav() throws Exception { launch(); ByteArrayOutputStream o = new ByteArrayOutputStream(); java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + 48000 * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.put("RIFF".getBytes()).putInt(36 + 192000).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 3).putShort((short) 1).putInt(48000).putInt(192000).putShort((short) 4).putShort((short) 32).put("data".getBytes()).putInt(192000); for (int i = 0; i < 48000; i++) b.putFloat((float) Math.sin(i * .05) * 4);
    Samples.Take t = Wav.read(new ByteArrayInputStream(b.array())); int id = s.library.add(t); Samples.Take u = s.library.read(id); float m = 0, n = 0; int flat = 0; for (int i = 0; i < 48000; i++) { m = Math.max(m, Math.abs(t.l[i])); n = Math.max(n, Math.abs(u.l[i])); if (Math.abs(u.l[i]) > .999f) flat++; } say("float wav peak " + m + " in memory, kept as " + n + ", clipped samples " + flat + " of 48000"); }
  @Test public void midiCut() throws Exception { byte[] trk = {0, (byte) 0x90, 60, 100, 48, (byte) 0x80, 60, 0, 0, (byte) 0x90, 62, 100, 48, (byte) 0x80, 62, 0, 0, (byte) 0x90}; ByteArrayOutputStream o = new ByteArrayOutputStream(); DataOutputStream d = new DataOutputStream(o); d.writeInt(0x4D546864); d.writeInt(6); d.writeShort(0); d.writeShort(1); d.writeShort(96); d.writeInt(0x4D54726B); d.writeInt(1000); d.write(trk); String r = "read"; try { MidiFile.read(o.toByteArray()); } catch (Throwable t) { r = top(t); } say("cut MIDI file with two whole notes: " + r);
    o = new ByteArrayOutputStream(); d = new DataOutputStream(o); byte[] t2 = {0, (byte) 0x90, 60, 100, (byte) 0xff, (byte) 0xff, (byte) 0xff, 127, (byte) 0x80, 60, 0, 0, (byte) 0xff, 0x2f, 0}; d.writeInt(0x4D546864); d.writeInt(6); d.writeShort(0); d.writeShort(1); d.writeShort(1); d.writeInt(0x4D54726B); d.writeInt(t2.length); d.write(t2); Project p = MidiFile.read(o.toByteArray()); say("note length " + p.tracks[0].clips[0].notes[0].len); launch(); s.engine.pool = null; say("negative note: " + use(p, true)); }
}
