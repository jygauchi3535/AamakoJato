package org.jyaguchi.jato.ui;
import java.awt.*;
import java.awt.geom.*;
import javax.swing.*;

/** Original compact Swing line icons; no external artwork or app-interface imitation. */
final class JatoIcons implements Icon{
    private final String type;JatoIcons(String type){this.type=type;}
    public int getIconWidth(){return 22;}public int getIconHeight(){return 22;}
    public void paintIcon(Component c,Graphics raw,int x,int y){
        Graphics2D g=(Graphics2D)raw.create();try{
            g.translate(x+2,y+2);g.scale(1.12,1.12);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(c.isEnabled()?new Color(31,100,105):new Color(145,155,160));g.setStroke(new BasicStroke(1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            switch(type){
                case "Voice"->{g.drawRoundRect(5,0,6,10,6,6);g.drawArc(2,2,12,11,180,180);g.drawLine(8,13,8,16);g.drawLine(5,16,11,16);}
                case "Fleet"->{for(int i=0;i<2;i++)for(int j=0;j<2;j++)g.drawRoundRect(1+i*8,1+j*8,6,6,2,2);}
                case "Device"->{g.drawRoundRect(2,0,12,15,3,3);g.drawLine(5,4,11,4);g.drawOval(6,10,4,3);}
                case "Twin"->{g.drawOval(1,3,14,6);g.drawLine(1,6,1,12);g.drawLine(15,6,15,12);g.drawArc(1,9,14,6,180,180);}
                case "Telemetry"->{g.drawLine(1,15,15,15);g.drawLine(1,15,1,1);g.drawPolyline(new int[]{3,6,9,14},new int[]{11,6,9,2},4);}
                case "Acoustics"->{g.drawPolyline(new int[]{0,3,5,7,9,11,13,16},new int[]{8,8,3,13,3,13,8,8},8);}
                case "Events"->{g.drawRoundRect(2,0,12,15,2,2);for(int i=0;i<3;i++)g.drawLine(5,4+i*4,11,4+i*4);}
                case "Video"->{g.drawRoundRect(1,2,14,12,3,3);g.drawPolygon(new int[]{6,6,11},new int[]{5,11,8},3);}
                case "Commands"->{g.drawRoundRect(0,2,16,12,2,2);g.drawPolyline(new int[]{3,6,3},new int[]{5,8,11},3);g.drawLine(9,11,13,11);}
                case "Design"->{g.drawPolygon(new int[]{1,7,15,9},new int[]{10,16,8,2},4);g.drawLine(6,5,12,11);g.drawLine(3,8,6,11);}
                case "Settings"->{g.drawOval(3,3,10,10);g.drawOval(6,6,4,4);for(int i=0;i<8;i++){double a=i*Math.PI/4;g.draw(new Line2D.Double(8+5*Math.cos(a),8+5*Math.sin(a),8+7.5*Math.cos(a),8+7.5*Math.sin(a)));}}
                case "Music"->{g.drawLine(6,12,6,2);g.drawLine(6,2,14,0);g.drawLine(14,0,14,10);g.fillOval(1,10,6,5);g.fillOval(9,8,6,5);}
                case "Network"->{g.drawOval(0,0,5,5);g.drawOval(11,0,5,5);g.drawOval(6,11,5,5);g.drawLine(5,3,11,3);g.drawLine(3,5,8,11);g.drawLine(13,5,9,11);}
                case "Save"->{g.drawRoundRect(1,1,14,14,2,2);g.drawRect(4,1,8,5);g.drawRect(4,9,8,6);}
                case "Check"->{g.drawOval(1,1,14,14);g.drawPolyline(new int[]{4,7,12},new int[]{8,11,5},3);}
                case "Lab"->{g.drawLine(5,1,11,1);g.drawLine(6,1,6,7);g.drawLine(10,1,10,7);g.drawPolygon(new int[]{6,10,15,1},new int[]{7,7,15,15},4);g.drawLine(4,11,12,11);}
                default->{g.drawOval(2,2,12,12);}
            }
        }finally{g.dispose();}
    }
}
