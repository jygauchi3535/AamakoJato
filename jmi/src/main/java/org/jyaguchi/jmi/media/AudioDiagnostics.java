package org.jyaguchi.jmi.media;
import javax.sound.sampled.*;
import java.util.function.IntConsumer;
import java.util.concurrent.atomic.AtomicBoolean;
/** Short local device tests. Capture bytes are discarded, never written to disk. */
public final class AudioDiagnostics {
    private static final AudioFormat FORMAT=new AudioFormat(16000,16,1,true,false);
    private AudioDiagnostics(){}
    public static int level(byte[] buf,int count){
        double sum=0; int n=count/2;
        for(int i=0;i<n;i++){int sample=(short)((buf[2*i]&255)|(buf[2*i+1]<<8));sum+=(double)sample*sample;}
        return n==0?0:Math.min(100,(int)Math.round(Math.sqrt(sum/n)*100/32768));
    }
    public static boolean microphone(AtomicBoolean cancelled,IntConsumer callback) throws Exception {
        try(TargetDataLine line=AudioSystem.getTargetDataLine(FORMAT)){
            line.open(FORMAT);line.start();byte[] buffer=new byte[2048];int max=0;
            long end=System.nanoTime()+3_000_000_000L;
            while(!cancelled.get()&&System.nanoTime()<end){
                int ready=Math.min(line.available(),buffer.length)&~1;
                if(ready>0){int n=line.read(buffer,0,ready);int value=level(buffer,n);max=Math.max(max,value);callback.accept(value);}
                else Thread.sleep(20);
            }
            return !cancelled.get()&&max>=1;
        }
    }
    public static void speaker(AtomicBoolean cancelled) throws Exception {
        try(SourceDataLine line=AudioSystem.getSourceDataLine(FORMAT)){
            line.open(FORMAT);line.start(); byte[] data=new byte[3200];
            for(int part=0;part<8&&!cancelled.get();part++){
                for(int i=0;i<1600;i++){int t=part*1600+i;double envelope=Math.min(1,Math.min(t,12799-t)/400.0);short v=(short)(5000*envelope*Math.sin(2*Math.PI*440*t/16000));data[2*i]=(byte)v;data[2*i+1]=(byte)(v>>>8);}
                line.write(data,0,data.length);
            }
            if(!cancelled.get())line.drain();else line.flush();
        }
    }
}
