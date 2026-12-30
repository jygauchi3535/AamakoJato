import java.io.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** S05A: S04 UDP presence with local-only read-only HTTP status. No actuator API. */
public final class PresenceGateway {
    static final long TTL = TimeUnit.SECONDS.toNanos(6);
    static final int MAX = 256;
    static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,31}");
    static final Pattern HEX = Pattern.compile("[0-9a-f]{32}");
    static final Pattern SEQ = Pattern.compile("[1-9][0-9]{0,9}");
    static final SecureRandom RANDOM = new SecureRandom();
    static String token() { byte[] b = new byte[16]; RANDOM.nextBytes(b); return HexFormat.of().formatHex(b); }
    static boolean privateV4(InetAddress ip) {
        byte[] b=ip.getAddress();
        if(b.length!=4) return false;
        int a=b[0]&255,c=b[1]&255;
        return a==10 || (a==172 && c>=16 && c<=31) || (a==192 && c==168);
    }
    static long bits(InetAddress a) {
        long n=0; for(byte b:a.getAddress()) n=(n<<8)|(b&255); return n;
    }
    static final class Scope {
        final InetAddress local; final long mask, network; final boolean loopback;
        Scope(InetAddress local, int prefix, boolean loopback) {
            this.local=local; this.loopback=loopback;
            if(prefix<1 || prefix>30) throw new IllegalArgumentException("Unsupported subnet prefix");
            mask=(0xffffffffL << (32-prefix)) & 0xffffffffL;
            network=bits(local)&mask;
        }
        boolean allows(InetAddress ip) {
            if(loopback) return ip.equals(local);
            if(!privateV4(ip) || ip.equals(local)) return false;
            long n=bits(ip); return (n&mask)==network && n!=network && n!=(network|(~mask&0xffffffffL));
        }
    }
    static final class Presence {
        final String device, instance=token();
        String boot, session; InetAddress peer; long last, seq;
        boolean ever;
        Presence(String device) { this.device=device; }
        boolean fresh(long now) { return ever && now-last<TTL; }
        synchronized String status(long now) {
            return "STATUS device="+device+" presence="+(!ever?"UNKNOWN":fresh(now)?"ONLINE":"OFFLINE")+
                " ip="+(peer==null?"UNKNOWN":peer.getHostAddress())+" sequence="+seq+
                " age_ms="+(ever?Long.toString(TimeUnit.NANOSECONDS.toMillis(Math.max(0,now-last))):"UNKNOWN")+
                " actuation=DISABLED measured=UNAVAILABLE";
        }
        synchronized String snapshot(long now,String endpoint) {
            return "schema=AJ-CPS-PRESENCE-1\n"+
                "gateway="+endpoint+"\n"+
                "device="+device+"\n"+
                "presence="+(!ever?"UNKNOWN":fresh(now)?"ONLINE":"OFFLINE")+"\n"+
                "ip="+(peer==null?"UNKNOWN":peer.getHostAddress())+"\n"+
                "sequence="+seq+"\n"+
                "age_ms="+(ever?Long.toString(TimeUnit.NANOSECONDS.toMillis(Math.max(0,now-last))):"UNKNOWN")+"\n"+
                "actuation=DISABLED\nmeasured=UNAVAILABLE\n";
        }
        synchronized String handle(String s, InetAddress from, long now) {
            String[] p=s.split(" ",-1);
            if(p.length<4 || !p[0].equals("AJ4") || !device.equals(p[2])) return null;
            switch(p[1]) {
                case "DISCOVER":
                    if(p.length!=4 || !HEX.matcher(p[3]).matches()) return null;
                    return "AJ4 OFFER "+device+" "+p[3]+" "+instance;
                case "REGISTER":
                    if(p.length!=6 || !HEX.matcher(p[3]).matches() || !HEX.matcher(p[4]).matches()
                            || !p[5].equals(instance)) return null;
                    if(fresh(now)) {
                        if(!p[3].equals(boot) || !from.equals(peer)) return null;
                    } else {
                        boot=p[3]; peer=from; session=token(); seq=0; last=now; ever=true;
                    }
                    // A repeated registration does not refresh a live session.
                    return "AJ4 REGISTERED "+device+" "+boot+" "+p[4]+" "+instance+" "+session+" "+seq;
                case "HEARTBEAT":
                    if(p.length!=6 || !fresh(now) || !from.equals(peer) ||
                        !p[3].equals(boot) || !p[4].equals(session) || !SEQ.matcher(p[5]).matches()) return null;
                    long next=Long.parseLong(p[5]);
                    if(next>4294967295L || next<seq) return null;
                    if(next>seq) { seq=next; last=now; }
                    // Duplicate ACK may be resent, but duplicates never extend freshness.
                    return "AJ4 ACK "+device+" "+boot+" "+session+" "+seq;
                default: return null;
            }
        }
    }
    static InetAddress literal(String s) throws Exception {
        if(!s.matches("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}"))
            throw new IllegalArgumentException("Use a numeric IPv4 address");
        return InetAddress.getByName(s);
    }
    static void run(String[] args) throws Exception {
        String bind="127.0.0.1", device=null; int port=8000; boolean lan=false;
        Set<String> seen=new HashSet<>();
        for(int i=0;i<args.length;i++) {
            String a=args[i]; if(!seen.add(a)) throw new IllegalArgumentException("Duplicate option "+a);
            switch(a) {
                case "--bind": bind=args[++i]; break;
                case "--port": port=Integer.parseInt(args[++i]); break;
                case "--device": device=args[++i]; break;
                case "--allow-lan": lan=true; break;
                default: throw new IllegalArgumentException("Unknown option "+a);
            }
        }
        if(device==null || !ID.matcher(device).matches() || port<1 || port>65535)
            throw new IllegalArgumentException("Require --device ID and valid --port");
        InetAddress local=literal(bind);
        boolean loopback=local.equals(InetAddress.getByName("127.0.0.1"));
        if(loopback==lan || (!loopback && !privateV4(local)))
            throw new IllegalArgumentException("Use loopback, or explicit RFC1918 --bind with --allow-lan");
        int prefix=8;
        if(lan) {
            NetworkInterface nic=NetworkInterface.getByInetAddress(local);
            if(nic==null || !nic.isUp()) throw new IllegalArgumentException("LAN address not on an active adapter");
            prefix=nic.getInterfaceAddresses().stream().filter(a->a.getAddress().equals(local))
                .findFirst().orElseThrow().getNetworkPrefixLength();
        }
        Scope scope=new Scope(local,prefix,loopback);
        Presence presence=new Presence(device);
        // Strictly local observer endpoint. Never listen on LAN for HTTP.
        HttpServer http=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),18004),8);
        final String endpoint=bind+":"+port;
        http.createContext("/status", exchange->{
            try {
                String path=exchange.getRequestURI().toString();
                if(!path.equals("/status")){exchange.sendResponseHeaders(404,-1);return;}
                if(!exchange.getRequestMethod().equals("GET")){
                    exchange.getResponseHeaders().set("Allow","GET");
                    exchange.sendResponseHeaders(405,-1);return;
                }
                byte[] data=presence.snapshot(System.nanoTime(),endpoint).getBytes(StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type","text/plain; charset=US-ASCII");
                exchange.getResponseHeaders().set("Cache-Control","no-store");
                exchange.getResponseHeaders().set("X-Content-Type-Options","nosniff");
                exchange.sendResponseHeaders(200,data.length);
                exchange.getResponseBody().write(data);
            } finally { exchange.close(); }
        });
        http.start();
        try(DatagramSocket sock=new DatagramSocket(null)) {
            // Wildcard receive is needed for directed broadcast; peer filtering is mandatory.
            sock.setReuseAddress(false);
            sock.bind(new InetSocketAddress(loopback?local:InetAddress.getByName("0.0.0.0"),port));
            sock.setSoTimeout(250);
            System.out.println("READY UDP "+bind+":"+port+" /"+prefix+" device="+device+" PRESENCE ONLY");
            if(lan) System.out.println("WARNING: wildcard UDP receive for discovery, source-subnet filter only; trusted isolated LAN, no actuation.");
            System.out.println("LOCAL STATUS HTTP http://127.0.0.1:18004/status (read only)");
            System.out.println("LOCAL COMMANDS: STATUS | QUIT");
            Thread console=new Thread(()->{
                try(BufferedReader r=new BufferedReader(new InputStreamReader(System.in))) {
                    String line; while((line=r.readLine())!=null) {
                        switch(line.trim().toUpperCase(Locale.ROOT)) {
                            case "STATUS": System.out.println(presence.status(System.nanoTime())); break;
                            case "QUIT": return;
                            default: System.out.println("LOCAL COMMANDS: STATUS | QUIT");
                        }
                    }
                } catch(IOException ignored) {} finally { sock.close(); }
            },"console");
            console.setDaemon(true); console.start();
            byte[] b=new byte[MAX+1]; String previous="presence=UNKNOWN";
            while(!sock.isClosed()) {
                try {
                    DatagramPacket p=new DatagramPacket(b,b.length); sock.receive(p);
                    if(p.getLength()<=MAX && scope.allows(p.getAddress())) {
                        boolean ascii=true;
                        for(int i=0;i<p.getLength();i++) if(b[i]<32 || b[i]>126) {ascii=false;break;}
                        if(ascii) {
                            String response=presence.handle(new String(b,0,p.getLength(),StandardCharsets.US_ASCII),
                                p.getAddress(),System.nanoTime());
                            if(response!=null) {
                                byte[] out=response.getBytes(StandardCharsets.US_ASCII);
                                sock.send(new DatagramPacket(out,out.length,p.getAddress(),p.getPort()));
                            }
                        }
                    }
                } catch(SocketTimeoutException ignored) {} catch(SocketException ex) { if(!sock.isClosed()) throw ex; }
                String status=presence.status(System.nanoTime());
                String state=status.split(" ")[2];
                if(!state.equals(previous)) {System.out.println(status);previous=state;}
            }
        } finally { http.stop(0); }
    }
    public static void main(String[] args) {
        try { run(args); } catch(Exception e) { System.err.println("ERROR: "+e.getMessage()); System.exit(1); }
    }
}
