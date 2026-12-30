package org.jyaguchi.jato.ui;
import java.awt.*;
import java.net.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.*;
import javax.swing.*;
import org.jyaguchi.jato.api.*;
import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.twin.*;
import org.jyaguchi.jmi.remote.*;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
public final class RemoteInteractionVerifier {
    static int checks;static JatoBinding binding;static RemoteReceiverPanel panel;
    static final AtomicReference<String> selected=new AtomicReference<>();
    static final AtomicInteger refresh=new AtomicInteger();
    static void check(String name,boolean result){if(!result)throw new AssertionError(name);checks++;System.out.println("[PASS] "+name);}
    static Component find(Component c,String name){if(name.equals(c.getName()))return c;if(c instanceof Container p)for(Component child:p.getComponents()){Component f=find(child,name);if(f!=null)return f;}return null;}
    static Request req(String token,String id,String phrase){return RemoteProtocol.request(token,Operation.TEXT,id,"en",phrase);}
    static JatoSimulator.State state()throws Exception{var value=new AtomicReference<JatoSimulator.State>();SwingUtilities.invokeAndWait(()->value.set(binding.snapshot().state()));return value.get();}
    public static void main(String[] args)throws Exception {
        final int port;try(var temp=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){port=temp.getLocalPort();}
        var token=new AtomicReference<String>();
        SwingUtilities.invokeAndWait(()->{
            try{
                LocalUI.load(Path.of("config"));
                var desc=JatoRegistry.load(Path.of("config/fleet-demo.properties")).exact("JATO-JP-000001").orElseThrow();
                selected.set(desc.id());binding=new JatoBinding(desc,SimulationConfig.load(Path.of("config/twin-simulation.properties")),System.out::println);
                var router=new LocalCommandRouter(java.util.List.of(binding),System.out::println);
                var registry=VoicePanel.createCommands(selected::get,id->id.equals(desc.id())?binding:null,router,id->refresh.incrementAndGet());
                panel=new RemoteReceiverPanel(selected::get,()->desc.id().equals(selected.get())&&binding.mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION,registry);
                ((JSpinner)find(panel,"jmi-remote-port")).setValue(port);
                if(!binding.bind())throw new AssertionError("Fixture bind failed");
                ((JButton)find(panel,"jmi-remote-start")).doClick(0);
                check("Bound endpoint cannot open remote session",((JTextField)find(panel,"jmi-remote-key")).getText().isEmpty());
                if(!binding.unbind())throw new AssertionError("Fixture unbind failed");
                ((JCheckBox)find(panel,"jmi-remote-multimodal")).setSelected(true);
                ((JButton)find(panel,"jmi-remote-start")).doClick(0);
                token.set(((JTextField)find(panel,"jmi-remote-key")).getText());
            }catch(Exception e){throw new RuntimeException(e);}
        });
        try{
            String key=token.get(),id=selected.get();
            check("Explicit host start creates session key",key.length()==64);
            check("Remote connection test does not start simulator",RemoteClient.send(port,RemoteProtocol.request(key,Operation.PING,id,"en","")).accepted()&&state()==JatoSimulator.State.IDLE);
            check("Wrong target cannot start",!RemoteClient.send(port,req(key,"WRONG","Start grinding")).accepted()&&state()==JatoSimulator.State.IDLE);
            Request start=req(key,id,"Start grinding");
            check("Remote text starts real simulator without manual start",RemoteClient.send(port,start).accepted()&&state()==JatoSimulator.State.STARTING&&refresh.get()==1);
            check("Replay cannot start again",!RemoteClient.send(port,start).accepted()&&refresh.get()==1);
            check("Remote text stops real simulator",RemoteClient.send(port,req(key,id,"Stop grinding")).accepted()&&state()==JatoSimulator.State.STOPPING&&refresh.get()==2);
            check("Actual adapter rejects low remote voice confidence",RemoteClient.send(port,RemoteProtocol.request(key,Operation.VOICE,id,"en","Check status",64)).code().equals("LOW_CONFIDENCE")&&refresh.get()==2);
            check("Actual adapter remote voice status",RemoteClient.send(port,RemoteProtocol.request(key,Operation.VOICE,id,"en","Check status",66)).accepted()&&refresh.get()==3);
            check("Actual adapter remote gesture status",RemoteClient.send(port,RemoteProtocol.request(key,Operation.GESTURE,id,"en","Pointing_Up",66)).accepted()&&refresh.get()==4);
            SwingUtilities.invokeAndWait(()->binding.advance(0.1));
            var startVoice=RemoteClient.send(port,RemoteProtocol.request(key,Operation.VOICE,id,"en","Start grinding",66));
            check("Actual adapter voice START changes simulator state",startVoice.accepted()&&state()==JatoSimulator.State.STARTING&&refresh.get()==5);
            check("Remote voice START reply from actual service",startVoice.reply().contains("starting the simulated stone grinder")&&RemoteVoiceReply.from(startVoice,"en").equals(startVoice.reply()));
            var already=RemoteClient.send(port,RemoteProtocol.request(key,Operation.VOICE,id,"en","Start grinding",90));
            check("Already running voice command reports decline and no false success",!already.accepted()&&already.reply().contains("already running")&&refresh.get()==5);
            var stopVoice=RemoteClient.send(port,RemoteProtocol.request(key,Operation.VOICE,id,"ja","運転停止",90));
            check("Actual adapter remote Japanese voice STOP changes state",stopVoice.accepted()&&state()==JatoSimulator.State.STOPPING&&refresh.get()==6);
            check("Japanese service-owned reply transported",stopVoice.reply().contains("停止")&&RemoteVoiceReply.from(stopVoice,"ja").equals(stopVoice.reply()));
            SwingUtilities.invokeAndWait(()->binding.advance(.2));
            check("Fresh remote START still works",RemoteClient.send(port,RemoteProtocol.request(key,Operation.VOICE,id,"en","Start grinding",66)).accepted()&&state()==JatoSimulator.State.STARTING&&refresh.get()==7);
            check("Actual adapter gesture STOP changes simulator state",RemoteClient.send(port,RemoteProtocol.request(key,Operation.GESTURE,id,"en","Open_Palm",66)).accepted()&&state()==JatoSimulator.State.STOPPING&&refresh.get()==8);
            SwingUtilities.invokeAndWait(()->selected.set("CHANGED"));
            check("Changed selection blocks pinned session",RemoteClient.send(port,req(key,id,"Start grinding")).code().equals("POLICY")&&refresh.get()==8);
            SwingUtilities.invokeAndWait(()->panel.revoke("Target changed"));
            SwingUtilities.invokeAndWait(()->check("Host revoke clears secret",((JTextField)find(panel,"jmi-remote-key")).getText().isEmpty()));
            try{RemoteClient.send(port,req(key,id,"Start grinding"));throw new AssertionError("revoked receiver accepted");}catch(java.io.IOException expected){check("Revoked receiver cannot receive commands",true);}
            System.out.printf("Remote Jato checks: %d passed, 0 failed%n",checks);
        }finally{SwingUtilities.invokeAndWait(panel::dispose);}
    }
}
