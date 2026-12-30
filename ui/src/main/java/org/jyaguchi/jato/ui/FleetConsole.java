package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.JatoRegistry;
import org.jyaguchi.jato.core.JatoRegistry.Descriptor;
import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.LocalLabRepository;
import org.jyaguchi.jato.core.design.DesignRepository;
import org.jyaguchi.jato.core.lab.AssemblyRepository;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.acoustics.*;
import org.jyaguchi.jato.api.LocalCommandRouter;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.time.LocalTime;
import java.util.*;
import java.util.List;

public final class FleetConsole extends JPanel implements AutoCloseable {
    private static final Color BG=new Color(238,242,245),INK=new Color(27,42,55),MUTED=new Color(85,103,114),TEAL=new Color(28,112,96);
    private static final int MAX_OPEN_TWINS=8;
    private final JatoRegistry registry;
    private final DesignRepository designs;
    private final CultureScenes scenes;
    private final DesignStudio designStudio;
    private final JatoLabStudio labStudio;
    private final LocalLabRepository lab;
    private final SimulationConfig simulationConfig;
    private final RecordingPanel recordings;
    private final MusicPanel music;
    private final JPanel fleetHost=new JPanel(new BorderLayout());
    private final Map<String,JatoBinding> sessions=new LinkedHashMap<>();
    private final Map<String,TwinDashboard> openTwins=new LinkedHashMap<>();
    private final WorkspaceNavigator tabs=new WorkspaceNavigator();
    private final CpsPresencePanel physicalCps;
    private final BenchModePanel benchMode;
    private final JTabbedPane workspace=new JTabbedPane();
    private final JPanel twinPage=new JPanel(new BorderLayout());
    private final JPanel voicePage=new JPanel(new BorderLayout());
    private final VoicePanel voice;
    private final JPanel commandPage=new JPanel(new BorderLayout());
    private final JPanel sharedWorkspace=new JPanel(new BorderLayout());
    private final JPanel workspaceToolbar=new JPanel(new BorderLayout(8,0));
    private final JPanel commandControls=new JPanel(new BorderLayout(0,3));
    private final JTextField commandInput=new JTextField(36);
    private final JLabel commandFeedback=label("Select a device and enter START, STOP, RESTART or STATUS.",12,false,MUTED);
    private final JLabel commandTarget=label("Selected: none",12,true,INK);
    private final JTextField search=new JTextField(15);
    private final JLabel resultLabel=label("Search by Jato ID, UUID, twin ID or location",12,false,MUTED);
    private final JLabel batchAlert=label("",13,true,TEAL);
    private JatoBinding.BatchNotice latestBatchNotice;
    private final JLabel soundInfo=label("Audio: off",12,false,MUTED);
    private final JCheckBox audioEnabled=new JCheckBox("Enable sound",true);
    private final boolean playbackAllowed;
    private final LocalCommandRouter commandRouter;
    private final JSlider volume=new JSlider(0,100,35);
    private final JLabel[] counts=new JLabel[4];
    private final JLabel acousticSource=label("No active twin",18,true,INK);
    private long auditionUntil;
    private GrainProfile auditionGrain=GrainProfile.COFFEE;
    private final JLabel acousticDetail=label("",14,false,MUTED);
    private final JTextArea details=new JTextArea();
    private final DefaultListModel<String> events=new DefaultListModel<>();
    private final DeviceTableModel deviceRows,telemetryRows;
    private final JTable devicesTable;
    private final JTree locationTree;
    private final JatoSound sound=new JatoSound();
    private String locationCountry="",locationSite="";
    private int ticks;
    private CultureClock cultureClock;
    private javax.swing.Timer timer;
    private boolean updatingTree;

    private record Location(String country,String site,String label){@Override public String toString(){return label;}}

    public FleetConsole(JatoRegistry registry,SimulationConfig config,boolean animate){this(registry,config,animate,new DesignRepository(),new CultureScenes());}
    public FleetConsole(JatoRegistry registry,SimulationConfig config,boolean animate,DesignRepository designs,CultureScenes scenes){
        this(registry,config,animate,designs,scenes,new LocalLabRepository());
    }
    public FleetConsole(JatoRegistry registry,SimulationConfig config,boolean animate,DesignRepository designs,CultureScenes scenes,LocalLabRepository lab){
        this(registry,config,animate,designs,scenes,lab,new AssemblyRepository());
    }
    public FleetConsole(JatoRegistry registry,SimulationConfig config,boolean animate,DesignRepository designs,CultureScenes scenes,LocalLabRepository lab,AssemblyRepository assemblies){
        this(registry,config,animate,designs,scenes,lab,assemblies,new PartArtwork());
    }
    public FleetConsole(JatoRegistry registry,SimulationConfig config,boolean animate,DesignRepository designs,CultureScenes scenes,LocalLabRepository lab,AssemblyRepository assemblies,PartArtwork artwork){
        this.registry=registry;playbackAllowed=animate;this.designs=designs;this.scenes=scenes;this.lab=lab;simulationConfig=config;
        for(var d:lab.devices())registry.addVirtual(d);
        scenes.useSettings(lab);
        for(Descriptor d:registry.devices()){
            JatoBinding binding=new JatoBinding(d,config,this::recordEvent);binding.setBatchListener(this::batchEvent);sessions.put(d.id(),binding);
        }
        commandRouter=new LocalCommandRouter(sessions.values(),this::recordEvent);
        setLayout(new BorderLayout(0,8));setBackground(BG);setBorder(new EmptyBorder(12,14,12,14));
        deviceRows=new DeviceTableModel(false,registry.devices());telemetryRows=new DeviceTableModel(true,registry.devices());
        devicesTable=new JTable(deviceRows);styleTable(devicesTable);
        locationTree=buildTree();
        add(header(),BorderLayout.NORTH);
        tabs.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));
        fleetHost.add(fleetPage(),BorderLayout.CENTER);tabs.addTab("Fleet Overview",fleetHost);
        tabs.addTab("Device Explorer",devicePage());
        twinPage.setOpaque(false);commandPage.setOpaque(false);sharedWorkspace.setOpaque(false);workspaceToolbar.setOpaque(false);
        JPanel twinActions=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,1));twinActions.setOpaque(false);
        JButton close=button("Close selected twin",false);close.setBorder(new EmptyBorder(4,8,4,8));close.addActionListener(e->closeSelectedTwin());twinActions.add(close);
        workspaceToolbar.add(twinActions,BorderLayout.EAST);
        sharedWorkspace.add(workspaceToolbar,BorderLayout.NORTH);sharedWorkspace.add(workspace,BorderLayout.CENTER);
        twinPage.add(sharedWorkspace,BorderLayout.CENTER);tabs.addTab("Digital Twins",twinPage);
        tabs.addTab("Telemetry",telemetryPage());
        tabs.addTab("Acoustics",acousticsPage());
        tabs.addTab("Events",eventsPage());
        recordings=new RecordingPanel(registry,this::recordEvent);tabs.addTab("Video",recordings);
        buildCommandControls();
        tabs.addTab("Commands",commandPage);
        designStudio=new DesignStudio(sessions,designs,scenes,this::selectWorkspace,id->{
            TwinDashboard dash=openTwins.get(id);if(dash!=null)dash.refreshView();
            recordEvent(id+" | Virtual design applied; no physical adjustment");
        },this::refreshOperationalViews,this::createDeviceDialog);
        tabs.addTab("Design",designStudio);
        labStudio=new JatoLabStudio(sessions,assemblies,this::selectWorkspace,this::createDeviceDialog,artwork,config);
        tabs.addTab("JatoLab Studio",labStudio);
        music=new MusicPanel(sessions.keySet(),playbackAllowed);tabs.addTab("Music",music);
        var cultureSettings=new CultureSettingsPanel(lab,scenes,this::refreshCultureViews);
        tabs.addTab("Settings",cultureSettings);tabs.addChangeListener(e->{if(tabs.getSelectedComponent()==cultureSettings)cultureSettings.refreshPlayback();});
        tabs.addTab("Learning Lab",new LearningLabPanel(sessions,this::activeDevice,designs));
        voice=new VoicePanel(this,commandRouter,this::refreshOperationalViews);
        voicePage.add(voice,BorderLayout.WEST);tabs.addTab("Voice",voicePage);
        physicalCps=new CpsPresencePanel(animate);benchMode=new BenchModePanel(animate,()->sessions.get(activeDevice()),this::benchModeChanged);
        JPanel physicalPage=new JPanel(new BorderLayout());physicalPage.add(benchMode,BorderLayout.NORTH);physicalPage.add(physicalCps,BorderLayout.CENTER);tabs.addTab("Physical CPS",physicalPage);
        String[] icons={"Fleet","Device","Twin","Telemetry","Acoustics","Events","Video","Commands","Design","Network","Music","Settings","Lab","Voice","Device"};
        for(int i=0;i<icons.length;i++)tabs.setIconAt(i,new JatoIcons(icons[i]));
        tabs.addChangeListener(e->{if(tabs.getSelectedIndex()!=tabs.indexOfTab("Acoustics"))auditionUntil=0;mountWorkspace();if(tabs.getSelectedComponent()==designStudio)designStudio.displayFrame();updateAudio();});
        add(tabs,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout());footer.setOpaque(false);
        batchAlert.setName("fleet-batch-notice");batchAlert.setOpaque(true);batchAlert.setBackground(new Color(222,244,235));batchAlert.setBorder(new EmptyBorder(6,8,6,8));batchAlert.setVisible(false);footer.add(batchAlert,BorderLayout.NORTH);
        footer.add(resultLabel,BorderLayout.WEST);footer.add(soundInfo,BorderLayout.EAST);add(footer,BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){changed();}public void removeUpdate(DocumentEvent e){changed();}public void changedUpdate(DocumentEvent e){changed();}
            private void changed(){if(!search.getText().isBlank()||tabs.getSelectedIndex()==1){resetLocation();refreshSearch();tabs.setSelectedIndex(1);}}
        });
        search.addActionListener(e->submitSearch(search.getText()));
        devicesTable.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting())showDetails();});
        devicesTable.addMouseListener(new java.awt.event.MouseAdapter(){public void mouseClicked(java.awt.event.MouseEvent e){if(e.getClickCount()==2)openSelectedRow();}});
        locationTree.addTreeSelectionListener(e->{if(updatingTree)return;Object obj=locationTree.getLastSelectedPathComponent();
            if(obj instanceof DefaultMutableTreeNode n&&n.getUserObject() instanceof Location x){locationCountry=x.country();locationSite=x.site();refreshSearch();}});
        workspace.addChangeListener(e->{voice.changed();syncCommandTarget();designStudio.selectDevice(activeDevice());labStudio.selectDevice(activeDevice());music.selectDevice(activeDevice());updateAudio();});
        audioEnabled.addActionListener(e->{if(audioEnabled.isSelected()&&playbackAllowed)sound.enable();updateAudio();});
        volume.addChangeListener(e->updateAudio());
        openDevice(registry.devices().getFirst().id());
        recordEvent("Local synthetic registry loaded: "+registry.devices().size()+" records; no physical actuation bindings");
        refreshTotals();
        if(animate){sound.enable();cultureClock=new CultureClock(scenes,this::refreshCultureViews);cultureClock.start();timer=new javax.swing.Timer(50,e->advanceFrame(0));timer.start();}
    }
    private JPanel header(){
        JPanel head=new JPanel(new BorderLayout(20,5));head.setBackground(INK);head.setBorder(new EmptyBorder(12,16,12,16));
        JPanel left=new JPanel();left.setOpaque(false);left.setLayout(new BoxLayout(left,BoxLayout.Y_AXIS));
        left.add(label("Aamako Jato",24,true,Color.WHITE));left.add(label("Global CPS Console   /   AJ-M02-S02L4E   /   v2.0.0-dev.27 + CPS S05A   /   SIMULATION",12,true,new Color(186,209,218)));head.add(left,BorderLayout.WEST);
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,7,4));right.setOpaque(false);
        search.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,13));search.setToolTipText("Exact device UUID, ID, twin ID, country or site");
        JButton find=button("Find device",true);find.addActionListener(e->submitSearch(search.getText()));
        audioEnabled.setOpaque(false);audioEnabled.setForeground(Color.WHITE);audioEnabled.setFont(new Font(Font.SANS_SERIF,Font.BOLD,12));
        LocalUI.bind(find,"Find device");LocalUI.bind(audioEnabled,"Enable sound");
        right.add(search);right.add(find);right.add(audioEnabled);head.add(right,BorderLayout.EAST);return head;
    }
    private DeviceTableModel fleetStatusRows;
    private JPanel fleetPage(){
        JPanel p=new JPanel(new BorderLayout(12,12));p.setBackground(BG);p.setBorder(new EmptyBorder(14,12,12,12));
        JPanel metrics=new JPanel(new GridLayout(1,4,12,12));metrics.setOpaque(false);
        String[] names={"Registered virtual Jatos","Running virtual twins","Bound stand-ins","Unavailable stand-ins"};
        for(int i=0;i<names.length;i++){
            JPanel c=new JPanel();c.setBackground(Color.WHITE);c.setBorder(new EmptyBorder(14,16,14,16));c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));
            c.add(label(names[i],13,true,MUTED));c.add(Box.createVerticalStrut(7));counts[i]=label("0",28,true,INK);c.add(counts[i]);metrics.add(c);
        }
        p.add(metrics,BorderLayout.NORTH);
        var areas=new TreeMap<String,Integer>();for(var d:registry.devices())areas.merge(d.country(),1,Integer::sum);
        JPanel middle=new JPanel(new BorderLayout(10,10));middle.setBackground(Color.WHITE);middle.setBorder(new EmptyBorder(14,14,10,14));
        middle.add(label("Device groups",18,true,INK),BorderLayout.NORTH);
        JPanel list=new JPanel();list.setOpaque(false);list.setLayout(new BoxLayout(list,BoxLayout.Y_AXIS));
        for(var e:areas.entrySet()){
            JPanel row=new JPanel(new BorderLayout(8,0));row.setBackground(new Color(242,247,249));row.setBorder(new EmptyBorder(5,10,5,10));
            var group=label(e.getKey(),14,true,INK);group.setToolTipText(e.getKey());row.add(group,BorderLayout.CENTER);
            JButton b=button(e.getValue()+(e.getValue()==1?" device":" devices")+"  ·  Browse",false);
            b.setName("browse-"+e.getKey());
            b.addActionListener(ev->{updatingTree=true;locationCountry=e.getKey();locationSite="";locationTree.clearSelection();updatingTree=false;search.setText("");locationCountry=e.getKey();refreshSearch();tabs.setSelectedIndex(1);});
            row.add(b,BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE,row.getPreferredSize().height));
            list.add(row);list.add(Box.createVerticalStrut(7));
        }
        var groups=new JScrollPane(list,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        groups.setBorder(null);groups.getViewport().setBackground(Color.WHITE);
        groups.getVerticalScrollBar().setUnitIncrement(18);
        middle.add(groups,BorderLayout.CENTER);middle.setPreferredSize(new Dimension(316,0));
        var body=new JPanel(new BorderLayout(12,0));body.setOpaque(false);body.add(middle,BorderLayout.WEST);
        var overview=new JPanel(new BorderLayout(0,12));overview.setBackground(Color.WHITE);
        overview.setBorder(new EmptyBorder(14,16,14,16));
        var heading=new JPanel(new BorderLayout());heading.setOpaque(false);
        heading.add(label("Virtual device status",18,true,INK),BorderLayout.WEST);
        fleetStatusRows=new DeviceTableModel(true,registry.devices());
        var table=new JTable(fleetStatusRows){
            @Override public boolean getScrollableTracksViewportWidth(){return getParent()!=null&&getParent().getWidth()>=710;}
        };styleTable(table);table.setName("fleetStatus");table.setRowHeight(33);
        int[] widths={160,192,116,65,86,86};
        for(int i=0;i<widths.length;i++)table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        var open=button("Open digital twin",true);open.setName("fleetOpen");
        open.addActionListener(e->{int row=table.getSelectedRow();if(row>=0)openDevice(table.getValueAt(row,0).toString());});
        table.getSelectionModel().addListSelectionListener(e->open.setEnabled(table.getSelectedRow()>=0));
        if(table.getRowCount()>0)table.setRowSelectionInterval(0,0);else open.setEnabled(false);
        table.addMouseListener(new java.awt.event.MouseAdapter(){
            public void mouseClicked(java.awt.event.MouseEvent e){if(e.getClickCount()==2&&table.rowAtPoint(e.getPoint())>=0)open.doClick(0);}
        });
        heading.add(open,BorderLayout.EAST);overview.add(heading,BorderLayout.NORTH);
        var scroll=tableScroll(table);scroll.setBorder(null);overview.add(scroll,BorderLayout.CENTER);
        overview.add(label("Local simulation only  ·  Select a row to open its twin.",13,false,MUTED),BorderLayout.SOUTH);
        body.add(overview,BorderLayout.CENTER);p.add(body,BorderLayout.CENTER);return p;
    }
    private JTree buildTree(){
        DefaultMutableTreeNode root=new DefaultMutableTreeNode(new Location("","","Worldwide"));
        Map<String,DefaultMutableTreeNode> countries=new TreeMap<>();Map<String,DefaultMutableTreeNode> sites=new LinkedHashMap<>();
        for(Descriptor d:registry.devices()){
            DefaultMutableTreeNode country=countries.computeIfAbsent(d.country(),k->{var n=new DefaultMutableTreeNode(new Location(k,"",k));root.add(n);return n;});
            String key=d.country()+"|"+d.site();sites.computeIfAbsent(key,k->{var n=new DefaultMutableTreeNode(new Location(d.country(),d.site(),d.site().replace(" (demo)","")));country.add(n);return n;});
        }
        JTree tree=new JTree(root);tree.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,14));tree.setRowHeight(25);
        for(int i=0;i<tree.getRowCount();i++)tree.expandRow(i);return tree;
    }
    private JPanel devicePage(){
        JPanel outer=new JPanel(new BorderLayout(10,10));outer.setBackground(BG);outer.setBorder(new EmptyBorder(10,10,10,10));
        JPanel geography=new JPanel(new BorderLayout(0,8));geography.setBackground(Color.WHITE);geography.setBorder(new EmptyBorder(12,12,12,12));
        geography.add(label("LOCATION",12,true,MUTED),BorderLayout.NORTH);
        geography.add(new JScrollPane(locationTree),BorderLayout.CENTER);geography.setPreferredSize(new Dimension(245,0));
        outer.add(geography,BorderLayout.WEST);
        JPanel middle=new JPanel(new BorderLayout(0,8));middle.setOpaque(false);
        middle.add(label("Search results / registered virtual devices",17,true,INK),BorderLayout.NORTH);
        middle.add(tableScroll(devicesTable),BorderLayout.CENTER);outer.add(middle,BorderLayout.CENTER);
        JPanel right=new JPanel(new BorderLayout(0,8));right.setBackground(Color.WHITE);right.setBorder(new EmptyBorder(12,12,12,12));right.setPreferredSize(new Dimension(306,0));
        right.add(label("Device details",16,true,INK),BorderLayout.NORTH);
        details.setEditable(false);details.setWrapStyleWord(true);details.setLineWrap(true);details.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,13));details.setBorder(new EmptyBorder(5,0,5,0));right.add(new JScrollPane(details),BorderLayout.CENTER);
        JButton open=button("Open digital twin",true);open.addActionListener(e->openSelectedRow());right.add(open,BorderLayout.SOUTH);outer.add(right,BorderLayout.EAST);
        if(deviceRows.getRowCount()>0)devicesTable.setRowSelectionInterval(0,0);showDetails();
        return outer;
    }
    private JPanel telemetryPage(){
        JPanel p=new JPanel(new BorderLayout(0,10));p.setBackground(BG);p.setBorder(new EmptyBorder(14,12,12,12));
        p.add(label("Synthetic telemetry — one row per independent Jato",17,true,INK),BorderLayout.NORTH);
        JTable table=new JTable(telemetryRows);styleTable(table);p.add(tableScroll(table),BorderLayout.CENTER);
        return p;
    }
    private JPanel acousticsPage(){
        JPanel p=new JPanel();p.setBackground(Color.WHITE);p.setBorder(new EmptyBorder(23,24,23,24));p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.add(label("JatoSound",23,true,INK));p.add(Box.createVerticalStrut(10));acousticSource.setName("acousticSource");p.add(acousticSource);p.add(Box.createVerticalStrut(6));p.add(acousticDetail);
        p.add(Box.createVerticalStrut(24));p.add(label("Output volume",14,true,INK));volume.setAlignmentX(Component.LEFT_ALIGNMENT);volume.setMaximumSize(new Dimension(350,45));p.add(volume);
        p.add(label("Sound defaults to 35%. Selected twin or visible Studio test is audible.",13,false,MUTED));
        p.add(Box.createVerticalStrut(16));
        var compare=new JPanel(new FlowLayout(FlowLayout.LEFT,8,2));compare.setOpaque(false);compare.setAlignmentX(Component.LEFT_ALIGNMENT);compare.setMaximumSize(new Dimension(700,48));
        var grain=new JComboBox<>(GrainProfile.values());grain.setName("acousticSampleMaterial");
        JButton listen=new JButton("Play 3 s sample"),cancel=new JButton("Stop sample");
        compare.add(new JLabel("Compare materials"));compare.add(grain);compare.add(listen);compare.add(cancel);p.add(compare);
        listen.addActionListener(e->{auditionGrain=(GrainProfile)grain.getSelectedItem();auditionUntil=System.nanoTime()+3_000_000_000L;updateAudio();});
        cancel.addActionListener(e->{auditionUntil=0;updateAudio();});
        p.add(label("Audition at an illustrative 60 rpm; no motor or device state changes.",12,false,MUTED));
        p.add(Box.createVerticalStrut(20));
        for(String description:List.of("Motor hum and friction vary as the synthetic RPM changes.",
                "Rice: bright dry rasp; corn: dense lower crushing friction; coffee: coarse stone-and-bean friction.",
                "Wheat, masala and other materials have distinct synthetic textures.",
                "Near-empty grinding reduces the synthetic crushing component; unloaded mechanical sound remains until stop.",
                "This is procedural sound, not measured audio or a validated acoustic classifier.")){
            p.add(label(description,14,false,INK));p.add(Box.createVerticalStrut(9));
        }
        return p;
    }
    /** Both top-level tabs mount the same Swing workspace, not a second dashboard or model. */
    private void mountWorkspace(){
        boolean commands=tabs.getSelectedComponent()==commandPage;
        boolean speaking=tabs.getSelectedComponent()==voicePage;
        if(!speaking)voice.end("Microphone off. Select Test microphone or Listen.");
        JPanel host=speaking?voicePage:commands?commandPage:twinPage;
        if(sharedWorkspace.getParent()!=host){
            Container old=sharedWorkspace.getParent();
            if(old!=null){old.remove(sharedWorkspace);old.revalidate();old.repaint();}
            host.add(sharedWorkspace,BorderLayout.CENTER);
        }
        if(commands){
            if(commandControls.getParent()!=workspaceToolbar)workspaceToolbar.add(commandControls,BorderLayout.CENTER);
        }else if(commandControls.getParent()==workspaceToolbar)workspaceToolbar.remove(commandControls);
        host.revalidate();host.repaint();
    }
    private void buildCommandControls(){
        commandControls.setOpaque(false);commandControls.setBorder(new EmptyBorder(4,8,6,0));
        JPanel row=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));row.setOpaque(false);
        row.add(commandTarget);
        commandInput.setToolTipText("Exact Jato ID or device UUID followed by START, STOP, RESTART or STATUS");
        commandInput.setName("commandInput");row.add(commandInput);
        JButton send=button("Send command",true);row.add(send);
        commandControls.add(row,BorderLayout.NORTH);commandControls.add(commandFeedback,BorderLayout.SOUTH);
        Runnable submit=()->{
            var r=commandRouter.executeTyped(commandInput.getText());
            String message="Last command: "+r.message();
            if(r.deviceId()!=null&&!selectWorkspace(r.deviceId()))message+=" | Workspace limit; close a twin and reopen target to inspect.";
            commandFeedback.setText(message);commandFeedback.setToolTipText(message);
            commandFeedback.setForeground(r.accepted()?TEAL:new Color(159,64,54));
            // Refresh already mounted/hidden views without advancing simulation time.
            openTwins.values().forEach(TwinDashboard::refreshView);updateAudio();refreshTotals();deviceRows.refresh();telemetryRows.refresh();
        };
        send.addActionListener(e->submit.run());commandInput.addActionListener(e->submit.run());
    }
    private void syncCommandTarget(){
        String id=activeDevice();
        commandTarget.setText("Selected: "+(id==null?"none":id));
        // On explicit device selection, prefill an exact target; no command is sent.
        commandInput.setText(id==null?"":id+" STATUS");
    }
    private JPanel eventsPage(){
        JPanel p=new JPanel(new BorderLayout(0,10));p.setBackground(BG);p.setBorder(new EmptyBorder(14,12,12,12));
        p.add(label("Local demo event log",17,true,INK),BorderLayout.NORTH);
        JList<String> l=new JList<>(events);l.setFont(new Font(Font.MONOSPACED,Font.PLAIN,13));p.add(new JScrollPane(l),BorderLayout.CENTER);return p;
    }
    private void recordEvent(String text){events.add(0,LocalTime.now().withNano(0)+"  "+text);while(events.size()>200)events.remove(events.size()-1);}
    private void resetLocation(){updatingTree=true;locationCountry="";locationSite="";locationTree.clearSelection();updatingTree=false;}
    private void refreshSearch(){
        List<Descriptor> found=registry.search(search.getText()).stream().filter(d->(locationCountry.isEmpty()||d.country().equals(locationCountry))&&(locationSite.isEmpty()||d.site().equals(locationSite))).toList();
        deviceRows.setRows(found);
        if(!found.isEmpty())devicesTable.setRowSelectionInterval(0,0);
        resultLabel.setText(found.size()+" matching demo device(s)");showDetails();
    }
    public boolean submitSearch(String value){
        search.setText(value);resetLocation();refreshSearch();
        Optional<Descriptor> exact=registry.exact(value);
        if(exact.isPresent())return openDevice(exact.get().id());
        List<Descriptor> found=registry.search(value);
        if(found.size()==1)return openDevice(found.getFirst().id());
        tabs.setSelectedIndex(1);return false;
    }
    private Descriptor selectedRow(){int row=devicesTable.getSelectedRow();return row<0?null:deviceRows.rows.get(devicesTable.convertRowIndexToModel(row));}
    private void showDetails(){
        Descriptor d=selectedRow();
        if(d==null){details.setText("No matching device.");return;}
        var s=sessions.get(d.id());
        details.setText("Device ID\n"+d.id()+"\n\nPermanent demo UUID\n"+d.uuid()+"\n\nTwin ID\n"+d.twinId()+"\n\nTwin UUID\n"+d.twinUuid()+"\n\nLocation\n"+d.country()+" / "+d.site()+"\n\nDemo endpoint\n"+(d.endpoint().isBlank()?"None":d.endpoint())+"\n"+d.endpointStatus()+"\n\nBinding mode\n"+s.mode()+"\n\nNo real device or authority.");
        details.setCaretPosition(0);
    }
    private void openSelectedRow(){Descriptor d=selectedRow();if(d!=null)openDevice(d.id());}
    public boolean openDevice(String id){
        if(!selectWorkspace(id))return false;
        if(tabs.getSelectedComponent()!=commandPage)tabs.setSelectedComponent(twinPage);
        return true;
    }
    private boolean selectWorkspace(String id){
        JatoBinding session=sessions.get(id);if(session==null)return false;
        TwinDashboard panel=openTwins.get(id);
        if(panel==null){
            if(openTwins.size()>=MAX_OPEN_TWINS){resultLabel.setText("Close a twin workspace before opening another.");return false;}
            panel=new TwinDashboard(session,false,designs,scenes);openTwins.put(id,panel);JScrollPane scroll=new JScrollPane(panel);scroll.setBorder(new EmptyBorder(0,0,0,0));workspace.addTab(id,new JatoIcons("Twin"),scroll);
            recordEvent(id+" | Opened twin workspace");
        }
        workspace.setSelectedIndex(workspace.indexOfTab(id));panel.refreshView();resultLabel.setText(session.descriptor().id()+" — synthetic workspace");updateAudio();return true;
    }
    private void refreshOperationalViews(String id){
        TwinDashboard dash=openTwins.get(id);if(dash!=null)dash.refreshView();
        refreshTotals();deviceRows.refresh();telemetryRows.refresh();updateAudio();
    }
    private void createDeviceDialog(){
        JTextField country=new JTextField("Nepal",16),site=new JTextField("Student lab",20);
        JPanel form=new JPanel(new GridLayout(2,2,6,6));form.add(new JLabel("Country / region"));form.add(country);form.add(new JLabel("Site / experiment name"));form.add(site);
        if(JOptionPane.showConfirmDialog(this,form,"Build a new virtual Jato",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{createVirtualDevice(country.getText(),site.getText());}
        catch(Exception ex){JOptionPane.showMessageDialog(this,"Cannot create: "+ex.getMessage(),"Virtual builder",JOptionPane.ERROR_MESSAGE);}
    }
    /** Creates a new stable virtual identity and updates every local registry/view. */
    public String createVirtualDevice(String country,String site)throws java.io.IOException{
        if(openTwins.size()>=MAX_OPEN_TWINS)throw new IllegalStateException("Close a twin workspace before creating another.");
        Descriptor d=lab.create(country,site);registry.addVirtual(d);
        JatoBinding binding=new JatoBinding(d,simulationConfig,this::recordEvent);binding.setBatchListener(this::batchEvent);sessions.put(d.id(),binding);commandRouter.register(binding);
        recordings.addDevice(d);music.addDevice(d.id());designStudio.addDevice(d.id());labStudio.addDevice(d.id());
        updatingTree=true;locationTree.setModel(buildTree().getModel());for(int i=0;i<locationTree.getRowCount();i++)locationTree.expandRow(i);updatingTree=false;
        fleetHost.removeAll();fleetHost.add(fleetPage(),BorderLayout.CENTER);fleetHost.revalidate();fleetHost.repaint();
        search.setText("");resetLocation();refreshSearch();telemetryRows.setRows(registry.devices());selectWorkspace(d.id());refreshTotals();
        recordEvent(d.id()+" | New user-built virtual Jato (no physical endpoint)");return d.id();
    }
    private void closeSelectedTwin(){
        int selected=workspace.getSelectedIndex();if(selected<0)return;
        String id=workspace.getTitleAt(selected);workspace.removeTabAt(selected);openTwins.remove(id);
        resultLabel.setText("Workspace closed; virtual device continues locally. Reopen to inspect or stop.");updateAudio();
    }
    public WorkspaceNavigator navigation(){return tabs;}
    public JatoBinding session(String id){return sessions.get(id);}
    public int openTwinCount(){return openTwins.size();}
    public TwinDashboard activeDashboard(){return openTwins.get(activeDevice());}
    public String activeDevice(){int x=workspace.getSelectedIndex();return x<0?null:workspace.getTitleAt(x);}
    void muteGrindingForSpeech(boolean muted){sound.setSpeechMuted(muted);updateAudio();}
    void voiceTrace(String event){recordEvent("JMI voice timing | "+event);}
    void gestureTrace(String event){recordEvent("JMI gesture timing | "+event);}
    private void batchEvent(JatoBinding.BatchNotice notice){latestBatchNotice=notice;refreshBatchAlert();}
    private void refreshBatchAlert(){
        JatoBinding.BatchNotice notice=latestBatchNotice;
        if(notice!=null){
            JatoBinding binding=sessions.get(notice.deviceId());
            if(binding==null||binding.mode()!=notice.mode()||binding.snapshot().batchId()!=notice.batchId()||binding.batchNotice().isEmpty())latestBatchNotice=notice=null;
            else notice=binding.batchNotice().orElse(null);
        }
        if(notice==null&&activeDevice()!=null){JatoBinding active=sessions.get(activeDevice());if(active!=null)notice=active.batchNotice().orElse(null);}
        if(notice==null){batchAlert.setText("");batchAlert.setVisible(false);batchAlert.setToolTipText(null);return;}
        String text=notice.deviceId()+" · "+BatchNoticeText.format(notice);
        if(!text.equals(batchAlert.getText())){batchAlert.setText(text);batchAlert.setToolTipText(text);LocalUI.fit(batchAlert,text);}
        batchAlert.setVisible(true);
    }
    private void updateAudio(){
        refreshBatchAlert();
        String id=activeDevice();
        double level=audioEnabled.isSelected()?volume.getValue()/100.0:0;
        if(tabs.getSelectedIndex()==tabs.indexOfTab("Acoustics")&&System.nanoTime()<auditionUntil){
            sound.update(new GrindingSynth.Signal(60,2.4,2.4,auditionGrain,level));
            acousticSource.setText("Audio preview: "+auditionGrain);acousticDetail.setText(auditionGrain.acousticCharacter()+" · synthetic 60 rpm · no motion command");
            soundInfo.setText(audioEnabled.isSelected()?"Audio: material preview":"Audio: off (enable sound to listen)");return;
        }
        if(tabs.getSelectedComponent()==labStudio){
            var signal=labStudio.testSignal(level);sound.update(signal);
            acousticSource.setText("Selected sound: Studio test");acousticDetail.setText(signal.grain().acousticCharacter());
            soundInfo.setText("Audio: "+(audioEnabled.isSelected()?(playbackAllowed?sound.status():"headless preview")+" / Studio test":"off"));return;
        }
        if(id==null){sound.update(GrindingSynth.Signal.silence());acousticSource.setText("No active twin");acousticDetail.setText("");soundInfo.setText(audioEnabled.isSelected()?"Audio: no selected twin":"Audio: off");return;}
        JatoBinding b=sessions.get(id);var s=b.snapshot();
        sound.update(b.isPhysicalMode()?GrindingSynth.Signal.silence():new GrindingSynth.Signal(s.rpm(),s.remainingKg(),s.initialKg(),b.profile(),level,b.fineness()));
        acousticSource.setText("Selected sound: "+id);
        acousticDetail.setText(b.isPhysicalMode()?"Relay bench — no recorded grinding or physical grain measurement":String.format(Locale.ROOT,"%s / %s   ·   %.1f rpm   ·   %.2f kg remaining   ·   %s",b.profile(),b.fineness(),s.rpm(),s.remainingKg(),b.mode())+" · "+b.profile().acousticCharacter());
        soundInfo.setText("Audio: "+(audioEnabled.isSelected()?(playbackAllowed?sound.status():"headless preview") +" / "+id:"off"));
    }
    void presentationInterval(int ms){if(cultureClock!=null)cultureClock.interval(ms);}
    private void refreshCultureViews(){
        TwinDashboard active=activeDashboard();if(active!=null)active.refreshCulture();
        if(tabs.getSelectedComponent()==designStudio)designStudio.refreshCulture();
    }
    public void advanceFrame(){advanceFrame(.05);}
    public void advanceFrame(double sceneSeconds){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("Run on the Swing EDT.");
        scenes.advance(sceneSeconds);labStudio.advanceTest();sessions.values().forEach(s->s.advance(.05));openTwins.values().forEach(TwinDashboard::displayFrame);if(tabs.getSelectedComponent()==designStudio)designStudio.displayFrame();music.displayFrame();
        updateAudio();
        if(++ticks%10==0){refreshTotals();deviceRows.refresh();telemetryRows.refresh();}
    }
    private void refreshTotals(){
        fleetStatusRows.refresh();
        int running=0,bound=0,offline=0;
        for(JatoBinding s:sessions.values()){if(s.snapshot().requestedRun()||s.snapshot().rpm()>0)running++;if(s.mode()==JatoBinding.Mode.BOUND_EMULATED)bound++;if(!s.descriptor().endpointAvailable())offline++;}
        String[] v={""+sessions.size(),""+running,""+bound,""+offline};for(int i=0;i<v.length;i++)counts[i].setText(v[i]);
    }
    private void benchModeChanged(){voice.changed();openTwins.values().forEach(TwinDashboard::refreshView);}
    @Override public void close(){benchMode.close();physicalCps.close();voice.end("Closed");if(timer!=null)timer.stop();if(cultureClock!=null)cultureClock.close();sound.close();music.close();}
    private static JLabel label(String text,int size,boolean bold,Color foreground){JLabel l=new JLabel(text);l.setFont(new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,size));l.setForeground(foreground);return l;}
    private static JButton button(String text,boolean primary){JButton b=new JButton(text);b.setFont(new Font(Font.SANS_SERIF,Font.BOLD,12));b.setBackground(primary?TEAL:new Color(225,232,235));b.setForeground(primary?Color.WHITE:INK);b.setBorder(new EmptyBorder(9,10,9,10));return b;}
    private static JScrollPane tableScroll(JTable table){JScrollPane scroll=new JScrollPane(table);scroll.setColumnHeaderView(table.getTableHeader());scroll.getViewport().setBackground(Color.WHITE);return scroll;}
    private static void styleTable(JTable t){t.setFillsViewportHeight(true);t.setRowHeight(32);t.setShowVerticalLines(false);t.setAutoCreateRowSorter(true);t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);t.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,12));}
    private final class DeviceTableModel extends AbstractTableModel{
        private final boolean telemetry;
        private List<Descriptor> rows;
        DeviceTableModel(boolean telemetry,List<Descriptor> rows){this.telemetry=telemetry;this.rows=rows;}
        void setRows(List<Descriptor> d){rows=d;fireTableDataChanged();}
        void refresh(){if(!rows.isEmpty())fireTableRowsUpdated(0,rows.size()-1);}
        public int getRowCount(){return rows.size();}
        public int getColumnCount(){return telemetry?6:5;}
        public String getColumnName(int c){return (telemetry?new String[]{"Device ID","Mode","State","RPM","Grain kg","Current A"}:new String[]{"Device ID","Country","Site","Demo endpoint","Mode"})[c];}
        public Object getValueAt(int row,int col){
            Descriptor d=rows.get(row);JatoBinding b=sessions.get(d.id());var s=b.snapshot();
            if(telemetry)return switch(col){case 0->d.id();case 1->b.isPhysicalMode()?b.operationMode():b.mode();case 2->b.isPhysicalMode()?"Relay bench":s.state();case 3->b.isPhysicalMode()?"Not measured":String.format(Locale.ROOT,"%.1f",s.rpm());case 4->b.isPhysicalMode()?"Unavailable":String.format(Locale.ROOT,"%.2f",s.remainingKg());default->b.isPhysicalMode()?"Unavailable":String.format(Locale.ROOT,"%.2f",s.currentA());};
            return switch(col){case 0->d.id();case 1->d.country();case 2->d.site();case 3->d.endpointStatus();default->b.isPhysicalMode()?b.operationMode().toString():b.mode()==JatoBinding.Mode.BOUND_EMULATED?"Bound demo":"Virtual only";};
        }
    }
}
