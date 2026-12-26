package org.jyaguchi.platform;

import java.nio.file.*;
import java.io.IOException;
import java.lang.management.ManagementFactory;

/** Local, advisory profiles. No hardware control or external probes. */
public final class Deployment {
    public enum Profile {
        AUTO(0), WORKSTATION(100), DESKTOP(125), NOTEBOOK(200), RASPBERRY_PI(250),
        EDGE_GATEWAY(500), SERVER(500), CUSTOM(0);
        public final int interval;
        Profile(int value){interval=value;}
    }
    public record Host(String os,String version,String arch,int processors,long memoryMiB,
                       long heapMiB,long diskMiB,boolean pi){
        public Profile recommendation(){
            if(pi)return Profile.RASPBERRY_PI;
            if(processors<=2||(memoryMiB>0&&memoryMiB<4096))return Profile.EDGE_GATEWAY;
            if(processors>=12&&memoryMiB>=16384)return Profile.WORKSTATION;
            return Profile.DESKTOP;
        }
    }
    public record Choice(Profile profile,int customMs){
        public Choice{
            if(profile==null||customMs<50||customMs>1000)throw new IllegalArgumentException();
        }
        public Profile effective(Host host){return profile==Profile.AUTO?host.recommendation():profile;}
        public int interval(Host host){return profile==Profile.CUSTOM?customMs:effective(host).interval;}
        public void save(Path file)throws IOException{
            Path tmp=Files.createTempFile(file.toAbsolutePath().getParent(),"profile-",".tmp");
            try{
                Files.writeString(tmp,profile.name()+" "+customMs);
                try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
                catch(AtomicMoveNotSupportedException ex){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
            }finally{Files.deleteIfExists(tmp);}
        }
        public static Choice load(Path file){
            if(Files.exists(file))try{
                String[] parts=Files.readString(file).strip().split(" ");
                if(parts.length==2)return new Choice(Profile.valueOf(parts[0]),Integer.parseInt(parts[1]));
            }catch(IOException|IllegalArgumentException ex){System.err.println("Invalid deployment preference. Using AUTO.");}
            return new Choice(Profile.AUTO,150);
        }
    }
    public static Host detect(Path root){
        long ram=-1,disk=-1;
        var mx=ManagementFactory.getOperatingSystemMXBean();
        if(mx instanceof com.sun.management.OperatingSystemMXBean bean&&bean.getTotalMemorySize()>0)
            ram=bean.getTotalMemorySize()>>20;
        try{disk=Files.getFileStore(root).getUsableSpace()>>20;}catch(IOException ignored){}
        boolean pi=false;
        if(mx.getName().equalsIgnoreCase("Linux"))try{
            pi=Files.readString(Path.of("/proc/device-tree/model")).contains("Raspberry Pi");
        }catch(IOException ignored){}
        return new Host(mx.getName(),mx.getVersion(),mx.getArch(),mx.getAvailableProcessors(),
                ram,Runtime.getRuntime().maxMemory()>>20,disk,pi);
    }
}
