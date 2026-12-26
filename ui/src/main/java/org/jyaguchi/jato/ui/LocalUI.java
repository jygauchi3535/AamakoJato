package org.jyaguchi.jato.ui;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.swing.*;
import javax.imageio.ImageIO;

public final class LocalUI {
    private static final org.jyaguchi.platform.SwingLanguages lang=new org.jyaguchi.platform.SwingLanguages();
    private static Path configDir=Path.of("config").toAbsolutePath();
    static Path configDir(){return configDir;}
    static String locale(){return lang.code();}
    private static BufferedImage strip;
    private static boolean show=true;
    static Font choose(Font base,String text){return lang.choose(base,text);}
    static void fit(JComponent c,String text){lang.fit(c,text);}
    public static void load(Path dir)throws Exception{
        lang.load(dir);
        configDir=dir.toAbsolutePath();
        Path photo=dir.resolve("family/hand.jpg");
        strip=Files.isRegularFile(photo)?ImageIO.read(photo.toFile()):null;
    }
    public static String t(String key){return lang.t(key);}
    public static void bind(JComponent c,String key){lang.bind(c,key);}
    static void combo(JComboBox<?> box){lang.combo(box);}
    public static JMenuBar menu(JComponent root){
        var bar=lang.menu(root,()->translate(root));
        if(strip!=null){var toggle=new JCheckBox("Family recording",show);bind(toggle,"Family recording");toggle.addActionListener(e->{show=toggle.isSelected();root.repaint();});bar.add(toggle);}
        return bar;
    }
    private static void translate(Container c){
        if(c instanceof WorkspaceNavigator n)n.translate();
        if(c instanceof org.jyaguchi.jmi.ui.InteractionPanel p)p.translate();
        for(Component child:c.getComponents())if(child instanceof Container nested)translate(nested);
    }
    public static boolean recording(Graphics2D g,double elapsed){
        if(!show||strip==null)return false;
        int frame=(int)(elapsed*8)%64,x=frame%8*432,y=frame/8*240;
        g.drawImage(strip,46,82,534,353,x,y,x+432,y+240,null);
        g.setColor(new Color(8,25,34,212));g.fillRoundRect(46,353,488,70,10,10);
        g.setFont(new Font("SansSerif",Font.BOLD,18));g.setFont(choose(g.getFont(),t("Mother turning the Jato by hand")));g.setColor(Color.WHITE);
        g.drawString(t("Mother turning the Jato by hand"),61,381);
        g.setFont(new Font("SansSerif",Font.PLAIN,14));g.setFont(choose(g.getFont(),t("Family recording")));g.setColor(new Color(166,227,212));
        g.drawString(t("Family recording"),61,407);return true;
    }
}
