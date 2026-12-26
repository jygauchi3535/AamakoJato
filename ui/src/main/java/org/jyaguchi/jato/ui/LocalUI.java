package org.jyaguchi.jato.ui;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.swing.*;
import javax.imageio.ImageIO;

public final class LocalUI {
    private static final Map<String,Map<String,String>> packs=new TreeMap<>();
    private static final Map<JComponent,String> widgets=new WeakHashMap<>();
    private static String code="en";
    private static Path pref;
    private static BufferedImage strip;
    private static boolean show=true;
    private static Font regular,bold;
    private static final Map<String,Font> selected=new HashMap<>();
    static Font choose(Font base,String text){
        int style=base.getStyle(),size=base.getSize();
        if(base.getFontName().contains("Poppins")&&base.getFontName().contains("Bold"))style=Font.BOLD;
        Font normal=new Font(Font.SANS_SERIF,style,size);
        if(regular==null||text==null)return normal;
        if(text.codePoints().anyMatch(n->n>=0x900&&n<=0x97f)){
            Font devanagari=((style&Font.BOLD)!=0?bold:regular).deriveFont((float)size);
            if(devanagari.canDisplayUpTo(text)<0)return devanagari;
        }
        if(normal.canDisplayUpTo(text)<0)return normal;
        return selected.computeIfAbsent(text+"|"+style+"|"+size,k->{
            for(Font f:GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts())
                if(f.canDisplayUpTo(text)<0)return f.deriveFont(normal.getStyle(),(float)size);
            return normal;
        });
    }
    static void fit(JComponent c,String text){
        Font f=choose(c.getFont(),text);
        if(!f.equals(c.getFont()))c.setFont(f);
    }
    // Windows may retain a file-backed Font for the lifetime of the JVM.
    // Read and close the source before handing the bytes to the font manager.
    private static Font readFont(Path source)throws Exception{
        try(var data=new java.io.ByteArrayInputStream(Files.readAllBytes(source))){
            return Font.createFont(Font.TRUETYPE_FONT,data);
        }
    }
    public static void load(Path dir)throws Exception{
        pref=dir.resolve("language.local.properties");
        packs.clear();selected.clear();
        regular=readFont(dir.resolve("fonts/Poppins_400Regular.ttf"));
        bold=readFont(dir.resolve("fonts/Poppins_700Bold.ttf"));
        try(var paths=Files.newDirectoryStream(dir.resolve("languages"),"*.txt")){
            for(Path file:paths){
                var values=new HashMap<String,String>();
                for(String row:Files.readAllLines(file)){
                    int n=row.indexOf('=');
                    if(n>0&&n<row.length()-1)values.put(row.substring(0,n),row.substring(n+1));
                }
                if(values.containsKey("English"))packs.put(file.getFileName().toString().replaceFirst("[.]txt$",""),values);
            }
        }
        code=Files.exists(pref)?Files.readString(pref).trim():"en";
        if(!packs.containsKey(code))code="en";
        Path photo=dir.resolve("family/hand.jpg");
        strip=Files.isRegularFile(photo)?ImageIO.read(photo.toFile()):null;
    }
    public static String t(String s){return packs.getOrDefault(code,Map.of()).getOrDefault(s,s);}
    public static void bind(JComponent c,String key){
        if(!packs.getOrDefault("en",Map.of()).containsKey(key)){if(c instanceof JLabel l)l.setText(key);return;}
        widgets.put(c,key);apply(c,key);
    }
    private static void apply(JComponent c,String key){
        fit(c,t(key));
        if(c instanceof JLabel l)l.setText(t(key));
        if(c instanceof AbstractButton b)b.setText(t(key));
    }
    private static final Set<JComboBox<?>> selectors=Collections.newSetFromMap(new WeakHashMap<>());
    static void combo(JComboBox<?> box){
        selectors.add(box);refreshCombo(box);
    }
    private static void refreshCombo(JComboBox<?> box){
        // Swing paints the closed value using the owning combo's font.
        StringBuilder all=new StringBuilder();
        for(int i=0;i<box.getItemCount();i++)all.append(t(box.getItemAt(i).toString()));
        fit(box,all.toString());
        // Replace the renderer to invalidate cached dimensions even for equal fonts.
        box.setRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){
                String label=t(String.valueOf(value));
                super.getListCellRendererComponent(list,label,index,selected,focus);
                fit(this,label);return this;
            }
        });
    }
    public static JMenuBar menu(JComponent root){
        var bar=new JMenuBar();var menu=new JMenu();bar.add(menu);bind(menu,"Language");
        var group=new ButtonGroup();
        packs.forEach((tag,pack)->{
            var item=new JRadioButtonMenuItem(pack.get("English")+"   ["+tag+"]",code.equals(tag));
            fit(item,item.getText());group.add(item);menu.add(item);
            item.addActionListener(e->{
                code=tag;selectors.forEach(LocalUI::refreshCombo);widgets.forEach(LocalUI::apply);translate(root);root.revalidate();root.repaint();
                try{Files.writeString(pref,tag);}catch(Exception ex){JOptionPane.showMessageDialog(root,ex.getMessage());}
            });
        });
        if(strip!=null){var toggle=new JCheckBox("Family recording",show);bind(toggle,"Family recording");toggle.addActionListener(e->{show=toggle.isSelected();root.repaint();});bar.add(toggle);}
        return bar;
    }
    private static void translate(Container c){
        if(c instanceof WorkspaceNavigator n)n.translate();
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
