package org.jyaguchi.platform;
import java.awt.*;

import java.nio.file.*;
import java.util.*;
import javax.swing.*;


public final class SwingLanguages {
    private final Map<String,Map<String,String>> packs=new TreeMap<>();
    private final Map<JComponent,String> widgets=new WeakHashMap<>();
    private String code="en";
    private Path pref;
    
    
    private Font regular,bold;
    private final Map<String,Font> selected=new HashMap<>();
    public Font choose(Font base,String text){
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
    public void fit(JComponent c,String text){
        Font f=choose(c.getFont(),text);
        if(!f.equals(c.getFont()))c.setFont(f);
    }
    // Windows may retain a file-backed Font for the lifetime of the JVM.
    // Read and close the source before handing the bytes to the font manager.
    private Font readFont(Path source)throws Exception{
        try(var data=new java.io.ByteArrayInputStream(Files.readAllBytes(source))){
            return Font.createFont(Font.TRUETYPE_FONT,data);
        }
    }
    public void load(Path dir)throws Exception{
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
    }
    public String code(){return code;}
    public String t(String s){return packs.getOrDefault(code,Map.of()).getOrDefault(s,s);}
    public void bind(JComponent c,String key){
        if(!packs.getOrDefault("en",Map.of()).containsKey(key)){if(c instanceof JLabel l)l.setText(key);return;}
        widgets.put(c,key);apply(c,key);
    }
    private void apply(JComponent c,String key){
        fit(c,t(key));
        if(c instanceof JLabel l)l.setText(t(key));
        if(c instanceof AbstractButton b)b.setText(t(key));
    }
    private final Set<JComboBox<?>> selectors=Collections.newSetFromMap(new WeakHashMap<>());
    public void combo(JComboBox<?> box){
        selectors.add(box);refreshCombo(box);
    }
    private void refreshCombo(JComboBox<?> box){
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
    public JMenuBar menu(JComponent root,Runnable refresh){
        var bar=new JMenuBar();var menu=new JMenu();bar.add(menu);bind(menu,"Language");
        var group=new ButtonGroup();
        packs.forEach((tag,pack)->{
            var item=new JRadioButtonMenuItem(pack.get("English")+"   ["+tag+"]",code.equals(tag));
            fit(item,item.getText());group.add(item);menu.add(item);
            item.addActionListener(e->{
                code=tag;selectors.forEach(this::refreshCombo);widgets.forEach(this::apply);refresh.run();root.revalidate();root.repaint();
                try{Files.writeString(pref,tag);}catch(Exception ex){JOptionPane.showMessageDialog(root,ex.getMessage());}
            });
        });
        return bar;
    }
}
