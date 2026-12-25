package org.jyaguchi.jato.ui;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import org.jyaguchi.jato.core.design.DesignProfile.Theme;
import org.jyaguchi.jato.core.LocalLabRepository;

/** Offline original concept scenery; never interpreted as actual device location. */
public final class CultureScenes {
    private final BufferedImage diptych,second;
    private LocalLabRepository lab=new LocalLabRepository();
    private double age;
    private record CacheKey(Theme theme,int slide,int width,int height){}
    private final java.util.Map<CacheKey,BufferedImage> cache=new java.util.LinkedHashMap<>(12,.75f,true){
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<CacheKey,BufferedImage> eldest){return size()>8;}
    };
    public CultureScenes(){diptych=null;second=null;}
    public CultureScenes(Path file){diptych=read(file);second=read(file.resolveSibling("culture-scenes-02.png"));}
    private static BufferedImage read(Path file){
        if(Files.isRegularFile(file))try{return ImageIO.read(file.toFile());}catch(java.io.IOException ignored){}
        return null;
    }
    public void useSettings(LocalLabRepository lab){this.lab=lab;age=0;}
    public LocalLabRepository.Presentation presentation(){return lab.presentation();}
    public void configure(boolean rotate,int seconds)throws java.io.IOException{
        var p=new LocalLabRepository.Presentation(rotate,seconds);
        if(p.equals(lab.presentation()))return;
        int slide=sceneIndex();lab.saveRotation(p);age=slide*seconds;
    }
    public void advance(double dt){if(!Double.isFinite(dt)||dt<0)return;if(lab.presentation().rotate())age=(age+dt)%(lab.presentation().seconds()*2.0);}
    public int sceneIndex(){return sceneCount()<2?0:(int)(age/lab.presentation().seconds())%2;}
    public int sceneCount(){return diptych==null||second==null?1:2;}
    public boolean automatic(){return lab.presentation().rotate()&&sceneCount()==2;}
    public int secondsRemaining(){return Math.max(1,(int)Math.ceil(lab.presentation().seconds()-age%lab.presentation().seconds()));}
    public boolean nextScene(){if(sceneCount()<2)return false;age=((sceneIndex()+1)%2)*lab.presentation().seconds();return true;}
    public String status(Theme theme){
        if(theme==Theme.TECHNICAL)return "Technical view — choose Nepal or Japan in Design";
        if(sceneCount()<2)return "Scene 1/1 — second image unavailable";
        return "Scene "+(sceneIndex()+1)+"/2 · "+(automatic()?"next in "+secondsRemaining()+"s":"auto paused");
    }
    public double transition(){var p=lab.presentation();if(!automatic())return 0;double fade=Math.min(2,p.seconds()/3.0);return Math.max(0,Math.min(1,(age%p.seconds()-(p.seconds()-fade))/fade));}
    public LocalLabRepository.Narrative narrative(Theme theme){return theme==Theme.NEPAL||theme==Theme.JAPAN?lab.narrative(theme,sceneIndex()):new LocalLabRepository.Narrative("","","","");}
    public boolean hasPhoto(){return diptych!=null&&diptych.getWidth()>1;}
    private static void drawScene(Graphics2D g,BufferedImage image,Theme theme,int width,int height){
        if(image==null)return;
        int half=image.getWidth()/2,x=theme==Theme.NEPAL?0:half;
        double scale=Math.max((double)width/half,(double)height/image.getHeight());
        int w=(int)Math.ceil(half*scale),h=(int)Math.ceil(image.getHeight()*scale),left=(width-w)/2,top=(height-h)/2;
        g.drawImage(image,left,top,left+w,top+h,x,0,x+half,image.getHeight(),null);
    }
    private BufferedImage backdrop(Theme theme,int slide,int width,int height){
        var key=new CacheKey(theme,slide,width,height);var found=cache.get(key);if(found!=null)return found;
        BufferedImage scaled=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);Graphics2D b=scaled.createGraphics();
        try{b.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);drawScene(b,slide==1?second:diptych,theme,width,height);}finally{b.dispose();}
        cache.put(key,scaled);return scaled;
    }
    void paint(Graphics2D g,Theme theme,int width,int height){
        g.setColor(new Color(23,41,56));g.fillRect(0,0,width,height);
        if(theme==Theme.TECHNICAL||width<=0||height<=0)return;
        if(hasPhoto()){
            int slide=sceneIndex();g.drawImage(backdrop(theme,slide,width,height),0,0,null);
            double blend=transition();
            if(blend>0){
                Composite old=g.getComposite();g.setComposite(AlphaComposite.SrcOver.derive((float)blend));
                g.drawImage(backdrop(theme,1-slide,width,height),0,0,null);g.setComposite(old);
            }
        }else{
            // Offline original scenic illustration fallback when the optional photograph is unavailable.
            Graphics2D s=(Graphics2D)g.create();try{
                s.scale(width/580.0,height/500.0);
                s.setPaint(new GradientPaint(0,0,new Color(124,177,202),0,300,new Color(209,214,195)));s.fillRect(0,0,580,500);
                if(theme==Theme.NEPAL){
                    s.setColor(new Color(104,133,153));s.fillPolygon(new int[]{0,88,165,226,316,389,466,580},new int[]{245,99,193,75,187,125,201,85},8);
                    s.setColor(new Color(235,241,242));s.fillPolygon(new int[]{64,88,111,102,87,72},new int[]{138,99,127,119,132,119},6);
                    s.fillPolygon(new int[]{192,226,264,245,226,210},new int[]{125,75,124,110,119,105},6);
                }else{
                    s.setColor(new Color(100,132,153));s.fillPolygon(new int[]{30,244,280,330,540},new int[]{275,126,122,131,275},5);
                    s.setColor(new Color(241,242,237));s.fillPolygon(new int[]{184,244,280,330,389,341,304,263,232},new int[]{169,126,122,131,169,162,172,161,180},9);
                }
                s.setColor(new Color(74,112,97));s.fillOval(-70,240,410,275);s.setColor(new Color(60,102,83));s.fillOval(200,215,475,330);
                s.setColor(new Color(125,145,91));s.fillOval(-40,320,710,230);
                // Original stylized roof tiers, not an identifiable real temple.
                int ax=theme==Theme.NEPAL?454:103,ay=277;
                s.setColor(new Color(116,76,57));s.fillRect(ax-27,ay-43,54,43);
                for(int i=0;i<(theme==Theme.NEPAL?3:2);i++){
                    int y=ay-43-i*19,w=39-i*8;
                    s.setColor(theme==Theme.NEPAL?new Color(113,61,48):new Color(64,76,70));
                    s.fillPolygon(new int[]{ax-w,ax-24+i*4,ax,ax+24-i*4,ax+w},new int[]{y+3,y-4,y-13,y-4,y+3},5);
                }
            }finally{s.dispose();}
        }
        // Dark backdrop keeps live model, callouts and status legible.
        g.setPaint(new GradientPaint(0,0,new Color(12,26,40,115),0,height,new Color(12,26,40,175)));
        g.fillRect(0,0,width,height);
    }
}
