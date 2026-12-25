package org.jyaguchi.jato.acoustics;

import javax.sound.sampled.*;
import java.util.concurrent.atomic.AtomicReference;

/** One selected demo twin at a time. Audio failures never affect simulated control. */
public final class JatoSound implements AutoCloseable {
    private final AtomicReference<GrindingSynth.Signal> signal=new AtomicReference<>(GrindingSynth.Signal.silence());
    private volatile String status="Sound disabled";
    private volatile boolean closed;
    private Thread worker;
    private volatile SourceDataLine line;
    public String status(){return status;}
    public void update(GrindingSynth.Signal s){signal.set(s);}
    public synchronized void enable(){
        if(closed||worker!=null&&worker.isAlive())return;
        status="Opening local audio output…";
        worker=new Thread(this::play,"jato-sound");worker.setDaemon(true);worker.start();
    }
    private void play(){
        try{
            AudioFormat format=new AudioFormat(GrindingSynth.SAMPLE_RATE,16,1,true,false);
            SourceDataLine opened=AudioSystem.getSourceDataLine(format);
            line=opened;opened.open(format,4096);opened.start();status="Local synthetic audio available";
            GrindingSynth synth=new GrindingSynth(20261225);
            while(!closed){
                byte[] b=synth.generate(signal.get(),512);
                opened.write(b,0,b.length);
            }
        }catch(Exception ex){if(!closed)status="Audio unavailable — "+ex.getClass().getSimpleName();}
        finally{SourceDataLine x=line;line=null;if(x!=null){try{x.stop();}catch(RuntimeException ignored){}try{x.close();}catch(RuntimeException ignored){}}}
    }
    public void close(){closed=true;signal.set(GrindingSynth.Signal.silence());SourceDataLine x=line;if(x!=null)x.close();}
}
