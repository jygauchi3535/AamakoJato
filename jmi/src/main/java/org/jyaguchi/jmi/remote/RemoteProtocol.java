package org.jyaguchi.jmi.remote;

import java.io.*;
import java.util.*;

/** JMI remote interaction v3. Framed, bounded binary messages; no object deserialization.
 * Confidentiality is provided by an authenticated external tunnel. */
public final class RemoteProtocol {
    public static final int VERSION=3, MAX_FRAME=4096, DEFAULT_PORT=47328;
    public static final int MAX_PHRASE=256;
    public enum Operation { PING, TEXT, VOICE, GESTURE, PROFILE, UNKNOWN }
    public record Request(String token, UUID id, long sentAtMillis, Operation operation,
                          String target, String language, String phrase, int confidence) {
        public Request(String token,UUID id,long sentAtMillis,Operation operation,String target,String language,String phrase){
            this(token,id,sentAtMillis,operation,target,language,phrase,operation==Operation.VOICE||operation==Operation.GESTURE?0:100);
        }
    }
    public record Response(boolean accepted,String code,String detail,String reply) {
        public Response(boolean accepted,String code,String detail){this(accepted,code,detail,"");}
    }
    private RemoteProtocol(){}
    public static Request request(String token,Operation operation,String target,String language,String phrase){
        return request(token,operation,target,language,phrase,operation==Operation.VOICE||operation==Operation.GESTURE?0:100);
    }
    public static Request request(String token,Operation operation,String target,String language,String phrase,int confidence){
        return new Request(token,UUID.randomUUID(),System.currentTimeMillis(),operation,target,language,phrase,confidence);
    }
    private static DataInputStream readFrame(InputStream in)throws IOException{
        var d=new DataInputStream(in);
        int n=d.readInt();
        if(n<1||n>MAX_FRAME)throw new IOException("Invalid frame length");
        byte[] data=d.readNBytes(n);
        if(data.length!=n)throw new EOFException("Truncated frame");
        return new DataInputStream(new ByteArrayInputStream(data));
    }
    private static void writeFrame(OutputStream out,ByteArrayOutputStream body)throws IOException{
        if(body.size()>MAX_FRAME)throw new IOException("Frame too large");
        var d=new DataOutputStream(out);d.writeInt(body.size());body.writeTo(d);d.flush();
    }
    private static void end(DataInputStream d)throws IOException{
        if(d.available()!=0)throw new IOException("Trailing data");
    }
    private static String field(DataInputStream d,int size)throws IOException{
        String s=d.readUTF();
        if(s.length()>size||s.indexOf(0)>=0)throw new IOException("Invalid field");
        return s;
    }
    public static Request readRequest(InputStream in)throws IOException {
        var d=readFrame(in);
        if(d.readUnsignedByte()!=VERSION)throw new IOException("Unsupported version");
        var id=new UUID(d.readLong(),d.readLong()); long time=d.readLong();
        int op=d.readUnsignedByte();
        Operation operation=switch(op){case 0->Operation.PING;case 1->Operation.TEXT;case 2->Operation.VOICE;case 3->Operation.GESTURE;case 4->Operation.PROFILE;default->Operation.UNKNOWN;};
        var r=new Request(field(d,64),id,time,operation,field(d,128),field(d,16),field(d,MAX_PHRASE),d.readUnsignedByte());
        end(d);return r;
    }
    public static void writeRequest(OutputStream out,Request r)throws IOException{
        var b=new ByteArrayOutputStream();var d=new DataOutputStream(b);
        d.writeByte(VERSION);d.writeLong(r.id().getMostSignificantBits());d.writeLong(r.id().getLeastSignificantBits());
        d.writeLong(r.sentAtMillis());d.writeByte(switch(r.operation()){case PING->0;case TEXT->1;case VOICE->2;case GESTURE->3;case PROFILE->4;case UNKNOWN->255;});
        d.writeUTF(r.token());d.writeUTF(r.target());d.writeUTF(r.language());d.writeUTF(r.phrase());if(r.confidence()<0||r.confidence()>100)throw new IOException("Invalid confidence");d.writeByte(r.confidence());writeFrame(out,b);
    }
    public static Response readResponse(InputStream in)throws IOException{
        var d=readFrame(in);if(d.readUnsignedByte()!=VERSION)throw new IOException("Unsupported version");
        var r=new Response(d.readBoolean(),field(d,64),field(d,3000),field(d,300));end(d);return r;
    }
    public static void writeResponse(OutputStream out,Response r)throws IOException{
        var b=new ByteArrayOutputStream();var d=new DataOutputStream(b);d.writeByte(VERSION);d.writeBoolean(r.accepted());
        d.writeUTF(r.code());
        String s=Objects.requireNonNullElse(r.detail(),"");int limit=r.code().equals("PROFILE")?3000:600;d.writeUTF(s.length()>limit?s.substring(0,limit):s);
        String spoken=Objects.requireNonNullElse(r.reply(),"").replace('\0',' ');
        // Profile payloads are bounded ASCII, with no spoken message. Other replies
        // max 600 + 300 UTF-16 code units fit within MAX_FRAME even in multilingual use.
        if(r.code().equals("PROFILE"))spoken="";
        d.writeUTF(spoken.length()>300?spoken.substring(0,300):spoken);
        writeFrame(out,b);
    }
}
