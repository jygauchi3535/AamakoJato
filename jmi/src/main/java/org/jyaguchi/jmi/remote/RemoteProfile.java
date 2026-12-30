package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.Command;
import java.io.*;
import java.util.*;

/** Authenticated, bounded command catalog for one requested language. No app-specific client code. */
public record RemoteProfile(String language,boolean multimodal,int voiceThreshold,int gestureThreshold,
                            List<Command> commands,Map<String,String> gestures) {
    public RemoteProfile {commands=List.copyOf(commands);gestures=Map.copyOf(gestures);}
    public static RemoteProfile from(CommandRegistry registry,String lang,boolean enabled){
        var commands=registry.commands().stream().map(c->new Command(c.id(),Map.of("en",c.phrase(lang)))).toList();
        return new RemoteProfile(lang,enabled,registry.voiceThreshold(),registry.gestureThreshold(),commands,registry.gestures());
    }
    public String encode() throws IOException {
        if(commands.size()>40||gestures.size()>7)throw new IOException("Profile limit");
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        out.writeUTF(language);out.writeBoolean(multimodal);out.writeByte(voiceThreshold);out.writeByte(gestureThreshold);
        out.writeByte(commands.size());for(var c:commands){out.writeUTF(c.id());out.writeUTF(c.phrase("en"));}
        out.writeByte(gestures.size());for(var e:gestures.entrySet()){out.writeUTF(e.getKey());out.writeUTF(e.getValue());}
        String encoded=Base64.getEncoder().encodeToString(bytes.toByteArray());if(encoded.length()>3000)throw new IOException("Profile too large");return encoded;
    }
    public static RemoteProfile decode(String encoded,String expectedLanguage)throws IOException{
        if(encoded.length()>3000)throw new IOException("Profile too large");
        try(var in=new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))){
            String lang=in.readUTF();boolean enabled=in.readBoolean();int voice=in.readUnsignedByte(),gesture=in.readUnsignedByte();
            if(!lang.equals(expectedLanguage)||voice<60||voice>95||gesture<60||gesture>95)throw new IOException("Invalid profile");
            var registry=new CommandRegistry(gesture,i->null);registry.setVoiceThreshold(voice);
            int n=in.readUnsignedByte();if(n>40)throw new IOException("Too many commands");
            for(int i=0;i<n;i++){String id=in.readUTF(),phrase=in.readUTF();if(id.equals("OFF")||phrase.length()>256||phrase.matches("(?s).*\\p{Cntrl}.*"))throw new IOException("Invalid grammar");registry.register(new Command(id,Map.of("en",phrase)));}
            int g=in.readUnsignedByte();if(g>7)throw new IOException("Too many gestures");
            for(int i=0;i<g;i++)registry.registerGesture(in.readUTF(),in.readUTF());
            if(in.available()!=0)throw new IOException("Trailing profile data");
            return new RemoteProfile(lang,enabled,voice,gesture,registry.commands(),registry.gestures());
        }catch(IllegalArgumentException e){throw new IOException("Invalid profile",e);}
    }
}
