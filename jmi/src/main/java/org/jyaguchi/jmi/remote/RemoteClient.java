package org.jyaguchi.jmi.remote;

import java.io.IOException;
import java.net.*;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;

public final class RemoteClient {
    private RemoteClient(){}
    /** Local forwarding endpoint only. Never transmits a bearer key directly to a remote IP. */
    public static Response send(int localPort,Request request)throws IOException {
        if(localPort<1||localPort>65535)throw new IllegalArgumentException("Invalid port");
        try(Socket s=new Socket()){
            s.connect(new InetSocketAddress("127.0.0.1",localPort),3000);s.setSoTimeout(8500);
            RemoteProtocol.writeRequest(s.getOutputStream(),request);
            return RemoteProtocol.readResponse(s.getInputStream());
        }
    }
}
