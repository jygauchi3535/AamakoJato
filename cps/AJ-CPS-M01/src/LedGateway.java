import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * AJ-CPS-M01 laboratory LED-only compatibility gateway.
 * No motor control, no remote operator API, no physical safety certification.
 */
public final class LedGateway {
    static final long FRESH_MS = 5000;
    static final long ON_LEASE_MS = 10000;
    static final int MAX_BODY = 512;
    static final String ID_RE = "[A-Za-z0-9_-]{1,64}";
    static final Pattern CLEAR = Pattern.compile("\\{\\s*\"device_id\"\\s*:\\s*\"("+ID_RE+")\"\\s*,\\s*\"clear_command\"\\s*:\\s*true\\s*\\}");
    static final Pattern ACK = Pattern.compile("\\{\\s*\"device_id\"\\s*:\\s*\"("+ID_RE+")\"\\s*,\\s*\"applied_id\"\\s*:\\s*\"("+ID_RE+")\"\\s*\\}");
    record Response(int code, String body) {}
    record Command(String id, boolean on) {
        static Command of(boolean on){return new Command(UUID.randomUUID().toString(),on);}
        String json(){return "{\"command_id\":\""+id+"\",\"on\":"+on+"}";}
    }
    static final class State {
        final String deviceId;
        Command desired=Command.of(false), lastSent, acked;
        long lastSync=-1, leaseUntil=0;
        boolean session=false;
        State(String id){deviceId=id;}
        static long now(){return System.nanoTime()/1_000_000L;}
        void reset(){
            desired=Command.of(false); lastSent=null; acked=null;
            session=false; lastSync=-1; leaseUntil=0;
        }
        boolean fresh(long n){return session && n-lastSync<FRESH_MS;}
        synchronized void tick(){
            long n=now();
            if(session && !fresh(n)) reset();
            if(desired.on && n>=leaseUntil) {
                desired=Command.of(false); leaseUntil=0;
            }
        }
        synchronized Response sync(String body) {
            tick();
            Matcher clear=CLEAR.matcher(body), ack=ACK.matcher(body);
            if(clear.matches()) {
                if(!deviceId.equals(clear.group(1)))return new Response(403,"{\"error\":\"unknown_device\"}");
                // Boot/reconnect handshake always cancels any previous ON intent.
                reset(); session=true; lastSync=now(); lastSent=desired;
                return new Response(200,desired.json());
            }
            if(!ack.matches())return new Response(400,"{\"error\":\"invalid_sync\"}");
            if(!deviceId.equals(ack.group(1)))return new Response(403,"{\"error\":\"unknown_device\"}");
            String applied=ack.group(2);
            if(!session || lastSent==null ||
               (!applied.equals(lastSent.id) && (acked==null || !applied.equals(acked.id))))
                return new Response(409,"{\"error\":\"clear_required\"}");
            // Request reports application of a previously returned command, not measured output.
            if(applied.equals(lastSent.id))acked=lastSent;
            lastSync=now(); lastSent=desired;
            return new Response(200,desired.json());
        }
        synchronized String on(){
            tick();
            if(!fresh(now()) || acked==null || acked.on || desired.on || !acked.id.equals(desired.id))
                return "REJECTED: require fresh session and acknowledged current OFF";
            desired=Command.of(true); leaseUntil=now()+ON_LEASE_MS;
            return "ACCEPTED: LED ON requested for at most 10 seconds of gateway intent; wait for acknowledgement";
        }
        synchronized String off(){
            tick();
            // Always cancel ON; preserve the existing OFF command if already requested.
            if(desired.on) desired=Command.of(false);
            leaseUntil=0;
            return "ACCEPTED: LED OFF requested; not proof of physical output";
        }
        synchronized String status(){
            tick();
            return "STATUS device="+deviceId+" session="+(fresh(now())?"FRESH":"UNKNOWN")
                +" requested="+(desired.on?"ON":"OFF")
                +" acknowledged="+(acked==null?"UNKNOWN":acked.on?"ON":"OFF")
                +" currentAck="+(acked!=null&&acked.id.equals(desired.id))
                +" measured=UNAVAILABLE";
        }
    }
    static void send(HttpExchange ex, int code, String body) throws IOException{
        byte[] b=body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type","application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control","no-store");
        ex.sendResponseHeaders(code,b.length);
        try(OutputStream out=ex.getResponseBody()){out.write(b);}
    }
    static void handle(HttpExchange ex, State state, InetAddress peer){
        try {
            if(!ex.getRemoteAddress().getAddress().equals(peer)){
                send(ex,403,"{\"error\":\"peer_not_allowed\"}");return;
            }
            if(!ex.getRequestURI().getPath().equals("/led/sync") || ex.getRequestURI().getRawQuery()!=null){
                send(ex,404,"{\"error\":\"not_found\"}");return;
            }
            if(!ex.getRequestMethod().equals("POST")){
                send(ex,405,"{\"error\":\"post_required\"}");return;
            }
            String ct=ex.getRequestHeaders().getFirst("Content-Type");
            if(ct==null || !ct.split(";",2)[0].trim().equalsIgnoreCase("application/json")){
                send(ex,415,"{\"error\":\"json_required\"}");return;
            }
            // Legacy messages are tiny, flat JSON objects. No arbitrary JSON accepted.
            byte[] bytes=ex.getRequestBody().readNBytes(MAX_BODY+1);
            if(bytes.length>MAX_BODY){send(ex,413,"{\"error\":\"too_large\"}");return;}
            Response response=state.sync(new String(bytes,StandardCharsets.UTF_8).trim());
            send(ex,response.code,response.body);
        } catch(IOException e){
            // Client disconnected; do not infer physical state.
        } finally { ex.close(); }
    }
    static void usage(){
        System.out.println("Usage: java --add-modules jdk.httpserver src/LedGateway.java [--bind IPv4] [--port n] [--device-id id] [--allow-lan --device-ip IPv4]");
        System.out.println("Default 127.0.0.1:8000 for software tests only. LAN mode is isolated LED-only and unauthenticated.");
    }
    static InetAddress ipv4(String s) throws Exception {
        if(!s.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))throw new IllegalArgumentException("Use literal IPv4");
        for(String part:s.split("\\."))if(Integer.parseInt(part)>255)throw new IllegalArgumentException("Invalid IPv4");
        return InetAddress.getByName(s);
    }
    public static void main(String[] args)throws Exception{
        String bind="127.0.0.1", device="jato-esp8266-01", peerStr=null;
        int port=8000; boolean lan=false;
        for(int i=0;i<args.length;i++){
            switch(args[i]){
                case "--help" -> { usage(); return; }
                case "--bind" -> bind=args[++i];
                case "--port" -> port=Integer.parseInt(args[++i]);
                case "--device-id" -> device=args[++i];
                case "--device-ip" -> peerStr=args[++i];
                case "--allow-lan" -> lan=true;
                default -> throw new IllegalArgumentException("Unknown option: "+args[i]);
            }
        }
        if(!device.matches(ID_RE)||port<0||port>65535)throw new IllegalArgumentException("Invalid device ID/port");
        InetAddress addr=ipv4(bind);
        InetAddress peer=ipv4(peerStr==null?"127.0.0.1":peerStr);
        if(lan) {
            if(!addr.isSiteLocalAddress() || addr.isLoopbackAddress() || peerStr==null || !peer.isSiteLocalAddress()
                    || addr.equals(peer)) throw new IllegalArgumentException("LAN requires explicit distinct private IPv4 bind and device IP");
            System.out.println("WARNING: legacy plaintext HTTP, IP filtering only; isolated LED test network only; disconnect motor.");
        } else if(!addr.isLoopbackAddress()||!peer.isLoopbackAddress())
            throw new IllegalArgumentException("Non-loopback configuration requires explicit --allow-lan and --device-ip");
        State state=new State(device);
        HttpServer server=HttpServer.create(new InetSocketAddress(addr,port),8);
        // Single expected device; bounded handler concurrency.
        ExecutorService workers=Executors.newFixedThreadPool(2);
        ScheduledExecutorService clock=Executors.newSingleThreadScheduledExecutor();
        server.setExecutor(workers);
        server.createContext("/led/sync",ex->handle(ex,state,peer));
        clock.scheduleAtFixedRate(state::tick,100,100,TimeUnit.MILLISECONDS);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(()->{
            state.off(); server.stop(0); workers.shutdownNow(); clock.shutdownNow();
        }));
        System.out.println("READY "+addr.getHostAddress()+":"+server.getAddress().getPort()+" device="+device+" LED ONLY");
        System.out.println("LOCAL COMMANDS: ON | OFF | STATUS | QUIT");
        System.out.flush();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8))){
            String line;
            while((line=in.readLine())!=null){
                switch(line.strip().toUpperCase(Locale.ROOT)){
                    case "ON" -> System.out.println(state.on());
                    case "OFF" -> System.out.println(state.off());
                    case "STATUS" -> System.out.println(state.status());
                    case "QUIT" -> {
                        state.off(); System.out.println("EXIT: OFF requested; verify LED physically before leaving."); return;
                    }
                    default -> System.out.println("Commands: ON | OFF | STATUS | QUIT");
                }
                System.out.flush();
            }
        } finally{
            state.off(); server.stop(0); workers.shutdownNow(); clock.shutdownNow();
        }
    }
}
