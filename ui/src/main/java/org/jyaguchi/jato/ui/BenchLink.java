package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.twin.BenchControl;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Local, bounded HTTP adapter. All network work runs outside the Swing event thread. */
final class BenchLink implements BenchControl,AutoCloseable {
    private static final String BASE="http://127.0.0.1:18004";
    private static final Set<String> KEYS=Set.of("schema","device","auth","armed","requested","acknowledged","command_id","ack_id","age_ms","measured");
    record Frame(Observation observation,long receivedAt) {}
    private volatile Frame frame=new Frame(unknown("UNAVAILABLE"),0);
    private volatile String pinned;
    private volatile String message="No authenticated relay session";
    private volatile boolean closed;
    private final ScheduledExecutorService io;
    private boolean onPending,offPending;
    BenchLink(boolean enabled){
        io=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"aj-bench-link");t.setDaemon(true);return t;});
        if(enabled)io.scheduleWithFixedDelay(this::poll,0,350,TimeUnit.MILLISECONDS);
        else closed=true;
    }
    static Observation unknown(String device){return new Observation(device,false,false,"UNKNOWN","UNKNOWN",false);}
    static Observation parse(String body) throws IOException {
        if(body.length()>1024)throw new IOException("Oversized bench status");
        Map<String,String> m=new HashMap<>();
        for(String line:body.split("\n")){
            int n=line.indexOf('=');
            if(n<1||line.indexOf('=',n+1)>=0||!KEYS.contains(line.substring(0,n))||m.put(line.substring(0,n),line.substring(n+1))!=null)throw new IOException("Invalid bench status");
        }
        if(!m.keySet().equals(KEYS)||!"AJ-CPS-BENCH-2".equals(m.get("schema"))||!"UNAVAILABLE".equals(m.get("measured"))||
            !m.get("device").matches("[A-Za-z0-9][A-Za-z0-9_-]{0,31}")||
            !Set.of("READY","UNAVAILABLE").contains(m.get("auth"))||!Set.of("YES","NO").contains(m.get("armed"))||
            !Set.of("ON","OFF").contains(m.get("requested")))throw new IOException("Invalid bench schema");
        boolean fresh=m.get("auth").equals("READY");
        long command=uint(m.get("command_id"));
        if(!fresh){
            if(!m.get("ack_id").equals("UNKNOWN")||!m.get("acknowledged").equals("UNKNOWN")||!m.get("age_ms").equals("UNKNOWN")||!m.get("armed").equals("NO"))throw new IOException("Inconsistent unauthenticated report");
            return unknown(m.get("device"));
        }
        long ack=uint(m.get("ack_id")),age=uint(m.get("age_ms"));
        if(ack>command||age>=3000||!Set.of("ON","OFF").contains(m.get("acknowledged"))||
            ("YES".equals(m.get("armed"))&&!"OFF".equals(m.get("acknowledged"))))throw new IOException("Inconsistent authenticated report");
        return new Observation(m.get("device"),true,m.get("armed").equals("YES"),m.get("requested"),m.get("acknowledged"),ack==command);
    }
    private static long uint(String s)throws IOException {
        if(!s.matches("0|[1-9][0-9]{0,9}"))throw new IOException("Invalid integer");
        long n=Long.parseLong(s);if(n>4294967295L)throw new IOException("Invalid integer");return n;
    }
    private record Response(int code,String body){}
    private static Response http(String path,String body)throws IOException {
        HttpURLConnection c=(HttpURLConnection)URI.create(BASE+path).toURL().openConnection(Proxy.NO_PROXY);
        c.setConnectTimeout(350);c.setReadTimeout(500);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
        try{
            if(body!=null){
                byte[] data=body.getBytes(StandardCharsets.US_ASCII);
                c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(data.length);
                c.setRequestProperty("Content-Type","application/x-aj-cps-bench");c.setRequestProperty("X-AJ-Bench","1");
                try(OutputStream out=c.getOutputStream()){out.write(data);}
            }
            int status=c.getResponseCode();
            InputStream in=status>=400?c.getErrorStream():c.getInputStream();
            if(in==null)return new Response(status,"No response");
            try(in){byte[] bytes=in.readNBytes(1025);if(bytes.length>1024)throw new IOException("Oversized response");return new Response(status,new String(bytes,StandardCharsets.US_ASCII));}
        }finally{c.disconnect();}
    }
    private void poll(){
        if(closed)return;
        try{
            long start=System.nanoTime();var data=http("/bench",null);
            if(data.code()!=200)throw new IOException("Gateway unavailable");
            Observation observed=parse(data.body());
            long age=observed.fresh()?Long.parseLong(data.body().split("\nage_ms=",2)[1].split("\n",2)[0]):0;
            frame=new Frame(observed,start-TimeUnit.MILLISECONDS.toNanos(age));
        }catch(IOException|RuntimeException e){frame=new Frame(unknown(pinned==null?"UNAVAILABLE":pinned),0);}
    }
    Observation detected(){
        Frame f=frame;return System.nanoTime()-f.receivedAt()>TimeUnit.MILLISECONDS.toNanos(1200)?unknown(f.observation().device()):f.observation();
    }
    @Override public Observation observation(){
        Observation o=detected();String p=pinned;
        return p!=null&&!p.equals(o.device())?unknown(p):o;
    }
    synchronized boolean pin(String device){
        if(closed||busy()||!detected().off()||!detected().device().equals(device))return false;
        if(pinned!=null&&!pinned.equals(device))return false;
        pinned=device;return true;
    }
    synchronized void unpin(){if(!busy()&&observation().off())pinned=null;}
    String message(){return message;}
    @Override public synchronized boolean busy(){return onPending||offPending;}
    @Override public synchronized boolean request(boolean on){
        String device=pinned;
        if(closed||device==null)return false;
        if(on){if(busy()||!observation().ready())return false;onPending=true;}
        else {if(offPending)return true;offPending=true;}
        message="Relay "+(on?"ON":"OFF")+" queued";
        io.execute(()->{
            try{
                synchronized(this){if(on&&offPending){message="Pending ON cancelled by OFF";return;}}
                var response=http("/bench/command","device="+device+"\naction="+(on?"ON":"OFF")+"\n");
                message=response.code()==200?response.body():"Request declined ("+response.code()+")";
            }catch(IOException|RuntimeException e){message="Delivery not confirmed; check device and local OFF";}
            finally{poll();synchronized(this){if(on)onPending=false;else offPending=false;}}
        });return true;
    }
    @Override public synchronized void close(){
        if(closed)return;
        if(pinned!=null)request(false);
        closed=true;
        io.shutdown(); // queued OFF is best effort; hardware must not rely on the app
    }
}
