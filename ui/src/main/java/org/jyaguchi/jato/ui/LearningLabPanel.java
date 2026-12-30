package org.jyaguchi.jato.ui;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.core.design.DesignRepository;

/** Student observations from explicit local synthetic samples, not experimental physical data. */
final class LearningLabPanel extends JPanel {
    private final Map<String,JatoBinding> sessions;private final Supplier<String> selected;private final DesignRepository designs;
    private final JLabel status=new JLabel("Select a twin, run a controlled scenario, then capture observations.");
    private final String[] columns={"UTC","Device UUID","Device ID","Design revision","Batch","State","Material","Fineness","Elapsed s","RPM","Remaining kg","Current A","Energy Wh"};
    private final DefaultTableModel table=new DefaultTableModel(columns,0){@Override public boolean isCellEditable(int r,int c){return false;}};
    LearningLabPanel(Map<String,JatoBinding> sessions,Supplier<String> selected,DesignRepository designs){
        this.sessions=sessions;this.selected=selected;this.designs=designs;setLayout(new BorderLayout(10,10));setBorder(new EmptyBorder(18,20,18,20));setBackground(new Color(238,242,245));
        JLabel title=new JLabel("Learning Lab — synthetic experiments");title.setFont(title.getFont().deriveFont(Font.BOLD,22f));add(title,BorderLayout.NORTH);
        JPanel body=new JPanel(new BorderLayout(10,10));body.setOpaque(false);
        JTextArea guide=new JTextArea("Electronics: compare simulated motor current at different materials and fineness.\nIoT: inspect individual device UUIDs, virtual binding and telemetry.\nProgramming: exercise START, STOP, RESTART, STATUS and illegal transitions.\nNetworking: compare independent device sessions; no network transport is simulated here.\nAI: design a future grain-depletion classifier using measured audio/sensor data; current data is synthetic.");
        guide.setEditable(false);guide.setLineWrap(true);guide.setWrapStyleWord(true);guide.setRows(5);guide.setBorder(new EmptyBorder(10,10,10,10));body.add(new JScrollPane(guide),BorderLayout.NORTH);
        JTable readings=new JTable(table);readings.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);for(int i=0;i<columns.length;i++)readings.getColumnModel().getColumn(i).setPreferredWidth(i<3?220:110);
        body.add(new JScrollPane(readings),BorderLayout.CENTER);add(body,BorderLayout.CENTER);
        JPanel bottom=new JPanel(new BorderLayout());bottom.setOpaque(false);JPanel row=new JPanel(new FlowLayout(FlowLayout.LEFT));row.setOpaque(false);JButton capture=new JButton("Capture selected twin"),export=new JButton("Export synthetic CSV");row.add(capture);row.add(export);bottom.add(row,BorderLayout.NORTH);bottom.add(status,BorderLayout.SOUTH);add(bottom,BorderLayout.SOUTH);
        capture.addActionListener(e->capture());export.addActionListener(e->{if(table.getRowCount()==0){status.setText("Capture observations first.");return;}JFileChooser picker=new JFileChooser();picker.setSelectedFile(new java.io.File("jato-synthetic-observations.csv"));if(picker.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;try{export(picker.getSelectedFile().toPath());status.setText("Synthetic observations exported.");}catch(Exception ex){status.setText("Not exported: "+ex.getMessage());}});
    }
    private void capture(){
        JatoBinding b=sessions.get(selected.get());if(b==null){status.setText("Open a twin first.");return;}
        if(b.isPhysicalMode()){status.setText("Physical grain and motor measurements are not available; select Cyber-Only for synthetic samples.");return;}
        if(table.getRowCount()>=10000){status.setText("Observation limit reached; export and start a new session.");return;}
        var s=b.snapshot();table.addRow(new Object[]{java.time.Instant.now(),b.descriptor().uuid(),b.descriptor().id(),designs.get(b.descriptor().uuid()).revision(),s.batchId(),s.state(),b.profile(),b.fineness(),s.elapsedSeconds(),s.rpm(),s.remainingKg(),s.currentA(),s.energyWh()});status.setText("Captured "+table.getRowCount()+" synthetic observations.");
    }
    private void export(Path path)throws java.io.IOException{
        try(var writer=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){
            writer.write("data_source,");writer.write(String.join(",",columns));writer.newLine();
            for(int r=0;r<table.getRowCount();r++){writer.write("SYNTHETIC");for(int c=0;c<columns.length;c++){writer.write(",\""+String.valueOf(table.getValueAt(r,c)).replace("\"","\"\"")+"\"");}writer.newLine();}
        }
    }
}
