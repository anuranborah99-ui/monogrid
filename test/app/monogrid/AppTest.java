package app.monogrid;
import static org.junit.Assert.*;
import android.app.Activity; import android.graphics.*; import android.os.SystemClock; import android.view.*;
import java.io.*; import java.util.*; import java.util.concurrent.TimeUnit;
import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*; import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class AppTest {
  ActivityController<MainActivity> ctl; GrooveView v; Session s; Bitmap bmp;
  void launch() throws Exception {
    ctl = Robolectric.buildActivity(MainActivity.class).setup();
    v = (GrooveView) ((ViewGroup) ctl.get().findViewById(android.R.id.content)).getChildAt(0);
    java.lang.reflect.Field f = MainActivity.class.getDeclaredField("session"); f.setAccessible(true); s = (Session) f.get(ctl.get());
    draw();
  }
  void takeAudio() throws Exception { java.lang.reflect.Field f = MainActivity.class.getDeclaredField("audio"); f.setAccessible(true); AudioOut a=(AudioOut)f.get(ctl.get()); a.quit(); a.join(2000); assertFalse(a.isAlive()); }
  void welcomeOff() { v.welcome = false; draw(); }
  void draw() { if (bmp == null || bmp.getWidth()!=v.getWidth()||bmp.getHeight()!=v.getHeight()) bmp = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(bmp)); }
  void shot(String n) throws Exception { for(int i=0;i<3;i++) draw(); new File("out/shots").mkdirs(); try (OutputStream o = new FileOutputStream("out/shots/"+n+".png")) { bmp.compress(Bitmap.CompressFormat.PNG, 100, o); } }
  long t0;
  void ev(int a, float x, float y) { if (a==0) t0=SystemClock.uptimeMillis(); MotionEvent e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x, y, 0); v.dispatchTouchEvent(e); e.recycle(); }
  GrooveView.Hit h(int k, int a, int b) { draw(); GrooveView.Hit h = v.find(k,a,b); assertNotNull("no control "+k+"/"+a+"/"+b, h); return h; }
  float cx(GrooveView.Hit h){return (h.l+h.r)/2;} float cy(GrooveView.Hit h){return (h.t+h.b)/2;}
  void wait(int ms){ ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS); }
  void tap(int k, int a, int b) { GrooveView.Hit h=h(k,a,b); float x=cx(h),y=cy(h); ev(0,x,y); wait(40); ev(1,x,y); wait(320); draw(); }
  void hold(int k,int a,int b){ GrooveView.Hit h=h(k,a,b); float x=cx(h),y=cy(h); ev(0,x,y); wait(600); ev(1,x,y); wait(50); draw(); }
  void drag(int k,int a,int b,float dx,float dy){ GrooveView.Hit h=h(k,a,b); float x=cx(h),y=cy(h); ev(0,x,y); for(int i=1;i<=20;i++){wait(8);ev(2,x+dx*i/20,y+dy*i/20);} ev(1,x+dx,y+dy); wait(320); draw(); }
  /** Pretend the audio thread ran: render engine directly. */
  void run(double sec){ float[] b=new float[512]; for(int i=0;i<sec*48000/256;i++) s.engine.render(b,256); }

  @Test public void editing() throws Exception {
    launch(); assertTrue(v.welcome); shot("p_welcome"); tap(GrooveView.H_CARD_END,0,-1); assertFalse(v.welcome); assertFalse(s.firstRun());
    Project.Pattern p = s.project.patterns[0];
    tap(GrooveView.H_ROW,7,-1); assertEquals(7,v.track);
    tap(GrooveView.H_STEP,7,3); assertEquals(80,p.vel[7][3]);
    tap(GrooveView.H_STEP,7,3); assertEquals(0,p.vel[7][3]);
    float w = h(GrooveView.H_STEP,7,1).l - h(GrooveView.H_STEP,7,0).l;
    drag(GrooveView.H_STEP,7,4,w*3,0); for(int i=4;i<8;i++) assertEquals(80,p.vel[7][i]);
    drag(GrooveView.H_STEP,7,4,w*2,0); assertEquals(0,p.vel[7][4]); assertEquals(0,p.vel[7][6]); assertEquals(80,p.vel[7][7]);
    drag(GrooveView.H_STEP,7,7,0,200); assertTrue(""+p.vel[7][7], p.vel[7][7]<60 && p.vel[7][7]>0);
    hold(GrooveView.H_STEP,7,7); assertEquals(GrooveView.STEP,v.sheet); assertTrue(p.vel[7][7]>0);
    GrooveView.Hit n=h(GrooveView.H_STEP_VALUE,2,-1); ev(0,n.r-5,cy(n)); ev(1,n.r-5,cy(n)); assertEquals(12,p.note[7][7]);
    n=h(GrooveView.H_STEP_VALUE,1,-1); ev(0,n.r-5,cy(n)); ev(1,n.r-5,cy(n)); assertEquals(4,p.roll[7][7]);
    n=h(GrooveView.H_STEP_VALUE,3,-1); ev(0,cx(n),cy(n)); ev(1,cx(n),cy(n)); assertEquals(60,p.chance[7][7]);
    shot("p_step"); tap(GrooveView.H_CLOSE,0,-1); assertEquals(0,v.sheet);
    tap(GrooveView.H_UNDO,0,-1); assertNotEquals(60,s.project.patterns[0].chance[7][7]);
    tap(GrooveView.H_LEN,0,-1); assertEquals(32,s.project.patterns[0].length);
    tap(GrooveView.H_PAGE,3,-1); assertEquals(64,s.project.patterns[0].length); assertEquals(3,v.page);
    assertEquals(100,s.project.patterns[0].vel[0][48]);
    hold(GrooveView.H_ROW,2,-1); assertTrue(s.project.mute[2]);
    drag(GrooveView.H_BPM,0,-1,0,-120); assertTrue(s.project.bpm>132);
  }
  @Test public void soundsSongAndSaving() throws Exception {
    launch(); welcomeOff();
    tap(GrooveView.H_TAB,1,-1); float a=s.project.track[0][1]; drag(GrooveView.H_SLIDER,1,-1,0,-200); assertTrue(s.project.track[0][1]>a);
    GrooveView.Hit h=h(GrooveView.H_SLIDER,1,-1); for(int i=0;i<2;i++){ev(0,cx(h),cy(h));wait(30);ev(1,cx(h),cy(h));wait(60);} assertEquals(.5f,s.project.track[0][1],0);
    tap(GrooveView.H_TAB,3,-1); tap(GrooveView.H_BANK,2,-1); assertEquals(2,v.edit); assertEquals(2,s.engine.pattern);
    tap(GrooveView.H_CHAIN_ADD,0,-1); assertEquals(3,s.project.chain.size()); tap(GrooveView.H_CHAIN,2,-1); assertEquals(2,s.project.chain.get(2)[1]);
    hold(GrooveView.H_CHAIN,2,-1); assertEquals(2,s.project.chain.size());
    tap(GrooveView.H_BANK,0,-1); tap(GrooveView.H_COPY,0,-1); tap(GrooveView.H_BANK,3,-1); tap(GrooveView.H_PASTE,0,-1); assertFalse(s.project.patterns[3].isEmpty());
    tap(GrooveView.H_MODE,0,-1); assertTrue(s.engine.songMode); tap(GrooveView.H_MODE,0,-1);
    tap(GrooveView.H_KITS,0,-1); shot("p_kits"); tap(GrooveView.H_KITMODE,1,-1); tap(GrooveView.H_USE_KIT,4,-1); assertEquals(4,s.project.kit); shot("p_kits2"); tap(GrooveView.H_KITMODE,0,-1); tap(GrooveView.H_DEMO,3,-1); assertEquals(3,s.project.kit); assertEquals(0,v.sheet);
    tap(GrooveView.H_PROJECTS,0,-1); shot("p_beats"); tap(GrooveView.H_SLOT,2,-1); assertEquals(2,s.slot); assertTrue(s.project.patterns[0].isEmpty());
    tap(GrooveView.H_PROJECTS,0,-1); tap(GrooveView.H_SLOT,0,-1); assertEquals(3,s.project.kit); assertFalse(s.project.patterns[0].isEmpty());
    s.project.bpm=99; ctl.pause().stop().destroy(); launch(); assertEquals(99,s.project.bpm); assertEquals(3,s.project.kit);
    assertEquals(s.project.save(), Project.load(s.project.save()).save());
  }
  void go(){ tap(GrooveView.H_LESSON_GO,0,-1); assertEquals(0,v.sheet); }
  void won(int q) throws Exception { draw(); assertTrue("quest "+q+" not won", v.questWon); shot("q_"+q+"_won"); Thread.sleep(950); draw(); assertEquals(GrooveView.LESSON,v.sheet); if(q==0||q==3) shot("q_"+q+"_done"); tap(GrooveView.H_LESSON_GO,1,-1); if(q<11) assertEquals(q+1,v.quest); }
  @Test public void quests() throws Exception {
    launch(); int bpm=s.project.bpm; shot("p_welcome"); tap(GrooveView.H_CARD_NEXT,0,-1); assertEquals(0,v.quest); shot("q_0_lesson"); go(); shot("q_0"); assertFalse(v.questWon);
    for(int k:new int[]{0,4,8,12}) tap(GrooveView.H_STEP,0,k); assertFalse(v.questWon); tap(GrooveView.H_PLAY,0,-1); won(0);
    go(); for(int k:new int[]{4,12}) tap(GrooveView.H_STEP,1,k); won(1);
    go(); for(int k=0;k<16;k+=2) tap(GrooveView.H_STEP,3,k); won(2);
    go(); for(int k=2;k<12;k+=4) drag(GrooveView.H_STEP,3,k,0,180); won(3);
    go(); for(int k=0;k<8;k+=2) tap(GrooveView.H_STEP,6,k); assertFalse(v.questWon); hold(GrooveView.H_STEP,6,4); GrooveView.Hit n=h(GrooveView.H_STEP_VALUE,2,-1); float pad=10*uu(); float x=n.l+pad+(n.r-n.l-2*pad)*15f/24; ev(0,x,cy(n)); ev(1,x,cy(n)); assertEquals(3,s.project.patterns[0].note[6][4]); won(4);
    go(); shot("q_5"); drag(GrooveView.H_SLIDER,9,-1,0,-250); won(5);
    go(); hold(GrooveView.H_STEP,3,14); n=h(GrooveView.H_STEP_VALUE,1,-1); ev(0,cx(n)+20,cy(n)); ev(1,cx(n)+20,cy(n)); won(6);
    go(); drag(GrooveView.H_SLIDER,7,-1,0,-300); won(7);
    go(); shot("q_8"); tap(GrooveView.H_COPY,0,-1); tap(GrooveView.H_BANK,1,-1); tap(GrooveView.H_PASTE,0,-1); assertFalse(v.questWon); tap(GrooveView.H_TAB,0,-1); tap(GrooveView.H_ROW,3,-1); tap(GrooveView.H_STEP,3,1); won(8);
    go(); if(s.engine.isPlaying()) tap(GrooveView.H_PLAY,0,-1); tap(GrooveView.H_BANK,0,-1); tap(GrooveView.H_CHAIN_ADD,0,-1); tap(GrooveView.H_BANK,1,-1); tap(GrooveView.H_CHAIN_ADD,0,-1); tap(GrooveView.H_MODE,0,-1); tap(GrooveView.H_PLAY,0,-1); won(9);
    go(); GrooveView.Hit p=h(GrooveView.H_LIVE,8,-1); ev(0,cx(p),cy(p)); assertEquals(256,s.engine.live); shot("q_10"); assertFalse(v.questWon); ev(1,cx(p),cy(p)); assertEquals(0,s.engine.live); won(10);
    go(); tap(GrooveView.H_EXPORT,0,-1); tap(GrooveView.H_RENDER,1,-1); for(int i=0;i<200&&s.exportProgress>=0;i++){Thread.sleep(20);wait(5);} won(11);
    assertEquals(-1,v.quest); assertEquals(0,s.slot); assertEquals(bpm,s.project.bpm); assertNotNull("kept copy", s.read(1)); assertEquals(12,s.questsDone());
    tap(GrooveView.H_HELP,0,-1); shot("p_help"); tap(GrooveView.H_QUESTS,0,-1); shot("p_quests"); tap(GrooveView.H_QUEST,5,-1); assertEquals(5,v.quest); go(); assertFalse(v.questWon); tap(GrooveView.H_QUEST_EXIT,0,-1); assertEquals(-1,v.quest);
  }
  @Test public void proTools() throws Exception {
    launch(); takeAudio(); welcomeOff(); String orig=s.project.save();
    tap(GrooveView.H_GEN,0,-1); shot("p_gen"); tap(GrooveView.H_NEW_BEAT,0,-1); assertNotEquals(orig,s.project.save()); tap(GrooveView.H_NEW_TUNE,0,-1); tap(GrooveView.H_HUMANISE,0,-1); tap(GrooveView.H_SHIFT,1,-1); tap(GrooveView.H_CLOSE,0,-1);
    for(int i=0;i<4;i++) tap(GrooveView.H_UNDO,0,-1); assertEquals(orig,s.project.save());
    tap(GrooveView.H_TAB,4,-1); tap(GrooveView.H_PLAYMODE,1,-1); tap(GrooveView.H_LATCH,0,-1); tap(GrooveView.H_PLAY,0,-1); tap(GrooveView.H_LIVE,2,-1); assertEquals(4,s.engine.live); shot("p_live"); tap(GrooveView.H_LIVE,2,-1); assertEquals(0,s.engine.live);
    GrooveView.Hit h=h(GrooveView.H_TEMPO_TAP,0,-1); for(int i=0;i<5;i++){ev(0,cx(h),cy(h));wait(100);ev(1,cx(h),cy(h));wait(500);} assertEquals(100,s.project.bpm,1);
    tap(GrooveView.H_EVOLVE,0,-1); String clean=s.project.save(); boolean moved=false; for(int i=0;i<2000&&!moved;i++){run(.05);draw();moved=!clean.equals(s.project.save());} assertTrue("evolves",moved); tap(GrooveView.H_EVOLVE,0,-1); assertEquals(clean,s.project.save()); tap(GrooveView.H_PLAY,0,-1);
    for(int k: new int[]{Session.STEMS,Session.MIDI}){ v.open(GrooveView.EXPORT); if(k==100) shot("p_export"); tap(GrooveView.H_RENDER,k,-1); for(int i=0;i<300&&s.exportProgress>=0;i++){Thread.sleep(20);wait(5);} System.out.println("EXPORT "+s.exportMessage+" "+s.exported.size()); assertEquals("Saved to Music/Monogrid",s.exportMessage); }
    assertEquals(1,s.exported.size());
    tap(GrooveView.H_SHARE,0,-1); assertNotNull(org.robolectric.Shadows.shadowOf(ctl.get()).getNextStartedActivity());
  }
  @Test public void instruments() throws Exception {
    launch(); takeAudio(); welcomeOff();
    tap(GrooveView.H_TAB,1,-1); tap(GrooveView.H_ROW,7,-1); tap(GrooveView.H_ENGINE,0,-1); tap(GrooveView.H_USE_ENGINE,Tones.POLY,-1); Project p=s.project; assertEquals(Tones.POLY,p.engine[7]); assertEquals(0,v.sheet);
    tap(GrooveView.H_PRESET,-1,-1); assertEquals(4,p.preset[7]); tap(GrooveView.H_PRESET,1,-1); assertEquals(0,p.preset[7]);
    float a=p.tone[7][1]; drag(GrooveView.H_SLIDER,25,-1,0,-150); assertTrue(p.tone[7][1]>a); GrooveView.Hit h=h(GrooveView.H_SLIDER,25,-1); for(int i=0;i<2;i++){ev(0,cx(h),cy(h));wait(30);ev(1,cx(h),cy(h));wait(60);} assertEquals(a,p.tone[7][1],0);
    tap(GrooveView.H_CHORD,0,-1); assertEquals(1,p.chord[7]); tap(GrooveView.H_ARP,0,-1); assertEquals(1,p.arp[7]); shot("i_sound");
    tap(GrooveView.H_TAB,4,-1); tap(GrooveView.H_PLAYMODE,0,-1);
    for(int t=0;t<16;t++) p.patterns[0].clearStep(7,t);
    tap(GrooveView.H_REC,0,-1); assertTrue(v.recording&&s.engine.isPlaying()); run(.5); draw(); h=h(GrooveView.H_KEY,7,-1); ev(0,cx(h),cy(h)); run(.4); shot("i_keys"); ev(1,cx(h),cy(h)); wait(300); int n=0; for(int i=0;i<16;i++) if(p.patterns[0].vel[7][i]>0){ n++; assertEquals(7,p.patterns[0].note[7][i]); assertTrue(p.patterns[0].len[7][i]>=2);} assertEquals(1,n);
    tap(GrooveView.H_REC,0,-1); assertFalse(v.recording); tap(GrooveView.H_ROOT,0,-1); assertEquals(10,p.key); tap(GrooveView.H_SCALE,0,-1); assertEquals(2,p.scale);
    tap(GrooveView.H_PLAYMODE,1,-1); tap(GrooveView.H_SCENE,0,-1); p.dream[3]=1; p.tone[7][0]=1; tap(GrooveView.H_SCENE,1,-1); h=h(GrooveView.H_MORPH,0,-1); ev(0,h.l+2,cy(h)); ev(1,h.l+2,cy(h)); assertEquals(0,p.dream[3],0.001); drag(GrooveView.H_MORPH,0,-1,3000,0); assertEquals(1,p.dream[3],0.001);
    tap(GrooveView.H_TAB,2,-1); drag(GrooveView.H_SLIDER,28,-1,-300,0); assertTrue(p.dream[0]<.5f); tap(GrooveView.H_MIXMODE,1,-1); a=p.track[3][0]; drag(GrooveView.H_SLIDER,19,-1,0,200); assertTrue(p.track[3][0]<a);
    tap(GrooveView.H_TAB,4,-1); tap(GrooveView.H_PLAYMODE,0,-1); tap(GrooveView.H_ROW,0,-1); tap(GrooveView.H_PAD,3,-1); assertEquals(3,v.track);
    tap(GrooveView.H_KITS,0,-1); tap(GrooveView.H_DEMO,Worlds.COUNT,-1); assertEquals(GrooveView.KITS,v.sheet); tap(GrooveView.H_CLOSE,0,-1);
    tap(GrooveView.H_HELP,0,-1); tap(GrooveView.H_COLOURS,0,-1); assertTrue(s.wallpaper()); shot("i_wall");
    String keep=s.project.save(); assertEquals(keep,Project.load(keep).save());
  }
  @Test public void exporting() throws Exception {
    launch(); welcomeOff(); v.open(GrooveView.EXPORT); tap(GrooveView.H_RENDER,1,-1);
    for(int i=0;i<200&&s.exportProgress>=0;i++){Thread.sleep(20);wait(5);} System.out.println("EXPORT "+s.exportMessage+" "+s.exported); assertNotNull(s.exportMessage); shot("p_export");
  }
  @Test public void help() throws Exception {
    launch(); tap(GrooveView.H_CARD_BACK,0,-1); assertEquals(0,v.tour); shot("p_tour1");
    tap(GrooveView.H_PLAY,0,-1); wait(1000); assertEquals(1,v.tour); tap(GrooveView.H_PLAY,0,-1);
    for (int i=1;i<Help.TOUR.length;i++){ draw(); Object[] st=Help.TOUR[i]; assertNotNull("tour target "+i, v.find((Integer)st[1],(Integer)st[2],-1)==null&&(Integer)st[2]<0? any((Integer)st[1]) : v.find((Integer)st[1],(Integer)st[2],-1)); shot("p_tour"+(i+1)); tap(GrooveView.H_CARD_NEXT,0,-1);} 
    assertEquals(-1,v.tour);
    tap(GrooveView.H_HELP,0,-1); shot("p_help"); tap(GrooveView.H_EXPLAIN,0,-1); assertTrue(v.explaining);
    String before=s.project.save(); tap(GrooveView.H_TAB,2,-1); assertEquals(2,v.tab); tap(GrooveView.H_SLIDER,12,-1); assertEquals("Duck",v.explained[0]); shot("p_explain"); assertEquals(before,s.project.save());
    tap(GrooveView.H_CARD_END,0,-1); assertFalse(v.explaining); assertEquals(0,v.sheet);
  }
  float uu() throws Exception { java.lang.reflect.Field f=GrooveView.class.getDeclaredField("u"); f.setAccessible(true); return f.getFloat(v); }
  Object any(int kind){ for(int a=0;a<16;a++) if(v.find(kind,a,-1)!=null) return a; return null; }
  void screens(String n) throws Exception {
    launch(); takeAudio(); welcomeOff();
    int[] w={0,5,8,11,12}, tr={6,6,7,7,5}, tb={0,1,4,2,3};
    for (int k=0;k<5;k++){ s.loadDemo(w[k]); v.track=tr[k]; v.playMode=0; s.engine.start(); run(.62); wait(900); for(int i=0;i<40;i++){draw();Thread.sleep(6);} run(.01); v.tab=tb[k]; shot(n+"_"+k); s.engine.stop(); }
    s.loadDemo(0); v.tab=1; v.track=0; shot(n+"_kitsound"); v.tab=4; shot(n+"_pads"); v.playMode=1; shot(n+"_live"); v.tab=2; v.mixMode=1; shot(n+"_levels"); v.tab=0; s.loadDemo(7); v.track=1;
    v.open(GrooveView.GENERATE); shot(n+"_gen"); v.open(GrooveView.EXPORT); shot(n+"_export"); v.open(GrooveView.HELP); shot(n+"_help"); v.open(GrooveView.STEP); shot(n+"_stepsheet"); v.open(GrooveView.KITS); shot(n+"_kits"); v.kitMode=1; shot(n+"_kits2"); v.kitMode=0; v.open(GrooveView.PROJECTS); shot(n+"_beats"); v.open(GrooveView.ENGINE); shot(n+"_engines"); v.closeSheet();
    s.loadDemo(9); s.engine.start(); run(1.3); v.open(GrooveView.VISUAL); wait(900); for(int j=0;j<Visuals.NAMES.length;j++){ v.visual=j; for(int i=0;i<10;i++){run(.02);draw();Thread.sleep(6);} shot(n+"_vis"+j);} s.engine.stop(); draw(); v.visual=0; tap(GrooveView.H_LAYER,6,-1); shot(n+"_layer"); tap(GrooveView.H_LAYER,6,-1); tap(GrooveView.H_VIS_STYLE,1,-1); assertEquals(1,v.visual); tap(GrooveView.H_CLOSE,0,-1); assertEquals(0,v.sheet);
    v.startQuest(1); shot(n+"_lesson"); v.closeSheet(); shot(n+"_quest"); v.open(GrooveView.QUESTS); shot(n+"_quests");
  }
  @Test public void portrait() throws Exception { screens("s25"); }
  @Test @Config(qualifiers="w780dp-h360dp-land-xxhdpi") public void landscape() throws Exception { screens("s25land"); }
  @Test @Config(qualifiers="w320dp-h568dp-port-xhdpi") public void small() throws Exception { screens("small"); }
  @Test @Config(qualifiers="w800dp-h1280dp-port-hdpi") public void tablet() throws Exception { screens("tab"); }
  @Test @Config(qualifiers="w1280dp-h800dp-land-hdpi") public void tabletLand() throws Exception { screens("tabland"); }
}
