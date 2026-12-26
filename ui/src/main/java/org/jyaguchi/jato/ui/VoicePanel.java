package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.api.LocalCommandRouter;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.deployment.Preferences;
import org.jyaguchi.jmi.ui.InteractionPanel;
import javax.swing.*;
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Jato adapter only: command catalog and existing simulation safety boundary. */
final class VoicePanel extends JPanel {
    private final InteractionPanel center;
    VoicePanel(FleetConsole owner,LocalCommandRouter router,Consumer<String> refresh){
        super(new BorderLayout());
        Path module=LocalUI.configDir().resolveSibling("jmi");
        // The headless language test loads temporary config; module location remains project relative.
        if(!Files.isDirectory(module))module=Path.of("jmi").toAbsolutePath();
        CommandRegistry commands=new CommandRegistry(intent->{
            String active=owner.activeDevice();
            if(active==null||!active.equals(intent.target())||owner.session(active).mode()!=JatoBinding.Mode.UNASSIGNED_SIMULATION)
                return new Result(false,"noTarget","");
            if(intent.modality()==Modality.GESTURE)return new Result(false,"declined","");
            var result=router.voice(intent.target(),active,intent.command(),intent.confidence(),intent.test());
            if(result.accepted())refresh.accept(active);
            var s=owner.session(active).snapshot();
            String details=LocalUI.t(s.state().name())+String.format(Locale.ROOT,"  /  %.2f kg  /  %.0f rpm",s.remainingKg(),s.rpm());
            String message=result.accepted()?"accepted":intent.confidence()<(intent.command().equals("STOP")?55:80)?"unclear":"declined";
            String reply="";
            if(result.accepted()&&intent.command().equals("STATUS")){
                reply=intent.language().equals("ja")?String.format(Locale.ROOT,"残り %.2f キロ、毎分 %.0f 回転",s.remainingKg(),s.rpm()):String.format(Locale.ROOT,"%.2f kilograms remaining. %.0f RPM",s.remainingKg(),s.rpm());
            }
            return new Result(result.accepted(),message,details,reply);
        });
        commands.register(command("START","Start grinding","जाँतो चलाऊ","運転開始","पीसना शुरू करो","Mulai menggiling","开始研磨"));
        commands.register(command("STOP","Stop grinding","जाँतो रोक","運転停止","पीसना बंद करो","Berhenti menggiling","停止研磨"));
        commands.register(command("RESUME","Resume grinding","फेरि चलाऊ","運転再開","फिर से शुरू करो","Lanjutkan menggiling","继续研磨"));
        commands.register(command("RESTART","New batch","नयाँ खेप","もう一度","नया बैच","Batch baru","新批次"));
        commands.register(command("STATUS","Check status","अवस्था बताऊ","状態確認","स्थिति बताओ","Periksa status","查看状态"));
        try{
            center=new InteractionPanel(module,new Texts(module.resolve("config/languages")),new Preferences(Preferences.defaultFile()),commands,LocalUI::locale,owner::activeDevice,LocalUI::fit);
        }catch(java.io.IOException e){throw new IllegalStateException("JMI language resources missing",e);}
        add(center,BorderLayout.CENTER);
    }
    private static Command command(String id,String en,String ne,String ja,String hi,String ind,String zh){
        return new Command(id,Map.of("en",en,"ne",ne,"ja",ja,"hi",hi,"id",ind,"zh-Hans",zh));
    }
    void changed(){center.targetChanged();}
    void end(String ignored){center.deactivate();}
}
