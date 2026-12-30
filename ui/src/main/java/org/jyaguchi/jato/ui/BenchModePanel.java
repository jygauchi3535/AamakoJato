package org.jyaguchi.jato.ui;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.twin.JatoBinding.OperationMode;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.*;

final class BenchModePanel extends JPanel implements AutoCloseable {
    private final BenchLink link;
    private final Supplier<JatoBinding> selection;
    private final Runnable changed;
    private JatoBinding owner;
    private final JComboBox<OperationMode> mode=new JComboBox<>(OperationMode.values());
    private final JLabel selected=new JLabel(),report=new JLabel(),delivery=new JLabel(),notice=new JLabel("Cyber-Only is the default. No GPIO action on mode changes.");
    private final JButton apply=new JButton("Apply mode to selected twin"),on=new JButton("Relay ON"),off=new JButton("Relay OFF");
    private final Timer timer;
    BenchModePanel(boolean enabled,Supplier<JatoBinding> selection,Runnable changed){
        super(new BorderLayout(6,4));this.selection=selection;this.changed=changed;link=new BenchLink(enabled);
        setBorder(new EmptyBorder(8,12,8,12));setName("benchModePanel");
        JPanel rows=new JPanel();rows.setLayout(new BoxLayout(rows,BoxLayout.Y_AXIS));
        JLabel title=new JLabel("Operational mode · Isolated relay bench (D5)");title.setFont(title.getFont().deriveFont(Font.BOLD,16f));rows.add(title);
        rows.add(selected);JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT,6,2));controls.add(mode);controls.add(apply);controls.add(on);controls.add(off);rows.add(controls);
        rows.add(report);rows.add(delivery);rows.add(notice);rows.add(new JLabel("Local USB ARM: one request, max 60 s. Grain and spindle sensors not installed."));
        add(rows,BorderLayout.CENTER);
        apply.addActionListener(e->apply());on.addActionListener(e->{if(owner!=null&&owner==selection.get())notice.setText(owner.start()?"ON queued; awaiting acknowledgement.":"ON declined: check fresh OFF and local ARM.");refresh();});
        off.addActionListener(e->{if(owner!=null)notice.setText(owner.stop()?"OFF queued; verify acknowledged OFF.":"OFF not delivered; use local USB OFF.");refresh();});
        timer=new Timer(350,e->refresh());if(enabled)timer.start();refresh();
    }
    private void apply(){
        JatoBinding target=selection.get();OperationMode next=(OperationMode)mode.getSelectedItem();
        if(target==null){notice.setText("Select a twin first.");return;}
        if(next==target.operationMode()){notice.setText("Mode unchanged.");return;}
        if(next!=OperationMode.CYBER_ONLY){
            if(owner!=null&&owner!=target){notice.setText("Return the currently bound twin to Cyber-Only first.");return;}
            if(!link.pin(link.detected().device())){notice.setText("Fresh, reconciled GPIO OFF required. Start gateway and enter private key.");return;}
        }
        if(!target.setOperationMode(next,link)){if(owner==null)link.unpin();notice.setText("Mode change declined: stop and reconcile OFF first.");return;}
        if(next==OperationMode.CYBER_ONLY){if(owner==target){owner=null;link.unpin();}}
        else owner=target;
        notice.setText("Mode applied. No ON request sent.");changed.run();refresh();
    }
    private void refresh(){
        JatoBinding target=selection.get();var o=link.observation();
        selected.setText("Selected twin: "+(target==null?"none":target.descriptor().id()+" · "+target.operationMode())+" | Bound: "+(owner==null?"none":owner.descriptor().id()+" → "+o.device()));
        report.setText(o.status()+" | authenticated="+o.fresh()+" | armed="+o.armed() );
        delivery.setText(link.message());
        apply.setEnabled(target!=null);on.setEnabled(owner!=null&&owner==target&&owner.canStart());off.setEnabled(owner!=null);
    }
    @Override public void close(){timer.stop();link.close();}
}
