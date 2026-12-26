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
    private double phase,low,high,impulse,impactPhase,gain,loaded,brightness=1,granularity=1,rpm;
    public GrindingSynth(long seed){noise=new Random(seed);}
    public byte[] generate(Signal signal,int frames){
        if(frames<0||frames>SAMPLE_RATE*5)throw new IllegalArgumentException("Invalid frame count");
        byte[] bytes=new byte[frames*2];
        double fraction=signal.initialKg>0?Math.min(1,signal.remainingKg/signal.initialKg):0;
        // Both relative fill and absolute residual contribute, with a strong near-empty transition.
        double targetLoad=Math.sqrt(fraction)*Math.min(1,signal.remainingKg/0.35);
        double decay=Math.exp(-1000.0/(SAMPLE_RATE*signal.grain.decayMs));
        double resonantStep=2*Math.PI*signal.grain.resonanceHz/SAMPLE_RATE;
        for(int i=0;i<frames;i++){
            rpm+=.0015*(signal.rpm-rpm);
            loaded+=.0012*(targetLoad-loaded);
            brightness+=.001*(signal.grain.brightness*signal.fineness.brightnessFactor()-brightness);
            granularity+=.001*(signal.grain.granularity/signal.fineness.brightnessFactor()-granularity);
            double speed=Math.min(1.5,rpm/60);
            gain+=.0015*((signal.rpm>0?signal.volume:0)-gain);
            double random=noise.nextDouble()*2-1;
            low+=.018*(random-low);high+=Math.min(.48,.11*brightness)*(random-high);
            phase+=(34+1.8*rpm)*2*Math.PI/SAMPLE_RATE;phase%=2*Math.PI;
            if(noise.nextDouble()<signal.grain.impactRate*speed*loaded*(.75+.25*granularity)/SAMPLE_RATE){
                impulse=Math.min(1.15,impulse+.65+noise.nextDouble()*.35);impactPhase=0;
            }
            impulse*=decay;impactPhase=(impactPhase+resonantStep)% (2*Math.PI);
            double motor=.075*Math.sin(phase)+.045*Math.sin(2*phase);
            double stone=(.09+.18*(1-loaded))*low + (.035+.075*(1-loaded))*high;
            double impact=signal.grain.impactAmplitude*impulse*(.72*Math.sin(impactPhase)+.28*random);
            double crushing=loaded*(signal.grain.scrape*high+impact+.035*random);
            double level=gain*Math.min(1,speed)*2.2;
            double sample=Math.max(-.99,Math.min(.99,(motor+stone+crushing)*level));
            short value=(short)Math.round(sample*32767);
            bytes[2*i]=(byte)value;bytes[2*i+1]=(byte)(value>>>8);
        }
        return bytes;
    }
}
