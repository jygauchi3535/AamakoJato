package org.jyaguchi.jato.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** Read-only physical presence monitor. Does not bind a twin or issue commands. */
public final class CpsPresencePanel extends JPanel implements AutoCloseable {
    private static final Color BG=new Color(238,242,245), INK=new Color(27,42,55), MUTED=new Color(85,103,114),
        GREEN=new Color(15,112,83), RED=new Color(174,48,48), AMBER=new Color(151,100,16);
    private static final String URL="http://127.0.0.1:18004/status";
    private static final Set<String> KEYS=Set.of("schema","gateway","device","presence","ip","sequence","age_ms","actuation","measured");
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm:ss");
    private final JLabel gatewayState=value("NOT CONNECTED"), deviceState=value("UNKNOWN"),
        heartbeat=value("—"), age=value("—"), gateway=value("—"), device=value("—"), ip=value("—"),
        refresh=value("—"), action=value("DISABLED"), measured=value("UNAVAILABLE");
    private final JProgressBar freshness=new JProgressBar(0,6000);
    private final DefaultListModel<String> events=new DefaultListModel<>();
    private final javax.swing.Timer timer;
    private SwingWorker<Snapshot,Void> worker;
    private boolean closed;
    private long requestedAt;
    private String lastTransition="";
    public record Snapshot(String gateway,String device,String presence,String ip,long sequence,long ageMs) {}

    private static JLabel value(String text) {
        JLabel l=new JLabel(text);l.setFont(new Font(Font.SANS_SERIF,Font.BOLD,20));l.setForeground(INK);return l;
    }
    private static JLabel label(String text,int size,Color color,boolean bold) {
        JLabel l=new JLabel(text);l.setFont(new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,size));l.setForeground(color);return l;
    }
    private static JPanel card(String name,JLabel value) {
        JPanel p=new JPanel();p.setBackground(Color.WHITE);p.setBorder(new EmptyBorder(12,14,12,14));
        p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.add(label(name,13,MUTED,true));
        p.add(Box.createVerticalStrut(8));p.add(value);return p;
    }
    private static JPanel field(String name,JLabel v) {
        JPanel r=new JPanel();r.setOpaque(false);r.setLayout(new BoxLayout(r,BoxLayout.Y_AXIS));
        r.setBorder(new EmptyBorder(6,0,6,0));r.add(label(name,13,MUTED,false));
        v.setFont(new Font(Font.MONOSPACED,Font.BOLD,14));r.add(Box.createVerticalStrut(4));r.add(v);return r;
    }
    public CpsPresencePanel(boolean observe) {
        super(new BorderLayout());setName("physicalCpsPanel");setBackground(BG);
        JPanel content=new JPanel();content.setLayout(new BoxLayout(content,BoxLayout.Y_AXIS));
        content.setBackground(BG);content.setBorder(new EmptyBorder(14,14,14,14));
        JPanel heading=new JPanel(new BorderLayout());heading.setOpaque(false);
        JPanel title=new JPanel();title.setLayout(new BoxLayout(title,BoxLayout.Y_AXIS));title.setOpaque(false);
        title.add(label("Physical CPS",24,INK,true));
        title.add(label("Live ESP8266 network presence  ·  Read-only monitoring",13,MUTED,false));
        heading.add(title,BorderLayout.WEST);JLabel badge=label("PRESENCE ONLY",12,GREEN,true);
        heading.add(badge,BorderLayout.EAST);heading.setMaximumSize(new Dimension(Integer.MAX_VALUE,60));content.add(heading);
        content.add(Box.createVerticalStrut(15));
        JPanel metrics=new JPanel(new GridLayout(1,4,12,0));metrics.setOpaque(false);
        gatewayState.setName("cpsGatewayState");deviceState.setName("cpsDeviceState");
        heartbeat.setName("cpsHeartbeat");age.setName("cpsHeartbeatAge");
        metrics.add(card("Java gateway",gatewayState));metrics.add(card("Physical device",deviceState));
        metrics.add(card("Heartbeat sequence",heartbeat));metrics.add(card("Last update age",age));
        metrics.setMaximumSize(new Dimension(Integer.MAX_VALUE,100));content.add(metrics);content.add(Box.createVerticalStrut(12));
        JPanel details=new JPanel();details.setLayout(new BoxLayout(details,BoxLayout.Y_AXIS));details.setBackground(Color.WHITE);
        details.setBorder(new EmptyBorder(13,16,13,16));JLabel detailTitle=label("Device connection",17,INK,true);detailTitle.setAlignmentX(LEFT_ALIGNMENT);details.add(detailTitle);
        gateway.setName("cpsGatewayEndpoint");device.setName("cpsDeviceId");ip.setName("cpsDeviceIp");
        refresh.setName("cpsRefresh");action.setName("cpsActuation");measured.setName("cpsMeasured");
        JPanel fields=new JPanel(new GridLayout(2,3,18,7));fields.setOpaque(false);fields.setAlignmentX(LEFT_ALIGNMENT);
        fields.add(field("Gateway endpoint (UDP)",gateway));fields.add(field("Device ID",device));fields.add(field("Observed DHCP IP",ip));
        fields.add(field("Last dashboard refresh",refresh));fields.add(field("Presence channel actuation",action));fields.add(field("Measured state",measured));
        details.add(fields);details.add(Box.createVerticalStrut(10));
        JLabel expiry=label("Presence freshness (gateway expiry: 6 seconds)",12,MUTED,true);expiry.setAlignmentX(LEFT_ALIGNMENT);details.add(expiry);
        freshness.setName("cpsFreshness");freshness.setStringPainted(true);freshness.setValue(0);freshness.setString("No current observation");
        freshness.setForeground(GREEN);freshness.setMaximumSize(new Dimension(Integer.MAX_VALUE,24));freshness.setAlignmentX(LEFT_ALIGNMENT);details.add(freshness);
        details.setMaximumSize(new Dimension(Integer.MAX_VALUE,215));content.add(details);content.add(Box.createVerticalStrut(12));
        JPanel history=new JPanel(new BorderLayout(0,8));history.setBackground(Color.WHITE);history.setBorder(new EmptyBorder(13,16,13,16));
        history.add(label("Connection events",17,INK,true),BorderLayout.NORTH);
        JList<String> list=new JList<>(events);list.setName("cpsEvents");list.setFont(new Font(Font.MONOSPACED,Font.PLAIN,13));
        JScrollPane eventScroll=new JScrollPane(list);eventScroll.setPreferredSize(new Dimension(500,100));history.add(eventScroll,BorderLayout.CENTER);
        history.setMaximumSize(new Dimension(Integer.MAX_VALUE,190));content.add(history);
        content.add(Box.createVerticalStrut(10));content.add(label("Presence channel is read-only. See relay bench controls above. Age is not network latency.",12,MUTED,false));
        for(Component child:content.getComponents())if(child instanceof JComponent jc)jc.setAlignmentX(LEFT_ALIGNMENT);
        JScrollPane scroll=new JScrollPane(content);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(20);
        add(scroll,BorderLayout.CENTER);
        timer=new javax.swing.Timer(1000,e->poll());timer.setInitialDelay(0);
        showUnavailable(observe?"NOT CONNECTED":"NOT MONITORED");
        if(observe)timer.start();
    }
    private static boolean ipv4(String s) {
        if(!s.matches("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}"))return false;
        for(String part:s.split("\\."))if(Integer.parseInt(part)>255)return false;
        return true;
    }
    public static Snapshot parse(String body) throws IOException {
        if(body.length()>2048)throw new IOException("Oversized status response");
        Map<String,String> m=new HashMap<>();
        for(String line:body.split("\\n")) {
            int n=line.indexOf('=');
            if(n<1 || line.indexOf('=',n+1)>=0 || !KEYS.contains(line.substring(0,n))
                    || m.put(line.substring(0,n),line.substring(n+1))!=null)throw new IOException("Invalid status fields");
        }
        if(!m.keySet().equals(KEYS)||!"AJ-CPS-PRESENCE-1".equals(m.get("schema"))
            ||!"DISABLED".equals(m.get("actuation"))||!"UNAVAILABLE".equals(m.get("measured")))throw new IOException("Unexpected status schema");
        String gateway=m.get("gateway"),id=m.get("device"),presence=m.get("presence"),ip=m.get("ip");
        if(!id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,31}")||!Set.of("UNKNOWN","ONLINE","OFFLINE").contains(presence))throw new IOException("Invalid device or state");
        String[] ep=gateway.split(":",-1);
        if(ep.length!=2||!ipv4(ep[0])||!ep[1].matches("[1-9][0-9]{0,4}")||Integer.parseInt(ep[1])>65535)throw new IOException("Invalid gateway");
        try {
            long seq=Long.parseLong(m.get("sequence"));
            if(seq<0||seq>4294967295L||!Long.toString(seq).equals(m.get("sequence")))throw new IOException("Invalid sequence");
            long age=presence.equals("UNKNOWN")?-1:Long.parseLong(m.get("age_ms"));
            if(presence.equals("UNKNOWN")) {
                if(!ip.equals("UNKNOWN")||seq!=0||!m.get("age_ms").equals("UNKNOWN"))throw new IOException("Inconsistent unknown status");
            } else if(!ipv4(ip)||age<0||!Long.toString(age).equals(m.get("age_ms"))||
                      (presence.equals("ONLINE")!=(age<6000)))throw new IOException("Inconsistent presence freshness");
            return new Snapshot(gateway,id,presence,ip,seq,age);
        } catch(NumberFormatException e){throw new IOException("Invalid number",e);}
    }
    public static Snapshot read() throws IOException {
        HttpURLConnection c=(HttpURLConnection)URI.create(URL).toURL().openConnection(Proxy.NO_PROXY);
        c.setRequestMethod("GET");c.setInstanceFollowRedirects(false);c.setConnectTimeout(500);c.setReadTimeout(800);
        c.setUseCaches(false);
        try {
            if(c.getResponseCode()!=200)throw new IOException("Status endpoint not available");
            try(InputStream in=c.getInputStream()) {
                byte[] b=in.readNBytes(2049);
                if(b.length>2048)throw new IOException("Oversized status response");
                return parse(new String(b,StandardCharsets.US_ASCII));
            }
        } finally {c.disconnect();}
    }
    private void poll() {
        if(closed)return;
        if(worker!=null) {
            if(System.nanoTime()-requestedAt>TimeUnit.SECONDS.toNanos(3))showUnavailable("UNREACHABLE");
            return;
        }
        requestedAt=System.nanoTime();
        worker=new SwingWorker<>() {
            protected Snapshot doInBackground() throws Exception {return read();}
            protected void done() {
                worker=null;if(closed)return;
                try {
                    Snapshot s=get();
                    if(System.nanoTime()-requestedAt>TimeUnit.SECONDS.toNanos(3))showUnavailable("UNREACHABLE");
                    else showSnapshot(s);
                } catch(InterruptedException ex){Thread.currentThread().interrupt();showUnavailable("UNREACHABLE");}
                  catch(ExecutionException|java.util.concurrent.CancellationException ex){showUnavailable("UNREACHABLE");}
            }
        };
        worker.execute();
    }
    private void event(String text) {
        if(text.equals(lastTransition))return;lastTransition=text;
        events.add(0,LocalTime.now().format(TIME)+"  "+text);
        if(events.size()>30)events.remove(events.size()-1);
    }
    void showUnavailable(String state) {
        gatewayState.setText(state);gatewayState.setForeground(AMBER);
        deviceState.setText("UNKNOWN");deviceState.setForeground(AMBER);
        heartbeat.setText("—");age.setText("—");gateway.setText("—");device.setText("—");ip.setText("—");
        refresh.setText("No live status");freshness.setValue(0);freshness.setString("No current observation");
        freshness.setForeground(AMBER);event("Gateway "+state+" • device state unknown");
    }
    void showSnapshot(Snapshot s) {
        gatewayState.setText("CONNECTED");gatewayState.setForeground(GREEN);
        deviceState.setText(s.presence());deviceState.setForeground(s.presence().equals("ONLINE")?GREEN:s.presence().equals("OFFLINE")?RED:AMBER);
        heartbeat.setText(s.presence().equals("UNKNOWN")?"—":Long.toString(s.sequence()));
        age.setText(s.ageMs()<0?"—":String.format(Locale.ROOT,"%.2f s",s.ageMs()/1000.0));
        gateway.setText(s.gateway());device.setText(s.device());ip.setText(s.ip());
        refresh.setText(LocalTime.now().format(TIME));
        freshness.setValue(s.ageMs()<0?0:6000-(int)Math.min(6000,s.ageMs()));
        freshness.setForeground(s.presence().equals("ONLINE")?GREEN:s.presence().equals("OFFLINE")?RED:AMBER);
        freshness.setString(s.ageMs()<0?"No registration":s.presence().equals("OFFLINE")?"Expired / device offline":"Fresh • "+s.ageMs()+" ms old");
        event("Gateway CONNECTED • "+s.device()+" "+s.presence());
    }
    @Override public void close(){closed=true;timer.stop();if(worker!=null)worker.cancel(true);}
}
