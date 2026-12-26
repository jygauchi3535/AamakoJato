package org.jyaguchi.jato.ui;
import javax.swing.*;
import java.nio.file.Path;
import java.awt.Component;
import java.awt.GridLayout;
import org.jyaguchi.platform.Deployment;
import org.jyaguchi.platform.Deployment.*;

final class ProfileSettings {
    private static String size(long n){return n<0?"?":n+" MiB";}
    static void install(JMenuBar bar,FleetConsole console,Path dir){
        Path pref=dir.resolve("deployment.local.properties");
        console.presentationInterval(Choice.load(pref).interval(Deployment.detect(dir)));
        var button=new JButton();LocalUI.bind(button,"System & Deployment");bar.add(button);
        button.addActionListener(event->{
            var host=Deployment.detect(dir);
            var saved=Choice.load(pref);
            var panel=new JPanel(new GridLayout(0,1,0,7));
            panel.add(new JLabel(host.os()+" "+host.version()+"   /   "+host.arch()+"   /   "+host.processors()+" CPU threads"));
            panel.add(new JLabel("RAM "+size(host.memoryMiB())+"    JVM max "+size(host.heapMiB())+"    Disk free "+size(host.diskMiB())));
            panel.add(new JLabel("AUTO   /   "+LocalUI.t(host.recommendation().name())));
            var selector=new JComboBox<>(Profile.values());selector.setSelectedItem(saved.profile());
            selector.setRenderer(new DefaultListCellRenderer(){
                public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){
                    String text=LocalUI.t(value.toString());
                    super.getListCellRendererComponent(list,text,index,selected,focus);
                    LocalUI.fit(this,text);return this;
                }
            });
            LocalUI.fit(selector,LocalUI.t("WORKSTATION"));panel.add(selector);
            var interval=new JSpinner(new SpinnerNumberModel(saved.customMs(),50,1000,25));
            var label=new JLabel();panel.add(label);panel.add(interval);
            Runnable update=()->{
                Profile p=(Profile)selector.getSelectedItem();
                interval.setEnabled(p==Profile.CUSTOM);
                int ms=new Choice(p,(Integer)interval.getValue()).interval(host);
                String text=LocalUI.t("Scene refresh")+"   "+ms+" ms";
                LocalUI.fit(label,text);label.setText(text);
            };
            selector.addActionListener(e->update.run());interval.addChangeListener(e->update.run());update.run();
            String scope=LocalUI.t("Only the cultural scene timer changes.");
            var note=new JLabel(scope);LocalUI.fit(note,scope);panel.add(note);
            if(JOptionPane.showConfirmDialog(console,panel,button.getText(),JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return;
            try{
                interval.commitEdit();
                var next=new Choice((Profile)selector.getSelectedItem(),(Integer)interval.getValue());
                next.save(pref);console.presentationInterval(next.interval(host));
            }catch(Exception ex){JOptionPane.showMessageDialog(console,ex.getMessage());}
        });
    }
}
