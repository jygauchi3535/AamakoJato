package org.jyaguchi.jmi.core;

import java.util.*;
import java.util.function.Function;

/** Application registers stable intent IDs and localized exact phrases; no device code. */
public final class CommandRegistry {
    public enum Modality { TEXT, VOICE, GESTURE }
    public record Command(String id, Map<String,String> phrases) {
        public Command {
            if(id==null||!id.matches("[A-Z][A-Z0-9_]{0,39}"))throw new IllegalArgumentException("Invalid intent ID");
            phrases=Map.copyOf(phrases);
            if(!phrases.containsKey("en")||phrases.values().stream().anyMatch(String::isBlank))throw new IllegalArgumentException("Missing phrase");
        }
        public String phrase(String locale){return phrases.getOrDefault(locale,phrases.get("en"));}
    }
    public record Intent(String target,String command,Modality modality,int confidence,boolean test,String language){
        public Intent(String target,String command,Modality modality,int confidence,boolean test){this(target,command,modality,confidence,test,"en");}
    }
    /** message is a localization key; detail may contain application-specific values. */
    public record Result(boolean accepted,String message,String detail,String reply){
        public Result(boolean accepted,String message,String detail){this(accepted,message,detail,"");}
    }
    /** Local voice UI may prepare an acknowledgement without executing a motion command.
     * A deferred plan must be revalidated by its service at commit; cancellation is mandatory. */
    public record VoicePlan(Result result,java.util.function.Supplier<Result> commit,Runnable cancel){
        public VoicePlan(Result result){this(result,null,()->{});}
        public boolean deferred(){return commit!=null;}
    }
    private Function<Intent,VoicePlan> voicePreparer;
    public void setVoicePreparer(Function<Intent,VoicePlan> preparer){voicePreparer=Objects.requireNonNull(preparer);}
    public VoicePlan prepareVoice(Intent i){
        Result invalid=validate(i);
        if(invalid!=null)return new VoicePlan(invalid);
        if(i.modality()!=Modality.VOICE||voicePreparer==null)return new VoicePlan(handler.apply(i));
        return Objects.requireNonNull(voicePreparer.apply(i));
    }
    /** Service-opt-in delayed gesture plan. Validity must be side-effect-free,
     * commit must reauthorize, and cancellation must release a reservation. */
    public record GesturePlan(Result result,java.util.function.Supplier<Result> commit,Runnable cancel,
                              java.util.function.BooleanSupplier valid,int delayMs,Set<String> cancelCommands){
        public GesturePlan(Result result){this(result,null,()->{},()->true,0,Set.of());}
        public GesturePlan {
            Objects.requireNonNull(result);Objects.requireNonNull(cancel);Objects.requireNonNull(valid);
            cancelCommands=Set.copyOf(cancelCommands);
            if(commit!=null&&(!result.accepted()||delayMs<1||delayMs>10000))throw new IllegalArgumentException("Invalid gesture plan");
        }
        public boolean deferred(){return commit!=null;}
    }
    private Function<Intent,GesturePlan> gesturePreparer;
    public void setGesturePreparer(Function<Intent,GesturePlan> preparer){gesturePreparer=Objects.requireNonNull(preparer);}
    public GesturePlan prepareGesture(Intent i){
        Result invalid=validate(i);
        if(invalid!=null)return new GesturePlan(invalid);
        if(i.modality()!=Modality.GESTURE||gesturePreparer==null)return new GesturePlan(handler.apply(i));
        return Objects.requireNonNull(gesturePreparer.apply(i));
    }
    private final Map<String,Command> commands=new LinkedHashMap<>();
    private final Map<String,String> gestures=new LinkedHashMap<>();
    private final Function<Intent,Result> handler;
    /** Per-service session policy; 85 by default, change only while disarmed. */
    private int gestureThreshold,voiceThreshold=80;
    public int voiceThreshold(){return voiceThreshold;}
    public void setVoiceThreshold(int threshold){if(threshold<60||threshold>95)throw new IllegalArgumentException("Voice threshold outside 60–95");voiceThreshold=threshold;}
    public int gestureThreshold(){return gestureThreshold;}
    public void setGestureThreshold(int threshold){
        if(threshold<60||threshold>95)throw new IllegalArgumentException("Gesture threshold outside 60–95");
        gestureThreshold=threshold;
    }
    public CommandRegistry(Function<Intent,Result> handler){this(85,handler);}
    public CommandRegistry(int threshold,Function<Intent,Result> handler){setGestureThreshold(threshold);this.handler=Objects.requireNonNull(handler);}
    private static String normalize(String s){return java.text.Normalizer.normalize(s.strip(),java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
    public void register(Command c){
        if(commands.containsKey(c.id()))throw new IllegalArgumentException("Duplicate intent");
        for(String locale:c.phrases().keySet())if(resolve(locale,c.phrase(locale)).isPresent())throw new IllegalArgumentException("Duplicate phrase");
        commands.put(c.id(),c);
    }
    public void registerGesture(String category,String command){
        if(!Set.of("Open_Palm","Closed_Fist","Thumb_Up","Thumb_Down","Victory","Pointing_Up","ILoveYou").contains(category)||!commands.containsKey(command)||gestures.containsKey(category))throw new IllegalArgumentException("Invalid gesture mapping");
        gestures.put(category,command);
    }
    public Map<String,String> gestures(){return Collections.unmodifiableMap(gestures);}
    public List<Command> commands(){return List.copyOf(commands.values());}
    public Optional<String> resolve(String locale,String text){
        if(text==null)return Optional.empty();
        return commands.values().stream().filter(c->normalize(c.phrase(locale)).equals(normalize(text))).map(Command::id).findFirst();
    }
    private Result validate(Intent i){
        if(i==null||i.command()==null||!commands.containsKey(i.command()))return new Result(false,"unknown","");
        if(i.target()==null||i.target().isBlank())return new Result(false,"noTarget","");
        if(i.confidence()<0||i.confidence()>100)return new Result(false,"unclear","");
        if(i.modality()==Modality.GESTURE&&(!gestures.containsValue(i.command())||i.confidence()<gestureThreshold))return new Result(false,"unclear","");
        if(i.modality()==Modality.VOICE&&i.confidence()<voiceThreshold)return new Result(false,"unclear","");
        if(i.test())return new Result(false,"dryRun","");
        return null;
    }
    public Result dispatch(Intent i){
        Result invalid=validate(i);
        return invalid!=null?invalid:Objects.requireNonNull(handler.apply(i));
    }
}
