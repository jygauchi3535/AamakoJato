package org.jyaguchi.jato.ui;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import org.jyaguchi.jato.core.LocalLabRepository;
import org.jyaguchi.jato.core.design.DesignProfile.Theme;

/** Expert-authored narratives are explicitly user supplied and not authenticated historical claims. */
final class CultureSettingsPanel extends JPanel {
    private final LocalLabRepository lab;
    private final CultureScenes scenes;
    private final JComboBox<Theme> theme=new JComboBox<>(new Theme[]{Theme.NEPAL,Theme.JAPAN});
    private final JComboBox<String> chapter=new JComboBox<>(new String[]{"Scene 1","Scene 2"});
    private final JCheckBox rotate=new JCheckBox("Automatically rotate cultural scenes");
    private final JSpinner duration=new JSpinner(new SpinnerNumberModel(6,3,180,1));
    private final JTextField title=new JTextField(30),author=new JTextField(30),source=new JTextField(30);
    private final JTextArea narrative=new JTextArea(10,40);
    private final JLabel status=new JLabel("Write or paste an expert-reviewed narrative; add author and source.");
    CultureSettingsPanel(LocalLabRepository lab,CultureScenes scenes,Runnable changed){
        this.lab=lab;this.scenes=scenes;setLayout(new BorderLayout(12,10));setBorder(new EmptyBorder(20,24,20,24));setBackground(new Color(238,242,245));
        JLabel heading=new JLabel("Culture & narrative settings");heading.setFont(heading.getFont().deriveFont(Font.BOLD,23f));add(heading,BorderLayout.NORTH);
        JPanel form=new JPanel(new GridBagLayout());form.setBackground(Color.WHITE);form.setBorder(new EmptyBorder(16,16,16,16));GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(4,6,4,6);c.fill=GridBagConstraints.HORIZONTAL;c.weightx=1;c.gridx=0;c.gridy=0;c.gridwidth=2;
        JPanel choices=new JPanel(new FlowLayout(FlowLayout.LEFT));choices.setOpaque(false);choices.add(new JLabel("Culture"));choices.add(theme);choices.add(new JLabel("Chapter"));choices.add(chapter);choices.add(rotate);choices.add(new JLabel("Seconds"));choices.add(duration);form.add(choices,c);
        narrative.setLineWrap(true);narrative.setWrapStyleWord(true);
        title.setName("narrativeTitle");author.setName("narrativeAuthor");source.setName("narrativeSource");narrative.setName("narrativeText");rotate.setName("cultureRotate");duration.setName("cultureDuration");
        c.gridwidth=1;addRow(form,c,"Title",title);addRow(form,c,"Expert / contributor",author);addRow(form,c,"Source / reference",source);
        c.gridy++;c.gridx=0;c.weightx=0;c.weighty=0;c.anchor=GridBagConstraints.NORTHWEST;form.add(new JLabel("Narrative"),c);
        c.gridx=1;c.weightx=1;c.weighty=1;c.fill=GridBagConstraints.BOTH;form.add(new JScrollPane(narrative),c);
        c.gridy++;c.gridx=0;c.gridwidth=2;c.weighty=0;c.fill=GridBagConstraints.HORIZONTAL;
        JPanel bottom=new JPanel(new FlowLayout(FlowLayout.LEFT));bottom.setOpaque(false);JButton save=new JButton("Save narrative & settings");bottom.add(save);bottom.add(status);form.add(bottom,c);
        add(form,BorderLayout.CENTER);add(new JLabel("Contributor names and sources are self-reported. Scene images are illustrative, not documentary evidence."),BorderLayout.SOUTH);
        var p=lab.presentation();rotate.setSelected(p.rotate());duration.setValue(p.seconds());restoreChapter();
        theme.addActionListener(e->restoreChapter());chapter.addActionListener(e->restoreChapter());
        save.addActionListener(e->{try{
            duration.commitEdit();lab.savePresentation(new LocalLabRepository.Presentation(rotate.isSelected(),((Number)duration.getValue()).intValue()),(Theme)theme.getSelectedItem(),chapter.getSelectedIndex(),new LocalLabRepository.Narrative(title.getText(),author.getText(),source.getText(),narrative.getText()));
            scenes.useSettings(lab);changed.run();status.setText("Saved locally; scene cycle restarted.");
        }catch(Exception ex){status.setText("Not saved: "+ex.getMessage());status.setToolTipText(status.getText());}});
    }
    void refreshPlayback(){var p=lab.presentation();rotate.setSelected(p.rotate());duration.setValue(p.seconds());}
    private void restoreChapter(){var n=lab.narrative((Theme)theme.getSelectedItem(),chapter.getSelectedIndex());title.setText(n.title());author.setText(n.author());source.setText(n.source());narrative.setText(n.text());status.setText("Save before changing culture or chapter.");}
    private static void addRow(JPanel p,GridBagConstraints c,String label,JComponent field){c.gridy++;c.gridx=0;c.weightx=0;p.add(new JLabel(label),c);c.gridx=1;c.weightx=1;p.add(field,c);}
}
