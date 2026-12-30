package org.jyaguchi.jato.ui;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.io.*;
import java.nio.file.*;

public final class CpsPresenceVerifier {
    private static int checks;
    private static void ck(boolean b,String label) {
        if(!b)throw new AssertionError(label);
        System.out.println("[PASS] "+label);checks++;
    }
    private static String status(String state,String ip,String seq,String age) {
        return "schema=AJ-CPS-PRESENCE-1\ngateway=192.168.116.69:8000\ndevice=jato-test\npresence="+state+
            "\nip="+ip+"\nsequence="+seq+"\nage_ms="+age+"\nactuation=DISABLED\nmeasured=UNAVAILABLE\n";
    }
    private static void reject(String s,String name) {
        try {CpsPresencePanel.parse(s);throw new AssertionError(name);}
        catch(IOException expected){ck(true,name);}
    }
    private static Component find(Component c,String name) {
        if(name.equals(c.getName()))return c;
        if(c instanceof Container p)for(Component child:p.getComponents()) {
            Component found=find(child,name);if(found!=null)return found;
        }
        return null;
    }
    private static String text(CpsPresencePanel p,String name){return ((JLabel)find(p,name)).getText();}
    private static void layout(Container c) {
        c.doLayout();for(Component child:c.getComponents())if(child instanceof Container n)layout(n);
    }
    public static void main(String[] args)throws Exception {
        String online=status("ONLINE","192.168.116.75","42","13");
        var on=CpsPresencePanel.parse(online);
        ck(on.sequence()==42&&on.ageMs()==13&&on.presence().equals("ONLINE"),"Parse live observation");
        var off=CpsPresencePanel.parse(status("OFFLINE","192.168.116.75","42","6016"));
        ck(off.presence().equals("OFFLINE"),"Parse expired observation");
        var unk=CpsPresencePanel.parse(status("UNKNOWN","UNKNOWN","0","UNKNOWN"));
        ck(unk.ageMs()==-1,"Parse not-yet-registered device");
        reject(online.replace("age_ms=13","age_ms=6000"),"Online status cannot exceed freshness");
        reject(online.replace("sequence=42","sequence=4294967296"),"Sequence overflow rejected");
        reject(online.replace("actuation=DISABLED","actuation=ENABLED"),"Unexpected actuation rejected");
        reject(online.replace("ip=192.168.116.75","ip=999.168.116.75"),"Invalid address rejected");
        reject(online+"device=other\n","Duplicate key rejected");
        reject(online.replace("schema=AJ-CPS-PRESENCE-1","schema=unknown"),"Unknown schema rejected");
        reject(online.replace("measured=UNAVAILABLE\n",""),"Missing physical measurement field rejected");
        SwingUtilities.invokeAndWait(()->{
            StudioTheme.install();
            try(CpsPresencePanel p=new CpsPresencePanel(false)) {
                ck(text(p,"cpsDeviceState").equals("UNKNOWN"),"Headless panel starts without inferred device state");
                p.showSnapshot(on);
                ck(text(p,"cpsGatewayState").equals("CONNECTED"),"Gateway connected displayed");
                ck(text(p,"cpsDeviceState").equals("ONLINE"),"Device online displayed");
                ck(text(p,"cpsDeviceIp").equals("192.168.116.75"),"Observed address displayed");
                ck(text(p,"cpsHeartbeat").equals("42"),"Heartbeat sequence displayed");
                ck(text(p,"cpsActuation").equals("DISABLED")&&text(p,"cpsMeasured").equals("UNAVAILABLE"),"No inferred physical state");
                if(args.length==1) {
                    p.setSize(1100,690);layout(p);
                    BufferedImage image=new BufferedImage(1100,690,BufferedImage.TYPE_INT_RGB);
                    Graphics2D g=image.createGraphics();p.paint(g);g.dispose();
                    try {ImageIO.write(image,"png",Path.of(args[0]).toFile());}catch(IOException e){throw new UncheckedIOException(e);}
                }
                p.showSnapshot(off);
                ck(text(p,"cpsGatewayState").equals("CONNECTED")&&text(p,"cpsDeviceState").equals("OFFLINE"),"Device offline distinct from gateway failure");
                p.showUnavailable("UNREACHABLE");
                ck(text(p,"cpsGatewayState").equals("UNREACHABLE")&&text(p,"cpsDeviceState").equals("UNKNOWN"),"Gateway failure invalidates device observation");
                ck(text(p,"cpsDeviceIp").equals("—")&&text(p,"cpsHeartbeat").equals("—"),"No stale address or sequence displayed as live");
                p.showSnapshot(unk);
                ck(text(p,"cpsDeviceState").equals("UNKNOWN"),"New gateway registration pending");
                p.showSnapshot(on);
                ck(text(p,"cpsDeviceState").equals("ONLINE"),"Recovery displayed");
            }
        });
        System.out.println("RESULT: "+checks+"/"+checks+" PASS; read-only UI/parser tests, synthetic status values");
    }
}
