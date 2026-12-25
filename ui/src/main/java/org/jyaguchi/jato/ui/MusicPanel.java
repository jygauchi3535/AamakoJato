package org.jyaguchi.jato.ui;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.sound.sampled.*;
import java.awt.*;
import java.nio.file.*;
import java.util.*;

/** Local, user-supplied playback only; independent of mechanical synthesis or sensing. */
final class MusicPanel extends JPanel implements AutoCloseable {
    private final JComboBox<String> device;
    private final Map<String,Path> tracks=new HashMap<>();
    private final JLabel selected=new JLabel("No local track selected"),status=new JLabel("Music is off until you explicitly press Play.");
    private final JSlider volume=new JSlider(0,100,20);
    private final JCheckBox loop=new JCheckBox("Loop playback");
    private final JButton play=new JButton("Play"),pause=new JButton("Pause"),stop=new JButton("Stop");
    private final boolean playbackAllowed;
    private Clip clip;private long generation;private String active;private boolean loading;
    MusicPanel(Collection<String> ids,boolean playbackAllowed){
        this.playbackAllowed=playbackAllowed;device=new JComboBox<>(ids.toArray(String[]::new));active=(String)device.getSelectedItem();
        setBackground(Color.WHITE);setBorder(new EmptyBorder(22,24,22,24));setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
        JLabel title=new JLabel("JatoMusic — optional background audio");title.setFont(title.getFont().deriveFont(Font.BOLD,23f));add(title);
        add(Box.createVerticalStrut(12));add(new JLabel("Choose a local WAV, AIFF or AU recording you are authorized to play."));
        JPanel row=new JPanel(new FlowLayout(FlowLayout.LEFT));row.setOpaque(false);row.setAlignmentX(LEFT_ALIGNMENT);row.add(new JLabel("Jato"));row.add(device);JButton choose=new JButton("Choose local music");row.add(choose);add(row);add(selected);
        JPanel transport=new JPanel(new FlowLayout(FlowLayout.LEFT));transport.setOpaque(false);transport.setAlignmentX(LEFT_ALIGNMENT);transport.add(play);transport.add(pause);transport.add(stop);loop.setOpaque(false);transport.add(loop);add(transport);
        add(new JLabel("Music volume (independent of grinding sound)"));volume.setMaximumSize(new Dimension(360,45));volume.setAlignmentX(LEFT_ALIGNMENT);add(volume);add(status);
        add(Box.createVerticalStrut(12));add(new JLabel("Track links are session-only. No files are uploaded. Music is never fed into the acoustic model."));
        add(new JLabel("Switching devices stops the previous track. Audio formats depend on the local Java Sound drivers."));
        device.addActionListener(e->selectDevice((String)device.getSelectedItem()));
        choose.addActionListener(e->{JFileChooser picker=new JFileChooser();picker.setFileFilter(new FileNameExtensionFilter("Local PCM audio","wav","aiff","aif","au"));picker.setAcceptAllFileFilterUsed(false);
            if(picker.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;
            try{attach(active,picker.getSelectedFile().toPath());status.setText("Track linked; press Play to listen.");}catch(Exception ex){status.setText("Cannot link track: "+ex.getMessage());}refresh();});
        play.addActionListener(e->startPlayback());pause.addActionListener(e->{if(clip!=null){clip.stop();status.setText("Paused.");refresh();}});stop.addActionListener(e->{stopPlayback();status.setText("Stopped.");refresh();});
        volume.addChangeListener(e->{if(clip!=null)setGain(clip);});refresh();
    }
    void addDevice(String id){device.addItem(id);}
    void selectDevice(String id){if(id==null||Objects.equals(active,id))return;stopPlayback();active=id;device.setSelectedItem(id);status.setText("Selected device; press Play to start its music.");refresh();}
    void attach(String id,Path p)throws java.io.IOException{
        p=p.toAbsolutePath().normalize();String name=p.getFileName().toString().toLowerCase(Locale.ROOT);
        if(!Files.isRegularFile(p)||!Files.isReadable(p)||Files.size(p)>50L*1024*1024||!(name.endsWith(".wav")||name.endsWith(".aiff")||name.endsWith(".aif")||name.endsWith(".au")))throw new java.io.IOException("Select a readable WAV/AIFF/AU file up to 50 MiB.");
        if(Objects.equals(active,id))stopPlayback();tracks.put(id,p);
    }
    private void startPlayback(){
        if(!playbackAllowed){status.setText("Playback requires an interactive local audio device.");return;}
        if(clip!=null){setGain(clip);if(loop.isSelected())clip.loop(Clip.LOOP_CONTINUOUSLY);else clip.start();status.setText("Playing local music.");refresh();return;}
        Path p=tracks.get(active);if(p==null||loading)return;long token=++generation;loading=true;status.setText("Loading local audio…");refresh();
        new SwingWorker<Clip,Void>(){
            protected Clip doInBackground()throws Exception{
                Clip c=AudioSystem.getClip();try(AudioInputStream in=AudioSystem.getAudioInputStream(p.toFile())){
                    var format=in.getFormat();
                    if(!(format.getEncoding().equals(AudioFormat.Encoding.PCM_SIGNED)||format.getEncoding().equals(AudioFormat.Encoding.PCM_UNSIGNED))||in.getFrameLength()<0||format.getFrameSize()<=0||in.getFrameLength()>50L*1024*1024/format.getFrameSize())
                        throw new java.io.IOException("Choose a standard uncompressed PCM audio file up to 50 MiB.");
                    c.open(in);if(!c.isControlSupported(FloatControl.Type.MASTER_GAIN))throw new LineUnavailableException("Music volume control unavailable; playback disabled.");
                    return c;
                }catch(Exception ex){c.close();throw ex;}
            }
            protected void done(){
                try{Clip loaded=get();if(token!=generation){loaded.close();return;}clip=loaded;loading=false;setGain(clip);if(loop.isSelected())clip.loop(Clip.LOOP_CONTINUOUSLY);else clip.start();status.setText("Playing local music.");}
                catch(Exception ex){if(token==generation){loading=false;status.setText("Audio unavailable: "+(ex.getCause()==null?ex.getMessage():ex.getCause().getMessage()));}}
                refresh();
            }
        }.execute();
    }
    private void setGain(Clip c){if(c.isControlSupported(FloatControl.Type.MASTER_GAIN)){var gain=(FloatControl)c.getControl(FloatControl.Type.MASTER_GAIN);float db=volume.getValue()==0?gain.getMinimum():(float)(20*Math.log10(volume.getValue()/100.0));gain.setValue(Math.max(gain.getMinimum(),Math.min(gain.getMaximum(),db)));if(c.isControlSupported(BooleanControl.Type.MUTE))((BooleanControl)c.getControl(BooleanControl.Type.MUTE)).setValue(volume.getValue()==0);}}
    private void stopPlayback(){generation++;loading=false;if(clip!=null){clip.stop();clip.close();clip=null;}}
    void displayFrame(){if(clip!=null&&clip.getFramePosition()>=clip.getFrameLength()&&!clip.isRunning()){stopPlayback();status.setText("Track finished.");refresh();}}
    private void refresh(){Path p=tracks.get(active);selected.setText(p==null?"No local track selected":"Linked: "+p.getFileName());play.setEnabled(p!=null&&!loading&&(clip==null||!clip.isRunning()));pause.setEnabled(clip!=null&&clip.isRunning());stop.setEnabled(clip!=null||loading);}
    @Override public void close(){stopPlayback();}
}
