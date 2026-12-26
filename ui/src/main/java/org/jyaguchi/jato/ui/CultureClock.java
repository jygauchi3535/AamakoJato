package org.jyaguchi.jato.ui;

import javax.swing.*;
import java.util.function.LongSupplier;

/** Independent presentation timer; never advances simulated machinery. Swing EDT only. */
public final class CultureClock implements AutoCloseable {
    private final CultureScenes scenes;
    private final Runnable repaint;
    private final LongSupplier nanos;
    private final Timer timer;
    private long last;
    public CultureClock(CultureScenes scenes,Runnable repaint){this(scenes,repaint,System::nanoTime);}
    public CultureClock(CultureScenes scenes,Runnable repaint,LongSupplier nanos){
        this.scenes=scenes;this.repaint=repaint;this.nanos=nanos;
        timer=new Timer(100,e->tick());timer.setCoalesce(true);
        last=nanos.getAsLong();
    }
    void interval(int ms){timer.setDelay(ms);}
    public void start(){last=nanos.getAsLong();timer.start();}
    public void tick(){long now=nanos.getAsLong();double dt=(now-last)/1_000_000_000.0;last=now;if(dt>=0)scenes.advance(dt);repaint.run();}
    @Override public void close(){timer.stop();}
}
