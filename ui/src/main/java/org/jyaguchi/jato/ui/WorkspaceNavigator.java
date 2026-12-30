package org.jyaguchi.jato.ui;

import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** Two-tier workspaces with stable logical page identities, regardless of category. */
public final class WorkspaceNavigator extends JPanel {
    private final JTabbedPane groups=new JTabbedPane();
    private final JTabbedPane[] pages=new JTabbedPane[4];
    private final List<Page> index=new ArrayList<>();
    private final EventListenerList listeners=new EventListenerList();
    private boolean changing;
    private record Page(String title,int group,int local,Component component){}
    public WorkspaceNavigator(){
        setLayout(new BorderLayout());setOpaque(false);setName("workspaceNavigator");
        groups.setName("workspaceGroups");groups.setFont(new Font(Font.SANS_SERIF,Font.BOLD,14));
        String[] names={"Fleet & Devices","Operation & Simulation","Design & Learning","Culture & Settings"};
        String[] icons={"Fleet","Twin","Design","Settings"};
        for(int i=0;i<4;i++){pages[i]=new JTabbedPane();pages[i].setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));pages[i].setName("workspacePages"+i);groups.addTab(LocalUI.t(names[i]),new JatoIcons(icons[i]),pages[i]);final int n=i;pages[i].addChangeListener(e->{if(!changing&&groups.getSelectedIndex()==n)fireChanged();});}
        translate();groups.addChangeListener(e->{if(!changing)fireChanged();});add(groups,BorderLayout.CENTER);
    }
    public static int category(String title){return switch(title){
        case "Fleet Overview","Device Explorer","Events","Physical CPS"->0;
        case "Digital Twins","Commands","Telemetry","Acoustics","Video","Voice"->1;
        case "Design","JatoLab Studio","Learning Lab"->2;
        case "Music","Settings"->3;
        default->throw new IllegalArgumentException("Unknown workspace "+title);
    };}
    public void addTab(String title,Component component){int group=category(title);changing=true;try{
        int local=pages[group].getTabCount();index.add(new Page(title,group,local,component));pages[group].addTab(displayTitle(title),component);
    }finally{changing=false;}}
    private static String displayTitle(String title){String translated=LocalUI.t(title);return title.equals("Voice")&&translated.equals("Voice")?"Smart Interaction":translated;}
    void translate(){
        LocalUI.fit(groups,LocalUI.t("Operation & Simulation"));
        for(var page:pages)LocalUI.fit(page,LocalUI.t("Digital Twins")+LocalUI.t("Settings"));
        String[] names={"Fleet & Devices","Operation & Simulation","Design & Learning","Culture & Settings"};for(int i=0;i<4;i++)groups.setTitleAt(i,LocalUI.t(names[i]));for(Page p:index)pages[p.group].setTitleAt(p.local,displayTitle(p.title));}
    public int getTabCount(){return index.size();}
    public int indexOfTab(String title){for(int i=0;i<index.size();i++)if(index.get(i).title.equals(title))return i;return -1;}
    public Component getComponentAt(int i){return index.get(i).component;}
    public Component getSelectedComponent(){int group=groups.getSelectedIndex();return group<0?null:pages[group].getSelectedComponent();}
    public int getSelectedIndex(){Component c=getSelectedComponent();for(int i=0;i<index.size();i++)if(index.get(i).component==c)return i;return -1;}
    public void setSelectedComponent(Component c){for(int i=0;i<index.size();i++)if(index.get(i).component==c){setSelectedIndex(i);return;}throw new IllegalArgumentException("Unknown workspace");}
    public void setSelectedIndex(int i){Page p=index.get(i);if(getSelectedIndex()==i)return;changing=true;try{pages[p.group].setSelectedIndex(p.local);groups.setSelectedIndex(p.group);}finally{changing=false;}fireChanged();}
    public void setIconAt(int i,Icon icon){Page p=index.get(i);pages[p.group].setIconAt(p.local,icon);}
    public Icon getIconAt(int i){Page p=index.get(i);return pages[p.group].getIconAt(p.local);}
    public void addChangeListener(ChangeListener listener){listeners.add(ChangeListener.class,listener);}
    private void fireChanged(){var e=new ChangeEvent(this);for(ChangeListener l:listeners.getListeners(ChangeListener.class))l.stateChanged(e);}
}
