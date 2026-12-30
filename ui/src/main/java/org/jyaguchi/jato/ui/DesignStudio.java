package org.jyaguchi.jato.ui;

import java.awt.*;
import java.io.IOException;
import java.util.*;
import java.util.function.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.jyaguchi.jato.core.design.*;
import org.jyaguchi.jato.core.design.DesignProfile.*;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.twin.JatoSimulator.State;

/** Editor for virtual proposals and separate manual physical references. Never issues actuator commands. */
final class DesignStudio extends JPanel {
    private final Map<String,JatoBinding> sessions;
    private final DesignRepository designs;
    private final CultureScenes scenes;
    private final CultureControls cultureControls;
    private final Predicate<String> selectWorkspace;
    private final Consumer<String> onApply;
    private final JComboBox<String> device;
    private final JComboBox<Theme> theme=new JComboBox<>(Theme.values());
    private final JComboBox<StoneColor> color=new JComboBox<>(StoneColor.values()),observedColor=new JComboBox<>(StoneColor.values());
    private final JComboBox<Layout> layout=new JComboBox<>(Layout.values());
    private final JSpinner diameter=spinner(32,20,60),thickness=spinner(8,4,18),observedDiameter=spinner(32,20,60),observedThickness=spinner(8,4,18);
    private final JTextArea story=new JTextArea(3,28),storyPreview=new JTextArea(3,30);
    private final JLabel revision=new JLabel(),comparison=new JLabel(),notice=new JLabel("Edit a draft, then Save & apply.");
    private final JCheckBox reference=new JCheckBox("Manual physical reference (unverified)");
    private final JButton match=new JButton("Match reference"),save=new JButton("Save & apply");
    private final JButton run=new JButton("Start simulation"),stop=new JButton("Stop simulation"),reload=new JButton("Reload grain");
    private final JSpinner loadMass=new JSpinner(new SpinnerNumberModel(2.4,0.0,5.0,.1));
    private final JLabel operation=new JLabel();
    private final JComboBox<org.jyaguchi.jato.acoustics.GrainProfile> material=new JComboBox<>(org.jyaguchi.jato.acoustics.GrainProfile.values());
    private final JComboBox<org.jyaguchi.jato.core.GrindingFineness> grind=new JComboBox<>(org.jyaguchi.jato.core.GrindingFineness.values());
    private boolean recipeSync;
    private long shownBatch=-1;private String shownDevice;private JatoBinding.Mode shownMode;
    private final JatoArtwork preview;
    private final Map<String,Draft> pending=new HashMap<>();
    private String current;
    private boolean loading;
    private DesignProfile displayedDraft=DesignProfile.defaults();
    private record Draft(DesignProfile proposed,Measurement measured){}
    DesignStudio(Map<String,JatoBinding> sessions,DesignRepository designs,CultureScenes scenes,Predicate<String> selectWorkspace,Consumer<String> onApply,Consumer<String> onOperate,Runnable createDevice){
        this.sessions=sessions;this.designs=designs;this.scenes=scenes;this.selectWorkspace=selectWorkspace;this.onApply=onApply;
        current=sessions.keySet().iterator().next();device=new JComboBox<>(sessions.keySet().toArray(String[]::new));
        device.setName("designDevice");theme.setName("designTheme");color.setName("designColor");layout.setName("designLayout");
        diameter.setName("designDiameter");thickness.setName("designThickness");reference.setName("designReference");
        observedDiameter.setName("referenceDiameter");observedThickness.setName("referenceThickness");observedColor.setName("referenceColor");story.setName("designStory");
        setLayout(new BorderLayout(12,12));setBorder(new EmptyBorder(12,14,12,14));setBackground(new Color(238,242,245));
        JPanel header=new JPanel(new BorderLayout());header.setOpaque(false);
        JLabel title=new JLabel("JatoDesign Studio");title.setFont(title.getFont().deriveFont(Font.BOLD,22f));header.add(title,BorderLayout.WEST);
        JPanel target=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));target.setOpaque(false);target.add(new JLabel("Jato"));target.add(device);JButton create=new JButton("New virtual Jato");create.addActionListener(e->createDevice.run());target.add(create);target.add(revision);header.add(target,BorderLayout.EAST);
        cultureControls=new CultureControls(scenes,()->displayedDraft.theme().resolve(session().descriptor().country()),this::refreshCulture,"designCulture");
        header.add(cultureControls,BorderLayout.SOUTH);add(header,BorderLayout.NORTH);
        preview=new JatoArtwork(()->session().snapshot(),()->displayedDraft,()->session().descriptor().country(),()->session().profile(),session().config().maxGrainKg(),scenes);
        preview.setBenchMode(()->session().isPhysicalMode());
        JPanel left=new JPanel(new BorderLayout(0,8));left.setOpaque(false);preview.setName("designArtwork");left.add(preview,BorderLayout.CENTER);
        storyPreview.setEditable(false);storyPreview.setLineWrap(true);storyPreview.setWrapStyleWord(true);storyPreview.setBackground(Color.WHITE);storyPreview.setBorder(new EmptyBorder(10,10,10,10));
        JPanel storyBox=new JPanel(new BorderLayout());storyBox.setBackground(Color.WHITE);storyBox.setBorder(new EmptyBorder(4,10,4,10));storyBox.add(new JLabel("Cultural story / design context"),BorderLayout.NORTH);JScrollPane storyScroll=new JScrollPane(storyPreview);storyScroll.setPreferredSize(new Dimension(100,86));storyScroll.setBorder(null);storyBox.add(storyScroll,BorderLayout.CENTER);JPanel bottom=new JPanel(new BorderLayout(0,5));bottom.setOpaque(false);
        JPanel live=new JPanel(new FlowLayout(FlowLayout.LEFT,6,2));live.setOpaque(false);live.add(run);live.add(stop);live.add(new JLabel("kg"));loadMass.setPreferredSize(new Dimension(74,27));live.add(loadMass);live.add(reload);material.setName("designMaterial");grind.setName("designFineness");live.add(material);live.add(grind);
        JPanel livePanel=new JPanel(new BorderLayout());livePanel.setOpaque(false);livePanel.add(live,BorderLayout.NORTH);livePanel.add(operation,BorderLayout.SOUTH);bottom.add(livePanel,BorderLayout.NORTH);bottom.add(storyBox,BorderLayout.CENTER);left.add(bottom,BorderLayout.SOUTH);
        run.setName("designStart");stop.setName("designStop");reload.setName("designReload");
        material.addActionListener(e->{if(!recipeSync&&session().selectProfile((org.jyaguchi.jato.acoustics.GrainProfile)material.getSelectedItem())){onOperate.accept(current);displayFrame();}});
        grind.addActionListener(e->{if(!recipeSync&&session().selectFineness((org.jyaguchi.jato.core.GrindingFineness)grind.getSelectedItem())){onOperate.accept(current);displayFrame();}});
        run.addActionListener(e->{session().start();onOperate.accept(current);displayFrame();});stop.addActionListener(e->{session().stop();onOperate.accept(current);displayFrame();});
        reload.addActionListener(e->{try{loadMass.commitEdit();session().reload(num(loadMass));onOperate.accept(current);displayFrame();}catch(java.text.ParseException ex){operation.setText("Enter a valid virtual grain load.");}});
        JPanel form=new ScrollForm();form.setBackground(Color.WHITE);form.setBorder(new EmptyBorder(12,14,12,14));form.setLayout(new BoxLayout(form,BoxLayout.Y_AXIS));
        form.add(section("Proposed virtual design"));
        form.add(row("Cultural theme",theme));form.add(row("Stone color",color));form.add(row("Stone diameter (cm)",diameter));form.add(row("Stone thickness (cm)",thickness));form.add(row("Dashboard layout",layout));
        story.setLineWrap(true);story.setWrapStyleWord(true);form.add(row("Custom story (optional)",new JScrollPane(story)));
        form.add(Box.createVerticalStrut(10));form.add(section("Physical reference"));
        reference.setOpaque(false);reference.setAlignmentX(LEFT_ALIGNMENT);form.add(reference);
        form.add(row("Recorded stone color",observedColor));form.add(row("Recorded diameter (cm)",observedDiameter));form.add(row("Recorded thickness (cm)",observedThickness));
        comparison.setAlignmentX(LEFT_ALIGNMENT);form.add(comparison);
        JPanel copy=new JPanel(new FlowLayout(FlowLayout.LEFT,0,4));copy.setOpaque(false);copy.setAlignmentX(LEFT_ALIGNMENT);copy.add(match);form.add(copy);
        form.add(new JLabel("Manual values only; no physical adjustment."));
        form.add(Box.createVerticalStrut(9));
        JPanel buttons=new JPanel(new FlowLayout(FlowLayout.LEFT,8,3));buttons.setOpaque(false);buttons.setAlignmentX(LEFT_ALIGNMENT);
        save.setBackground(new Color(28,112,96));save.setForeground(Color.WHITE);
        JButton discard=new JButton("Discard draft");buttons.add(save);buttons.add(discard);form.add(buttons);
        notice.setAlignmentX(LEFT_ALIGNMENT);notice.setMaximumSize(new Dimension(Integer.MAX_VALUE,24));form.add(notice);
        JScrollPane formScroll=new JScrollPane(form);formScroll.setBorder(new EmptyBorder(0,0,0,0));formScroll.setPreferredSize(new Dimension(460,450));formScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);formScroll.getVerticalScrollBar().setUnitIncrement(14);
        JPanel body=new JPanel(new BorderLayout(14,0));body.setOpaque(false);body.add(left,BorderLayout.CENTER);body.add(formScroll,BorderLayout.EAST);add(body,BorderLayout.CENTER);
        for(JComboBox<?> combo:java.util.List.of(theme,color,layout,observedColor))combo.addActionListener(e->changed());
        for(JSpinner spinner:java.util.List.of(diameter,thickness,observedDiameter,observedThickness))spinner.addChangeListener(e->changed());
        reference.addActionListener(e->changed());
        story.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){changed();}public void removeUpdate(DocumentEvent e){changed();}public void changedUpdate(DocumentEvent e){changed();}});
        device.addActionListener(e->{if(loading)return;String id=(String)device.getSelectedItem();if(!selectWorkspace.test(id)){selectDevice(current);notice.setText("Close another twin workspace first.");return;}selectDevice(id);});
        match.addActionListener(e->{if(!reference.isSelected())return;var m=measurement();loading=true;color.setSelectedItem(m.color());diameter.setValue(m.diameterCm());thickness.setValue(m.thicknessCm());loading=false;changed();notice.setText("Reference copied into draft only. Save & apply to visualize.");});
        discard.addActionListener(e->{pending.remove(current);load(current);notice.setText("Saved design restored.");});
        save.addActionListener(e->{
            try{
                commitEditors();Draft draft=draft();
                DesignRepository.Entry saved=designs.save(session().descriptor().uuid(),draft.proposed(),draft.measured());pending.remove(current);
                revision.setText("Revision "+saved.revision());onApply.accept(current);changed();
                notice.setText("Saved revision "+saved.revision()+" (virtual only).");
            }catch(IOException|IllegalArgumentException|java.text.ParseException ex){notice.setText("Not saved: "+ex.getMessage());notice.setToolTipText(notice.getText());}
        });
        load(current);
    }
    private static final class ScrollForm extends JPanel implements Scrollable {
        public Dimension getPreferredScrollableViewportSize(){return new Dimension(460,450);}
        public int getScrollableUnitIncrement(Rectangle visible,int orientation,int direction){return 14;}
        public int getScrollableBlockIncrement(Rectangle visible,int orientation,int direction){return Math.max(14,visible.height-28);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private static JPanel row(String title,JComponent control){
        JPanel p=new JPanel(new BorderLayout(8,4));p.setOpaque(false);p.setAlignmentX(LEFT_ALIGNMENT);p.setBorder(new EmptyBorder(3,0,3,0));
        JLabel l=new JLabel(title);l.setPreferredSize(new Dimension(165,22));p.add(l,BorderLayout.WEST);p.add(control,BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE,control instanceof JScrollPane?82:32));return p;
    }
    private static JLabel section(String text){JLabel l=new JLabel(text);l.setFont(l.getFont().deriveFont(Font.BOLD,15f));l.setAlignmentX(LEFT_ALIGNMENT);return l;}
    private static JSpinner spinner(double initial,double min,double max){return new JSpinner(new SpinnerNumberModel(initial,min,max,.5));}
    private JatoBinding session(){return sessions.get(current);}
    private double num(JSpinner s){return ((Number)s.getValue()).doubleValue();}
    private Measurement measurement(){return reference.isSelected()?new Measurement((StoneColor)observedColor.getSelectedItem(),num(observedDiameter),num(observedThickness)):null;}
    private Draft draft(){return new Draft(new DesignProfile((Theme)theme.getSelectedItem(),(StoneColor)color.getSelectedItem(),num(diameter),num(thickness),(Layout)layout.getSelectedItem(),story.getText()),measurement());}
    private void commitEditors()throws java.text.ParseException{diameter.commitEdit();thickness.commitEdit();if(reference.isSelected()){observedDiameter.commitEdit();observedThickness.commitEdit();}}
    void addDevice(String id){loading=true;device.addItem(id);loading=false;}
    void selectDevice(String id){
        if(id==null||!sessions.containsKey(id))return;
        if(id.equals(current)){
            loading=true;device.setSelectedItem(id);loading=false;return;
        }
        load(id);
    }
    private void load(String id){
        loading=true;current=id;device.setSelectedItem(id);
        var entry=designs.get(session().descriptor().uuid());Draft draft=pending.getOrDefault(id,new Draft(entry.proposed(),entry.measured()));
        var p=draft.proposed();var m=draft.measured();theme.setSelectedItem(p.theme());color.setSelectedItem(p.color());diameter.setValue(p.diameterCm());thickness.setValue(p.thicknessCm());
        layout.setSelectedItem(p.layout());story.setText(p.story());reference.setSelected(m!=null);
        observedColor.setSelectedItem(m==null?StoneColor.GRANITE:m.color());observedDiameter.setValue(m==null?32.0:m.diameterCm());observedThickness.setValue(m==null?8.0:m.thicknessCm());
        revision.setText("Revision "+entry.revision());loading=false;changed();displayFrame();
    }
    private void changed(){
        if(loading)return;
        boolean enabled=reference.isSelected();observedColor.setEnabled(enabled);observedDiameter.setEnabled(enabled);observedThickness.setEnabled(enabled);match.setEnabled(enabled);
        try{
            Draft d=draft();displayedDraft=d.proposed();
            var saved=designs.get(session().descriptor().uuid());
            boolean dirty=!saved.proposed().equals(d.proposed())||!Objects.equals(saved.measured(),d.measured());
            if(dirty)pending.put(current,d);else pending.remove(current);
            refreshStory();
            var m=d.measured();
            comparison.setText(m==null?"No manual physical reference recorded.":String.format(Locale.ROOT,"Difference: %+.1f cm Ø / %+.1f cm thick",d.proposed().diameterCm()-m.diameterCm(),d.proposed().thicknessCm()-m.thicknessCm()));
            comparison.setToolTipText(m==null?null:"Color "+(d.proposed().color()==m.color()?"matches recorded selection":"differs from recorded selection")+"; dimensions are user-entered, not verified.");
            notice.setText(dirty?"Unsaved draft — preview only.":"Saved design shown.");save.setEnabled(dirty);preview.repaint();
        }catch(IllegalArgumentException ex){notice.setText(ex.getMessage());save.setEnabled(false);}
    }
    void refreshCulture(){cultureControls.sync();refreshStory();preview.repaint();}
    private void refreshStory(){
        var n=scenes.narrative(displayedDraft.theme().resolve(session().descriptor().country()));
        String text=n.supplied()?n.title()+" — "+(n.author().isBlank()?"Contributor not specified":n.author())+"\n"+n.text()+(n.source().isBlank()?"":"\nSource: "+n.source()):displayedDraft.culturalStory(session().descriptor().country())+"\nExpert history can be entered in Settings.";
        if(!text.equals(storyPreview.getText())){storyPreview.setText(text);storyPreview.setCaretPosition(0);}
    }
    void displayFrame(){
        var s=session().snapshot();
        if(!current.equals(shownDevice)||shownMode!=session().mode()||shownBatch!=s.batchId()){
            shownDevice=current;shownMode=session().mode();shownBatch=s.batchId();
            loadMass.setModel(new SpinnerNumberModel(s.initialKg(),0.0,session().config().maxGrainKg(),.1));
        }
        run.setText(s.state()==State.COMPLETED?"Restart batch":s.state()==State.STOPPED?"Resume simulation":"Start simulation");
        run.setEnabled(session().canStart());stop.setEnabled(session().canStop());reload.setEnabled(!session().isPhysicalMode()&&session().isStationary());loadMass.setEnabled(!session().isPhysicalMode()&&session().isStationary());
        recipeSync=true;try{material.setSelectedItem(session().profile());grind.setSelectedItem(session().fineness());material.setEnabled(!session().isPhysicalMode()&&session().isStationary());grind.setEnabled(!session().isPhysicalMode()&&session().isStationary());}finally{recipeSync=false;}
        cultureControls.sync();refreshStory();operation.setText(session().isPhysicalMode()?session().operationMode()+" · "+session().physicalStatus()+" · grain unavailable":String.format(Locale.ROOT,"%s  ·  %s  ·  %.1f rpm  ·  %.2f kg remaining",current,s.state(),s.rpm(),s.remainingKg()));
        preview.repaint();
    }
}
