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
    private final Map<String,Command> commands=new LinkedHashMap<>();
    private final Function<Intent,Result> handler;
    public CommandRegistry(Function<Intent,Result> handler){this.handler=Objects.requireNonNull(handler);}
    private static String normalize(String s){return java.text.Normalizer.normalize(s.strip(),java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
    public void register(Command c){
        if(commands.containsKey(c.id()))throw new IllegalArgumentException("Duplicate intent");
        for(String locale:c.phrases().keySet())if(resolve(locale,c.phrase(locale)).isPresent())throw new IllegalArgumentException("Duplicate phrase");
        commands.put(c.id(),c);
    }
    public List<Command> commands(){return List.copyOf(commands.values());}
    public Optional<String> resolve(String locale,String text){
        if(text==null)return Optional.empty();
        return commands.values().stream().filter(c->normalize(c.phrase(locale)).equals(normalize(text))).map(Command::id).findFirst();
    }
    public Result dispatch(Intent i){
        if(i==null||i.command()==null||!commands.containsKey(i.command()))return new Result(false,"unknown","");
        if(i.target()==null||i.target().isBlank())return new Result(false,"noTarget","");
        if(i.confidence()<0||i.confidence()>100)return new Result(false,"unclear","");
        if(i.test())return new Result(false,"dryRun","");
        return Objects.requireNonNull(handler.apply(i));
    }
}
