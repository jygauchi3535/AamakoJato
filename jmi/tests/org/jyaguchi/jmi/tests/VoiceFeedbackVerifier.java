package org.jyaguchi.jmi.tests;

import org.jyaguchi.jmi.voice.*;
import org.jyaguchi.jmi.remote.RemoteVoiceReply;
import org.jyaguchi.jmi.remote.RemoteProtocol;
import org.jyaguchi.jmi.remote.RemoteProtocol.Response;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

public final class VoiceFeedbackVerifier {
    private static int checks;
    private static void check(String name,boolean ok){if(!ok)throw new AssertionError(name);checks++;System.out.println("[PASS] "+name);}
    private static Component named(Component c,String name){if(name.equals(c.getName()))return c;if(c instanceof Container p)for(Component child:p.getComponents()){Component f=named(child,name);if(f!=null)return f;}return null;}
    public static void main(String[] args)throws Exception{
        if(args.length>0&&args[0].equals("fixture")){
            var input=new BufferedReader(new InputStreamReader(System.in));
            System.out.println("READY en-US True");System.out.println("LISTENING");System.out.println("SPEECH");System.out.println("HEARD START 88 Start grinding");System.out.flush();
            if(!"Starting the simulated grinder.".equals(input.readLine())){System.out.println("ERROR wrong reply");return;}
            System.out.println("SPEAKING");System.out.println("SPOKEN");System.out.println("LISTENING");System.out.println("HEARD STOP 88 Stop grinding");System.out.flush();
            if(!"Stopping the simulated grinder.".equals(input.readLine())){System.out.println("ERROR diagnostic consumed reply");return;}
            System.out.println("SPEAKING");System.out.println("TTS_ERROR");System.out.println("LISTENING");System.out.println("HEARD OFF 99 Stop listening");System.out.flush();return;
        }
        var kinds=new ArrayList<String>();var process=new AtomicReference<Process>();var javaExe=ProcessHandle.current().info().command().orElse("java");
        WindowsVoice.runProcess(new ProcessBuilder(javaExe,"-cp",System.getProperty("java.class.path"),VoiceFeedbackVerifier.class.getName(),"fixture"),process::set,e->{
            kinds.add(e.kind());
            if(e.kind().equals("heard"))return switch(e.value()){case "START"->"Starting the simulated grinder.";case "STOP"->"Stopping the simulated grinder.";default->"EXIT";};
            return "diagnostic must not write";
        });
        check("Pipe sends actual conversational reply only for final recognized command",kinds.equals(java.util.List.of("ready","listening","speech","heard","speaking","spoken","listening","heard","speaking","ttsError","listening","heard")));
        SwingUtilities.invokeAndWait(()->{
            var card=new VoiceFeedback();var phrase=(JTextArea)named(card,"jmi-conversation-heard");var reply=(JTextArea)named(card,"jmi-conversation-reply");var output=(JLabel)named(card,"jmi-conversation-audio");
            card.reset("en",true);card.audioEvent(WindowsVoice.decodeLine("READY en-US True"));
            check("Speaker ready based on reported availability",output.getText().equals("Speaker ready"));
            card.recognized("Start grinding",88);card.pending();card.response("Starting the simulated grinder.",true);
            check("Recognized words and confidence remain visible",phrase.getText().contains("Start grinding")&&phrase.getText().contains("88%"));
            check("Actual response visible separately from recognition",reply.getText().equals("Starting the simulated grinder."));
            card.audioEvent(WindowsVoice.decodeLine("SPEAKING"));check("Speaking status explicitly pauses capture",output.getText().contains("microphone paused"));
            card.audioEvent(WindowsVoice.decodeLine("SPOKEN"));check("Playback completion only after engine event",output.getText().contains("completed"));
            card.audioEvent(WindowsVoice.decodeLine("LISTENING"));check("Listening preserves prior reply and playback outcome",reply.getText().contains("Starting")&&output.getText().contains("completed"));
            card.audioEvent(WindowsVoice.decodeLine("TTS_ERROR"));check("TTS failure reports text only and retains actual reply",output.getText().contains("failed")&&reply.getText().contains("Starting"));
            card.reset("en",true);card.audioEvent(WindowsVoice.decodeLine("READY en-US False"));check("Unavailable native voice distinguished from completed playback",output.getText().contains("unavailable"));
            card.reset("en",false);card.audioEvent(WindowsVoice.decodeLine("READY en-US False"));check("Spoken replies can deliberately be disabled",output.getText().equals("Text only"));
            card.reset("ja",true);card.recognized("運転開始",90);card.response("石臼のシミュレーションを開始します。",true);check("Japanese recognition and reply retained",phrase.getText().contains("運転開始")&&reply.getText().contains("石臼"));
        });
        // Generic service opt-in and policy checks, independent of Jato.
        var invoked=new java.util.concurrent.atomic.AtomicInteger();
        var prepared=new java.util.concurrent.atomic.AtomicInteger();
        var registry=new org.jyaguchi.jmi.core.CommandRegistry(i->{invoked.incrementAndGet();return new org.jyaguchi.jmi.core.CommandRegistry.Result(true,"accepted","");});
        registry.register(new org.jyaguchi.jmi.core.CommandRegistry.Command("GO",Map.of("en","Go")));
        registry.setVoicePreparer(i->{prepared.incrementAndGet();return new org.jyaguchi.jmi.core.CommandRegistry.VoicePlan(new org.jyaguchi.jmi.core.CommandRegistry.Result(true,"accepted","","After reply."),()->registry.dispatch(i),()->{});});
        var intent=new org.jyaguchi.jmi.core.CommandRegistry.Intent("demo","GO",org.jyaguchi.jmi.core.CommandRegistry.Modality.VOICE,90,false);
        var plan=registry.prepareVoice(intent);
        check("Service opt-in can prepare without dispatch",plan.deferred()&&prepared.get()==1&&invoked.get()==0);
        check("Explicit commit invokes service only after preparation",plan.commit().get().accepted()&&invoked.get()==1);
        check("Low confidence cannot reach voice preparer",!registry.prepareVoice(new org.jyaguchi.jmi.core.CommandRegistry.Intent("demo","GO",intent.modality(),20,false)).deferred()&&prepared.get()==1);
        check("Dry run cannot reach voice preparer",!registry.prepareVoice(new org.jyaguchi.jmi.core.CommandRegistry.Intent("demo","GO",intent.modality(),90,true)).deferred()&&prepared.get()==1);
        registry.registerGesture("Thumb_Up","GO");
        var gestureIntent=new org.jyaguchi.jmi.core.CommandRegistry.Intent("demo","GO",org.jyaguchi.jmi.core.CommandRegistry.Modality.GESTURE,95,false);
        registry.setGesturePreparer(i->new org.jyaguchi.jmi.core.CommandRegistry.GesturePlan(new org.jyaguchi.jmi.core.CommandRegistry.Result(true,"gesturePending",""),()->registry.dispatch(i),()->{},()->true,2500,Set.of("STOP")));
        var gp=registry.prepareGesture(gestureIntent);
        check("Service opt-in gesture preparation is non-actuating with configured delay",gp.deferred()&&gp.delayMs()==2500&&gp.cancelCommands().contains("STOP")&&invoked.get()==1);
        check("Gesture plan commit is separately authorized",gp.commit().get().accepted()&&invoked.get()==2);
        check("Low score gesture cannot create deferred action",!registry.prepareGesture(new org.jyaguchi.jmi.core.CommandRegistry.Intent("demo","GO",gestureIntent.modality(),20,false)).deferred());
        check("Gesture dry run cannot create deferred action",!registry.prepareGesture(new org.jyaguchi.jmi.core.CommandRegistry.Intent("demo","GO",gestureIntent.modality(),95,true)).deferred());
        var response=new Response(true,"ACCEPTED","STARTING","Understood. I am starting the simulated stone grinder now.");
        var b=new ByteArrayOutputStream();RemoteProtocol.writeResponse(b,response);
        check("Actual service reply survives wire v3",response.equals(RemoteProtocol.readResponse(new ByteArrayInputStream(b.toByteArray()))));
        check("Remote client speaks service-owned result",RemoteVoiceReply.from(response,"en").equals(response.reply()));
        check("Remote decline without service reply is never success",RemoteVoiceReply.from(new Response(false,"DECLINED","IDLE"),"en").contains("declined"));
        check("Remote timeout announces uncertainty rather than successful execution",RemoteVoiceReply.from(new Response(false,"UNCERTAIN","timeout"),"en").contains("could not confirm"));
        check("Test-only reply explicitly says no command sent",RemoteVoiceReply.test("en").contains("no command was sent"));
        System.out.printf("Voice feedback checks: %d passed, 0 failed%n",checks);
    }
}
