package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.lab.*;
import org.jyaguchi.jato.core.lab.AssemblyGraph.*;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.twin.AssemblyTest;
import org.jyaguchi.jato.core.SimulationConfig;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.function.Predicate;

/** Educational assembly editor for the selected virtual Jato. No power or motion command. */
final class JatoLabStudio extends JPanel {
    private static final Color INK=new Color(24,47,65),TEAL=new Color(0,120,122),MUTED=new Color(88,112,129),BG=new Color(237,243,247),LINE=new Color(211,225,233);
    private final Map<String,JatoBinding> sessions;
    private final AssemblyRepository repository;
    private final PartArtwork artwork;
    private final Predicate<String> selectWorkspace;
    private final Map<UUID,AssemblyGraph> drafts=new HashMap<>();
    private final JComboBox<String> device;
    private final JList<Part> parts=new JList<>(Part.values());
    private final JLabel kind=new JLabel("Select a component"),status=new JLabel("Drag a component onto the canvas to begin."),count=new JLabel();
    private final JTextArea description=new JTextArea(3,15),note=new JTextArea(4,15),validation=new JTextArea(5,15);
    private final DefaultListModel<Link> connectionRows=new DefaultListModel<>();
    private final JList<Link> connections=new JList<>(connectionRows);
    private final JButton applyNote=new JButton("Apply note"),delete=new JButton("Remove component"),disconnect=new JButton("Remove link"),linkButton=new JButton("Connect"),save=new JButton("Save assembly");
    private final JComboBox<MotorType> motorChoice=new JComboBox<>(MotorType.values());
    private boolean loadingMotor;
    private final Canvas canvas=new Canvas();
    private final JButton rotateLeft=new JButton("Rotate −90°"),rotateRight=new JButton("Rotate +90°");
    private final LabTestPanel testPanel;
    private final JComboBox<String> view=new JComboBox<>(new String[]{"Physical","Schematic"});
    private final JComboBox<String> zoom=new JComboBox<>(new String[]{"Fit","100%","125%","150%"});
    private String current;
    private UUID selected,linkSource;
    private boolean syncing;

    JatoLabStudio(Map<String,JatoBinding> sessions,AssemblyRepository repository,Predicate<String> selectWorkspace,Runnable createDevice,PartArtwork artwork,SimulationConfig config){
        this.sessions=sessions;this.repository=repository;this.selectWorkspace=selectWorkspace;this.artwork=artwork;
        current=sessions.keySet().iterator().next();
        device=new JComboBox<>(sessions.keySet().toArray(String[]::new));device.setName("labDevice");
        setBackground(BG);setBorder(new EmptyBorder(12,12,12,12));setLayout(new BorderLayout(10,10));
        JPanel header=new JPanel(new BorderLayout(8,6));header.setOpaque(false);
        JPanel headline=new JPanel(new BorderLayout());headline.setOpaque(false);JLabel name=new JLabel("JatoLab Studio");name.setFont(name.getFont().deriveFont(Font.BOLD,23f));name.setForeground(INK);
        headline.add(name,BorderLayout.NORTH);headline.add(new JLabel("Design and test a virtual CPS · synthetic simulation"),BorderLayout.SOUTH);header.add(headline,BorderLayout.WEST);
        JPanel target=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,2));target.setOpaque(false);target.add(new JLabel("Jato"));target.add(device);JButton create=new JButton("+ New virtual Jato");create.addActionListener(e->createDevice.run());target.add(create);header.add(target,BorderLayout.EAST);
        JPanel tools=new JPanel(new FlowLayout(FlowLayout.LEFT,8,4));tools.setOpaque(false);
        JButton add=new JButton("Add selected to canvas"),example=new JButton("Load example"),mechanicalExample=new JButton("Transmission example"),clear=new JButton("Clear canvas"),revert=new JButton("Discard draft"),validate=new JButton("Check assembly");
        linkButton.setIcon(new JatoIcons("Network"));save.setIcon(new JatoIcons("Save"));validate.setIcon(new JatoIcons("Check"));example.setIcon(new JatoIcons("Lab"));
        tools.add(add);tools.add(linkButton);tools.add(example);tools.add(clear);tools.add(validate);tools.add(revert);tools.add(save);
        JPanel viewTools=new JPanel(new FlowLayout(FlowLayout.LEFT,8,3));viewTools.setOpaque(false);viewTools.add(mechanicalExample);
        JButton align=new JButton("Align grinder");align.setIcon(new JatoIcons("Design"));viewTools.add(align);viewTools.add(new JLabel("View"));view.setName("labView");viewTools.add(view);viewTools.add(new JLabel("Zoom"));viewTools.add(zoom);viewTools.add(rotateLeft);viewTools.add(rotateRight);
        rotateLeft.setName("labRotateLeft");rotateRight.setName("labRotateRight");rotateLeft.setToolTipText("Rotate selected artwork counterclockwise");rotateRight.setToolTipText("Rotate selected artwork clockwise");
        rotateLeft.addActionListener(e->rotate(-1));rotateRight.addActionListener(e->rotate(1));
        if(!artwork.complete()){view.setSelectedItem("Schematic");viewTools.add(new JLabel("Illustrations unavailable; schematic fallback"));}
        view.addActionListener(e->{parts.repaint();canvas.repaint();});
        align.addActionListener(e->{try{setGraph(graph().alignMechanics(selected));refreshInspector();status.setText("Grinder aligned on canvas. Conceptual positions only.");}catch(Exception ex){status.setText(ex.getMessage());}});
        JPanel toolRows=new JPanel(new GridLayout(2,1));toolRows.setOpaque(false);toolRows.add(tools);toolRows.add(viewTools);header.add(toolRows,BorderLayout.SOUTH);add(header,BorderLayout.NORTH);
        add(palette(),BorderLayout.WEST);add(inspector(),BorderLayout.EAST);
        JPanel center=card("Assembly workspace");JScrollPane canvasScroll=new JScrollPane(canvas);canvasScroll.setBorder(null);center.add(canvasScroll,BorderLayout.CENTER);
        zoom.setName("labZoom");zoom.addActionListener(e->{canvas.zoomMode=zoom.getSelectedIndex();canvas.revalidate();canvas.repaint();});
        JPanel legend=new JPanel(new FlowLayout(FlowLayout.LEFT,10,5));legend.setBackground(Color.WHITE);
        for(Signal signal:Signal.values()){JLabel l=new JLabel("● "+signal.title);l.setForeground(signalColor(signal));l.setFont(l.getFont().deriveFont(Font.BOLD,11f));legend.add(l);}
        center.add(legend,BorderLayout.SOUTH);add(center,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout());footer.setOpaque(false);status.setForeground(MUTED);footer.add(status,BorderLayout.CENTER);footer.add(count,BorderLayout.EAST);
        testPanel=new LabTestPanel(config,this::graph,canvas::repaint,this::showCompilation);
        JPanel bottom=new JPanel(new BorderLayout(0,4));bottom.setOpaque(false);bottom.add(testPanel,BorderLayout.CENTER);bottom.add(footer,BorderLayout.SOUTH);add(bottom,BorderLayout.SOUTH);
        device.addActionListener(e->{if(!syncing&&device.getSelectedItem()!=null){String id=(String)device.getSelectedItem();if(selectWorkspace.test(id))selectDevice(id);else selectDevice(current);}});
        add.addActionListener(e->{if(parts.getSelectedValue()!=null){int k=graph().nodes().size();place(parts.getSelectedValue(),135+(k%5)*155,80+(k/5%5)*90);}});
        example.addActionListener(e->{if(confirmReplace("Replace the current draft with the example?")){setGraph(AssemblyGraph.example());selected=null;linkSource=null;refreshInspector();status.setText("Example loaded in draft. Move or connect components.");}});
        mechanicalExample.setIcon(new JatoIcons("Design"));
        mechanicalExample.addActionListener(e->{if(confirmReplace("Replace the current draft with the transmission example?")){setGraph(AssemblyGraph.mechanicalExample());selected=null;linkSource=null;refreshInspector();status.setText("Transmission example loaded; visual model only, not hardware sizing.");}});
        clear.addActionListener(e->{if(confirmReplace("Clear the current assembly draft?")){setGraph(AssemblyGraph.empty());selected=null;linkSource=null;refreshInspector();status.setText("Empty draft; drag components from the library.");}});
        revert.addActionListener(e->{if(dirty()&&JOptionPane.showConfirmDialog(this,"Discard unsaved assembly changes?","Discard draft",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;testPanel.invalidate("Test cleared: saved assembly restored.");drafts.remove(uuid());selected=null;linkSource=null;refreshInspector();status.setText("Saved assembly restored.");});
        linkButton.addActionListener(e->{if(linkSource!=null){linkSource=null;status.setText("Connect cancelled.");}else if(selected!=null){linkSource=selected;status.setText("Select the destination component on the canvas.");}refreshInspector();});
        validate.addActionListener(e->showValidation());
        save.addActionListener(e->{try{repository.save(uuid(),graph());status.setText("Saved assembly for "+current+" (local, conceptual).");refreshInspector();}catch(Exception ex){status.setText("Save failed: "+ex.getMessage());}});
        applyNote.addActionListener(e->{if(selected!=null){try{setGraph(graph().note(selected,note.getText()));status.setText("Note applied to draft.");refreshInspector();}catch(Exception ex){status.setText("Note not applied: "+ex.getMessage());}}});
        delete.addActionListener(e->{if(selected!=null){setGraph(graph().remove(selected));selected=null;linkSource=null;refreshInspector();status.setText("Component and its connections removed from draft.");}});
        disconnect.addActionListener(e->{Link l=connections.getSelectedValue();if(l!=null){setGraph(graph().disconnect(l));refreshInspector();status.setText("Conceptual link removed.");}});
        connections.addListSelectionListener(e->disconnect.setEnabled(connections.getSelectedValue()!=null));
        canvas.setTransferHandler(new TransferHandler(){
            @Override public boolean canImport(TransferSupport s){return s.isDataFlavorSupported(DataFlavor.stringFlavor);}
            @Override public boolean importData(TransferSupport s){
                if(!canImport(s))return false;
                try{String token=(String)s.getTransferable().getTransferData(DataFlavor.stringFlavor);if(!token.startsWith("AJ-PART:"))return false;
                    Part part=Part.valueOf(token.substring(8));Point p=s.isDrop()?s.getDropLocation().getDropPoint():new Point(canvas.getWidth()/2,canvas.getHeight()/2);
                    Point2D.Double logical=canvas.logical(p);place(part,(int)logical.x,(int)logical.y);return true;
                }catch(Exception ex){status.setText("Cannot add component: "+ex.getMessage());return false;}
            }
        });
        refreshInspector();
    }
    private JPanel palette(){
        JPanel pane=card("Component library");pane.setPreferredSize(new Dimension(220,0));
        parts.setName("labPalette");parts.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);parts.setSelectedIndex(0);parts.setFixedCellHeight(44);
        parts.setCellRenderer(new DefaultListCellRenderer(){@Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){
            JLabel l=(JLabel)super.getListCellRendererComponent(list,value,index,selected,focus);Part p=(Part)value;l.setText(p.title);l.setIcon(physical()&&artwork.has(p)?artwork.icon(p,38):new PartIcon(p,29));l.setIconTextGap(10);l.setBorder(new EmptyBorder(4,9,4,4));l.setFont(l.getFont().deriveFont(Font.PLAIN,13f));l.setBackground(selected?new Color(217,239,239):Color.WHITE);l.setForeground(INK);l.setToolTipText(p.category+" · "+p.description);return l;}});
        parts.setTransferHandler(new TransferHandler(){@Override public int getSourceActions(JComponent c){return COPY;}@Override protected Transferable createTransferable(JComponent c){Part p=parts.getSelectedValue();return p==null?null:new StringSelection("AJ-PART:"+p.name());}});
        if(!GraphicsEnvironment.isHeadless())parts.setDragEnabled(true);
        parts.addMouseListener(new MouseAdapter(){@Override public void mouseClicked(MouseEvent e){if(e.getClickCount()==2&&parts.getSelectedValue()!=null){int k=graph().nodes().size();place(parts.getSelectedValue(),135+(k%5)*155,80+(k/5%5)*90);}}});
        JScrollPane scroll=new JScrollPane(parts);scroll.setBorder(BorderFactory.createEmptyBorder());pane.add(scroll,BorderLayout.CENTER);
        JLabel hint=new JLabel("<html>Drag to the workspace<br>or double-click to add.</html>");hint.setBorder(new EmptyBorder(5,8,8,8));hint.setForeground(MUTED);pane.add(hint,BorderLayout.SOUTH);return pane;
    }
    private JPanel inspector(){
        JPanel pane=card("Inspector");pane.setPreferredSize(new Dimension(245,0));
        JPanel form=new WidthTrackingPanel();form.setBackground(Color.WHITE);form.setBorder(new EmptyBorder(12,10,12,10));form.setLayout(new BoxLayout(form,BoxLayout.Y_AXIS));
        kind.setFont(kind.getFont().deriveFont(Font.BOLD,15f));kind.setForeground(INK);kind.setAlignmentX(LEFT_ALIGNMENT);form.add(kind);
        for(JTextArea area:new JTextArea[]{description,note,validation}){area.setLineWrap(true);area.setWrapStyleWord(true);area.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,12));}
        description.setEditable(false);description.setBackground(Color.WHITE);description.setForeground(MUTED);description.setAlignmentX(LEFT_ALIGNMENT);description.setMaximumSize(new Dimension(Integer.MAX_VALUE,66));form.add(description);
        motorChoice.setName("motorChoice");motorChoice.setAlignmentX(LEFT_ALIGNMENT);motorChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE,34));form.add(motorChoice);
        motorChoice.addActionListener(e->{if(!loadingMotor&&selected!=null&&graph().node(selected).map(Node::part).orElse(null)==Part.MOTOR){
            var changed=graph().motorType(selected,(MotorType)motorChoice.getSelectedItem());
            setGraph(changed);description.setText(changed.node(selected).orElseThrow().motorType().detail);
            status.setText("Motor reference changed. Simulation settings remain synthetic.");
        }});
        form.add(Box.createVerticalStrut(8));form.add(section("Design note"));
        JScrollPane notes=new JScrollPane(note);notes.setAlignmentX(LEFT_ALIGNMENT);notes.setMaximumSize(new Dimension(Integer.MAX_VALUE,92));form.add(notes);form.add(applyNote);form.add(Box.createVerticalStrut(10));form.add(section("Conceptual links"));
        connections.setCellRenderer(new DefaultListCellRenderer(){@Override public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean sel,boolean f){JLabel label=(JLabel)super.getListCellRendererComponent(l,v,i,sel,f);Link x=(Link)v;var g=graph();String a=g.node(x.from()).map(n->n.part().title).orElse("?"),b=g.node(x.to()).map(n->n.part().title).orElse("?");label.setText((x.from().equals(selected)?"→ "+b:"← "+a)+" · "+x.signal().title);label.setToolTipText(a+" → "+b+" ("+x.signal().title+")");return label;}});
        JScrollPane links=new JScrollPane(connections);links.setAlignmentX(LEFT_ALIGNMENT);links.setMaximumSize(new Dimension(Integer.MAX_VALUE,115));form.add(links);form.add(disconnect);form.add(delete);form.add(Box.createVerticalStrut(10));form.add(section("Assembly check"));
        validation.setEditable(false);validation.setForeground(MUTED);JScrollPane result=new JScrollPane(validation);result.setAlignmentX(LEFT_ALIGNMENT);result.setMaximumSize(new Dimension(Integer.MAX_VALUE,140));form.add(result);form.add(Box.createVerticalGlue());
        JScrollPane scroll=new JScrollPane(form);scroll.setBorder(null);scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);pane.add(scroll,BorderLayout.CENTER);return pane;
    }
    private static final class WidthTrackingPanel extends JPanel implements Scrollable{
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction){return 18;}
        public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction){return Math.max(18,r.height-18);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private static JLabel section(String s){JLabel l=new JLabel(s);l.setFont(l.getFont().deriveFont(Font.BOLD,12f));l.setForeground(INK);l.setAlignmentX(LEFT_ALIGNMENT);return l;}
    private static JPanel card(String title){JPanel p=new JPanel(new BorderLayout());p.setBackground(Color.WHITE);p.setBorder(BorderFactory.createLineBorder(LINE));JLabel h=new JLabel(title);h.setOpaque(true);h.setBackground(new Color(224,238,244));h.setForeground(INK);h.setFont(h.getFont().deriveFont(Font.BOLD,13f));h.setBorder(new EmptyBorder(10,12,10,12));p.add(h,BorderLayout.NORTH);return p;}
    private UUID uuid(){return sessions.get(current).descriptor().uuid();}
    private AssemblyGraph graph(){return drafts.getOrDefault(uuid(),repository.get(uuid()));}
    private boolean dirty(){return !graph().equals(repository.get(uuid()));}
    private void setGraph(AssemblyGraph g){if(!g.equals(graph()))testPanel.invalidate("Test cleared: design changed. Start a new test.");drafts.put(uuid(),g);canvas.repaint();count.setText(g.nodes().size()+" components · "+g.links().size()+" links"+(dirty()?" · Unsaved":" · Saved"));save.setEnabled(dirty());validation.setText("Run Check assembly after edits.");}
    void addDevice(String id){device.addItem(id);}
    void selectDevice(String id){if(id==null||!sessions.containsKey(id))return;syncing=true;try{device.setSelectedItem(id);if(!Objects.equals(current,id)){testPanel.invalidate("Test cleared: selected device changed.");current=id;selected=null;linkSource=null;status.setText("Assembly for "+id+" — local draft.");refreshInspector();}}finally{syncing=false;}}
    void advanceTest(){testPanel.advance();}
    org.jyaguchi.jato.acoustics.GrindingSynth.Signal testSignal(double level){
        var test=testPanel.test();if(test==null)return org.jyaguchi.jato.acoustics.GrindingSynth.Signal.silence();var s=test.snapshot();
        return new org.jyaguchi.jato.acoustics.GrindingSynth.Signal(s.rpm(),s.remainingKg(),s.initialKg(),test.profile(),level,test.fineness());
    }
    private void rotate(int steps){if(selected==null)return;
        try{setGraph(graph().rotate(selected,steps));refreshInspector();var n=graph().node(selected).orElseThrow();status.setText(n.part().title+" orientation: "+n.quarterTurns()*90+"° (view only).");}
        catch(Exception e){status.setText(e.getMessage());}
    }
    private void place(Part part,int x,int y){try{AssemblyGraph g=graph().add(part,x,y);selected=g.nodes().getLast().id();linkSource=null;setGraph(g);refreshInspector();status.setText(part.title+" added. Drag to reposition; use Connect to add a link.");}catch(Exception ex){status.setText(ex.getMessage());}}
    private boolean confirmReplace(String message){return graph().nodes().isEmpty()||JOptionPane.showConfirmDialog(this,message,"Replace assembly",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION;}
    private void select(UUID id){if(linkSource!=null&&id!=null&&!linkSource.equals(id)){
        try{setGraph(graph().connect(linkSource,id));status.setText("Conceptual link added.");linkSource=null;}catch(Exception e){status.setText(e.getMessage());}
    }selected=id;refreshInspector();}
    private void refreshInspector(){var n=graph().node(selected).orElse(null);kind.setText(n==null?"Select a component":n.part().title);description.setText(n==null?"Drag parts from the library. Select a component, then Connect and choose its destination.":n.part().category+" · "+n.quarterTurns()*90+"°\n"+n.part().description);
        loadingMotor=true;try{boolean motor=n!=null&&n.part()==Part.MOTOR;motorChoice.setVisible(motor);
            description.setMaximumSize(new Dimension(Integer.MAX_VALUE,motor?112:66));
            if(motor){motorChoice.setSelectedItem(n.motorType());description.setText(n.motorType().detail);description.setCaretPosition(0);}
        }finally{loadingMotor=false;}
        rotateLeft.setEnabled(n!=null);rotateRight.setEnabled(n!=null);
        note.setText(n==null?"":n.note());note.setEnabled(n!=null);applyNote.setEnabled(n!=null);delete.setEnabled(n!=null);linkButton.setEnabled(n!=null||linkSource!=null);linkButton.setText(linkSource!=null?"Cancel connect":"Connect");connectionRows.clear();if(n!=null)for(Link l:graph().links())if(l.from().equals(n.id())||l.to().equals(n.id()))connectionRows.addElement(l);
        disconnect.setEnabled(false);count.setText(graph().nodes().size()+" components · "+graph().links().size()+" links"+(dirty()?" · Unsaved":" · Saved"));save.setEnabled(dirty());canvas.repaint();}
    private void showValidation(){showCompilation(AssemblySimulationPlan.compile(graph()));}
    private void showCompilation(AssemblySimulationPlan.Result result){
        String details=result.runnable()?"Ready for isolated synthetic test.":"Blocked:\n"+String.join("\n",result.errors());
        if(!result.warnings().isEmpty())details+="\n\nOptional channels:\n"+String.join("\n",result.warnings());
        details+="\n\nNot electrical or mechanical safety validation.";validation.setText(details);validation.setCaretPosition(0);
        status.setText(result.runnable()?"Graph compiled for synthetic simulation.":"Design test blocked — see Inspector.");
    }
    private boolean physical(){return view.getSelectedIndex()==0;}
    private static Color signalColor(Signal s){return switch(s){case POWER->new Color(184,116,34);case CONTROL->new Color(50,109,184);case MECHANICAL->new Color(74,82,97);case MATERIAL->new Color(145,113,58);case OBSERVATION->new Color(109,92,166);case TELEMETRY->new Color(0,128,121);case NETWORK->new Color(40,112,151);case SUPPORT->new Color(83,116,103);case PROTECTION->new Color(168,132,24);};}
    private static Color partColor(Part p){return switch(p.category){case "Mechanical"->new Color(55,91,112);case "Electronics"->new Color(164,102,28);case "Sensing"->new Color(17,125,117);default->new Color(62,104,175);};}

    private final class Canvas extends JPanel implements Scrollable {
        private int zoomMode;
        public Dimension getPreferredSize(){double multiplier=switch(zoomMode){case 2->1.25;case 3->1.5;default->1.0;};return new Dimension((int)(AssemblyGraph.WIDTH*multiplier),(int)(AssemblyGraph.HEIGHT*multiplier));}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public boolean getScrollableTracksViewportWidth(){return zoomMode==0;}
        public boolean getScrollableTracksViewportHeight(){return zoomMode==0;}
        public int getScrollableUnitIncrement(Rectangle visible,int orientation,int direction){return 24;}
        public int getScrollableBlockIncrement(Rectangle visible,int orientation,int direction){return Math.max(24,(orientation==SwingConstants.HORIZONTAL?visible.width:visible.height)-24);}
        private UUID dragging;private Point2D.Double start;private int origX,origY;
        Canvas(){
            setName("labCanvas");setFocusable(true);
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke('r'),"rotateCW");getActionMap().put("rotateCW",new AbstractAction(){public void actionPerformed(ActionEvent e){rotate(1);}});
            setBackground(new Color(249,251,252));setToolTipText("Drop components from the library; drag components to move. Connect source → destination.");
            MouseAdapter mouse=new MouseAdapter(){
                @Override public void mousePressed(MouseEvent e){requestFocusInWindow();Point2D.Double at=logical(e.getPoint());Node hit=hit(at);boolean linking=linkSource!=null;select(hit==null?null:hit.id());if(hit!=null&&!linking){dragging=hit.id();origX=hit.x();origY=hit.y();start=at;}}
                @Override public void mouseDragged(MouseEvent e){if(dragging!=null){var p=logical(e.getPoint());setGraph(graph().move(dragging,origX+(int)Math.round(p.x-start.x),origY+(int)Math.round(p.y-start.y)));}}
                @Override public void mouseReleased(MouseEvent e){dragging=null;}
            };addMouseListener(mouse);addMouseMotionListener(mouse);
        }
        private double scale(){return Math.max(.01,Math.min(getWidth()/(double)AssemblyGraph.WIDTH,getHeight()/(double)AssemblyGraph.HEIGHT));}
        private double ox(){return (getWidth()-AssemblyGraph.WIDTH*scale())/2;}
        private double oy(){return (getHeight()-AssemblyGraph.HEIGHT*scale())/2;}
        Point2D.Double logical(Point p){return new Point2D.Double((p.x-ox())/scale(),(p.y-oy())/scale());}
        Node hit(Point2D.Double p){var list=graph().nodes();for(int i=list.size()-1;i>=0;i--){Node n=list.get(i);if(Math.abs(p.x-n.x())<=(physical()?60:67)&&Math.abs(p.y-n.y())<=(physical()?42:36))return n;}return null;}
        @Override protected void paintComponent(Graphics raw){
            super.paintComponent(raw);Graphics2D g=(Graphics2D)raw.create();try{
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.translate(ox(),oy());g.scale(scale(),scale());
                g.setColor(new Color(219,232,239));for(int x=0;x<=AssemblyGraph.WIDTH;x+=20)for(int y=0;y<=AssemblyGraph.HEIGHT;y+=20)g.fillOval(x,y,2,2);
                AssemblyGraph graph=graph();
                if(graph.nodes().isEmpty()){
                    g.setColor(MUTED);g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,24));centerText(g,"Drag components here",450,245);
                    g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,15));centerText(g,"Build from mechanical, electronic, sensing and network blocks",450,274);centerText(g,"or load an example assembly.",450,298);
                }
                AssemblyTest test=testPanel==null?null:testPanel.test();
                var active=test==null?Set.<Link>of():test.activeLinks();
                for(Link l:graph.links()){Node a=graph.node(l.from()).orElseThrow(),b=graph.node(l.to()).orElseThrow();drawLink(g,a,b,l.signal(),active.contains(l),test==null?0:test.snapshot().elapsedSeconds());}
                for(Node n:graph.nodes()){drawNode(g,n);if(test!=null)drawActivity(g,n,test,active);}
            }finally{g.dispose();}
        }
        private void drawLink(Graphics2D g,Node a,Node b,Signal signal,boolean active,double elapsed){
            double dx=b.x()-a.x(),dy=b.y()-a.y();if(dx==0&&dy==0)return;double da=Math.min((physical()?52.0:65.0)/Math.max(.01,Math.abs(dx)),(physical()?33.0:35.0)/Math.max(.01,Math.abs(dy)));if(da>=.5)return;double sx=a.x()+dx*da,sy=a.y()+dy*da,tx=b.x()-dx*da,ty=b.y()-dy*da;
            Color c=signalColor(signal);g.setColor(c);g.setStroke(new BasicStroke(3,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(new Line2D.Double(sx,sy,tx,ty));
            if(active){g.setColor(new Color(8,160,111));g.setStroke(new BasicStroke(4,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND,10,new float[]{7,10},(float)(elapsed*45%17)));g.draw(new Line2D.Double(sx,sy,tx,ty));g.setColor(c);}
            double angle=Math.atan2(ty-sy,tx-sx);Path2D arrow=new Path2D.Double();arrow.moveTo(tx,ty);arrow.lineTo(tx-11*Math.cos(angle-.5),ty-11*Math.sin(angle-.5));arrow.lineTo(tx-11*Math.cos(angle+.5),ty-11*Math.sin(angle+.5));arrow.closePath();g.fill(arrow);
        }
        private void drawNode(Graphics2D g,Node n){
            String title=n.motorType()==MotorType.GENERIC?n.part().title:n.motorType()==MotorType.ZD_NERVE?"ZD geared DC":"Geared DC";int x=n.x()-67,y=n.y()-36;boolean sel=n.id().equals(selected)||n.id().equals(linkSource);
            if(physical()&&artwork.has(n.part())){
                if(sel){g.setColor(new Color(0,120,122,35));g.fillOval(n.x()-63,n.y()-36,126,73);g.setColor(TEAL);g.setStroke(new BasicStroke(2));g.drawOval(n.x()-63,n.y()-36,126,73);}
                Graphics2D component=(Graphics2D)g.create();try{
                    component.translate(n.x(),n.y()-5);component.rotate(n.quarterTurns()*Math.PI/2);
                    boolean vertical=n.quarterTurns()%2!=0;
                    int w=vertical?72:120,h=vertical?120:72;
                    if(n.motorType()!=MotorType.GENERIC)drawGearMotor(component,n.motorType(),vertical);
                    else artwork.draw(component,n.part(),-w/2,-h/2,w,h);
                }finally{component.dispose();}
                g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));int width=g.getFontMetrics().stringWidth(title);
                g.setColor(new Color(249,251,252,235));g.fillRoundRect(n.x()-width/2-4,n.y()+31,width+8,17,6,6);
                g.setColor(sel?TEAL:INK);centerText(g,title,n.x(),n.y()+43);
                return;
            }
            g.setColor(new Color(25,53,68,18));g.fillRoundRect(x+2,y+3,134,72,14,14);g.setColor(Color.WHITE);g.fillRoundRect(x,y,134,72,14,14);g.setColor(sel?TEAL:new Color(190,210,220));g.setStroke(new BasicStroke(sel?3:1.4f));g.drawRoundRect(x,y,134,72,14,14);
            Graphics2D component=(Graphics2D)g.create();try{component.translate(n.x(),y+24);component.rotate(n.quarterTurns()*Math.PI/2);PartIcon.draw(component,n.part(),-17,-17,34);}finally{component.dispose();}g.setColor(INK);g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));centerText(g,title,n.x(),y+55);g.setColor(partColor(n.part()));g.fillOval(x+8,y+8,7,7);
        }
        // Side elevation based on the user's navy cylindrical motor and square gearhead.
        private void drawGearMotor(Graphics2D g,MotorType type,boolean vertical){
            if(vertical)g.scale(.70,.70);
            Color navy=type==MotorType.ZD_NERVE?new Color(23,47,87):new Color(72,83,89);
            g.setPaint(new GradientPaint(0,-19,navy.brighter(),0,18,navy.darker()));
            g.fillRoundRect(-51,-18,59,36,9,9);g.setColor(new Color(158,177,196));g.fillRoundRect(-52,-18,10,36,5,5);
            g.setColor(navy);g.fillRoundRect(4,-24,37,48,5,5);g.setColor(new Color(158,178,195));g.fillRect(3,-23,3,46);
            g.fillRoundRect(41,-5,13,10,3,3);g.setColor(new Color(226,238,241));g.fillRect(42,-4,12,3);
            for(int i:new int[]{9,36})for(int j:new int[]{-19,19})g.fillOval(i-2,j-2,4,4);
            if(type==MotorType.ZD_NERVE){g.setColor(Color.WHITE);g.fillRoundRect(-33,-10,25,20,3,3);g.setColor(new Color(10,128,184));g.fillRect(-33,-7,25,11);g.setColor(Color.WHITE);g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,9));g.drawString("ZD",-28,2);}
        }
        private void drawActivity(Graphics2D g,Node n,AssemblyTest test,Set<Link> active){
            boolean live=active.stream().anyMatch(l->l.from().equals(n.id())||l.to().equals(n.id()));
            if(!live)return;
            g.setColor(new Color(8,154,100));g.fillOval(n.x()-57,n.y()-37,10,10);
            if((n.part()==Part.STONE||n.part()==Part.MOTOR||n.part()==Part.COUPLING||n.part()==Part.SPINDLE)&&test.snapshot().rpm()>0){
                // Animated shaft/stone rotation indicator, not physical kinematics.
                int x=n.x()+38,y=n.y()-29;g.setColor(new Color(248,253,250));g.fillOval(x-14,y-14,28,28);g.setColor(new Color(8,154,100));g.setStroke(new BasicStroke(2.5f));
                double angle=Math.toRadians(test.snapshot().angleDegrees());g.drawOval(x-11,y-11,22,22);g.drawLine(x,y,x+(int)(10*Math.cos(angle)),y+(int)(10*Math.sin(angle)));g.fillOval(x-2,y-2,4,4);
            }
        }
        private void centerText(Graphics2D g,String s,int x,int y){g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);}
    }

    private static final class PartIcon implements Icon{
        private final Part part;private final int size;PartIcon(Part p,int size){part=p;this.size=size;}public int getIconWidth(){return size;}public int getIconHeight(){return size;}
        public void paintIcon(Component c,Graphics g,int x,int y){draw((Graphics2D)g,part,x,y,size);}
        static void draw(Graphics2D raw,Part p,int x,int y,int size){Graphics2D g=(Graphics2D)raw.create();try{
            g.translate(x,y);g.scale(size/32.,size/32.);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(partColor(p));g.setStroke(new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            switch(p){
                case STONE->{g.drawOval(2,5,28,12);g.drawLine(2,11,2,22);g.drawLine(30,11,30,22);g.drawArc(2,16,28,12,180,180);g.drawOval(13,9,6,4);}
                case HOPPER->{g.drawPolygon(new int[]{4,28,20,20,12,12},new int[]{3,3,18,29,29,18},6);g.drawLine(8,8,24,8);}
                case MOTOR->{g.drawRoundRect(4,8,22,18,4,4);g.drawLine(26,17,31,17);g.drawLine(7,26,7,30);g.drawLine(23,26,23,30);for(int i=0;i<4;i++)g.drawLine(8+i*4,11,8+i*4,23);}
                case CONTROLLER->{g.drawRoundRect(2,3,28,26,3,3);g.drawRoundRect(10,9,12,14,2,2);for(int i=0;i<4;i++){g.drawLine(4,7+i*5,8,7+i*5);g.drawLine(24,7+i*5,28,7+i*5);}}
                case RELAY->{g.drawRoundRect(2,3,28,26,3,3);g.drawOval(5,15,8,8);g.drawLine(9,15,9,8);g.drawLine(9,8,19,8);g.drawLine(19,8,26,3);g.drawLine(22,15,26,15);g.drawLine(19,8,19,23);}
                case DRIVER->{g.drawRoundRect(2,3,28,26,3,3);g.drawRect(9,8,14,16);for(int i=0;i<4;i++)g.drawLine(11+i*3,9,11+i*3,22);g.drawLine(4,12,8,12);g.drawLine(24,12,28,12);g.drawLine(4,20,8,20);g.drawLine(24,20,28,20);}
                case POWER->{g.drawRoundRect(4,7,24,22,3,3);g.drawLine(10,3,10,7);g.drawLine(22,3,22,7);g.drawLine(8,15,14,15);g.drawLine(11,12,11,18);g.drawLine(19,15,25,15);}
                case RPM->{g.drawOval(3,3,26,26);g.drawArc(7,7,18,18,20,140);g.drawLine(16,16,23,9);g.fillOval(14,14,4,4);}
                case MIC->{g.drawRoundRect(11,3,10,18,6,6);g.drawArc(7,9,18,17,180,180);g.drawLine(16,26,16,30);g.drawLine(10,30,22,30);}
                case LOAD->{g.drawRoundRect(3,19,26,10,3,3);g.drawRect(8,7,16,7);g.drawLine(16,14,16,19);g.drawLine(11,24,21,24);}
                case GATEWAY->{g.drawRoundRect(3,16,26,11,3,3);g.drawLine(7,16,7,7);g.drawLine(25,16,25,7);g.drawArc(8,1,16,10,30,120);g.fillOval(12,20,3,3);g.fillOval(18,20,3,3);}
                case CLIENT->{g.drawRoundRect(3,4,26,19,2,2);g.drawLine(16,23,16,29);g.drawLine(9,29,23,29);}
                case COUPLING->{g.drawRoundRect(2,9,12,14,3,3);g.drawRoundRect(18,9,12,14,3,3);g.drawLine(14,11,18,11);g.drawLine(14,21,18,21);}
                case SPINDLE->{g.drawRoundRect(1,13,30,6,2,2);g.drawRect(8,10,16,12);}
                case BEARING->{g.drawOval(5,3,22,22);g.drawOval(11,9,10,10);g.drawRect(2,25,28,4);}
                case MOUNT->{g.drawRect(7,3,19,22);g.drawRect(2,25,28,4);g.drawOval(12,9,9,9);}
                case GUARD->{g.drawRoundRect(2,4,28,24,5,5);for(int u=7;u<28;u+=6)for(int v=9;v<26;v+=6)g.drawOval(u,v,2,2);}
            }
        }finally{g.dispose();}}
    }
}
