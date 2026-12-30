package org.jyaguchi.jato.ui;

import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;
import org.jyaguchi.jato.acoustics.GrainProfile;
import org.jyaguchi.jato.core.design.DesignProfile;
import org.jyaguchi.jato.twin.JatoSimulator.*;

final class CollectionView {
    private final Graphics2D g;
    private final Color ice=new Color(208,234,242), wood=new Color(210,148,81), glass=new Color(162,217,238,49);
    private CollectionView(Graphics2D g){this.g=g;}
    static void draw(Graphics2D g,Snapshot s,DesignProfile design,GrainProfile grain){
        draw(g,s,design,grain,false);
    }
    static void draw(Graphics2D g,Snapshot s,DesignProfile design,GrainProfile grain,boolean bench){
        new CollectionView(g).paint(s,design,grain,bench);
    }
    private void oval(int x,int y,int r,int h,Color color){
        g.setColor(color);g.fillOval(x-r,y-h,r*2,h*2);
    }
    private void box(int x,int y,int w,int h,Color c){
        g.setColor(c);g.fillRoundRect(x,y,w,h,6,6);
    }
    private void text(int x,int y,String label){
        g.setFont(new Font("SansSerif",Font.BOLD,13));g.setFont(LocalUI.choose(g.getFont(),label));g.setColor(ice);g.drawString(label,x,y);
    }
    private void paint(Snapshot s,DesignProfile p,GrainProfile grain,boolean bench){
        boolean large=s.preset()==Preset.LARGE, hand=s.preset()==Preset.TRADITIONAL;
        Color flour=new Color(switch(grain){
            case CORN->0xffcf62;case COFFEE->0xa56843;case MASALA->0xe78742;
            case WHEAT->0xead1a4;case RICE->0xfff9e8;default->0xc5b499;});
        int x=large?242:290,y=hand?253:218,r=(int)(53+p.diameterCm()*1.35),t=(int)(14+p.thicknessCm()*1.35);
        int a=r+47,base=y+2*t+8,bin=large?453:x;
        double angle=Math.toRadians(s.angleDegrees()),fraction=s.collectedKg()/Math.max(.000001,s.initialKg());
        g.setStroke(new BasicStroke(2));
        if(!bench&&hand&&LocalUI.recording(g,s.elapsedSeconds())){
            text(48,455,LocalUI.t(grain.toString())+"    /    "+LocalUI.t(s.state().toString()));
            text(48,479,LocalUI.t("Grain remaining")+String.format(Locale.ROOT,"  %.2f kg     /     %.1f rpm",s.remainingKg(),s.rpm()));return;
        }
        oval(x,423,a+24,15,new Color(6,22,29,140));
        if(!hand){
            box(x-a+9,base,a*2-18,418-base,glass);
            box(x-a+9,base,9,418-base,ice);box(x+a-18,base,9,418-base,ice);
            box(x-a,414,2*a,10,wood);
            box(x-34,base,68,69,new Color(47,85,110));
            for(int i=-24;i<=24;i+=8)box(x+i,base+9,4,47,new Color(26,54,72));
            box(x-39,base,78,21,new Color(115,139,153));
            if(large){
                g.setColor(ice);g.fillPolygon(new int[]{x+a-20,bin+14,bin+7,x+a-20},new int[]{base,base+28,base+40,base+16},4);
            }
            int top=large?361:358;
            box(bin-46,top,92,56,new Color(15,40,54,207));
            int level=(int)(46*fraction);
            if(level>0){box(bin-43,411-level,86,level,flour);oval(bin,411-level,42,4,flour);}
            g.setColor(ice);g.drawRoundRect(bin-46,top,92,56,12,12);g.drawOval(bin-46,top-5,92,10);
            g.drawArc(bin+36,top+9,28,32,-90,180);
            if(large)text(bin-15,211,"Outlet");
        }else{
            box(x-a,base,2*a,36,wood.darker());oval(x,base+34,a,34,wood.darker());
        }
        oval(x,base,a+6,41,large?wood:new Color(149,102,66));
        oval(x,base,a,37,new Color(72,55,44));
        if(large){
            box(x-a,base+32,2*a,10,new Color(44,111,183));
            for(int i:new int[]{-1,1})box(x+i*(a-21),base+12,8,36,ice);
        }
        int count=hand?(int)(700*fraction):(int)(480*Math.min(1,s.trayKg()/.09));
        for(int i=0;i<count;i++){
            double phase=hand?i*2.4:angle+(i%71)/73.0,rad=r+4+i*17%38;
            oval(x+(int)(rad*Math.cos(phase)),base+(int)(rad*0.21*Math.sin(phase)),3,2,flour);
        }
        if(!hand){
            oval(large?x+a-17:x,large?base:base+27,15,6,new Color(9,21,33));
            double delta=s.dischargeAge()*330;
            if(s.collectedKg()>0 && delta<100 && s.rpm()>0){
                int from=base+(large?40:28);
                for(int i=0;i<64;i++){
                    double f=(delta-i*.7)/55;
                    if(f>=0&&f<1)oval(bin+(i*31+i*i)%17-8,from+(int)(f*(405-46*fraction-from)),2,2,flour);
                }
            }
        }
        Color stone=new Color(p.color().rgb());
        for(int j=1;j>=0;j--){
            int cy=y+j*t;
            box(x-r,cy,2*r,t,stone.darker());oval(x,cy+t,r,22,stone.darker());
            for(int i=0;i<430;i++){
                double q=(i*.618+(j==0?angle:0))%(Math.PI*2);
                if(q<Math.PI)oval(x+(int)(r*Math.cos(q)),cy+(int)(22*Math.sin(q))+i*29%t,1,1,i%2==0?stone:stone.darker().darker());
            }
            oval(x,cy,r,22,stone);
        }
        for(int i=0;i<10;i++){
            double q=angle+i*.62831853;
            g.setColor(stone.darker());g.drawLine(x+(int)(r*.22*Math.cos(q)),y+(int)(5*Math.sin(q)),x+(int)(r*.94*Math.cos(q+.2)),y+(int)(20*Math.sin(q+.2)));
        }
        oval(x,y,18,6,Color.DARK_GRAY);
        if(hand){
            int u=x+(int)(.78*r*Math.cos(angle)),v=y+(int)(17*Math.sin(angle));
            box(u-7,v-85,14,86,wood);oval(u,v-85,8,5,wood.brighter());
            oval(104,365,51,14,ice);if(s.remainingKg()>0)oval(104,362,(int)(47*Math.sqrt(1-s.progress())),10,flour);
            text(24,107,"Manual drive   /   auto demo");text(24,128,"Grain fed by hand");
            text(184,402,"Flour gathers around the stone");
        }else{
            int u=x+(int)((r+21)*Math.cos(angle)),v=base+(int)((r+21)*.21*Math.sin(angle));
            if(Math.sin(angle)>=0||Math.abs(u-x)>r){
                g.setColor(wood);g.setStroke(new BasicStroke(5));g.drawLine(x+(int)(r*Math.cos(angle)),y+(int)(22*Math.sin(angle)),u,v-12);
                for(int i=-13;i<=13;i+=4)g.drawLine(u+i,v-11,u+i+3,v);
                g.setStroke(new BasicStroke(2));
            }
            box(x-a,y-27,a*2,base-y+30,glass);g.setColor(ice);g.drawRoundRect(x-a,y-27,a*2,base-y+30,16,16);
            oval(x,y-28,a,12,large?wood:glass);
            box(x-16,144,32,70,large?Color.DARK_GRAY:glass);
            if(large){g.setColor(new Color(168,198,58));g.fillPolygon(new int[]{x-24,x+24,x+89,x-89},new int[]{153,153,190,190},4);}
            Polygon hopper=new Polygon(new int[]{x-75,x+75,x+17,x-17},new int[]{88,88,151,151},4);
            g.setColor(glass);g.fill(hopper);
            GrainAppearance.paint(g,hopper,x-75,88,150,63,bench?0:1-s.progress(),grain);
            g.setColor(ice);g.draw(hopper);g.drawOval(x-75,82,150,12);
            text(x+88,107,bench?"Unmeasured":grain.toString());text(x+88,127,"Cutaway");
        }
        box(18,442,544,46,new Color(9,30,42,226));
        text(32,462,s.preset()+"    /    "+(hand?"Hand crank":large?"Side outlet":"Bottom outlet"));
        text(32,480,bench?"Relay animation only; grain sensor not installed":String.format(Locale.ROOT,"Ground %.1f g    ·    Tray %.1f g    ·    %s %.1f g",1000*(s.initialKg()-s.remainingKg()),1000*s.trayKg(),hand?"Around stone":"Bin",1000*s.collectedKg()));
    }
}
