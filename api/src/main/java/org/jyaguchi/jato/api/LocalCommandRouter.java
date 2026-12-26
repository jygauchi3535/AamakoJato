package org.jyaguchi.jato.api;

import java.util.*;
import java.util.function.Consumer;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.twin.JatoSimulator.State;

/** Local console command boundary; not a network API or authority to operate real machinery.
 * All calls must be serialized on the simulation's event-dispatch thread. */
public final class LocalCommandRouter {
    public enum Action { START, STOP, RESTART, STATUS }
    /** deviceId is present only when an exact registered target was resolved for a supported action. */
    public record Result(boolean accepted,String message,String deviceId) {}
    private final Map<String,JatoBinding> targets=new HashMap<>();
    private final Consumer<String> audit;
    public LocalCommandRouter(Collection<JatoBinding> bindings,Consumer<String> audit) {
        this.audit=Objects.requireNonNull(audit);
        for(var b:bindings)register(b);
    }
    public void register(JatoBinding b){
        var keys=List.of(b.descriptor().id().toUpperCase(Locale.ROOT),b.descriptor().uuid().toString().toUpperCase(Locale.ROOT));
        for(String id:keys)if(targets.containsKey(id))throw new IllegalArgumentException("Duplicate command target");
        for(String id:keys)targets.put(id,b);
    }
    public Result executeTyped(String text){return route(text,"Typed");}
    public Result voice(String pinned,String active,String action,int confidence,boolean test){
        var b=targets.get(pinned);
        if(b==null||!pinned.equals(active)||!b.descriptor().id().equals(pinned)
                ||b.mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION)
            return new Result(false,"Select an unassigned simulated twin.",null);
        if(!Set.of("START","STOP","RESUME","STATUS","RESTART").contains(action)
                ||confidence>100||confidence<(action.equals("STOP")?55:80))
            return new Result(false,"Unclear command. Please repeat.",null);
        if(test)return new Result(false,"Test only. No command sent.",null);
        if(action.equals("RESUME")&&b.snapshot().state()!=State.STOPPED)
            return new Result(false,"Resume requires a paused batch.",pinned);
        return route(pinned+" "+(action.equals("RESUME")?"START":action),"Voice");
    }
    private Result route(String text,String source){
        if(text==null||text.length()>128)return reject("Invalid command.");
        String[] tokens=text.strip().split("\\s+");
        if(tokens.length!=2)return reject("Use exact device ID or UUID, followed by START, STOP, RESTART, or STATUS.");
        JatoBinding target=targets.get(tokens[0].toUpperCase(Locale.ROOT));
        if(target==null)return reject("Unknown exact device ID or UUID; no command delivered.");
        final Action action;
        try{action=Action.valueOf(tokens[1].toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException e){return reject("Unknown command; no command delivered.");}
        State state=target.snapshot().state();
        boolean accepted=switch(action){
            case START -> state!=State.COMPLETED&&target.start();
            case STOP -> target.stop();
            case RESTART -> state==State.COMPLETED&&target.start();
            case STATUS -> true;
        };
        String description=target.descriptor().id()+" | "+target.mode()+" | "+action+" | "+
            (accepted?"accepted; state "+target.snapshot().state():"rejected in "+state+(state==State.COMPLETED?" (use RESTART for a new virtual batch)":""));
        audit.accept(source+" local command: "+description);
        return new Result(accepted,description,target.descriptor().id());
    }
    private Result reject(String reason){audit.accept("Typed local command rejected: "+reason);return new Result(false,reason,null);}
}
