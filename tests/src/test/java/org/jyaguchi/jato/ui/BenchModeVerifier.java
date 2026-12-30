package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.twin.*;
import org.jyaguchi.jato.twin.JatoBinding.OperationMode;
import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.api.*;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import java.nio.file.Path;
import java.util.*;

public final class BenchModeVerifier {
    private static int count;
    static void ck(boolean b,String msg){if(!b)throw new AssertionError(msg);System.out.println("[PASS] "+msg);count++;}
    static class Fake implements BenchControl {
        Observation current=new Observation("jato-test",true,false,"OFF","OFF",true);
        int on,off;boolean busy;
        public Observation observation(){return current;}
        public boolean busy(){return busy;}
        public boolean request(boolean run){if(run&&!current.ready())return false;if(run)on++;else off++;return true;}
        void state(boolean fresh,boolean armed,String req,String ack,boolean reconciled){current=new Observation("jato-test",fresh,armed,req,ack,reconciled);}
    }
    public static void main(String[] args)throws Exception {
        LocalUI.load(Path.of("config"));
        var desc=JatoRegistry.load(Path.of("config/fleet-demo.properties")).exact("JATO-JP-000001").orElseThrow();
        var b=new JatoBinding(desc,SimulationConfig.load(Path.of("config/twin-simulation.properties")),x->{});
        var link=new Fake();
        ck(b.operationMode()==OperationMode.CYBER_ONLY,"Default cyber-only");
        ck(b.start()&&link.on==0,"Cyber-only never routes hardware command");
        ck(!b.setOperationMode(OperationMode.CYBER_PHYSICAL,link),"Running virtual twin cannot switch modes");
        b.stop();for(int i=0;i<300;i++)b.advance(.05);
        var savedCyber=b.snapshot();
        link.state(false,false,"UNKNOWN","UNKNOWN",false);
        ck(!b.setOperationMode(OperationMode.CYBER_PHYSICAL,link),"Unknown output prevents physical binding");
        link.state(true,false,"OFF","OFF",true);
        ck(b.setOperationMode(OperationMode.CYBER_PHYSICAL,link)&&link.on==0,"Explicit CPS binding, no automatic ON");
        ck(!b.canStart()&&!b.start(),"Unarmed relay cannot start");
        link.state(true,true,"OFF","OFF",true);
        ck(b.start()&&link.on==1,"Bound start submits one ON request");
        link.state(true,false,"ON","OFF",false);b.advance(.05);
        ck(b.snapshot().rpm()==0,"Pending ON does not animate");
        link.state(true,false,"ON","ON",true);b.advance(.05);
        ck(b.snapshot().rpm()>0,"Fresh ON acknowledgement starts virtual rotation");
        for(int i=0;i<900;i++)b.advance(.05);
        ck(b.snapshot().rpm()>0&&b.snapshot().remainingKg()==0&&b.snapshot().collectedKg()==0&&link.off==0,"45 seconds of relay animation without simulated grain or automatic virtual depletion STOP");
        ck(b.batchNotice().isEmpty(),"No synthetic batch notices in physical bench");
        ck(!b.setOperationMode(OperationMode.CYBER_ONLY,link),"Cannot unbind while acknowledged ON");
        ck(b.stop()&&link.off==1,"STOP submits OFF");
        link.state(true,false,"OFF","ON",false);b.advance(.05);
        ck(b.snapshot().rpm()>0,"Virtual animation follows reported ON until OFF report");
        link.state(true,false,"OFF","OFF",true);b.advance(.05);
        ck(b.snapshot().rpm()==0,"Acknowledged OFF halts virtual rotation");
        link.state(true,false,"ON","ON",true);b.advance(.05);
        ck(b.snapshot().rpm()>0,"External acknowledged bench ON synchronizes virtual rotation");
        link.state(false,false,"UNKNOWN","UNKNOWN",false);b.advance(.05);
        ck(b.snapshot().rpm()==0,"Lost observation halts animation");
        link.state(true,false,"ON","ON",true);b.advance(.05);
        ck(b.snapshot().rpm()==0,"Stale or resumed ON after loss does not restart animation");
        link.state(true,false,"OFF","OFF",true);b.advance(.05);
        ck(b.setOperationMode(OperationMode.PHYSICAL_ONLY,link),"Switch to physical-only after OFF");
        link.state(true,true,"OFF","OFF",true);
        var router=new LocalCommandRouter(List.of(b),x->{});
        var commands=VoicePanel.createCommands(desc::id,id->b,router,id->{});
        var voice=new Intent(desc.id(),"START",Modality.VOICE,95,false,"en");
        var plan=commands.prepareVoice(voice);
        ck(plan.commit()!=null&&link.on==1,"Voice acknowledgement precedes physical request");
        ck(plan.commit().get().accepted()&&link.on==2,"Existing voice START queues relay");
        link.state(true,false,"ON","ON",true);
        var before=b.snapshot();for(int i=0;i<20;i++)b.advance(.05);
        ck(b.snapshot().equals(before),"Physical-only freezes virtual dynamics");
        ck(router.gesture(desc.id(),desc.id(),"STOP",95,false).accepted()&&link.off==2,"Existing gesture STOP queues OFF");
        link.state(true,true,"OFF","OFF",true);
        ck(!router.voice(desc.id(),desc.id(),"START",95,true).accepted()&&link.on==2,"Voice test cannot energize relay");
        ck(b.setOperationMode(OperationMode.CYBER_ONLY,link)&&link.on==2,"Safe mode exit does not request ON");
        ck(b.snapshot().equals(savedCyber),"Original cyber-only batch preserved across bench operation");
        String wire="schema=AJ-CPS-BENCH-2\ndevice=jato-test\nauth=READY\narmed=YES\nrequested=OFF\nacknowledged=OFF\ncommand_id=3\nack_id=3\nage_ms=2\nmeasured=UNAVAILABLE\n";
        ck(BenchLink.parse(wire).ready(),"Validated bench status parser");
        try{BenchLink.parse(wire.replace("ack_id=3","ack_id=4"));throw new AssertionError("Invalid ack accepted");}
        catch(java.io.IOException expected){ck(true,"Impossible ACK rejected");}
        System.out.println("Bench mode checks: "+count+" passed; software only");
    }
}
