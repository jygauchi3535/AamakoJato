package org.jyaguchi.jato.core.design;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Per-device UUID design revisions. One local writer; optional atomic portable properties persistence. */
public final class DesignRepository {
    public record Entry(long revision,DesignProfile proposed,DesignProfile.Measurement measured){
        public Entry{if(revision<0)throw new IllegalArgumentException("Invalid design revision");Objects.requireNonNull(proposed);}
        public static Entry defaults(){return new Entry(0,DesignProfile.defaults(),null);}
    }
    private final Path file;
    private final Map<UUID,Entry> entries=new HashMap<>();
    public DesignRepository(){file=null;}
    public DesignRepository(Path file)throws IOException {
        this.file=Objects.requireNonNull(file).toAbsolutePath().normalize();
        if(!Files.exists(this.file))return;
        Properties p=new Properties();
        try(var in=Files.newBufferedReader(this.file)){p.load(in);}
        if(!"1".equals(p.getProperty("schema")))throw new IOException("Unsupported local design profile schema.");
        try{
            for(String key:p.stringPropertyNames()){
                if(!key.endsWith(".revision"))continue;
                String prefix=key.substring(0,key.length()-"revision".length());UUID id=UUID.fromString(prefix.substring(0,prefix.length()-1));
                var v=new DesignProfile(DesignProfile.Theme.valueOf(required(p,prefix+"theme")),DesignProfile.StoneColor.valueOf(required(p,prefix+"color")),
                    Double.parseDouble(required(p,prefix+"diameterCm")),Double.parseDouble(required(p,prefix+"thicknessCm")),DesignProfile.Layout.valueOf(required(p,prefix+"layout")),required(p,prefix+"story"));
                var m=p.containsKey(prefix+"measured.diameterCm")?new DesignProfile.Measurement(DesignProfile.StoneColor.valueOf(required(p,prefix+"measured.color")),
                    Double.parseDouble(required(p,prefix+"measured.diameterCm")),Double.parseDouble(required(p,prefix+"measured.thicknessCm"))):null;
                entries.put(id,new Entry(Long.parseLong(required(p,key)),v,m));
            }
        }catch(RuntimeException e){throw new IOException("Invalid local design profile; original file unchanged.",e);}
    }
    private static String required(Properties p,String k){return Objects.requireNonNull(p.getProperty(k),k);}
    public Entry get(UUID id){return entries.getOrDefault(Objects.requireNonNull(id),Entry.defaults());}
    public Entry save(UUID id,DesignProfile v,DesignProfile.Measurement reference)throws IOException{
        Entry next=new Entry(Math.addExact(get(id).revision(),1),v,reference);
        Map<UUID,Entry> copy=new HashMap<>(entries);copy.put(id,next);
        if(file!=null)persist(copy);
        entries.put(id,next);return next;
    }
    private void persist(Map<UUID,Entry> copy)throws IOException{
        Properties p=new Properties();p.setProperty("schema","1");
        for(var item:copy.entrySet()){
            String k=item.getKey()+".";Entry e=item.getValue();DesignProfile v=e.proposed();
            p.setProperty(k+"revision",Long.toString(e.revision()));p.setProperty(k+"theme",v.theme().name());p.setProperty(k+"color",v.color().name());
            p.setProperty(k+"diameterCm",Double.toString(v.diameterCm()));p.setProperty(k+"thicknessCm",Double.toString(v.thicknessCm()));
            p.setProperty(k+"layout",v.layout().name());p.setProperty(k+"story",v.story());
            if(e.measured()!=null){var m=e.measured();p.setProperty(k+"measured.color",m.color().name());p.setProperty(k+"measured.diameterCm",Double.toString(m.diameterCm()));p.setProperty(k+"measured.thicknessCm",Double.toString(m.thicknessCm()));}
        }
        Files.createDirectories(file.getParent());Path temp=Files.createTempFile(file.getParent(),".jato-design-", ".tmp");
        try{
            try(var writer=Files.newBufferedWriter(temp)){p.store(writer,"Local JatoDesign profiles — virtual proposals and unverified manual reference");}
            Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(temp);}
    }
}
