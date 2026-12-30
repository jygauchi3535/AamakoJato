package org.jyaguchi.jmi.tests;

import org.jyaguchi.jmi.remote.*;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.swing.SwingUtilities;

public final class RemoteVerifier {
    static int checks;
    static void check(String name,boolean ok){if(!ok)throw new AssertionError(name);checks++;System.out.println("[PASS] "+name);}
    static final class TestClock extends Clock {
        long now=System.currentTimeMillis();
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId z){return this;}
        public Instant instant(){return Instant.ofEpochMilli(now);}
    }
    static Request req(RemoteSession s,Operation op,String target,String phrase){return RemoteProtocol.request(s.token(),op,target,"en",phrase);}
    static Request modify(Request r,String token,long time,String target,Operation operation,String locale,String phrase){
        return new Request(token,UUID.randomUUID(),time,operation,target,locale,phrase);
    }
    public static void main(String[] args)throws Exception{
        AtomicInteger dispatch=new AtomicInteger();AtomicBoolean allowed=new AtomicBoolean(true);AtomicBoolean edt=new AtomicBoolean();
        var registry=new CommandRegistry(i->{dispatch.incrementAndGet();edt.set(SwingUtilities.isEventDispatchThread());return new Result(true,"accepted",i.command());});
        registry.register(new Command("START",Map.of("en","Start grinding","ja","運転開始")));
        String id="SIM-1";
        var clock=new TestClock();var session=new RemoteSession(id,registry,allowed::get,clock);
        Request ping=req(session,Operation.PING,id,""),start=req(session,Operation.TEXT,id,"Start grinding");
        check("256-bit session key",session.token().matches("[0-9a-f]{64}"));
        try(var other=new RemoteSession(id,registry,allowed::get)){check("Unique independent key",!session.token().equals(other.token()));}
        var b=new ByteArrayOutputStream();RemoteProtocol.writeRequest(b,start);
        check("Protocol exact request round trip",RemoteProtocol.readRequest(new ByteArrayInputStream(b.toByteArray())).equals(start));
        b.reset();var rr=new Response(true,"ACCEPTED","運転開始");RemoteProtocol.writeResponse(b,rr);
        check("Unicode response round trip",RemoteProtocol.readResponse(new ByteArrayInputStream(b.toByteArray())).equals(rr));
        for(int n:new int[]{-1,0,RemoteProtocol.MAX_FRAME+1}){b.reset();new DataOutputStream(b).writeInt(n);try{RemoteProtocol.readRequest(new ByteArrayInputStream(b.toByteArray()));throw new AssertionError("accepted invalid frame");}catch(IOException expected){check("Invalid frame length "+n,true);}}
        check("Authenticated ping does not dispatch",session.dispatch(ping).accepted()&&dispatch.get()==0);
        check("Replay rejected",session.dispatch(ping).code().equals("REPLAY")&&dispatch.get()==0);
        check("Invalid key rejected",session.dispatch(modify(start,"0".repeat(64),clock.now,id,Operation.TEXT,"en",start.phrase())).code().equals("AUTH"));
        check("Stale request denied",session.dispatch(modify(start,session.token(),clock.now-31000,id,Operation.TEXT,"en",start.phrase())).code().equals("STALE"));
        check("Future request denied",session.dispatch(modify(start,session.token(),clock.now+31000,id,Operation.TEXT,"en",start.phrase())).code().equals("STALE"));
        check("Wrong target denied",session.dispatch(req(session,Operation.TEXT,"SIM-2",start.phrase())).code().equals("TARGET"));
        check("Unknown operation denied",session.dispatch(req(session,Operation.UNKNOWN,id,start.phrase())).code().equals("UNSUPPORTED"));
        check("Unknown language denied",session.dispatch(modify(start,session.token(),clock.now,id,Operation.TEXT,"xx",start.phrase())).code().equals("INVALID"));
        check("Unregistered phrase denied",session.dispatch(req(session,Operation.TEXT,id,"Start")).code().equals("UNKNOWN_COMMAND")&&dispatch.get()==0);
        allowed.set(false);check("Revoked target policy denies dispatch",session.dispatch(req(session,Operation.TEXT,id,start.phrase())).code().equals("POLICY"));allowed.set(true);
        check("Final text invokes service exactly once",session.dispatch(start).accepted()&&dispatch.get()==1);
        check("Replay of command cannot dispatch again",session.dispatch(start).code().equals("REPLAY")&&dispatch.get()==1);
        check("Local language exact phrase can resolve",session.dispatch(modify(start,session.token(),clock.now,id,Operation.TEXT,"ja","運転開始")).accepted()&&dispatch.get()==2);
        clock.now+=RemoteSession.TTL_MS;check("Expired session rejects without dispatch",session.dispatch(req(session,Operation.TEXT,id,start.phrase())).code().equals("SESSION_CLOSED")&&dispatch.get()==2);
        session.close();
        var live=new RemoteSession(id,registry,allowed::get);
        var server=new RemoteServer(0,live,SwingUtilities::invokeLater,r->{});
        int port=server.port();
        try{
            check("Real TCP loopback ping",RemoteClient.send(port,req(live,Operation.PING,id,"")).accepted()&&dispatch.get()==2);
            Request r=req(live,Operation.TEXT,id,"Start grinding");
            check("Real TCP command serialized on Swing EDT",RemoteClient.send(port,r).accepted()&&dispatch.get()==3&&edt.get());
            check("Real TCP replay cannot start again",RemoteClient.send(port,r).code().equals("REPLAY")&&dispatch.get()==3);
            try(var s=new Socket("127.0.0.1",port)){
                s.setSoTimeout(3000);var out=new DataOutputStream(s.getOutputStream());out.writeInt(RemoteProtocol.MAX_FRAME+1);out.flush();
                check("Oversized TCP request rejected",RemoteProtocol.readResponse(s.getInputStream()).code().equals("MALFORMED")&&dispatch.get()==3);
            }
            check("Listener is explicitly IPv4 loopback only",server.bindAddress().getHostAddress().equals("127.0.0.1"));
            try(var slow=new Socket("127.0.0.1",port)){
                slow.setSoTimeout(3500);
                var out=new DataOutputStream(slow.getOutputStream());out.writeInt(256);out.writeByte(1);out.flush();
                check("Incomplete frame times out and cannot dispatch",RemoteProtocol.readResponse(slow.getInputStream()).code().equals("MALFORMED")&&dispatch.get()==3);
            }
            check("Receiver remains usable after malformed requests",RemoteClient.send(port,req(live,Operation.PING,id,"")).accepted());

        }finally{server.close();}
        check("Closed receiver reports stopped",!server.isRunning()&&!live.active());
        try{RemoteClient.send(port,req(live,Operation.PING,id,""));throw new AssertionError("closed listener accepted");}catch(IOException expected){check("Revoked receiver closes network listener",true);}
        // Queued dispatch must not run when revoked before executor accepts it.
        var pending=new LinkedBlockingQueue<Runnable>();var deferred=new RemoteSession(id,registry,allowed::get);
        try(var s=new RemoteServer(0,deferred,pending::offer,r->{})){
            var response=CompletableFuture.runAsync(()->{try{RemoteClient.send(s.port(),req(deferred,Operation.TEXT,id,start.phrase()));}catch(IOException ignored){}});
            Runnable task=pending.poll(3,TimeUnit.SECONDS);if(task==null)throw new AssertionError("missing queued dispatch");
            s.close();task.run();response.get(4,TimeUnit.SECONDS);
            check("Revocation blocks queued command",dispatch.get()==3);
        }
        System.out.printf("Remote JMI checks: %d passed, 0 failed%n",checks);
    }
}
