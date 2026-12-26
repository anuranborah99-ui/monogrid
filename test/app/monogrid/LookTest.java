package app.monogrid;
import static org.junit.Assert.*;
import android.graphics.Color;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;

/** Material's contrast rules for every colour the app grows: 4.5 for text, 3 for pictures and controls. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 36)
public class LookTest {
  static void need(double want, int a, int b, String what) { double c = Look.contrast(a, b); if (c < want) bad.add(what + String.format(" %.2f %08X on %08X", c, a, b)); }
  static final java.util.List<String> bad = new java.util.ArrayList<>();

  @Test public void contrast() {
    Look k = new Look();
    int[] seeds = java.util.Arrays.copyOf(Styles.COLOURS, Styles.COLOURS.length + 4);
    seeds[seeds.length - 4] = 0xFF0000FF; seeds[seeds.length - 3] = 0xFFFFFF00; seeds[seeds.length - 2] = 0xFF00FF00; seeds[seeds.length - 1] = 0xFF777777;
    for (int w = 0; w < seeds.length + Look.THEMES.length; w++) for (int d = 0; d < 2; d++) {
      String n; if (w < seeds.length) { k.set(seeds[w], d == 0); n = String.format("%08X ", seeds[w]); } else { k.theme(w - seeds.length, d == 0); n = Look.THEMES[w - seeds.length]; } n += d == 0 ? " dark " : " light ";
      need(4.5, k.on, k.highest, n + "on"); need(4.5, k.soft, k.high, n + "soft"); need(4.5, k.onSecond, k.second, n + "second"); need(4.5, k.onPrimary, k.primary, n + "primary"); need(4.5, k.primary, k.surface, n + "primary text"); need(4.5, k.onPrimaryBox, k.primaryBox, n + "primary box"); need(4.5, k.faint, k.low, n + "faint");
      for (int i = 0; i < 12; i++) {
        String m = n + "track " + i + " ";
        need(4.5, k.onTrack(i), k.track(i), m + "text on colour"); need(4.5, k.onTrackBox(i), k.trackBox(i), m + "text on box"); need(3, k.track(i), k.surface, m + "on page"); need(3, k.track(i), k.trackBox(i), m + "notes on box"); need(4.5, k.soft, k.tint(k.surface, i, .42f), m + "text on row");
      }
    }
    for (String x : bad) System.out.println(x);
    assertTrue(bad.size() + " too weak, such as " + (bad.isEmpty() ? "" : bad.get(0)), bad.isEmpty());
  }
  /** Every pair of tracks can be told apart. */
  @Test public void different() {
    Look k = new Look();
    for (int w = -1; w < Look.THEMES.length; w++) for (int d = 0; d < 2; d++) { if (w < 0) k.set(0xFF6C63B0, d == 0); else k.theme(w, d == 0);
      for (int i = 0; i < 12; i++) for (int j = 0; j < i; j++) { int a = k.track(i), b = k.track(j); double x = Math.hypot(Math.hypot(Color.red(a) - Color.red(b), Color.green(a) - Color.green(b)), Color.blue(a) - Color.blue(b)); assertTrue(w + " " + d + ": " + i + " and " + j + " " + x, x > 35); } }
  }
}
