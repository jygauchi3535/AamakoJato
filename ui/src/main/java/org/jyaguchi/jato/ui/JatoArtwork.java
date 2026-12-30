package org.jyaguchi.jato.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;
import java.util.function.Supplier;
import org.jyaguchi.jato.core.design.DesignProfile;
import org.jyaguchi.jato.twin.JatoSimulator.Snapshot;
import org.jyaguchi.jato.acoustics.GrainProfile;

/** Single renderer used by operational twins and non-actuating design drafts. */
final class JatoArtwork extends JPanel {
    private final Supplier<Snapshot> snapshot;
    private final Supplier<DesignProfile> profile;
    private final Supplier<String> country;
    private final Supplier<GrainProfile> material;
    private final double maxGrain;
    private final CultureScenes scenes;
    private java.util.function.BooleanSupplier benchMode=()->false;
    void setBenchMode(java.util.function.BooleanSupplier enabled){benchMode=enabled;}
    JatoArtwork(Supplier<Snapshot> snapshot,Supplier<DesignProfile> profile,Supplier<String> country,Supplier<GrainProfile> material,double maxGrain,CultureScenes scenes){
        this.snapshot=snapshot;this.profile=profile;this.country=country;this.material=material;this.maxGrain=maxGrain;this.scenes=scenes;
        setPreferredSize(new Dimension(600,480));setOpaque(false);
    }
    @Override protected void paintComponent(Graphics raw){
        super.paintComponent(raw);
        Graphics2D g=(Graphics2D)raw.create();
        try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.clip(new RoundRectangle2D.Double(0,0,getWidth(),getHeight(),20,20));
            DesignProfile p=profile.get();var theme=p.theme().resolve(country.get());
            scenes.paint(g,theme,getWidth(),getHeight());
            double scale=Math.min(getWidth()/580.0,getHeight()/500.0);
            if(scale<=0)return;
            g.translate((getWidth()-580*scale)/2,(getHeight()-500*scale)/2);g.scale(scale,scale);
            Snapshot s=snapshot.get();boolean bench=benchMode.getAsBoolean();double cx=290;
            double w=p.diameterCm()*6.1,h=w*.26,t=p.thicknessCm()*3.0,uy=220,ly=uy+t+12,base=ly+t+h/2;
            double motorY=base+10,frameBottom=430;
            Color stone=new Color(p.color().rgb()), side=tint(stone,.68), face=tint(stone,1.18), edge=tint(stone,1.42);
            caption(g,theme==DesignProfile.Theme.TECHNICAL?"VIRTUAL STONE GRINDER":theme+"  /  CULTURAL SCENE",24,30,new Color(218,229,233),13,Font.BOLD);
            caption(g,String.format(Locale.ROOT,"Proposed Ø %.1f cm  ·  thickness %.1f cm",p.diameterCm(),p.thicknessCm()),24,50,new Color(207,223,230),12,Font.PLAIN);
            if(theme!=DesignProfile.Theme.TECHNICAL){
                var n=scenes.narrative(theme);String title=n.title().isBlank()?"Cultural scene "+(scenes.sceneIndex()+1)+"/"+scenes.sceneCount():n.title();
                if(title.length()>60)title=title.substring(0,57)+"…";
                caption(g,title,24,67,new Color(245,228,175),11,Font.BOLD);
            }
            if(s.preset()!=org.jyaguchi.jato.twin.JatoSimulator.Preset.STANDARD){CollectionView.draw(g,s,p,material.get(),bench);return;}
            g.setColor(new Color(9,23,33,180));g.fill(new Ellipse2D.Double(cx-w/2-25,410,w+50,30));
            g.setStroke(new BasicStroke(9,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(new Color(96,122,133));
            g.draw(new Line2D.Double(cx-w*.43,base-3,cx-w*.43,frameBottom));g.draw(new Line2D.Double(cx+w*.43,base-3,cx+w*.43,frameBottom));g.draw(new Line2D.Double(cx-w*.43,422,cx+w*.43,422));
            g.setStroke(new BasicStroke(1.5f));
            // Fixed lower stone.
            g.setColor(tint(stone,.60));g.fill(new RoundRectangle2D.Double(cx-w*.52,ly,w*1.04,t+h/2,16,16));
            g.setColor(stone);g.fill(new Ellipse2D.Double(cx-w*.52,ly-h/2,w*1.04,h));g.setColor(edge);g.draw(new Ellipse2D.Double(cx-w*.52,ly-h/2,w*1.04,h));
            // Rotating stone. Geometry is proportional to proposed dimensions within the visual preview bounds.
            g.setColor(side);g.fill(new RoundRectangle2D.Double(cx-w/2,uy,w,t+h/2,14,14));
            g.setPaint(new GradientPaint((float)(cx-w/2),(float)(uy-h/2),face,(float)(cx+w/2),(float)(uy+h/2),stone));
            g.fill(new Ellipse2D.Double(cx-w/2,uy-h/2,w,h));g.setColor(edge);g.draw(new Ellipse2D.Double(cx-w/2,uy-h/2,w,h));
            AffineTransform prev=g.getTransform();g.translate(cx,uy);g.scale(1,h/w);g.rotate(Math.toRadians(s.angleDegrees()));
            g.setColor(tint(stone,.48));g.setStroke(new BasicStroke(3,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            for(int i=0;i<8;i++){double a=i*Math.PI/4;g.draw(new Line2D.Double(w*.16*Math.cos(a),w*.16*Math.sin(a),w*.44*Math.cos(a+.13),w*.44*Math.sin(a+.13)));}
            g.setTransform(prev);g.setColor(new Color(45,57,56));g.fill(new Ellipse2D.Double(cx-w*.09,uy-h*.09,w*.18,h*.18));
            // Hopper follows the top face position.
            double hopperBottom=uy-h/2-12,hopperTop=83,hopperW=Math.min(104,w*.54);
            Path2D hopper=new Path2D.Double();hopper.moveTo(cx-hopperW/2,hopperTop);hopper.lineTo(cx+hopperW/2,hopperTop);hopper.lineTo(cx+19,hopperBottom);hopper.lineTo(cx-19,hopperBottom);hopper.closePath();
            g.setColor(new Color(104,150,170,180));g.fill(hopper);
            double fill=bench?0:Math.max(0,Math.min(1,s.remainingKg()/maxGrain));
            GrainProfile grain=material.get();
            GrainAppearance.paint(g,hopper,cx-hopperW/2,hopperTop,hopperW,hopperBottom-hopperTop,fill,grain);
            g.setColor(new Color(176,210,220));g.setStroke(new BasicStroke(2));g.draw(hopper);
            caption(g,bench?"Unmeasured":grain.toString(),(int)(cx-hopperW/2),77,new Color(245,238,210),12,Font.BOLD);
            g.setColor(new Color(156,185,190));g.fill(new RoundRectangle2D.Double(cx-19,hopperBottom,38,17,4,4));
            // Motor and supports remain a schematic, not engineering dimensions.
            g.setColor(new Color(44,61,72));g.fill(new RoundRectangle2D.Double(cx-17,base-3,34,21,5,5));
            g.setColor(new Color(63,129,155));g.fill(new RoundRectangle2D.Double(cx-47,motorY,94,36,8,8));
            g.setColor(new Color(36,78,104));for(int i=0;i<8;i++)g.fill(new Rectangle2D.Double(cx-38+i*9,motorY+5,4,26));
            g.setColor(s.rpm()>0?new Color(107,225,172):new Color(138,154,161));g.fill(new Ellipse2D.Double(cx+35,motorY+4,6,6));
            callout(g,bench?"Sensor absent":"Grain level",410,104,cx+hopperW/2,112);
            callout(g,"Rotating stone",24,uy-17,cx-w/2,uy);
            callout(g,"Fixed stone",450,ly+9,cx+w*.52,ly+8);
            callout(g,"DC motor",420,motorY+19,cx+47,motorY+20);
            g.setColor(new Color(74,104,116));g.fillRoundRect(25,450,530,8,8,8);g.setColor(new Color(95,198,155));g.fillRoundRect(25,450,(int)(530*s.progress()),8,8,8);
            caption(g,bench?"Relay animation only · physical grain unavailable":String.format(Locale.ROOT,"%.0f%% of simulated load ground",100*s.progress()),25,480,new Color(221,235,238),12,Font.BOLD);
            caption(g,"SYNTHETIC",466,480,new Color(242,195,116),12,Font.BOLD);
        }finally{g.dispose();}
    }
    private static Color tint(Color c,double factor){return new Color((int)Math.min(255,c.getRed()*factor),(int)Math.min(255,c.getGreen()*factor),(int)Math.min(255,c.getBlue()*factor));}
    private static void callout(Graphics2D g,String title,double x,double y,double tx,double ty){
        g.setStroke(new BasicStroke(1));g.setColor(new Color(180,208,218));double start=x<tx?x+Math.min(84,title.length()*6):x-6;g.draw(new Line2D.Double(start,y+3,tx,ty));g.fill(new Ellipse2D.Double(tx-3,ty-3,6,6));
        caption(g,title,(int)x,(int)y,new Color(229,238,241),11,Font.PLAIN);
    }
    private static void caption(Graphics2D g,String t,int x,int y,Color c,int size,int style){g.setColor(c);g.setFont(new Font(Font.SANS_SERIF,style,size));g.drawString(t,x,y);}
}
