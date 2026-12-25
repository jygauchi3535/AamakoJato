package org.jyaguchi.jato.ui;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.*;
import javax.swing.plaf.basic.*;

/** Local Swing-only flat styling inspired by the project's engineering-console palette. */
public final class StudioTheme {
    private static final Color INK=new Color(25,50,68),TEAL=new Color(13,117,122),BG=new Color(239,245,249),SURFACE=new Color(255,255,255),BORDER=new Color(206,223,232);
    private StudioTheme(){}
    public static void install(){
        try{UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());}catch(Exception e){throw new IllegalStateException("Cannot initialize local console appearance",e);}
        UIDefaults d=UIManager.getLookAndFeelDefaults();FontUIResource font=new FontUIResource(Font.SANS_SERIF,Font.PLAIN,13);
        for(Object key:d.keySet().toArray())if(d.get(key) instanceof FontUIResource)d.put(key,font);
        for(String k:new String[]{"Panel.background","Viewport.background","TabbedPane.background","ScrollPane.background"})UIManager.put(k,new ColorUIResource(BG));
        for(String k:new String[]{"Label.foreground","Button.foreground","TabbedPane.foreground","Table.foreground","List.foreground","Tree.foreground","TextField.foreground","TextArea.foreground"})UIManager.put(k,new ColorUIResource(INK));
        for(String k:new String[]{"Table.background","List.background","Tree.background","TextField.background","TextArea.background","ComboBox.background"})UIManager.put(k,new ColorUIResource(SURFACE));
        for(String k:new String[]{"Table.selectionBackground","List.selectionBackground","Tree.selectionBackground","ComboBox.selectionBackground"})UIManager.put(k,new ColorUIResource(217,239,239));
        for(String k:new String[]{"Table.selectionForeground","List.selectionForeground","Tree.selectionForeground","ComboBox.selectionForeground"})UIManager.put(k,new ColorUIResource(INK));
        UIManager.put("TableHeader.background",new ColorUIResource(224,238,244));UIManager.put("TableHeader.foreground",new ColorUIResource(INK));
        UIManager.put("Button.background",new ColorUIResource(230,239,244));UIManager.put("Button.border",new BorderUIResource(new EmptyBorder(8,12,8,12)));UIManager.put("ButtonUI",FlatButtonUI.class.getName());
        UIManager.put("ScrollBarUI",FlatScrollBarUI.class.getName());UIManager.put("ScrollBar.width",12);UIManager.put("TabbedPaneUI",FlatTabsUI.class.getName());UIManager.put("TabbedPane.tabInsets",new InsetsUIResource(8,12,8,12));
        UIManager.put("TabbedPane.selectedTabPadInsets",new InsetsUIResource(0,0,0,0));
        UIManager.put("TabbedPane.contentBorderInsets",new InsetsUIResource(1,0,0,0));
        UIManager.put("TextField.border",new BorderUIResource(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),new EmptyBorder(5,7,5,7))));
    }
    public static class FlatButtonUI extends BasicButtonUI {
        public static ComponentUI createUI(JComponent c){return new FlatButtonUI();}
        @Override public void installUI(JComponent c){super.installUI(c);c.setOpaque(false);if(c instanceof AbstractButton b){b.setRolloverEnabled(true);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}}
        @Override public void paint(Graphics raw,JComponent c){
            AbstractButton b=(AbstractButton)c;Graphics2D g=(Graphics2D)raw.create();
            try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);Color base=b.isEnabled()?b.getBackground():new Color(233,238,241);
                if(b.isEnabled()&&(b.getModel().isPressed()||b.getModel().isRollover()))base=new Color(Math.max(0,base.getRed()-13),Math.max(0,base.getGreen()-13),Math.max(0,base.getBlue()-13));
                g.setColor(base);g.fillRoundRect(0,0,c.getWidth()-1,c.getHeight()-1,9,9);g.setColor(b.isFocusOwner()?TEAL:BORDER);g.drawRoundRect(0,0,c.getWidth()-1,c.getHeight()-1,9,9);
            }finally{g.dispose();}
            super.paint(raw,c);
        }
        @Override protected void paintButtonPressed(Graphics g,AbstractButton b){}
        @Override protected void paintFocus(Graphics raw,AbstractButton b,Rectangle v,Rectangle t,Rectangle i){}
    }
    public static class FlatScrollBarUI extends BasicScrollBarUI {
        public static ComponentUI createUI(JComponent c){return new FlatScrollBarUI();}
        private JButton hiddenArrow(){JButton b=new JButton();b.setPreferredSize(new Dimension(0,0));b.setMinimumSize(new Dimension(0,0));b.setMaximumSize(new Dimension(0,0));return b;}
        @Override protected JButton createDecreaseButton(int orientation){return hiddenArrow();}
        @Override protected JButton createIncreaseButton(int orientation){return hiddenArrow();}
        @Override protected void paintTrack(Graphics g,JComponent c,Rectangle r){g.setColor(new Color(239,245,249));g.fillRect(r.x,r.y,r.width,r.height);}
        @Override protected void paintThumb(Graphics raw,JComponent c,Rectangle r){if(r.isEmpty())return;Graphics2D g=(Graphics2D)raw.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(new Color(158,185,200));g.fillRoundRect(r.x+2,r.y+2,Math.max(2,r.width-4),Math.max(2,r.height-4),8,8);}finally{g.dispose();}}
    }
    public static class FlatTabsUI extends BasicTabbedPaneUI {
        public static ComponentUI createUI(JComponent c){return new FlatTabsUI();}
        @Override protected LayoutManager createLayoutManager(){
            if(tabPane.getTabLayoutPolicy()==JTabbedPane.SCROLL_TAB_LAYOUT)return super.createLayoutManager();
            return new TabbedPaneLayout(){
                @Override protected void rotateTabRuns(int tabPlacement,int selectedRun){}
                @Override protected void calculateTabRects(int tabPlacement,int tabCount){
                    super.calculateTabRects(tabPlacement,tabCount);
                    if(tabPlacement!=JTabbedPane.TOP||tabCount<2)return;
                    int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
                    for(int i=0;i<tabCount;i++){min=Math.min(min,rects[i].y);max=Math.max(max,rects[i].y);}
                    if(max!=min)for(int i=0;i<tabCount;i++)rects[i].y=min+max-rects[i].y;
                }
            };
        }
        @Override protected void paintTabBackground(Graphics raw,int placement,int index,int x,int y,int w,int h,boolean selected){
            Graphics2D g=(Graphics2D)raw.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(selected?new Color(216,238,239):new Color(244,248,250));g.fillRoundRect(x+1,y+1,w-3,h-2,9,9);if(selected){g.setColor(TEAL);g.fillRoundRect(x+7,y+h-3,w-15,3,3,3);}}finally{g.dispose();}
        }
        @Override protected void paintTabBorder(Graphics g,int placement,int index,int x,int y,int w,int h,boolean selected){}
        @Override protected void paintFocusIndicator(Graphics g,int placement,Rectangle[] r,int i,Rectangle icon,Rectangle text,boolean selected){if(tabPane.hasFocus()&&selected){g.setColor(TEAL);Rectangle b=r[i];g.drawRoundRect(b.x+2,b.y+2,b.width-5,b.height-5,8,8);}}
        @Override protected void paintContentBorder(Graphics g,int placement,int selected){ }
    }
}
