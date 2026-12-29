package app.monogrid;
import static org.junit.Assert.*;
import android.content.*; import android.database.Cursor; import android.net.Uri; import android.os.ParcelFileDescriptor;
import java.io.*; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.Robolectric; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*; import org.robolectric.shadows.ShadowContentResolver;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class MixTest extends Phone {
  static final Class<?> MIX = MixScreen.class;
  static final String SMALL = "w320dp-h568dp-port-xhdpi", LAND = "w780dp-h360dp-land-xxhdpi", TABLET = "w800dp-h1200dp-port-hdpi";

  /** Stands in for the phone's media library. */
  public static class Media extends ContentProvider {
    static final Map<Integer, File> files = new TreeMap<>(); static final Map<Integer, String> names = new TreeMap<>(); static int n;
    public boolean onCreate() { return true; }
    public Uri insert(Uri u, ContentValues v) { int id = ++n; try { files.put(id, File.createTempFile("media", ".bin")); } catch (IOException e) { throw new RuntimeException(e); } names.put(id, v.getAsString("_display_name")); return ContentUris.withAppendedId(u, id); }
    public ParcelFileDescriptor openFile(Uri u, String m) throws FileNotFoundException { return ParcelFileDescriptor.open(files.get((int) ContentUris.parseId(u)), ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_TRUNCATE); }
    public int delete(Uri u, String s, String[] a) { files.remove((int) ContentUris.parseId(u)); return 1; }
    public int update(Uri u, ContentValues v, String s, String[] a) { return 1; }
    public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    public String getType(Uri u) { return null; }
  }

  void begin(int theme) throws Exception { launch(); while (v.closeSheet()) {} s.setFlag("welcomed3", true); theme(theme); s.save(); }
  /** Sheets need a moment to slide in. */
  @Override Ui.Hit need(Class<?> c, int id, int a, int b) { wait(260); return super.need(c, id, a, b); }
  void settle() throws Exception { for (int i = 0; i < 2; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(50); } }
  float p(int t, int k) { return s.project.tracks[t].p[k]; }
  int files() { int n = 0; for (File f : s.context.getFilesDir().listFiles()) if (f.getName().startsWith("song-") && f.getName().endsWith(".json")) n++; return n; }

  @Test public void mixing() throws Exception {
    begin(2); tab(4); assertEquals("mix", v.pages[4].help());
    v.setPlaying(true); run(3); shot("mix_tracks");
    float was = p(0, Params.VOLUME); turn(0, Params.VOLUME, 0, 60); assertTrue(p(0, Params.VOLUME) < was - 0.1f); s.undo(); assertEquals(was, p(0, Params.VOLUME), 1e-3);
    float pan = p(1, Params.PAN); turn(1, Params.PAN, 0, -40); assertTrue(p(1, Params.PAN) > pan + 0.1f);
    float echo = p(1, Params.SEND_DELAY); turn(1, Params.SEND_DELAY, 0, -40); assertTrue(p(1, Params.SEND_DELAY) > echo);
    tap(MIX, 2, 1, 0); float duck = p(1, Params.DUCK); turn(1, Params.DUCK, 0, -40); assertTrue(p(1, Params.DUCK) > duck); turn(1, Params.SWEEP, 0, 40); assertTrue(p(1, Params.SWEEP) < 0.45f);
    tap(MIX, 2, 2, 0); turn(1, Params.WIDTH, 0, -40); assertTrue(p(1, Params.WIDTH) > 0.6f);
    tap(MIX, 4, 0, 0); assertTrue(s.project.tracks[0].mute); run(1); tap(MIX, 5, 2, 0); assertTrue(s.project.tracks[2].solo); tap(MIX, 3, 2, 0); assertEquals(2, v.track); shot("mix_solo");
    assertFalse(s.project.audible(1)); s.undo(); assertFalse(s.project.tracks[2].solo); tap(MIX, 4, 0, 0); assertFalse(s.project.tracks[0].mute);
    hold(MIX, 3, 1, 0); android.app.AlertDialog d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d); d.dismiss();
    while (s.project.addTrack(Project.MELODY) != null) {} float x = v.u.scroll("mix").x; Ui.Hit h = need(MIX, 3, 3, 0); drag(cx(h), cy(h), -150, 0); wait(300); assertTrue(v.u.scroll("mix").x > x + 80); shot("mix_many");
  }
  @Test public void master() throws Exception {
    begin(2); tab(4); tap(MIX, 1, 1, 0); v.setPlaying(true); run(3); for (int i = 0; i < 40; i++) draw(); shot("mix_master");
    for (int id = 0; id < Params.MASTER_COUNT; id++) { float was = s.project.master[id]; Ui.Hit h = need(null, -2, id, -1); int dir = StudioView.part(-1, id, was) > 0.5f ? 1 : -1; drag(cx(h), cy(h), 0, dir * 50); assertNotEquals("" + id, was, s.project.master[id], 1e-3); s.undo(); assertEquals(was, s.project.master[id], 1e-3); }
    turn(-1, Params.M_FILTER, 0, 60); hold(null, -2, Params.M_GLUE, -1); assertTrue(v.topSheet() instanceof ControlSheet); shot("mix_explain");
  }
  @Test public void balance() throws Exception {
    begin(2); tab(4); tap(MIX, 1, 2, 0); v.setPlaying(true); run(3); shot("mix_balance");
    float pan = p(3, Params.PAN), vol = p(3, Params.VOLUME); drag(MIX, 6, 3, 0, 70, 60); assertTrue(p(3, Params.PAN) > pan + 0.05f); assertTrue(p(3, Params.VOLUME) > vol + 0.08f); assertEquals(3, v.track); shot("mix_balance_drag");
    s.undo(); assertEquals(pan, p(3, Params.PAN), 1e-3); assertEquals(vol, p(3, Params.VOLUME), 1e-3);
    String before = s.project.save(); tap(MIX, 7, 0, 0); assertEquals(0.80f, p(0, Params.VOLUME), 0.001); assertTrue(p(1, Params.VOLUME) > p(2, Params.VOLUME)); tap(MIX, 8, 0, 0); assertTrue(p(2, Params.SEND_REVERB) > 0.3f); assertEquals(0.5f, p(0, Params.PAN), 0.001); shot("mix_balance_even");
    s.undo(); s.undo(); assertEquals(before, s.project.save());
    v.select(0, -1); drag(MIX, 6, 0, 0, -400, -900); assertEquals(0, p(0, Params.PAN), 0.02); assertEquals(0, p(0, Params.VOLUME), 0.02);
  }
  @Test public void songs() throws Exception {
    begin(2); String first = s.file, title = s.project.title; settle(); int n = files();
    v.open(new SongsSheet()); shot("songs_first"); tap(SongsSheet.class, 1, 0, 0); assertTrue(v.topSheet() instanceof NewSongSheet); shot("songs_new");
    tap(NewSongSheet.class, 1, 0, 0); assertEquals(0, s.project.style); assertTrue(v.playing()); String own = s.file; assertNotEquals(first, own); run(2); shot("songs_audition");
    tap(NewSongSheet.class, 1, 5, 0); assertEquals(5, s.project.style); String a = s.project.title + s.project.save().hashCode(); tap(NewSongSheet.class, 1, 5, 0); assertNotEquals(a, s.project.title + s.project.save().hashCode());
    tap(NewSongSheet.class, 2, 0, 0); tap(NewSongSheet.class, 6, 0, 0); run(1); assertTrue(s.engine.outL > 0.001f); assertEquals(own, s.file); settle(); assertEquals(n + 1, files());
    tap(NewSongSheet.class, 7, 0, 0); assertNull(v.topSheet()); assertEquals(own, s.file);
    v.open(new SongsSheet()); settle(); shot("songs_list"); assertNotNull(find(SongsSheet.class, 3, 0, 0)); tap(SongsSheet.class, 3, 0, 0); assertEquals(first, s.file); assertEquals(title, s.project.title);
    v.open(new SongsSheet()); settle(); tap(SongsSheet.class, 4, 0, 0); shot("songs_choice"); tap(ChoiceSheet.class, 1, 2, 0); assertTrue(v.topSheet() instanceof DeleteSheet); shot("songs_delete"); tap(DeleteSheet.class, 1, 0, 0); settle(); assertEquals(n + 1, files());
    tap(SongsSheet.class, 4, 0, 0); tap(ChoiceSheet.class, 1, 2, 0); tap(DeleteSheet.class, 2, 0, 0); settle(); assertEquals(n, files()); assertNull(s.read(own));
    v.closeSheets(); v.open(new SongsSheet()); tap(SongsSheet.class, 5, 0, 0); assertTrue(s.project.title.endsWith("copy")); settle(); assertEquals(n + 1, files());
    // Walking away from a tried style offers the way back, and nothing is left behind.
    String copy = s.file; v.open(new NewSongSheet()); tap(NewSongSheet.class, 1, 1, 0); assertNotEquals(copy, s.file); v.closeSheet(); draw(); Ui.Hit back = need(null, 14, 0, 0); tapAt(cx(back), cy(back)); settle(); assertEquals(copy, s.file); assertEquals(n + 1, files());
    v.open(new NewSongSheet()); tap(NewSongSheet.class, 4, 0, 0); assertNull(v.topSheet()); assertEquals(2, s.project.tracks.length); assertNotNull(s.project.tracks[1].clips[0]); assertFalse(v.playing());
    v.open(new NewSongSheet()); tap(NewSongSheet.class, 3, 0, 0); assertTrue(v.topSheet() instanceof HumSheet);
    long now = System.currentTimeMillis(); assertEquals("just now", SongsSheet.ago(now, now)); assertEquals("5 minutes ago", SongsSheet.ago(now, now - 300000)); assertEquals("3 days ago", SongsSheet.ago(now, now - 3 * 86400000L));
  }
  void export() throws Exception { for (int i = 0; i < 1200 && s.exportProgress >= 0; i++) { Thread.sleep(100); wait(1); } assertEquals(-1, s.exportProgress, 0); draw(); }
  @Test public void exporting() throws Exception {
    begin(2); ShadowContentResolver.registerProviderInternal("media", Robolectric.buildContentProvider(Media.class).create("media").get()); s.project.bpm = 200; Class<?> x = ExportSheet.class;
    v.open(new MoreSheet()); shot("more"); tap(MoreSheet.class, 1, 0, 0); shot("export"); tap(x, 1, 1, 0); tap(x, 2, 0, 0); shot("export_scene");
    tap(x, 4, 0, 0); assertTrue(s.exportProgress >= 0); shot("export_run"); export(); shot("export_done"); assertEquals(s.exportMessage, 1, s.exported.size());
    File f = Media.files.get(Media.n); long frames = Math.round(s.project.sceneSteps(v.scene) * (double) Project.TICKS / Engine.perFrame(200)) + 48000 * 3; assertEquals(44 + frames * 6, f.length()); assertTrue(Media.names.get(Media.n).endsWith(".wav"));
    byte[] w = java.nio.file.Files.readAllBytes(f.toPath()); int top = 0; for (int i = 46; i < w.length; i += 3) top = Math.max(top, Math.abs(w[i])); assertTrue("loud enough: " + top, top > 25);
    tap(x, 7, 0, 0); tap(x, 3, 4, 0); tap(x, 4, 0, 0); export(); assertEquals(1, s.exported.size()); assertTrue(s.exportedSong); assertTrue(Media.names.get(Media.n).endsWith(".monogrid")); try (InputStream in = new FileInputStream(Media.files.get(Media.n))) { assertEquals(s.project.save(), SongFile.any(in, s.library).save()); }
    tap(x, 7, 0, 0); tap(x, 3, 3, 0); tap(x, 4, 0, 0); export(); assertFalse(s.exportedSong); byte[] m = java.nio.file.Files.readAllBytes(Media.files.get(Media.n).toPath()); assertEquals("MThd", new String(m, 0, 4)); assertTrue(m.length > 200);
    tap(x, 7, 0, 0); tap(x, 3, 2, 0); tap(x, 4, 0, 0); export(); assertTrue(s.exported.size() > 2); shot("export_stems");
    tap(x, 7, 0, 0); tap(x, 1, 0, 0); tap(x, 3, 0, 0); tap(x, 4, 0, 0); tap(x, 5, 0, 0); export(); assertEquals("Export cancelled", s.exportMessage); assertEquals(0, s.exported.size()); draw(); shot("export_cancel");
  }
  @Test public void settings() throws Exception {
    begin(2); Class<?> x = SettingsSheet.class; v.open(new SettingsSheet()); shot("settings"); tap(x, 1, 1, 0); assertFalse(v.look.dark); tap(x, 1, 2, 0); assertTrue(v.look.dark);
    s.prefs.edit().remove("colours").remove("wallpaper").commit(); v.colours(); assertEquals("starts with Graphite", 0, v.look.theme); s.setFlag("wallpaper", true); assertEquals("a choice made before stays", 0, v.own()); Class<?> c = ColourSheet.class; tap(x, 2, 0, 0); shot("settings_colours"); for (int i = 7; i >= 0; i--) { v.u.scroll("sheet Colours").to(0, i > 3 ? 900 : 0); draw(); Ui.Hit h = null; for (Ui.Hit q : v.u.hits) if (q.screen instanceof ColourSheet && q.id == 1 && q.a == i) h = q; assertNotNull(h); tapAt(cx(h), cy(h)); assertEquals(i, ColourSheet.now(v)); assertEquals(i - 2 < 0 ? -1 : i - 2, v.look.theme); }
    s.setFlag("wallpaper", false); v.closeSheet(); draw(); tap(x, 3, 0, 0); assertTrue(s.engine.click); tap(x, 3, 0, 0);
    tap(x, 4, 0, 0); shot("settings_snap"); tap(ChoiceSheet.class, 1, 0, 0); assertEquals(0, v.recorder.snap); tap(x, 5, 0, 0); tap(ChoiceSheet.class, 1, 1, 0); assertEquals(4, s.engine.launchSteps);
    v.recorder.snap = 24; s.engine.launchSteps = 16; SettingsSheet.restore(v); assertEquals(0, v.recorder.snap); assertEquals(4, s.engine.launchSteps);
    tap(x, 6, 0, 0); Class<?> t = SettingsSheet.TuningSheet.class; for (int i = 5; i >= 0; i--) { tap(t, 1, i, 0); assertEquals(i, SettingsSheet.tuning(s.project)); if (i == 1) shot("settings_tuning"); } s.undo(); assertEquals(1, SettingsSheet.tuning(s.project)); assertEquals(1, SettingsSheet.tuning(Project.load(s.project.save())));
    v.closeSheets(); v.open(new MoreSheet()); tap(MoreSheet.class, 1, 7, 0); assertTrue(v.topSheet() instanceof AboutSheet); shot("about"); v.closeSheets(); v.open(new MoreSheet()); tap(MoreSheet.class, 1, 4, 0); assertTrue(v.full instanceof Stage); v.closeSheet();
  }
  @Test public void help() throws Exception {
    begin(2); Map<String, Integer> seen = new HashMap<>();
    for (int k = -Params.MASTER_COUNT; k < Params.COUNT; k++) { int t = k < 0 ? -1 : 0, id = k < 0 ? k + Params.MASTER_COUNT : k; String x = Help.control(t, id); assertTrue(k + " " + x, x != null && x.length() > 25 && x.length() <= 220 && x.endsWith(".") && !x.contains("#") && !x.contains("!") && !x.contains("\u2014")); assertNull(k + " and " + seen.get(x) + ": " + x, seen.put(x, k)); }
    for (String key : new String[]{"tempo", "song", "timeline", "notes", "play", "sound", "mix", "export", "hum", "songs", "styles", "settings", "learn"}) { assertEquals(key, Help.topic(key)[0]); v.open(new HelpSheet(key)); draw(); v.closeSheet(); }
    for (String[] t : Help.TOPICS) { assertEquals(t[0], 1, t.length % 2); for (int i = 3; i < t.length; i++) assertTrue(!t[i].isEmpty() && !t[i].contains("!")); }
    v.open(new HelpTopics()); shot("help"); tap(HelpTopics.class, 1, 6, 0); shot("help_mix"); tap(HelpSheet.class, 1, 0, 0); assertTrue(v.topSheet() instanceof HelpTopics); assertEquals("start", Help.topic("nothing")[0]); v.open(new HelpSheet(null)); draw();
  }
  @Test public void lessons() throws Exception {
    begin(2); String home = s.file, was = s.project.save(); settle(); int n = files(); v.open(new LessonsSheet()); shot("lessons"); tap(LessonsSheet.class, 1, 0, 0); Class<?> x = LessonSheet.class; String own = s.file; assertNotEquals(home, own);
    for (int l = 0; l < Learn.NAMES.length; l++) {
      assertTrue(s.project.title, s.project.title.startsWith("Lesson: ")); assertTrue(v.playing());
      for (int g = 0; g < Learn.PAGES[l].length; g++) {
        Learn.Page q = Learn.PAGES[l][g]; run(1); draw();
        if (q.pair != null) { String a = s.project.save() + s.engine.song + s.engine.queuedOf(0); tap(x, 1, 1, 0); String b = s.project.save() + s.engine.song + s.engine.queuedOf(0); assertNotEquals(l + "/" + g, a, b); run(2.5); assertTrue(l + "/" + g + " silent", s.engine.outL > 0.004f); tap(x, 1, 0, 0); tap(x, 1, 1, 0); }
        if (q.row >= 0) { shot("lesson_" + l + g + "_empty"); for (int k : q.goal) tap(x, 2, k, 0); run(0.7); }
        if (q.role > -2) { int t = -1; if (q.role >= 0) t = find(null, -2, q.param, 1) != null ? 1 : find(null, -2, q.param, 2) != null ? 2 : 3; Ui.Hit h = need(null, -2, q.param, t); drag(cx(h), cy(h) + 8, -60, 0); s.undo(); }
        if (q.acts != null && l != 9) for (int k = q.acts.length - 1; k >= 0; k--) { String a = s.project.save() + s.engine.queuedOf(0); tap(x, 3, k, 0); if (l != 6) assertNotEquals(a, s.project.save()); }
        if (l == 9 && g == 1) { tap(x, 3, 3, 0); tap(x, 3, 1, 0); assertTrue(s.engine.song); run(3); } if (l == 9 && g == 2) { tap(x, 3, 0, 0); assertTrue(v.topSheet() instanceof ExportSheet); v.closeSheet(); }
        shot("lesson_" + l + g); if (g == 1) { tap(x, 4, 0, 0); tap(x, 5, 0, 0); }
        tap(x, 5, 0, 0);
      }
      assertTrue(Learn.done(v, l)); if (l == 0 || l >= 9) shot("lesson_end" + l); assertEquals(own, s.file); if (l < Learn.NAMES.length - 1) tap(x, 8 + 1, 0, 0);
    }
    tap(x, 7, 0, 0); settle(); assertNull(v.topSheet()); assertEquals(home, s.file); assertEquals(was, s.project.save()); assertEquals(n, files()); v.open(new LessonsSheet()); shot("lessons_done");
    tap(LessonsSheet.class, 1, 4, 0); v.closeSheet(); shot("lesson_left"); Ui.Hit back = need(null, 14, 0, 0); tapAt(cx(back), cy(back)); settle(); assertEquals(home, s.file); assertEquals(n, files());
  }
  @Test public void welcome() throws Exception {
    begin(2); s.setFlag("welcomed3", false); Learn.welcome(v); shot("welcome"); tap(WelcomeSheet.class, 1, 0, 0); assertTrue(v.topSheet() instanceof NewSongSheet); assertTrue(s.flag("welcomed3", false)); v.closeSheets();
    Learn.welcome(v); assertNull(v.topSheet()); v.open(new WelcomeSheet()); tap(WelcomeSheet.class, 1, 2, 0); assertNotNull(v.tour); v.endTour(); v.open(new WelcomeSheet()); tap(WelcomeSheet.class, 1, 1, 0); assertTrue(v.topSheet() instanceof HumSheet);
  }

  /** Every state in one shape and theme. */
  void tour(String n) throws Exception {
    Class<?> x = null; tab(4); v.setPlaying(true); run(3); shot(n + "_tracks"); tap(MIX, 1, 1, 0); shot(n + "_master"); tap(MIX, 1, 2, 0); shot(n + "_balance"); v.setPlaying(false);
    v.open(new SongsSheet()); shot(n + "_songs"); v.closeSheets(); NewSongSheet q = new NewSongSheet(); v.open(q); tap(NewSongSheet.class, 1, 3, 0); shot(n + "_new"); v.closeSheets(); wait(5000); v.open(new SongsSheet()); settle(); shot(n + "_songs2"); v.closeSheets(); v.setPlaying(false);
    Screen[] all = {new MoreSheet(), new ExportSheet(), new ConnectSheet(), new HelpSheet("connect"), new HelpSheet("record"), new ControlSheet(1, Params.VOLUME), new SettingsSheet(), new SettingsSheet.TuningSheet(), new AboutSheet(), new HelpTopics(), new HelpSheet("mix"), new LessonsSheet(), new WelcomeSheet(), new DeleteSheet("Velvet tunnel", null)};
    String[] names = {"more", "export", "connect", "help_connect", "help_record", "volume", "settings", "tuning", "about", "help", "help_mix", "lessons", "welcome", "delete"};
    for (int i = 0; i < all.length; i++) { v.open(all[i]); shot(n + "_" + names[i]); v.closeSheets(); }
    wait(5000); v.open(new LessonSheet(0)); tap(LessonSheet.class, 5, 0, 0); tap(LessonSheet.class, 2, 0, 0); shot(n + "_lesson0"); v.closeSheets(); wait(5000); v.open(new LessonSheet(4)); run(1); shot(n + "_lesson4"); v.closeSheets(); wait(5000); v.open(new LessonSheet(9)); tap(LessonSheet.class, 5, 0, 0); tap(LessonSheet.class, 3, 1, 0); shot(n + "_lesson9"); tap(LessonSheet.class, 5, 0, 0); tap(LessonSheet.class, 5, 0, 0); shot(n + "_lessonend");
  }
  @Test public void light() throws Exception { begin(1); tour("mixl"); }
  @Test @Config(qualifiers = SMALL) public void small() throws Exception { begin(2); tour("mixs"); }
  @Test @Config(qualifiers = LAND) public void land() throws Exception { begin(2); tour("mixw"); }
  @Test @Config(qualifiers = TABLET) public void tablet() throws Exception { begin(1); tour("mixt"); }
}
