package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.acoustics.GrainProfile;
import java.awt.*;
import java.awt.geom.*;
import java.util.Random;

/** Original illustrative grain textures; shape, color and size follow the selected recipe. */
public final class GrainAppearance {
    private GrainAppearance(){}
    public static void paint(Graphics2D raw,Shape bin,double x,double y,double w,double h,double fill,GrainProfile material){
        if(fill<=0||w<=0||h<=0)return;
        var g=(Graphics2D)raw.create();
        try{
            double top=y+h*(1-Math.min(1,fill));
            g.clip(bin);g.clip(new Rectangle2D.Double(x,top,w,y+h-top));
            Color base=switch(material){case RICE->new Color(218,214,192);case CORN->new Color(202,142,24);case COFFEE->new Color(80,44,30);case WHEAT->new Color(163,126,69);case MASALA->new Color(137,65,35);case OTHER->new Color(124,119,106);};
            g.setColor(base);g.fill(new Rectangle2D.Double(x,top,w,y+h-top));
            double stepX=switch(material){case CORN->12;case COFFEE->10;case WHEAT->7;case RICE->6;case MASALA->5;case OTHER->8;};
            double stepY=switch(material){case CORN->10;case COFFEE->8;case WHEAT->5;case RICE->4;case MASALA->4;case OTHER->6;};
            Random rnd=new Random(1978+material.ordinal()); // deterministic grain arrangement, not flickering
            for(double gy=y;gy<y+h+stepY;gy+=stepY)for(double gx=x;gx<x+w+stepX;gx+=stepX){
                double px=gx+(rnd.nextDouble()-.5)*stepX,py=gy+(rnd.nextDouble()-.5)*stepY;
                double a=(rnd.nextDouble()-.5)*Math.PI;var old=g.getTransform();g.translate(px,py);g.rotate(a);
                int variant=rnd.nextInt(3);
                switch(material){
                    case RICE->{g.setColor(variant==0?new Color(255,252,232):new Color(240,234,207));g.fill(new RoundRectangle2D.Double(-3.7,-1,7.4,2,1.8,1.8));}
                    case CORN->{g.setColor(variant==0?new Color(255,218,84):new Color(242,180,47));g.fill(new RoundRectangle2D.Double(-5,-4,10,8,4,3));g.setColor(new Color(255,239,146));g.fill(new Ellipse2D.Double(-3,-2.9,3,2));}
                    case COFFEE->{g.setColor(variant==0?new Color(151,91,49):new Color(116,63,36));g.fill(new Ellipse2D.Double(-4.6,-3,9.2,6));g.setColor(new Color(52,27,19));g.setStroke(new BasicStroke(.9f));g.draw(new QuadCurve2D.Double(-3,0,0,-1.8,3,1));}
                    case WHEAT->{g.setColor(variant==0?new Color(226,189,112):new Color(195,149,76));g.fill(new Ellipse2D.Double(-4,-1.8,8,3.6));g.setColor(new Color(123,87,39));g.draw(new Line2D.Double(-2,0,2,0));}
                    case MASALA->{g.setColor(variant==0?new Color(231,178,71):variant==1?new Color(159,78,43):new Color(70,87,45));g.fill(new Ellipse2D.Double(-2.5,-1.8,5,3.6));}
                    case OTHER->{g.setColor(variant==0?new Color(220,213,194):new Color(176,166,139));g.fill(new Ellipse2D.Double(-3,-2.5,6,5));}
                }g.setTransform(old);
            }
        }finally{g.dispose();}
    }
}
