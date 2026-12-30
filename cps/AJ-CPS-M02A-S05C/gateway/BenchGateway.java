import java.io.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** S05C: authenticated, single-shot unloaded relay bench protocol. NOT a motor safety controller. */
public final class BenchGateway {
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
    static final class Bench {
        final Presence p; final byte[] key=new byte[32];
        String session="",arm="-",output="UNKNOWN",desired="OFF",targetArm="-",usedArm="-";
        long lastAuth,cmd,ack,requestedAt;
        boolean authenticated=false;
        Bench(Presence p){this.p=p;RANDOM.nextBytes(key);}
        String keyHex(){return HexFormat.of().formatHex(key);}
        String mac(String data) {
            try {
                Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key,"HmacSHA256"));
                return HexFormat.of().formatHex(m.doFinal(data.getBytes(StandardCharsets.US_ASCII)));
            }catch(Exception ex){throw new IllegalStateException(ex);}
        }
        boolean authentic(String data,String tag) {
            if(!tag.matches("[0-9a-f]{64}"))return false;
            return MessageDigest.isEqual(mac(data).getBytes(StandardCharsets.US_ASCII),tag.getBytes(StandardCharsets.US_ASCII));
        }
        static boolean uint(String s){return s.matches("0|[1-9][0-9]{0,9}")&&Long.parseLong(s)<=4294967295L;}
        boolean fresh(long now) {
            synchronized(p){return authenticated&&p.fresh(now)&&session.equals(p.session)&&now-lastAuth<TimeUnit.SECONDS.toNanos(3);}
        }
        void stop(long now) {
            if(cmd<4294967295L){++cmd;desired="OFF";targetArm="-";requestedAt=now;}
            else {desired="OFF";targetArm="-";authenticated=false;}
        }
        void expire(long now) {
            if(desired.equals("ON")&&(!fresh(now)||now-requestedAt>=TimeUnit.SECONDS.toNanos(60)))stop(now);
        }
        synchronized String request(String action,long now) {
            expire(now);
            if(action.equals("OFF")){
                if(authenticated)stop(now);
                return "OFF requested; output remains unconfirmed until fresh acknowledgement";
            }
            if(!action.equals("ON")||!fresh(now)||!output.equals("OFF")||!desired.equals("OFF")||
                arm.equals("-")||arm.equals(usedArm)||ack!=cmd||cmd>=4294967294L)return null;
            ++cmd;desired="ON";targetArm=arm;usedArm=arm;requestedAt=now;
            return "ON requested; waiting for authenticated device acknowledgement";
        }
        synchronized String poll(String raw,InetAddress from,long now) {
            String[] a=raw.split(" ",-1);
            if(a.length!=10||!a[0].equals("AJ6")||!a[1].equals("POLL")||!p.device.equals(a[2])||
                !HEX.matcher(a[3]).matches()||!HEX.matcher(a[4]).matches()||
                !uint(a[5])||a[5].equals("0")||!(a[6].equals("-")||HEX.matcher(a[6]).matches())||
                !Set.of("ON","OFF").contains(a[7])||!uint(a[8])||
                !authentic(raw.substring(0,raw.lastIndexOf(' ')),a[9]))return null;
            synchronized(p) {
                long sn=Long.parseLong(a[5]), reportedAck=Long.parseLong(a[8]);
                if(!p.fresh(now)||!from.equals(p.peer)||!a[3].equals(p.boot)||!a[4].equals(p.session)||sn<=p.seq)return null;
                if(!a[4].equals(session)){
                    session=a[4];cmd=0;ack=0;desired="OFF";targetArm="-";usedArm="-";authenticated=false;
                }
                if(reportedAck>cmd||reportedAck<ack)return null;
                if(p.handle("AJ4 HEARTBEAT "+a[2]+" "+a[3]+" "+a[4]+" "+a[5],from,now)==null)return null;
                lastAuth=now;authenticated=true;arm=a[6];output=a[7];ack=reportedAck;
            }
            expire(now);
            // A disarmed or locally stopped device invalidates any previous ON request.
            if(desired.equals("ON")&&(!arm.equals(targetArm)||(output.equals("OFF")&&ack==cmd)))stop(now);
            if(desired.equals("OFF")&&output.equals("ON")&&ack==cmd)stop(now);
            String response="AJ6 CMD "+p.device+" "+a[3]+" "+a[4]+" "+a[5]+" "+arm+" "+cmd+" "+desired;
            return response+" "+mac(response);
        }
        synchronized String snapshot(long now){
            expire(now);boolean f=fresh(now);
            return "schema=AJ-CPS-BENCH-2\ndevice="+p.device+"\nauth="+(f?"READY":"UNAVAILABLE")+
                "\narmed="+(f&&!arm.equals("-")&&!arm.equals(usedArm)&&output.equals("OFF")?"YES":"NO")+
                "\nrequested="+desired+"\nacknowledged="+(f?output:"UNKNOWN")+
                "\ncommand_id="+cmd+"\nack_id="+(f?Long.toString(ack):"UNKNOWN")+
                "\nage_ms="+(f?Long.toString(TimeUnit.NANOSECONDS.toMillis(Math.max(0,now-lastAuth))):"UNKNOWN")+
                "\nmeasured=UNAVAILABLE\n";
        }
    }
    static InetAddress literal(String s) throws Exception {
        if(!s.matches("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}"))
            throw new IllegalArgumentException("Use a numeric IPv4 address");
        return InetAddress.getByName(s);
    }
    static void run(String[] args) throws Exception {
        String bind="127.0.0.1", device=null; int port=8000; boolean lan=false, isolated=false;
        Set<String> seen=new HashSet<>();
        for(int i=0;i<args.length;i++) {
            String a=args[i]; if(!seen.add(a)) throw new IllegalArgumentException("Duplicate option "+a);
            switch(a) {
                case "--bind": bind=args[++i]; break;
                case "--port": port=Integer.parseInt(args[++i]); break;
                case "--device": device=args[++i]; break;
                case "--allow-lan": lan=true; break;
                case "--confirm-load-isolated": isolated=true;break;
                default: throw new IllegalArgumentException("Unknown option "+a);
            }
        }
        if(device==null || !ID.matcher(device).matches() || port<1 || port>65535)
            throw new IllegalArgumentException("Require --device ID and valid --port");
        InetAddress local=literal(bind);
        boolean loopback=local.equals(InetAddress.getByName("127.0.0.1"));
        if(lan&&!isolated)throw new IllegalArgumentException("Confirm all motor/relay load-side power isolated with --confirm-load-isolated");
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
        Bench bench=new Bench(presence);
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
        http.createContext("/bench", exchange->{
            try {
                String path=exchange.getRequestURI().toString();
                if(!path.equals("/bench")&&!path.equals("/bench/command")){exchange.sendResponseHeaders(404,-1);return;}
                if(!"127.0.0.1:18004".equals(exchange.getRequestHeaders().getFirst("Host"))){exchange.sendResponseHeaders(403,-1);return;}
                String reply;int code=200;
                if(path.equals("/bench")&&exchange.getRequestMethod().equals("GET"))reply=bench.snapshot(System.nanoTime());
                else if(path.equals("/bench/command")&&exchange.getRequestMethod().equals("POST")&&
                    "1".equals(exchange.getRequestHeaders().getFirst("X-AJ-Bench"))&&
                    "application/x-aj-cps-bench".equals(exchange.getRequestHeaders().getFirst("Content-Type"))){
                    byte[] b=exchange.getRequestBody().readNBytes(128);
                    String body=new String(b,StandardCharsets.US_ASCII);
                    if(body.equals("device="+presence.device+"\naction=ON\n"))reply=bench.request("ON",System.nanoTime());
                    else if(body.equals("device="+presence.device+"\naction=OFF\n"))reply=bench.request("OFF",System.nanoTime());
                    else reply=null;
                    if(reply==null){code=409;reply="Rejected: device not freshly authenticated, armed and OFF, or invalid request";}
                }else{exchange.sendResponseHeaders(405,-1);return;}
                byte[] data=reply.getBytes(StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type","text/plain; charset=US-ASCII");
                exchange.getResponseHeaders().set("Cache-Control","no-store");
                exchange.sendResponseHeaders(code,data.length);exchange.getResponseBody().write(data);
            }finally{exchange.close();}
        });
        http.start();
        try(DatagramSocket sock=new DatagramSocket(null)) {
            // Wildcard receive is needed for directed broadcast; peer filtering is mandatory.
            sock.setReuseAddress(false);
            sock.bind(new InetSocketAddress(loopback?local:InetAddress.getByName("0.0.0.0"),port));
            sock.setSoTimeout(250);
            System.out.println("READY UDP "+bind+":"+port+" /"+prefix+" device="+device+" UNLOADED RELAY BENCH ONLY");
            if(lan) System.out.println("WARNING: wildcard UDP receive for discovery, source-subnet filter only; trusted isolated LAN, authenticated unloaded bench controls only.");
            System.out.println("LOCAL STATUS HTTP http://127.0.0.1:18004/status and /bench");
            System.out.println("BENCH KEY (PRIVATE; enter only in USB serial console): "+bench.keyHex());
            System.out.println("BENCH ONLY: all motor/load-side power isolated; local USB ARM required; 60s maximum ON.");
            System.out.println("LOCAL COMMANDS: STATUS | ON | OFF | QUIT");
            Thread console=new Thread(()->{
                try(BufferedReader r=new BufferedReader(new InputStreamReader(System.in))) {
                    String line; while((line=r.readLine())!=null) {
                        switch(line.trim().toUpperCase(Locale.ROOT)) {
                            case "STATUS": System.out.println(presence.status(System.nanoTime()));System.out.println(bench.snapshot(System.nanoTime())); break;
                            case "ON": case "OFF": String result=bench.request(line.trim().toUpperCase(Locale.ROOT),System.nanoTime());System.out.println(result==null?"REJECTED: no fresh armed OFF device":result); break;
                            case "QUIT":
                                bench.request("OFF",System.nanoTime());
                                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                                while(System.nanoTime()<deadline){
                                    synchronized(bench){if(bench.fresh(System.nanoTime())&&bench.output.equals("OFF")&&bench.cmd==bench.ack)break;}
                                    Thread.sleep(100);
                                }
                                System.out.println("Closing gateway; OFF delivery is not a physical measurement.");
                                return;
                            default: System.out.println("LOCAL COMMANDS: STATUS | ON | OFF | QUIT");
                        }
                    }
                } catch(IOException ignored) {} catch(InterruptedException ex){Thread.currentThread().interrupt();} finally { sock.close(); }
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
                            String raw=new String(b,0,p.getLength(),StandardCharsets.US_ASCII);
                            String response=raw.startsWith("AJ6 ")?bench.poll(raw,p.getAddress(),System.nanoTime()):presence.handle(raw,p.getAddress(),System.nanoTime());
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
