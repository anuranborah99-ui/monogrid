package app.monogrid;
import static org.junit.Assert.*;
import android.content.*; import android.net.Uri; import java.util.*;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*;

/** Reviews, reports and the last crash: what is written, and that it only goes to the project's own page. */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class FeedbackTest extends Phone {
  Uri sent() { Intent i = Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity(); assertNotNull(i); assertEquals(Intent.ACTION_VIEW, i.getAction()); Uri u = i.getData(); assertEquals("https", u.getScheme()); assertEquals("github.com", u.getHost()); assertTrue(u.getPath().startsWith("/anuranborah99-ui/monogrid/")); return u; }
  /** Every field in a link exists in the form it opens. */
  void fits(Uri u) throws Exception { String form = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(".github/ISSUE_TEMPLATE/" + u.getQueryParameter("template"))), "UTF-8"); for (String q : u.getQueryParameterNames()) if (!q.equals("template")) assertTrue(q, form.contains("id: " + q + "\n")); }

  @Test public void sheets() throws Exception {
    launch(); theme(2); v.open(new MoreSheet()); wait(300); draw(); shot("fb_more"); tap(MoreSheet.class, 1, 6, 0); shot("fb_sheet");
    tap(FeedbackSheet.class, 2, 4, 0); Uri u = sent(); assertEquals("review.yml", u.getQueryParameter("template")); assertEquals("4 of 5", u.getQueryParameter("stars")); fits(u);
    tap(FeedbackSheet.class, 1, 2, 0); assertEquals("idea.yml", sent().getQueryParameter("template")); tap(FeedbackSheet.class, 1, 3, 0); assertTrue(sent().getPath().endsWith("/releases"));
    tap(FeedbackSheet.class, 1, 0, 0); assertEquals("Something does not work", v.topSheet().title()); shot("fb_trouble"); v.closeSheet();
    tap(FeedbackSheet.class, 1, 1, 0); shot("fb_report"); assertNull(find(ReportSheet.class, 1, 0, 0));
    tap(ReportSheet.class, 2, 0, 0); u = sent(); assertNull(u.getQueryParameter("crash")); assertEquals(Feedback.version(v.getContext()), u.getQueryParameter("version")); assertTrue(u.getQueryParameter("window").startsWith("360 x 780")); fits(u);
    tap(ReportSheet.class, 3, 0, 0); String c = v.getContext().getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString(); assertTrue(c.startsWith("Monogrid 4"));
  }
  @Test public void crash() throws Exception {
    launch(); Context c = v.getContext(); assertNull(Feedback.crash(c));
    Thread.UncaughtExceptionHandler h = Thread.getDefaultUncaughtExceptionHandler(); Feedback.watch(c); assertSame(h, Thread.getDefaultUncaughtExceptionHandler());
    Feedback.keep(c, "audio", new RuntimeException("My secret song.json", new IllegalStateException("/storage/private")));
    String t = Feedback.crash(c); assertTrue(t.contains("java.lang.RuntimeException\n") && t.contains("Caused by java.lang.IllegalStateException") && t.contains("FeedbackTest.crash")); assertFalse(t.contains("secret")); assertFalse(t.contains("private"));
    assertTrue(Feedback.problem(v, true).length() < 8000);
    Feedback.ask(v); shot("fb_ask"); v.open(new ReportSheet()); wait(300); draw(); shot("fb_crash"); String full = Feedback.problem(v, true); assertTrue(full.contains("&crash="));
    tap(ReportSheet.class, 1, 0, 0); tap(ReportSheet.class, 2, 0, 0); assertNull(sent().getQueryParameter("crash")); tap(ReportSheet.class, 1, 0, 0); tap(ReportSheet.class, 2, 0, 0); Uri u = sent(); assertTrue(u.getQueryParameter("crash").contains("RuntimeException")); fits(u);
    v.u.scroll("sheet Report a problem").to(0, 3000); draw(); Feedback.forget(c); assertNull(Feedback.crash(c));
  }
}
