package org.jyaguchi.jmi.remote;

import java.io.*;
import java.net.*;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;

/** One bounded request per loopback socket. No public listener; use approved SSH forwarding.
 * The application supplies its serialized dispatcher, e.g. SwingUtilities::invokeLater. */
public final class RemoteServer implements AutoCloseable {
    private final RemoteSession session;
    private final Consumer<Runnable> executor;
    private final Consumer<Response> audit;
    private final ServerSocket listener;
    private final Thread worker;
    private volatile boolean closed;
    private volatile Socket connection;
    public RemoteServer(int port,RemoteSession session,Consumer<Runnable> executor,Consumer<Response> audit)throws IOException{
        this.session=Objects.requireNonNull(session);this.executor=Objects.requireNonNull(executor);this.audit=Objects.requireNonNull(audit);
        listener=new ServerSocket();
        try{listener.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),port),8);listener.setSoTimeout(500);}
        catch(IOException|RuntimeException e){listener.close();throw e;}
        worker=new Thread(this::serve,"jmi-remote-loopback");worker.setDaemon(true);worker.start();
    }
    public int port(){return listener.getLocalPort();}
    public InetAddress bindAddress(){return listener.getInetAddress();}
    public boolean isRunning(){return !closed&&!listener.isClosed()&&session.active();}
    private void serve(){
        try{
            while(isRunning()){
                try(Socket s=listener.accept()){
                    connection=s;
                    if(!isRunning())continue;
                    s.setSoTimeout(1500);s.setTcpNoDelay(true);
                    Response reply;
                    try{
                        Request r=RemoteProtocol.readRequest(deadlineInput(s));
                        var task=new FutureTask<Response>(()->{
                            if(!isRunning())return new Response(false,"SESSION_CLOSED","Receiver stopped.");
                            return session.dispatch(r);
                        });
                        executor.accept(task);
                        try{reply=task.get(5,TimeUnit.SECONDS);}
                        catch(TimeoutException e){task.cancel(false);reply=new Response(false,"UNCERTAIN","Dispatch timed out; check state before retrying.");}
                        catch(ExecutionException e){reply=new Response(false,"UNCERTAIN","Dispatch failed; check state before retrying.");}
                    }catch(IOException|RuntimeException e){reply=new Response(false,"MALFORMED","Invalid or incomplete request.");}
                    try{audit.accept(reply);}catch(RuntimeException ignored){}
                    RemoteProtocol.writeResponse(s.getOutputStream(),reply);
                }catch(SocketTimeoutException ignored){}catch(IOException e){if(closed)break;}
                finally{connection=null;}
            }
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        finally{close();}
    }
    /** Absolute read deadline, not merely an inactivity timeout. */
    private static InputStream deadlineInput(Socket socket)throws IOException {
        final long deadline=System.nanoTime()+2_000_000_000L;
        return new FilterInputStream(socket.getInputStream()){
            private void setDeadline()throws IOException{
                long left=deadline-System.nanoTime();
                if(left<=0)throw new SocketTimeoutException("Request deadline exceeded");
                socket.setSoTimeout((int)Math.max(1,Math.min(1500,TimeUnit.NANOSECONDS.toMillis(left))));
            }
            @Override public int read()throws IOException{setDeadline();return in.read();}
            @Override public int read(byte[] b,int off,int len)throws IOException{setDeadline();return in.read(b,off,len);}
        };
    }
    @Override public void close(){
        closed=true;session.close();
        try{listener.close();}catch(IOException ignored){}
        Socket s=connection;if(s!=null)try{s.close();}catch(IOException ignored){}
    }
}
