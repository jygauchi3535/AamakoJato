package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.JatoRegistry;
import org.jyaguchi.jato.core.RecordingCatalog;
import java.awt.*;
import java.nio.file.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Explicit recording association; local media playback through the user's installed player. */
final class RecordingPanel extends JPanel {
    private final JComboBox<String> target;
    private final JLabel recording=new JLabel();
    private final JLabel result=new JLabel("Select a Jato and attach its locally recorded video.");
    private final JButton open=new JButton("Play recording"),remove=new JButton("Remove link");
    private final JatoRegistry registry;
    private final RecordingCatalog catalog;
    RecordingPanel(JatoRegistry registry,Consumer<String> audit){
        this.registry=registry;
        catalog=new RecordingCatalog(registry.devices().stream().map(JatoRegistry.Descriptor::uuid).toList());
        target=new JComboBox<>(registry.devices().stream().map(JatoRegistry.Descriptor::id).toArray(String[]::new));
        setBackground(Color.WHITE);setBorder(new EmptyBorder(24,24,24,24));setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
        JLabel title=new JLabel("Device recordings");title.setFont(title.getFont().deriveFont(Font.BOLD,22f));add(title);
        add(Box.createVerticalStrut(10));add(new JLabel("Attach locally recorded video to a particular Jato ID."));
        add(new JLabel("This is an unsynchronized recording reference, not a live camera or evidence of device state."));
        add(Box.createVerticalStrut(20));
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT));controls.setOpaque(false);controls.setAlignmentX(LEFT_ALIGNMENT);
        controls.add(new JLabel("Device"));controls.add(target);
        JButton attach=new JButton("Import recording");controls.add(attach);controls.add(open);controls.add(remove);add(controls);
        add(Box.createVerticalStrut(12));add(recording);add(Box.createVerticalStrut(10));add(result);
        add(Box.createVerticalStrut(18));add(new JLabel("Files remain on your computer. Links last for this session; playback uses the installed video player."));
        add(new JLabel("Live video and time-aligned telemetry will be added through the future edge media service."));
        target.addActionListener(e->{result.setText("Select a recording for this device.");refresh();});
        attach.addActionListener(e->{
            JFileChooser chooser=new JFileChooser();chooser.setFileFilter(new FileNameExtensionFilter("Video recordings","mp4","mov","avi","mkv","webm","m4v"));
            chooser.setAcceptAllFileFilterUsed(false);
            if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;
            try{catalog.attach(device().uuid(),chooser.getSelectedFile().toPath());result.setText("Recording linked for this session.");audit.accept(device().id()+" | Local video reference attached (unverified provenance).");}
            catch(IllegalArgumentException ex){result.setText(ex.getMessage());}
            refresh();
        });
        open.addActionListener(e->{
            var path=catalog.recording(device().uuid()).orElseThrow();
            try{
                if(!Files.isRegularFile(path)||!Files.isReadable(path))throw new IllegalStateException("Recording is unavailable.");
                if(!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(Desktop.Action.OPEN))throw new IllegalStateException("No desktop file-opening service.");
                Desktop.getDesktop().open(path.toFile());result.setText("Requested playback in your local video player.");
            }catch(Exception ex){result.setText("Could not open recording: "+ex.getMessage());}
        });
        remove.addActionListener(e->{catalog.remove(device().uuid());result.setText("Recording link removed; original file unchanged.");refresh();});
        refresh();
    }
    void addDevice(JatoRegistry.Descriptor d){catalog.addDevice(d.uuid());target.addItem(d.id());}
    private JatoRegistry.Descriptor device(){return registry.exact((String)target.getSelectedItem()).orElseThrow();}
    private void refresh(){
        var path=catalog.recording(device().uuid());recording.setText(path.map(p->"Linked file: "+p.getFileName()).orElse("No recording linked."));
        recording.setToolTipText(path.map(Path::toString).orElse(null));open.setEnabled(path.isPresent());remove.setEnabled(path.isPresent());
    }
}
