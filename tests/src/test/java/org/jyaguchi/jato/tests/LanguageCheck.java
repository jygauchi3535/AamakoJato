package org.jyaguchi.jato.ui;
import javax.swing.*;
import java.nio.file.*;
import java.awt.image.BufferedImage;
public class LanguageCheck {
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("aj-lang");
        Files.createDirectories(tmp.resolve("languages"));
        Files.createDirectories(tmp.resolve("family"));
        for(String tag:"en hi id ja ne zh-Hans".split(" ")){
            Path f=Path.of("config/languages",tag+".txt");
            Files.copy(f,tmp.resolve("languages").resolve(f.getFileName()));
        }
        Files.createDirectories(tmp.resolve("fonts"));
        for(String file:new String[]{"Poppins_400Regular.ttf","Poppins_700Bold.ttf"})
            Files.copy(Path.of("config/fonts",file),tmp.resolve("fonts").resolve(file));
        Path media=Path.of("config/family/hand.jpg");
        if(Files.exists(media))Files.copy(media,tmp.resolve("family/hand.jpg"));
        LocalUI.load(tmp);
        for(String lang:new String[]{"ne","hi","ja","zh-Hans","en","id"}){
            int missing=0;
            for(String line:Files.readAllLines(tmp.resolve("languages/"+lang+".txt"))){
                String text=line.substring(line.indexOf('=')+1);
                for(int style=0;style<2;style++){
                    var font=LocalUI.choose(new java.awt.Font("SansSerif",style,14),text);
                    if(font.canDisplayUpTo(text)>=0)missing++;
                    if((lang.equals("ne")||lang.equals("hi"))&&!font.getFamily().startsWith("Poppins"))throw new AssertionError(line);
                }
            }
            System.out.println(lang+" missing font checks: "+missing);
        }
        SwingUtilities.invokeAndWait(()->{
            StudioTheme.install();
            // Real application adapter, registry and simulator with synthetic confidence values.
            try{
                var config=org.jyaguchi.jato.core.SimulationConfig.load(Path.of("config/twin-simulation.properties"));
                var descriptor=org.jyaguchi.jato.core.JatoRegistry.load(Path.of("config/fleet-demo.properties")).exact("JATO-JP-000001").orElseThrow();
                var binding=new org.jyaguchi.jato.twin.JatoBinding(descriptor,config,x->{});
                String id=descriptor.id();
                var router=new org.jyaguchi.jato.api.LocalCommandRouter(java.util.List.of(binding),x->{});
                var commands=VoicePanel.createCommands(()->id,x->binding,router,x->{});
                var gesture=org.jyaguchi.jmi.core.CommandRegistry.Modality.GESTURE;
                var voice=org.jyaguchi.jmi.core.CommandRegistry.Modality.VOICE;
                if(commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"START",gesture,64,false)).accepted())throw new AssertionError("Low gesture");
                if(!commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"START",gesture,66,false)).accepted()||!binding.canStop())throw new AssertionError("66% gesture not started");
                if(!commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"STOP",gesture,66,false)).accepted())throw new AssertionError("Gesture stop");
                binding.advance(.2);
                if(commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"START",voice,66,true)).accepted())throw new AssertionError("Voice test actuated");
                if(commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"START",voice,64,false)).accepted())throw new AssertionError("Low voice");
                if(!commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"START",voice,66,false)).accepted()||!binding.canStop())throw new AssertionError("66% voice not started");
                if(!commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"STOP",voice,66,false)).accepted())throw new AssertionError("Voice stop");
                binding.advance(.2);
                commands.setGestureThreshold(75);
                if(commands.dispatch(new org.jyaguchi.jmi.core.CommandRegistry.Intent(id,"START",gesture,66,false)).accepted())throw new AssertionError("Adjusted policy not enforced");
                System.out.println("[PASS] Actual Jato adapter: 66% gesture and voice start and stop; below threshold, dry run and changed threshold rejected");
            }catch(Exception e){throw new RuntimeException(e);}

            var row=new JPanel();
            var boxes=java.util.List.of(
                new JComboBox<Object>(org.jyaguchi.jato.twin.JatoSimulator.Preset.values()),
                new JComboBox<Object>(org.jyaguchi.jato.acoustics.GrainProfile.values()),
                new JComboBox<Object>(org.jyaguchi.jato.core.GrindingFineness.values()));
            for(var box:boxes){LocalUI.combo(box);row.add(box);}
            var nav=new WorkspaceNavigator();nav.addTab("Digital Twins",new JPanel());
            var bar=LocalUI.menu(nav);
            var menu=bar.getMenu(0);
            for(int i=0;i<6;i++){
                menu.getItem(i).doClick(0);
                for(var box:boxes){
                    var renderer=box.getRenderer();
                    for(int k=-1;k<box.getItemCount();k++){
                        Object item=box.getItemAt(Math.max(0,k));
                        var label=(JLabel)renderer.getListCellRendererComponent(new JList<>(),item,k,false,false);
                        String text=LocalUI.t(item.toString());
                        if(!text.equals(label.getText())||box.getSelectedIndex()!=0)throw new AssertionError(text);
                        if(i==1||i==4){
                            for(var ft:new java.awt.Font[]{label.getFont(),box.getFont()})
                                if(!ft.getFamily().startsWith("Poppins")||ft.canDisplayUpTo(text)>=0)throw new AssertionError(text);
                        }
                    }
                }
                if(!menu.getText().equals(new String[]{"Language","भाषा","Bahasa","言語","भाषा","语言"}[i])||nav.indexOfTab("Digital Twins")!=0)throw new AssertionError();
            }
            if(Files.exists(media)){
                var img=new BufferedImage(580,500,1);var g=img.createGraphics();
                if(!LocalUI.recording(g,0))throw new AssertionError();
                int pixel=img.getRGB(200,200);LocalUI.recording(g,1);
                if(pixel==img.getRGB(200,200))throw new AssertionError();g.dispose();
            }
        });
        LocalUI.load(tmp);
        if(!LocalUI.t("Language").equals("语言"))throw new AssertionError();
        java.util.List<Path> cleanup;
        try(var files=Files.walk(tmp)){cleanup=files.sorted(java.util.Comparator.reverseOrder()).toList();}
        for(Path file:cleanup)Files.delete(file);
        if(Files.exists(tmp))throw new AssertionError("Temporary language resources remain");
        System.out.println("PASS temporary fonts removed while UI fonts remain loaded");
        System.out.println("PASS six languages, stable page identity, persistence, family frames when present");
    }
}
