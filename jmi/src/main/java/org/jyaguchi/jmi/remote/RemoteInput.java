package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.voice.VoiceEngine;
import org.jyaguchi.jmi.gesture.GestureGate;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
import java.util.*;

/** Client-side evidence filter. Host independently validates modality, mapping and score.
 * This is not cryptographic attestation of the recognizer or human operator. */
public final class RemoteInput {
    public record Endpoint(int port,String token,String target,String language){
        public Request request(Operation operation,String evidence,int confidence){
            return RemoteProtocol.request(token,operation,target,language,evidence,confidence);
        }
    }
    private final RemoteProfile profile;
    private final GestureGate gate=new GestureGate(true);
    private boolean armed;
    public RemoteInput(RemoteProfile profile){this.profile=Objects.requireNonNull(profile);}
    public Optional<Request> voice(Endpoint endpoint,VoiceEngine.Event event,boolean live){
        if(!live||!profile.multimodal()||!profile.language().equals(endpoint.language())||!event.kind().equals("heard")||event.confidence()<profile.voiceThreshold()||event.confidence()>100)return Optional.empty();
        return profile.commands().stream().filter(c->c.id().equals(event.value()))
            .filter(c->normalized(c.phrase("en")).equals(normalized(event.detail())))
            .findFirst().map(c->endpoint.request(Operation.VOICE,c.phrase("en"),event.confidence()));
    }
    private static String normalized(String s){return s==null?"":java.text.Normalizer.normalize(s.strip(),java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
    public void arm(boolean value){armed=value&&profile.multimodal();gate.reset();}
    public boolean armed(){return armed;}
    public record GestureResult(GestureGate.Decision decision,Optional<Request> request){}
    public GestureResult gesture(Endpoint e,String category,int score,long millis,boolean aiReady){
        if(!aiReady||!profile.language().equals(e.language())){arm(false);return new GestureResult(new GestureGate.Decision(GestureGate.Stage.NEUTRAL,0,Optional.empty()),Optional.empty());}
        var decision=gate.evaluate(category,score,millis,profile.gestures().containsKey(category),profile.gestureThreshold());
        Optional<Request> r=Optional.empty();
        if(armed&&decision.approval().isPresent()){
            r=Optional.of(e.request(Operation.GESTURE,category,decision.approval().get()));
            arm(false); // Explicit rearm and fresh neutral release for every remote action.
        }
        return new GestureResult(decision,r);
    }
}
