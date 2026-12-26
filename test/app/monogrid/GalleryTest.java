package app.monogrid;
import static org.junit.Assert.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

/** Takes the screenshots of the project page. tools/gallery.js frames them. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class GalleryTest extends Phone {
  void song(int style, int seed, int theme) throws Exception { launch(); theme(theme); s.create(Styles.make(style, seed)); s.setFlag("wallpaper", false); draw(); wait(5000); v.select(1, 3); v.setPlaying(true); run(3.4); draw(); }
  /** Lets the music go on a little, so meters and playheads show it. */
  void take(String n) throws Exception { run(.35); wait(400); run(.05); shot("g_" + n); }

  void pages(String n) throws Exception {
    take(n + "song"); tab(StudioView.TRACK); take(n + "bass"); v.select(0, 3); take(n + "drums");
    tab(StudioView.SOUND); v.select(1, 3); draw(); take(n + "sound"); ((SoundScreen) v.pages[StudioView.SOUND]).show(1); draw(); take(n + "osc"); ((SoundScreen) v.pages[StudioView.SOUND]).show(6); draw(); take(n + "fx"); tab(StudioView.NOTES); take(n + "notes");
    tab(StudioView.MIX); take(n + "mix"); ((MixScreen) v.pages[StudioView.MIX]).mode = 2; take(n + "balance"); ((MixScreen) v.pages[StudioView.MIX]).mode = 1; take(n + "master");
    tab(StudioView.SONG); v.setSong(true); ((SongScreen) v.pages[0]).view = 1; run(18); draw(); take(n + "timeline"); tab(StudioView.PLAY); v.select(2, 3); take(n + "play");
  }
  @Test public void synthwave() throws Exception { song(3, 5, 2); pages("wave_"); v.open(new NewSongSheet()); take("styles"); }
  @Test public void techno() throws Exception { song(0, 8, 2); pages("tech_"); }
  @Test public void light() throws Exception { song(6, 4, 1); pages("light_"); }
  @Test public void tour() throws Exception { song(3, 5, 2); v.startTour(); take("tour1"); for (int i = 0; i < 2; i++) tap(Tour.class, Tour.NEXT, 0, 0); take("tour2"); v.endTour(); v.open(new HelpSheet("song")); take("help"); v.closeSheets(); v.open(new LessonsSheet()); take("lessons"); v.closeSheets(); v.open(new LessonSheet(4)); run(1); take("lesson"); }
  @Test public void stage() throws Exception { song(3, 5, 2); Stage g = new Stage(); v.fill(g); for (int i = 0; i < 5; i++) { g.pick(i); for (int k = 0; k < 40; k++) { run(.03); wait(30); draw(); } shot("g_stage" + i); } }
  @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi") public void wide() throws Exception { song(3, 5, 2); take("wide_song"); tab(StudioView.TRACK); take("wide_track"); }
  /** Song, Track and Mix in every theme, dark and light. */
  @Test public void themes() throws Exception {
    song(3, 5, 2);
    for (int i = 1; i <= Look.THEMES.length; i++) for (int d = 2; d > 0; d--) {
      s.prefs.edit().putInt("colours", i).putInt("theme", d).commit(); v.colours(); String n = "theme" + i + (d == 2 ? "d" : "l") + "_";
      tab(StudioView.SONG); take(n + "song"); tab(StudioView.TRACK); take(n + "track"); tab(StudioView.MIX); take(n + "mix");
    }
    s.prefs.edit().putInt("colours", 1).putInt("theme", 2).commit(); v.colours(); v.open(new ColourSheet()); take("colours");
  }
  /** A sound of the song recorded, and the page of connections. */
  @Test public void connect() throws Exception {
    song(3, 5, 2); v.open(new RecordSheet(-1)); take("record");
    Samples.Take t = Tape.note(s.copy(), v.track, 48, 2); t.name = "Bass C3"; t.root = 48; int id = s.library.add(t);
    v.closeSheets(); v.open(new TrimSheet(id, t, -1)); take("trim"); v.closeSheets(); v.open(new ConnectSheet()); take("connect");
  }
  @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi") public void tablet() throws Exception { song(3, 5, 2); take("tablet_song"); tab(StudioView.TRACK); take("tablet_track"); }
  @Test @Config(qualifiers = "w673dp-h841dp-port-xhdpi") public void fold() throws Exception { song(3, 5, 2); take("fold_song"); tab(StudioView.TRACK); take("fold_track"); }
  /** The icon's shapes, read by Android's own path reader: five notes, all inside the area no launcher cuts off. */
  @Test public void icon() throws Exception {
    java.lang.reflect.Method read = Class.forName("android.util.PathParser").getMethod("createPathFromPathData", String.class);
    for (String name : new String[] {"icon", "icon_mono"}) {
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("pathData=\"([^\"]+)\"").matcher(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("res/drawable/" + name + ".xml")), "UTF-8"));
      int n = 0;
      while (m.find()) {
        android.graphics.RectF b = new android.graphics.RectF(); ((android.graphics.Path) read.invoke(null, m.group(1))).computeBounds(b, true); n++;
        assertTrue(b.width() > 8 && b.height() > 18);
        for (float x : new float[] {b.left, b.right}) for (float y : new float[] {b.top, b.bottom}) assertTrue(Math.hypot(x - 54, y - 54) < 36);
      }
      assertEquals(5, n);
    }
  }
}
