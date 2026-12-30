package org.jyaguchi.jato.acoustics;

import java.util.Random;
import org.jyaguchi.jato.core.GrindingFineness;

/** Continuous non-musical procedural grinding/motor noise, mono signed 16-bit PCM. */
public final class GrindingSynth {
    public static final int SAMPLE_RATE=22050;
    public record Signal(double rpm,double remainingKg,double initialKg,GrainProfile grain,double volume,GrindingFineness fineness){
        public Signal(double rpm,double remainingKg,double initialKg,GrainProfile grain,double volume){this(rpm,remainingKg,initialKg,grain,volume,GrindingFineness.MEDIUM);}
        public Signal{
            if(!Double.isFinite(rpm)||rpm<0||!Double.isFinite(remainingKg)||remainingKg<0
                    ||!Double.isFinite(initialKg)||initialKg<0||!Double.isFinite(volume)||volume<0||volume>1||grain==null||fineness==null)
                throw new IllegalArgumentException("Invalid synthetic sound state");
        }
        public static Signal silence(){return new Signal(0,0,0,GrainProfile.COFFEE,0);}
    }
    private final Random noise;
    private double phase,rotation,low,mid,fast,texture,roughness,gain,loaded,brightness=1,granularity=1,rpm;
    public GrindingSynth(long seed){noise=new Random(seed);}
    public byte[] generate(Signal signal,int frames){
        if(frames<0||frames>SAMPLE_RATE*5)throw new IllegalArgumentException("Invalid frame count");
        byte[] bytes=new byte[frames*2];
        double fraction=signal.initialKg>0?Math.min(1,signal.remainingKg/signal.initialKg):0;
        // Both relative fill and absolute residual contribute, with a strong near-empty transition.
        double targetLoad=Math.sqrt(fraction)*Math.min(1,signal.remainingKg/0.35);
        // Broad, overlapping friction bands, not resonant popcorn-like clicks.
        // Speed modulates texture and the contact sweep once per stone revolution.
        for(int i=0;i<frames;i++){
            rpm+=.0015*(signal.rpm-rpm);
            loaded+=.0012*(targetLoad-loaded);
            brightness+=.001*(signal.grain.brightness*signal.fineness.brightnessFactor()-brightness);
            granularity+=.001*(signal.grain.granularity/signal.fineness.brightnessFactor()-granularity);
            double speed=Math.min(1.5,rpm/60);
            gain+=.0015*((signal.rpm>0?signal.volume:0)-gain);
            double random=noise.nextDouble()*2-1, grainNoise=noise.nextDouble()*2-1;
            low+=.035*(random-low);
            mid+=Math.min(.36,.12*brightness)*(random-mid);
            fast+=Math.min(.82,.43*brightness)*(random-fast);
            texture+=Math.min(.15,.022+.018*speed)*((grainNoise*grainNoise)-texture);
            // Dense low-band crushing and broadband abrasive particles run continuously.
            roughness+=.004*(grainNoise-roughness);
            phase=(phase+(35+.85*rpm)*2*Math.PI/SAMPLE_RATE)%(2*Math.PI);
            rotation=(rotation+rpm*2*Math.PI/(60*SAMPLE_RATE))%(2*Math.PI);
            double sweep=0.86+.11*Math.sin(rotation)+.03*Math.sin(rotation*3);
            double motor=.052*Math.sin(phase)+.019*Math.sin(2*phase);
            double stone=(.31+.13*(1-loaded))*low+(.25+.12*(1-loaded))*(mid-low);
            double crush=(.45+.27*granularity)*mid+(.22+.37*granularity)*low;
            double abrasive=(.15+.31*brightness)*(fast-mid)+(.09+.14*brightness)*(random-fast);
            double bed=loaded*(signal.grain.scrape*(crush+abrasive)*(0.7+.85*texture)+.13*granularity*roughness);
            double level=gain*Math.min(1,speed)*2.05;
            double sample=Math.max(-.97,Math.min(.97,(motor+stone*sweep+bed*sweep)*level));
            short value=(short)Math.round(sample*32767);
            bytes[2*i]=(byte)value;bytes[2*i+1]=(byte)(value>>>8);
        }
        return bytes;
    }
}
