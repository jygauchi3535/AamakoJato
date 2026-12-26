package org.jyaguchi.jato.tests;
import org.jyaguchi.platform.*;
import org.jyaguchi.platform.Deployment.*;
import java.nio.file.*;
public final class PlatformCheck {
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("deployment"),file=dir.resolve("local");
        var pi=new Host("Linux","","aarch64",4,8192,512,256,true);
        var ws=new Host("Windows","","amd64",16,65536,8192,2048,false);
        if(pi.recommendation()!=Profile.RASPBERRY_PI||ws.recommendation()!=Profile.WORKSTATION)throw new AssertionError();
        if(new Host("Linux","","aarch64",4,8192,512,256,false).recommendation()==Profile.RASPBERRY_PI)throw new AssertionError();
        for(Profile p:Profile.values()){
            var choice=new Choice(p,225);choice.save(file);
            if(!choice.equals(Choice.load(file))||choice.interval(ws)<50||choice.interval(ws)>1000)throw new AssertionError();
        }
        Files.writeString(file,"CUSTOM 0");
        if(Choice.load(file).profile()!=Profile.AUTO)throw new AssertionError();
        Files.delete(file);Files.delete(dir);
        System.out.println("PASS profile persistence, fallback, board detection and host scan: "+Deployment.detect(Path.of(".")));
    }
}
