package org.jyaguchi.jmi.deployment;
import java.nio.file.*;
import java.io.*;
import java.util.*;
/** Shared, portable settings. No audio/video or application commands persisted. */
public final class Preferences {
    private final Path file;
    private final Properties values=new Properties();
    public Preferences(Path file){this.file=file.toAbsolutePath();if(Files.isRegularFile(file))try(var in=Files.newBufferedReader(file)){values.load(in);}catch(IOException|IllegalArgumentException ignored){values.clear();}}
    public static Path defaultFile(){
        String root=System.getenv("JMI_HOME");
        return (root==null||root.isBlank()?Path.of(System.getProperty("user.home"),".jyaguchi","jmi"):Path.of(root)).resolve("preferences.properties");
    }
    public synchronized String get(String key,String fallback){return values.getProperty(key,fallback);}
    public synchronized void put(String key,String value) throws IOException {
        values.setProperty(key,value);Files.createDirectories(file.getParent());
        Path tmp=Files.createTempFile(file.getParent(),"jmi-",".tmp");
        try{try(var out=Files.newBufferedWriter(tmp)){values.store(out,"JMI preferences");}
            try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
}
