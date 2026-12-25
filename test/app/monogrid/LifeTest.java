package app.monogrid;

import static org.junit.Assert.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class LifeTest extends Phone {
  void settle() throws Exception { for (int i = 0; i < 4; i++) { s.work.submit(new Runnable() { public void run() {} }).get(); wait(60); } draw(); }
  StudioView view(MainActivity a) { return (StudioView) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0); }
  Object get(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  org.robolectric.shadows.ShadowApplication app() { return Shadows.shadowOf(RuntimeEnvironment.getApplication()); }
  void play() { s.setFlag(Background.FLAG, true); v.setPlaying(true); assertTrue(s.engine.isPlaying()); while (app().getNextStoppedService() != null) { } while (app().getNextStartedService() != null) { } }

  /** Relaunch: start and stop of the service inside one message of the screen thread. */
  @Test public void relaunchCrash() throws Exception {
    launch(); play();
    ctl.recreate();
    Intent a = app().getNextStartedService(), b = app().getNextStoppedService();
    System.out.println("started " + a + " stopped " + b);
    assertFalse("service started and stopped before it could run", a != null && b != null);
  }

  @Test public void relaunchLosesEdit() throws Exception {
    launch(); settle(); int lost = 0;
    for (int i = 0; i < 8; i++) {
      v = view(ctl.get()); s = v.s; s.snapshot(); s.project.title = "Edit " + i; s.touched();
      ctl.recreate();
      if (!view(ctl.get()).s.project.title.equals("Edit " + i)) lost++;
    }
    System.out.println("lost idle " + lost + " of 8"); int busy = 0;
    v = view(ctl.get()); s = v.s; s.project.title = "Busy"; s.touched();
    s.work.execute(new Runnable() { public void run() { try { Thread.sleep(500); } catch (InterruptedException e) { } } });
    ctl.recreate(); String t = view(ctl.get()).s.project.title; System.out.println("busy: " + t);
    assertEquals(0, lost); assertEquals("Busy", t);
  }

  @Test public void silentButStillThere() throws Exception {
    launch(); play(); ctl.pause().stop(); assertNotNull(app().getNextStartedService()); Background.up = true; assertTrue(s.engine.isPlaying());
    RuntimeEnvironment.getApplication().sendBroadcast(new Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); wait(2500);
    System.out.println("playing " + s.engine.isPlaying() + " midi " + v.midi.connected() + " listening " + get(ctl.get(), "listening"));
    assertFalse(s.engine.isPlaying());
    assertNotNull("service and notification stay for silence", app().getNextStoppedService());
  }

  @Test public void focusLoss() throws Exception {
    launch(); play(); ctl.pause().stop(); assertNotNull(app().getNextStartedService()); Background.up = true;
    org.robolectric.shadows.ShadowAudioManager m = Shadows.shadowOf(RuntimeEnvironment.getApplication().getSystemService(AudioManager.class));
    java.lang.reflect.Method q = AudioFocusRequest.class.getMethod("getOnAudioFocusChangeListener"); AudioFocusRequest r = (AudioFocusRequest) get(ctl.get(), "focus");
    ((AudioManager.OnAudioFocusChangeListener) q.invoke(r)).onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS); wait(2500);
    assertFalse(s.engine.isPlaying()); assertNotNull("service stays", app().getNextStoppedService());
  }

  @Test public void historyImportsAgain() throws Exception {
    launch(); byte[] z = Midi.write(s.project, -1); Uri u = Uri.parse("content://test/a"); 
    Shadows.shadowOf(s.context.getContentResolver()).registerInputStream(u, new ByteArrayInputStream(z));
    s.save(); settle(); int n = s.songs().size();
    Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "audio/midi").addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY | Intent.FLAG_ACTIVITY_NEW_TASK);
    ctl.pause().stop().destroy();
    ctl = Robolectric.buildActivity(MainActivity.class, i).setup(); v = view(ctl.get()); s = v.s; settle();
    assertEquals(n, s.songs().size());
  }

  @Test public void restoredSongPlaysNewVoice() throws Exception {
    launch(); int a = s.library.add(LinkTone.tone(300)); int t = 0; while (s.project.tracks[t].drums()) t++;
    s.project.tracks[t].p[Params.REC + Params.R_SOUND] = a; s.save(); settle();
    // A new phone from the cloud: everything but samples/.
    File d = new File(s.context.getFilesDir(), "samples"); for (File f : d.listFiles()) f.delete();
    Session fresh = new Session(s.context); assertNull(fresh.library.find(a));
    Samples.Take voice = LinkTone.tone(900); voice.name = "Microphone"; int b = fresh.library.add(voice);
    System.out.println("old " + a + " new " + b + " song uses new: " + Samples.uses(fresh.project, b));
    assertFalse("the old song plays the new recording", Samples.uses(fresh.project, b));
  }

  @Test public void micEndsOnStop() throws Exception {
    launch(); final int[] c = new int[2];
    Mic.instead = new Mic() { boolean open() { c[0]++; return true; } int read(float[] x, int n) { try { Thread.sleep(n / 48); } catch (InterruptedException e) { } for (int i = 0; i < n; i++) x[i] = .2f; return n; } void close() { c[1]++; } };
    Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
    v.open(new RecordSheet(-1)); wait(300); draw(); s.setFlag(Background.FLAG, true);
    ((RecordSheet) v.topSheet()).tap(RecordSheet.MIC, 0, 0, 0, 0); Thread.sleep(300); assertEquals(1, c[0]); assertEquals(0, c[1]);
    ctl.pause().stop(); wait(100); Thread.sleep(300); System.out.println("window " + v.getWindowVisibility() + " closed " + c[1]);
    int stopped = c[1]; ctl.destroy(); Thread.sleep(300); System.out.println("after destroy closed " + c[1]); Mic.instead = null; assertEquals(1, c[1]); assertEquals(1, stopped);
  }

  @Test public void songEndsInBackground() throws Exception {
    launch(); s.engine.song = true; play(); ctl.pause().stop(); assertNotNull(app().getNextStartedService()); Background.up = true;
    java.lang.reflect.Method m = Engine.class.getDeclaredMethod("finish"); m.setAccessible(true); m.invoke(s.engine);
    System.out.println("bars " + s.project.songBars() + " playing " + s.engine.isPlaying()); wait(5000);
    assertFalse(s.engine.isPlaying()); assertNotNull("service stays after the end", app().getNextStoppedService());
  }
  static final class LinkTone { static Samples.Take tone(double hz) { float[] x = new float[24000]; for (int i = 0; i < x.length; i++) x[i] = (float) Math.sin(i * 2 * Math.PI * hz / 48000) * .5f; return new Samples.Take("Tone " + hz, x, null); } }
}
