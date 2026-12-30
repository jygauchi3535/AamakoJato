package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.api.LocalCommandRouter;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.twin.JatoSimulator;
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.deployment.Preferences;
import org.jyaguchi.jmi.ui.InteractionPanel;
import org.jyaguchi.jmi.remote.RemoteReceiverPanel;
import javax.swing.*;
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Jato adapter only: command catalog and existing simulation safety boundary. */
final class VoicePanel extends JPanel {
    private final InteractionPanel center;
    private final RemoteReceiverPanel remote;
    private final JPanel interactionCards=new JPanel(new CardLayout());
    VoicePanel(FleetConsole owner,LocalCommandRouter router,Consumer<String> refresh){
        super(new BorderLayout());
        Path module=LocalUI.configDir().resolveSibling("jmi");
        // The headless language test loads temporary config; module location remains project relative.
        if(!Files.isDirectory(module))module=Path.of("jmi").toAbsolutePath();
        CommandRegistry commands=createCommands(owner::activeDevice,owner::session,router,refresh);
        try{
            center=new InteractionPanel(module,new Texts(module.resolve("config/languages")),new Preferences(Preferences.defaultFile()),commands,LocalUI::locale,owner::activeDevice,LocalUI::fit);
        }catch(java.io.IOException e){throw new IllegalStateException("JMI language resources missing",e);}
        center.setVoiceLifecycle(owner::muteGrindingForSpeech,owner::voiceTrace);
        center.setGestureTrace(owner::gestureTrace);
        remote=new RemoteReceiverPanel(owner::activeDevice,()->{
            String selected=owner.activeDevice();
            return selected!=null&&owner.session(selected)!=null&&!owner.session(selected).isPhysicalMode()&&owner.session(selected).mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION;
        },commands);
        interactionCards.add(center,"local");interactionCards.add(remote,"remote");
        JPanel modeSelector=new JPanel(new GridLayout(1,2,5,0));
        JToggleButton local=new JToggleButton("Local",true), remoteMode=new JToggleButton("Remote receiver");
        local.setName("jmi-mode-local");remoteMode.setName("jmi-mode-remote");
        ButtonGroup modes=new ButtonGroup();modes.add(local);modes.add(remoteMode);modeSelector.add(local);modeSelector.add(remoteMode);
        local.addActionListener(e->{remote.revoke("Local interaction selected.");((CardLayout)interactionCards.getLayout()).show(interactionCards,"local");});
        remoteMode.addActionListener(e->{center.deactivate();((CardLayout)interactionCards.getLayout()).show(interactionCards,"remote");});
        add(modeSelector,BorderLayout.NORTH);add(interactionCards,BorderLayout.CENTER);
    }
    static CommandRegistry createCommands(java.util.function.Supplier<String> selected,java.util.function.Function<String,JatoBinding> sessions,LocalCommandRouter router,Consumer<String> refresh){
        // One policy instance shared by the UI gate, registry, and application router.
        final CommandRegistry[] policy=new CommandRegistry[1];
        CommandRegistry commands=new CommandRegistry(65,intent->{
            String active=selected.get();
            if(active==null||!active.equals(intent.target())||sessions.apply(active)==null)
                return new Result(false,"noTarget","Select a registered simulated twin.");
            if(sessions.apply(active).mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION)
                return new Result(false,"declined","Target is a bound emulated endpoint; unbind to use Smart Interaction.");
            if(intent.modality()==Modality.GESTURE&&(!Set.of("START","STOP","RESUME","STATUS").contains(intent.command())||intent.confidence()<policy[0].gestureThreshold()))return new Result(false,"declined","");
            var result=intent.modality()==Modality.GESTURE?router.gesture(intent.target(),active,intent.command(),intent.confidence(),intent.test(),policy[0].gestureThreshold()):router.voice(intent.target(),active,intent.command(),intent.confidence(),intent.test(),policy[0].voiceThreshold());
            if(result.accepted())refresh.accept(active);
            var s=sessions.apply(active).snapshot();
            String details=LocalUI.t(s.state().name())+String.format(Locale.ROOT,"  /  %.2f kg  /  %.0f rpm",s.remainingKg(),s.rpm());
            String message=result.accepted()?"accepted":intent.confidence()<(intent.modality()==Modality.GESTURE?policy[0].gestureThreshold():policy[0].voiceThreshold())?"unclear":"declined";
            String reply=reply(intent.command(),intent.language(),result.accepted(),s);
            if(sessions.apply(active).isPhysicalMode()){
                boolean ja="ja".equals(intent.language());
                details=sessions.apply(active).physicalStatus()+" | physical grain=UNAVAILABLE";
                reply=!result.accepted()?(ja?"リレー指令は拒否されました。":"Relay command declined. Check the bench status."):
                    intent.command().equals("STATUS")?(ja?"リレーの報告状態を確認してください。":"See the reported relay output status. Motor motion is not measured."):
                    (ja?"リレー指令を受け付けました。応答を確認してください。":"Relay request queued. Awaiting device acknowledgement.");
            }
            return new Result(result.accepted(),message,result.message()+"\n"+details,reply);
        });
        policy[0]=commands;commands.setVoiceThreshold(65);
        commands.register(command("START","Start grinding","जाँतो चलाऊ","運転開始","पीसना शुरू करो","Mulai menggiling","开始研磨"));
        commands.register(command("STOP","Stop grinding","जाँतो रोक","運転停止","पीसना बंद करो","Berhenti menggiling","停止研磨"));
        commands.register(command("RESUME","Resume grinding","फेरि चलाऊ","運転再開","फिर से शुरू करो","Lanjutkan menggiling","继续研磨"));
        commands.register(command("RESTART","New batch","नयाँ खेप","もう一度","नया बैच","Batch baru","新批次"));
        commands.register(command("STATUS","Check status","अवस्था बताऊ","状態確認","स्थिति बताओ","Periksa status","查看状态"));
        // Opt-in only for local voice with spoken replies. Remote/text/gesture dispatch stays unchanged.
        commands.setVoicePreparer(intent->{
            if(!Set.of("START","RESUME","RESTART").contains(intent.command()))return new VoicePlan(commands.dispatch(intent));
            String active=selected.get();
            JatoBinding b=active==null?null:sessions.apply(active);
            if(b==null||!active.equals(intent.target())||b.mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION)
                return new VoicePlan(commands.dispatch(intent)); // rejected by service gate
            var state=b.snapshot().state();
            boolean eligible=b.canStart()&&switch(intent.command()){
                case "START" -> b.isPhysicalOnly()||state!=JatoSimulator.State.COMPLETED;
                case "RESUME" -> b.isPhysicalOnly()||state==JatoSimulator.State.STOPPED;
                case "RESTART" -> !b.isPhysicalOnly()&&state==JatoSimulator.State.COMPLETED;
                default -> false;
            };
            if(!eligible)return new VoicePlan(commands.dispatch(intent)); // service rejection; no mutation
            long token=b.reserveVoiceStart();refresh.accept(active);
            boolean ja="ja".equals(intent.language());
            String acknowledgement=b.isPhysicalMode()?(ja?"応答の後、リレー試験指令を送信します。":"After this reply I will request the isolated relay bench output."):switch(intent.command()){
                case "START" -> ja?"承知しました。応答の後、石臼のシミュレーションを開始します。":"Understood. I will start the simulated stone grinder after this reply.";
                case "RESUME" -> ja?"応答の後、石臼のシミュレーションを再開します。":"I will resume the simulated stone grinder after this reply.";
                default -> ja?"応答の後、新しいバッチを開始します。":"I will start the new simulated grinding batch after this reply.";
            };
            return new VoicePlan(new Result(true,"accepted","Awaiting speech completion; no motion yet.",acknowledgement),()->{
                if(!b.voiceStartValid(token)||!Objects.equals(selected.get(),active)||sessions.apply(active)!=b||b.mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION){
                    b.clearVoiceStart(token);refresh.accept(active);
                    return new Result(false,"declined","Pending command cancelled or target changed.",ja?"開始を取り消しました。":"Start cancelled; conditions changed.");
                }
                b.clearVoiceStart(token);
                return commands.dispatch(intent);
            },()->{b.clearVoiceStart(token);refresh.accept(active);});
        });
        // Local gesture start/resume only: text acknowledgement plus a 2.5-second cancellation window.
        commands.setGesturePreparer(intent->{
            if(!Set.of("START","RESUME").contains(intent.command()))return new GesturePlan(commands.dispatch(intent));
            String active=selected.get();JatoBinding b=active==null?null:sessions.apply(active);
            if(b==null||!active.equals(intent.target())||b.mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION)
                return new GesturePlan(commands.dispatch(intent));
            var state=b.snapshot().state();
            boolean eligible=b.canStart()&&(b.isPhysicalOnly()||(intent.command().equals("START")?state!=JatoSimulator.State.COMPLETED:state==JatoSimulator.State.STOPPED));
            if(!eligible)return new GesturePlan(commands.dispatch(intent));
            long token=b.reservePendingStart();refresh.accept(active);
            java.util.function.BooleanSupplier valid=()->b.pendingStartValid(token)&&Objects.equals(selected.get(),active)&&sessions.apply(active)==b&&b.mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION;
            boolean ja="ja".equals(intent.language());
            return new GesturePlan(new Result(true,"gesturePending","",ja?"開始ジェスチャーを認識しました。":"Start gesture recognized."),()->{
                if(!valid.getAsBoolean()){b.clearPendingStart(token);refresh.accept(active);return new Result(false,"declined","Pending command cancelled or target changed.");}
                b.clearPendingStart(token);return commands.dispatch(intent);
            },()->{b.clearPendingStart(token);refresh.accept(active);},valid,2500,Set.of("STOP"));
        });
        commands.registerGesture("Thumb_Up","START");
        commands.registerGesture("Open_Palm","STOP");
        commands.registerGesture("Closed_Fist","STOP");
        commands.registerGesture("Victory","RESUME");
        commands.registerGesture("Pointing_Up","STATUS");
        return commands;
    }
    // Service-owned natural language response, selected only AFTER command/state validation.
    private static String reply(String command,String lang,boolean accepted,JatoSimulator.Snapshot s){
        boolean ja="ja".equals(lang);
        if(accepted)return switch(command){
            case "START" -> ja?"承知しました。石臼のシミュレーションを開始します。":"Understood. I am starting the simulated stone grinder now.";
            case "STOP" -> ja?"承知しました。石臼のシミュレーションに停止指示を出しました。":"Understood. The simulated stone grinder has received the stop command.";
            case "RESUME" -> ja?"石臼のシミュレーションを再開します。":"I am resuming the simulated stone grinder.";
            case "RESTART" -> ja?"新しいバッチを開始します。":"I am starting a new simulated grinding batch.";
            case "STATUS" -> ja?String.format(Locale.ROOT,"残り %.2f キロ、毎分 %.0f 回転です。",s.remainingKg(),s.rpm()):String.format(Locale.ROOT,"The grinder has %.2f kilograms remaining and is turning at %.0f RPM.",s.remainingKg(),s.rpm());
            default -> ja?"コマンドを受け付けました。":"Command accepted.";
        };
        if("START".equals(command)&&s.state()==JatoSimulator.State.COMPLETED)
            return ja?"前のバッチは完了しています。新しいバッチを開始してください。":"The previous batch is complete. Please say New batch.";
        if("START".equals(command)&&s.remainingKg()<=1e-9)
            return ja?"穀物が空です。補充してから運転を開始してください。":"I cannot start. Please reload the grain first.";
        if("START".equals(command)&&Set.of(JatoSimulator.State.STARTING,JatoSimulator.State.GRINDING).contains(s.state()))
            return ja?"石臼のシミュレーションはすでに稼働中です。":"The simulated grinder is already running.";
        if("RESUME".equals(command))return ja?"一時停止中のバッチがありません。":"There is no paused batch to resume.";
        if("STOP".equals(command))return ja?"現在、停止できる運転状態ではありません。":"I cannot stop grinding in the current state.";
        if("RESTART".equals(command))return ja?"現在のバッチが完了していません。":"A new batch cannot start until the current batch is complete.";
        return ja?"コマンドを実行できません。シミュレーション状態を確認してください。":"The command was declined. Please check the simulation state.";
    }
    private static Command command(String id,String en,String ne,String ja,String hi,String ind,String zh){
        return new Command(id,Map.of("en",en,"ne",ne,"ja",ja,"hi",hi,"id",ind,"zh-Hans",zh));
    }
    void changed(){center.targetChanged();remote.revoke("Target changed; start a new remote session.");}
    void end(String reason){center.deactivate();remote.revoke(reason);if("Closed".equals(reason))remote.dispose();}
}
