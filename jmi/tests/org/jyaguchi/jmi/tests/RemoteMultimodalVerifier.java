package org.jyaguchi.jmi.tests;
import org.jyaguchi.jmi.remote.*;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.voice.VoiceEngine;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.atomic.*;
import javax.swing.SwingUtilities;

public final class RemoteMultimodalVerifier {
    static int checks;
    static void check(String name,boolean ok){if(!ok)throw new AssertionError(name);checks++;System.out.println("[PASS] "+name);}
    static VoiceEngine.Event event(String kind,String id,int score,String phrase){return new VoiceEngine.Event(kind,id,score,phrase);}
    static RemoteInput.GestureResult pose(RemoteInput i,RemoteInput.Endpoint ep,int score,long start){
        RemoteInput.GestureResult r=null;
        for(long t=start;t<=start+1000;t+=100)r=i.gesture(ep,"Thumb_Up",score,t,true);
        return r;
    }
    public static void main(String[] args)throws Exception{
        var last=new AtomicReference<Intent>();var calls=new AtomicInteger();
        var reg=new CommandRegistry(65,i->{last.set(i);calls.incrementAndGet();return new Result(true,"ok",i.command());});
        reg.setVoiceThreshold(65);reg.register(new Command("START",Map.of("en","Start grinding","ja","運転開始")));reg.registerGesture("Thumb_Up","START");
        try(var text=new RemoteSession("SIM",reg,()->true)){
            check("Text-only session rejects voice",text.dispatch(RemoteProtocol.request(text.token(),Operation.VOICE,"SIM","en","Start grinding",90)).code().equals("MODALITY_DISABLED"));
            check("Text-only session rejects gesture",text.dispatch(RemoteProtocol.request(text.token(),Operation.GESTURE,"SIM","en","Thumb_Up",90)).code().equals("MODALITY_DISABLED"));
        }
        var session=new RemoteSession("SIM",reg,()->true,Clock.systemUTC(),true);
        try(var server=new RemoteServer(0,session,SwingUtilities::invokeLater,r->{})){
            var ep=new RemoteInput.Endpoint(server.port(),session.token(),"SIM","en");
            java.util.function.Function<Request,Response> send=r->{try{return RemoteClient.send(ep.port(),r);}catch(Exception e){throw new RuntimeException(e);}};
            var reply=send.apply(ep.request(Operation.PROFILE,"",100));
            var p=RemoteProfile.decode(reply.detail(),"en");
            check("Authenticated command catalog returns policy and mapping",reply.accepted()&&p.multimodal()&&p.voiceThreshold()==65&&p.gestures().get("Thumb_Up").equals("START")&&calls.get()==0);
            var ja=RemoteProfile.decode(send.apply(RemoteProtocol.request(ep.token(),Operation.PROFILE,"SIM","ja","",100)).detail(),"ja");
            check("Unicode grammar from host",ja.commands().getFirst().phrase("ja").equals("運転開始"));
            check("Wrong-language profile rejected",rejectProfile(reply.detail(),"ja"));
            var filter=new RemoteInput(p);
            for(var kind:List.of("ready","speech","level","partial","rejected","noMatch","noMatchSpeech","audioProblem"))
                check("No dispatch from "+kind,filter.voice(ep,event(kind,"START",90,"Start grinding"),true).isEmpty());
            check("Dry-run recognition never sends",filter.voice(ep,event("heard","START",90,"Start grinding"),false).isEmpty());
            check("Unknown or inconsistent final speech blocked",filter.voice(ep,event("heard","START",90,"Stop grinding"),true).isEmpty());
            check("Low local confidence blocked",filter.voice(ep,event("heard","START",64,"Start grinding"),true).isEmpty());
            check("Host independently rejects low score",send.apply(ep.request(Operation.VOICE,"Start grinding",64)).code().equals("LOW_CONFIDENCE"));
            check("Host rejects unmapped gesture",send.apply(ep.request(Operation.GESTURE,"Victory",90)).code().equals("UNKNOWN_COMMAND"));
            check("Host rejects low gesture confidence",send.apply(ep.request(Operation.GESTURE,"Thumb_Up",64)).code().equals("LOW_CONFIDENCE"));
            check("Wrong spoken phrase rejected",send.apply(ep.request(Operation.VOICE,"Start",90)).code().equals("UNKNOWN_COMMAND"));
            var r=filter.voice(ep,event("heard","START",66,"Start grinding"),true).orElseThrow();
            check("Final voice over real TCP reaches registry as VOICE",send.apply(r).accepted()&&last.get().modality()==Modality.VOICE&&last.get().confidence()==66&&calls.get()==1);
            check("Voice replay cannot execute",send.apply(r).code().equals("REPLAY")&&calls.get()==1);
            for(int t=0;t<=500;t+=100)filter.gesture(ep,"None",0,t,true);
            check("Preview gesture cannot send",pose(filter,ep,90,600).request().isEmpty());
            filter.arm(true);check("Arming requires fresh neutral",pose(filter,ep,90,2000).request().isEmpty());
            for(int t=3100;t<=3600;t+=100)filter.gesture(ep,"None",0,t,true);
            Optional<Request> gesture=Optional.empty();
            for(int t=3700;t<=4800;t+=100){var g=filter.gesture(ep,"Thumb_Up",66,t,true);if(g.request().isPresent()){check("Single approval only",gesture.isEmpty());gesture=g.request();}}
            check("Sustained armed gesture approves one action",gesture.isPresent()&&!filter.armed());
            var gr=gesture.orElseThrow();check("Gesture over real TCP reaches registry as GESTURE",send.apply(gr).accepted()&&last.get().modality()==Modality.GESTURE&&last.get().confidence()==66&&calls.get()==2);
            check("Gesture replay cannot execute",send.apply(gr).code().equals("REPLAY")&&calls.get()==2);
            filter.arm(true);filter.gesture(ep,"None",0,5000,false);check("AI loss disarms",!filter.armed());
            check("Unsupported voice locale denied",send.apply(RemoteProtocol.request(ep.token(),Operation.VOICE,"SIM","ne","Start grinding",90)).code().equals("INVALID"));
            check("Wrong target denied",send.apply(RemoteProtocol.request(ep.token(),Operation.GESTURE,"OTHER","en","Thumb_Up",90)).code().equals("TARGET"));
        }
        System.out.printf("Remote multimodal checks: %d passed, 0 failed%n",checks);
    }
    static boolean rejectProfile(String data,String lang){try{RemoteProfile.decode(data,lang);return false;}catch(Exception e){return true;}}
}
