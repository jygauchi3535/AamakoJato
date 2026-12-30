package org.jyaguchi.jmi.gesture;

import java.util.ArrayDeque;
import java.util.Optional;

/** Local simulation gesture gate. Monotonic arrival times, bounded evidence, one action per pose.
 * Default constructor retains the strict policy for existing programmatic clients.
 * The smoothed policy tolerates only short, near-threshold dips of the SAME category. */
public final class GestureGate {
    public static final int HOLD_MS=850, NEUTRAL_MS=400, MAX_GAP_MS=500, MIN_SAMPLES=5;
    public static final int WINDOW_MS=2400, MAX_WINDOW_SAMPLES=128, DIP_MARGIN=8, DIP_MS=250, QUALIFIED_PERCENT=75;
    public enum Stage { NEUTRAL, READY, LOW_SCORE, UNMAPPED, HOLDING, LATCHED, RECOVERING, UNSTABLE, STREAM_GAP }
    public record Decision(Stage stage,int progress,Optional<Integer> approval,int windowScore,int qualified,int samples) {
        public Decision(Stage stage,int progress,Optional<Integer> approval){this(stage,progress,approval,-1,0,0);}
    }
    private record Sample(long time,int score) {}
    private final boolean smoothing;
    private final ArrayDeque<Sample> window=new ArrayDeque<>();
    private String candidate="";
    private long since,last,neutralSince=-1,dipSince=-1;
    private int samples,minimum=100;
    private boolean released,latched,seen,gapBlocked;
    public GestureGate(){this(false);}
    public GestureGate(boolean smoothing){this.smoothing=smoothing;}
    public void reset(){clearCandidate();since=last=0;neutralSince=-1;released=latched=seen=gapBlocked=false;}
    private void clearCandidate(){candidate="";samples=0;minimum=100;dipSince=-1;window.clear();}
    private Decision state(Stage stage,int progress){return new Decision(stage,progress,Optional.empty());}
    private Decision stats(Stage stage,int progress,int mean,int qualified){
        return new Decision(stage,progress,Optional.empty(),mean,qualified,window.size());
    }
    public Optional<Integer> update(String gesture,int score,long millis,boolean mapped){
        return evaluate(gesture,score,millis,mapped,85).approval();
    }
    public Decision evaluate(String gesture,int score,long millis,boolean mapped,int threshold){
        if(threshold<60||threshold>95)throw new IllegalArgumentException("Gesture threshold outside 60–95");
        if(seen&&(millis<last||millis-last>MAX_GAP_MS)){reset();gapBlocked=true;}
        last=millis;seen=true;
        if("None".equals(gesture)){
            clearCandidate();
            if(neutralSince<0)neutralSince=millis;
            if(millis-neutralSince>=NEUTRAL_MS){released=true;latched=false;gapBlocked=false;}
            return state(released?Stage.READY:gapBlocked?Stage.STREAM_GAP:Stage.NEUTRAL,0);
        }
        neutralSince=-1;
        if(!released)return state(latched?Stage.LATCHED:gapBlocked?Stage.STREAM_GAP:Stage.NEUTRAL,latched?100:0);
        if(!mapped){clearCandidate();return state(Stage.UNMAPPED,0);}
        if(score<0||score>100){clearCandidate();return state(Stage.LOW_SCORE,0);}
        return smoothing?smoothed(gesture,score,millis,threshold):strict(gesture,score,millis,threshold);
    }
    private Decision strict(String gesture,int score,long millis,int threshold){
        if(score<threshold){clearCandidate();return state(Stage.LOW_SCORE,0);}
        if(!candidate.equals(gesture)){candidate=gesture;since=millis;samples=1;minimum=score;}
        else {samples++;minimum=Math.min(minimum,score);}
        if(samples>=MIN_SAMPLES&&millis-since>=HOLD_MS){
            int approved=minimum,count=samples;released=false;latched=true;clearCandidate();
            return new Decision(Stage.LATCHED,100,Optional.of(approved),approved,count,count);
        }
        int progress=(int)Math.min(99,Math.min(100L*(millis-since)/HOLD_MS,100L*samples/MIN_SAMPLES));
        return new Decision(Stage.HOLDING,progress,Optional.empty(),minimum,samples,samples);
    }
    private Decision smoothed(String gesture,int score,long millis,int threshold){
        // A different pose, ambiguous pose, deep dip or prolonged dip cannot borrow old evidence.
        if(!candidate.equals(gesture))clearCandidate();
        boolean strong=score>=threshold;
        if(!strong){
            if(candidate.isEmpty()||score<threshold-DIP_MARGIN){clearCandidate();return state(Stage.LOW_SCORE,0);}
            if(dipSince<0)dipSince=millis;
            if(millis-dipSince>DIP_MS){clearCandidate();return state(Stage.LOW_SCORE,0);}
        }else{
            if(dipSince>=0&&millis-dipSince>DIP_MS)clearCandidate();
            dipSince=-1;
        }
        if(candidate.isEmpty()){
            candidate=gesture;since=millis;
        }
        window.addLast(new Sample(millis,score));
        while(window.size()>MAX_WINDOW_SAMPLES||millis-window.getFirst().time()>WINDOW_MS)window.removeFirst();
        int sum=0,qualified=0;
        for(Sample sample:window){sum+=sample.score();if(sample.score()>=threshold)qualified++;}
        int total=window.size(),mean=sum/total;
        long span=millis-window.getFirst().time();
        boolean duration=span>=HOLD_MS, enough=qualified>=MIN_SAMPLES;
        boolean stable=100L*qualified>=QUALIFIED_PERCENT*(long)total&&mean>=threshold;
        if(strong&&duration&&enough&&stable){
            released=false;latched=true;clearCandidate();
            return new Decision(Stage.LATCHED,100,Optional.of(mean),mean,qualified,total);
        }
        int progress=(int)Math.min(99,Math.min(100L*span/HOLD_MS,100L*qualified/MIN_SAMPLES));
        return stats(!strong?Stage.RECOVERING:duration&&enough&&!stable?Stage.UNSTABLE:Stage.HOLDING,progress,mean,qualified);
    }
}
