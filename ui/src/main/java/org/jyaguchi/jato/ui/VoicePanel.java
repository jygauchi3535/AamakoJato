package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.api.LocalCommandRouter;
import org.jyaguchi.jato.twin.JatoBinding;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;

/** One explicit microphone session, pinned to a single visible local simulation. */
final class VoicePanel extends JPanel {
    private final FleetConsole owner;
    private final LocalCommandRouter router;
    private final Consumer<String> refresh;
    private final JComboBox<String> language=new JComboBox<>(new String[]{"Auto","English","Japanese"});
    private final JButton test=new JButton("Test microphone"),on=new JButton("Listen"),off=new JButton("Mic off");
    private final JCheckBox speak=new JCheckBox("Speak replies",true);
    private final JLabel status=new JLabel(),guide=new JLabel(),feedback=new JLabel("No audio is recorded to disk.");
    private long generation;
    private Process process;
    private String pinned;
    private boolean japanese;
    VoicePanel(FleetConsole owner,LocalCommandRouter router,Consumer<String> refresh){
        super(new BorderLayout(2,2));this.owner=owner;this.router=router;this.refresh=refresh;
        setBackground(new Color(230,244,245));
        var bar=new JPanel(new FlowLayout(FlowLayout.LEFT,6,2));bar.setOpaque(false);
        bar.add(language);bar.add(test);bar.add(on);bar.add(off);bar.add(speak);bar.add(status);
        add(bar,BorderLayout.NORTH);add(guide,BorderLayout.CENTER);add(feedback,BorderLayout.SOUTH);
        guide.setForeground(new Color(12,98,100));guide.setBorder(BorderFactory.createEmptyBorder(1,8,1,0));
        feedback.setBorder(BorderFactory.createEmptyBorder(1,8,2,0));
        language.addActionListener(e->phrases(language.getSelectedIndex()==2));
        test.addActionListener(e->begin(true));on.addActionListener(e->begin(false));
        off.addActionListener(e->end("Microphone off. Simulation state unchanged."));
        phrases(false);end("Select Test microphone or Listen. Uses the Windows default input.");
    }
    private void phrases(boolean ja){
        japanese=ja;
        guide.setText(ja?"運転開始    /    運転停止    /    運転再開    /    もう一度    /    状態確認    /    音声終了":
            "Start grinding    /    Stop grinding    /    Resume grinding    /    New batch    /    Check status    /    Stop listening");
        LocalUI.fit(guide,guide.getText());
    }
    private void note(String msg){
        feedback.setText(msg);feedback.setToolTipText(msg);LocalUI.fit(feedback,msg);
    }
    void changed(){
        if(pinned!=null)end("Device changed. Microphone off.");
        else status.setText("OFF   /   "+Objects.toString(owner.activeDevice(),"No twin"));
    }
    void end(String msg){
        generation++;pinned=null;
        if(process!=null){process.destroyForcibly();process=null;}
        off.setEnabled(false);on.setEnabled(true);test.setEnabled(true);language.setEnabled(true);speak.setEnabled(true);
        changed();note(msg);
    }
    private void begin(boolean dry){
        String id=owner.activeDevice();
        if(id==null||owner.session(id).mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION){
            note("Select an unassigned simulation first.");return;
        }
        if(!System.getProperty("os.name","").startsWith("Windows")){note("This speech adapter requires Windows desktop.");return;}
        pinned=id;long token=++generation;
        on.setEnabled(false);test.setEnabled(false);off.setEnabled(true);language.setEnabled(false);speak.setEnabled(false);
        status.setText("Opening microphone / "+id);note("Waiting for Windows Speech...");
        var args=new ArrayList<>(java.util.List.of("powershell.exe","-NoLogo","-NoProfile","-NonInteractive","-File",
            Path.of("voice","WindowsSpeech.ps1").toAbsolutePath().toString(),"-Language",
            new String[]{"auto","en","ja"}[language.getSelectedIndex()]));
        args.add("-OwnerId");args.add(Long.toString(ProcessHandle.current().pid()));
        if(speak.isSelected())args.add("-Speak");
        Thread.ofPlatform().daemon().start(()->run(token,args,dry));
    }
    private void run(long token,ArrayList<String> args,boolean dry){
        Process child=null;
        try{
            child=new ProcessBuilder(args).redirectErrorStream(true).start();
            final Process p=child;
            SwingUtilities.invokeAndWait(()->{if(token==generation)process=p;else p.destroyForcibly();});
            try(var input=p.inputReader(StandardCharsets.UTF_8);var output=p.outputWriter(StandardCharsets.UTF_8)){
                String line;
                while((line=input.readLine())!=null){
                    final String data=line;
                    var task=new FutureTask<String>(()->token==generation?receive(data,dry):"EXIT");
                    SwingUtilities.invokeLater(task);String response=task.get();
                    if("EXIT".equals(response))return;
                    if(response!=null){output.write(response);output.newLine();output.flush();}
                }
            }
            throw new IOException("Speech process closed. Check microphone access and installed speech languages.");
        }catch(Exception ex){
            SwingUtilities.invokeLater(()->{if(token==generation)end("Speech unavailable: "+ex.getMessage());});
        }finally{if(child!=null)child.destroyForcibly();}
    }
    private String receive(String data,boolean dry){
        if(data.startsWith("READY ")){
            String[] info=data.split(" ");phrases(info[1].startsWith("ja"));
            status.setText((dry?"TEST":"LISTENING")+"  /  "+info[1]+"  /  "+pinned);
            note((dry?"Test only. Say a phrase. No commands will run.":"Simulation only. Say one phrase at a time.")+
                 (info[2].equalsIgnoreCase("true")?" Spoken replies on.":" Text replies only."));
            return null;
        }
        if(!data.startsWith("HEARD ")){end("Speech adapter: "+data);return "EXIT";}
        String[] fields=data.split(" ",4);int score=Integer.parseInt(fields[2]);
        if("OFF".equals(fields[1])&&score>=65){end("Microphone off. Simulation state unchanged.");return "EXIT";}
        var binding=owner.session(pinned);
        if(!pinned.equals(owner.activeDevice())||binding.mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION){
            end("Target changed. Microphone off.");return "EXIT";
        }
        var result=router.voice(pinned,owner.activeDevice(),fields[1],score,dry);
        if(result.accepted())refresh.accept(pinned);
        var s=binding.snapshot();
        String details=String.format(Locale.ROOT,"%.2f kg / %.0f rpm",s.remainingKg(),s.rpm());
        note(fields[3]+"  ("+score+"%)   /   "+(result.accepted()?s.state()+"   /   "+details:result.message()));
        if(dry)return japanese?"テストです":"Test only";
        if(!result.accepted())return japanese?"実行できません":"Command declined";
        if(fields[1].equals("STATUS"))return japanese?String.format(Locale.ROOT,"残り %.2f キロ、毎分 %.0f 回転",s.remainingKg(),s.rpm()):
            String.format(Locale.ROOT,"%s. %.2f kilograms remaining. %.0f RPM",s.state(),s.remainingKg(),s.rpm());
        return fields[1].equals("STOP")?(japanese?"停止します":"Stopping"):(japanese?"開始します":"Starting");
    }
}
