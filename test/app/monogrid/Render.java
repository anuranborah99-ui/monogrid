package app.monogrid;
import java.io.*;
public class Render {
  public static void main(String[] a) throws Exception {
    new File("out").mkdirs();
    for (int k = 0; k < Kits.COUNT; k++) {
      long t0=System.nanoTime(); final float[][] s = Synth.render(k); long t1=System.nanoTime();
      Project p = Kits.demo(k);
      for (int i=0;i<8;i++){ double e=0; int bad=0; for(float v:s[i]){e+=v*v; if(Float.isNaN(v))bad++;}
        System.out.printf("%s/%s len %.2f rms %.3f bad %d | ",Kits.NAMES[k],Kits.SOUNDS[k][i],s[i].length/48000.0,Math.sqrt(e/s[i].length),bad);
        try(DataOutputStream d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream("out/"+k+"_"+i+".f32")))){for(float v:s[i])d.writeFloat(v);} }
      long t2=System.nanoTime();
      try (OutputStream o = new BufferedOutputStream(new FileOutputStream("out/song"+k+".wav"))) { Wav.write(p,s,0,0,-1,o,new Wav.Progress(){public boolean update(float f){return true;}}); }
      double secs=p.songSteps()*15.0/p.bpm+2;
      System.out.printf("%nsynth %d ms, song %.1fs rendered in %d ms%n",(t1-t0)/1000000,secs,(System.nanoTime()-t2)/1000000);
    }
  }
}
