package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.lab.AssemblyGraph.Part;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.EnumMap;

/** Original illustrative component artwork; not a dimensioned CAD or actual hardware model. */
public final class PartArtwork {
    private final EnumMap<Part,BufferedImage> tiles=new EnumMap<>(Part.class);
    public PartArtwork(){ }
    public PartArtwork(Path path){
        load(path,4,3,0,12);
        load(path.resolveSibling("lab-mechanical-atlas.png"),3,2,12,5);
    }
    private void load(Path path,int cols,int rows,int offset,int count){
        try{
            BufferedImage atlas=ImageIO.read(path.toFile());
            if(atlas==null||atlas.getWidth()<400||atlas.getHeight()<300)return;
            int w=atlas.getWidth()/cols,h=atlas.getHeight()/rows;
            for(int i=0;i<count;i++){
                Part part=Part.values()[offset+i];BufferedImage cell=atlas.getSubimage(i%cols*w,i/cols*h,w,h);
                int left=w,top=h,right=-1,bottom=-1;
                for(int y=0;y<h;y++)for(int x=0;x<w;x++)if((cell.getRGB(x,y)>>>24)>128){left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x);bottom=Math.max(bottom,y);}
                if(right>=left&&bottom>=top)tiles.put(part,cell.getSubimage(left,top,right-left+1,bottom-top+1));
            }
        }catch(java.io.IOException|RuntimeException e){/* independent atlas missing: retain other artwork */}
    }
    public boolean has(Part p){return tiles.containsKey(p);}
    public boolean complete(){return tiles.size()==Part.values().length;}
    public boolean draw(Graphics raw,Part p,int x,int y,int w,int h){
        BufferedImage img=tiles.get(p);if(img==null)return false;
        double z=Math.min(w/(double)img.getWidth(),h/(double)img.getHeight());
        int iw=(int)Math.round(img.getWidth()*z),ih=(int)Math.round(img.getHeight()*z);
        Graphics2D g=(Graphics2D)raw.create();
        try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img,x+(w-iw)/2,y+(h-ih)/2,iw,ih,null);
        }finally{g.dispose();}
        return true;
    }
    public Icon icon(Part p,int size){return new Icon(){
        public int getIconWidth(){return size;}
        public int getIconHeight(){return size;}
        public void paintIcon(Component c,Graphics g,int x,int y){draw(g,p,x,y,size,size);}
    };}
}
