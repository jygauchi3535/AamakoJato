package org.jyaguchi.jato.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.jyaguchi.jato.core.design.DesignProfile.Theme;

/** Local educational lab definitions and expert-entered cultural settings. No physical endpoints. */
public final class LocalLabRepository {
    public record Narrative(String title,String author,String source,String text){
        public Narrative{
            Objects.requireNonNull(title);Objects.requireNonNull(author);Objects.requireNonNull(source);Objects.requireNonNull(text);
            if(!text.isBlank()&&(title.isBlank()||author.isBlank()))throw new IllegalArgumentException("A narrative needs a title and contributor name.");
            if(title.length()>100||author.length()>100||source.length()>300||text.length()>4000)throw new IllegalArgumentException("Narrative exceeds field limits.");
        }
        public boolean supplied(){return !text.isBlank();}
    }
    public record Presentation(boolean rotate,int seconds){
        public Presentation{if(seconds<3||seconds>180)throw new IllegalArgumentException("Scene duration must be 3–180 seconds.");}
    }
    private final Path file;
    private Properties data=new Properties();
    public LocalLabRepository(){file=null;}
    public LocalLabRepository(Path path)throws IOException{
        file=path.toAbsolutePath().normalize();
        if(Files.exists(file)){
            try(var r=Files.newBufferedReader(file)){data.load(r);}
            if(!"1".equals(data.getProperty("schema")))throw new IOException("Unsupported local lab settings schema.");
            try{devices();presentation();for(Theme t:List.of(Theme.NEPAL,Theme.JAPAN))for(int i=0;i<2;i++)narrative(t,i);}
            catch(RuntimeException e){throw new IOException("Invalid local lab settings; original unchanged.",e);}
        }
    }
    public List<JatoRegistry.Descriptor> devices(){
        List<JatoRegistry.Descriptor> result=new ArrayList<>();
        for(String id:data.getProperty("virtual.devices","").split(",")){
            if(id.isBlank())continue;String k="virtual."+id+".";
            if(!id.matches("JATO-LAB-[A-Z0-9]{8}"))throw new IllegalArgumentException("Invalid saved virtual ID");
            result.add(new JatoRegistry.Descriptor(id,UUID.fromString(data.getProperty(k+"uuid")),"TWIN-"+id.substring(5),UUID.fromString(data.getProperty(k+"twinUuid")),data.getProperty(k+"country"),data.getProperty(k+"site"),"",false));
        }
        new JatoRegistry(result);return List.copyOf(result);
    }
    public JatoRegistry.Descriptor create(String country,String site)throws IOException{
        country=country.strip();site=site.strip();
        if(country.isEmpty()||country.length()>40||site.isEmpty()||site.length()>80)throw new IllegalArgumentException("Country/site required (40/80 characters maximum).");
        if(country.chars().anyMatch(Character::isISOControl)||site.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid location text.");
        if(devices().size()>=100)throw new IllegalArgumentException("Local lab limit: 100 created devices (not a scale benchmark).");
        UUID uuid=UUID.randomUUID(),twin=UUID.randomUUID();String id="JATO-LAB-"+uuid.toString().substring(0,8).toUpperCase(Locale.ROOT);
        while(data.containsKey("virtual."+id+".uuid")){uuid=UUID.randomUUID();id="JATO-LAB-"+uuid.toString().substring(0,8).toUpperCase(Locale.ROOT);}
        var descriptor=new JatoRegistry.Descriptor(id,uuid,"TWIN-"+id.substring(5),twin,country,site,"",false);
        Properties next=copy();String k="virtual."+id+".";
        next.setProperty("virtual.devices",next.getProperty("virtual.devices","")+(next.getProperty("virtual.devices","").isBlank()?"":",")+id);
        next.setProperty(k+"uuid",uuid.toString());next.setProperty(k+"twinUuid",twin.toString());next.setProperty(k+"country",country);next.setProperty(k+"site",site);
        save(next);return descriptor;
    }
    public Presentation presentation(){return new Presentation(Boolean.parseBoolean(data.getProperty("culture.rotate","true")),Integer.parseInt(data.getProperty("culture.seconds","6")));}
    public Narrative narrative(Theme theme,int slide){
        if(theme!=Theme.NEPAL&&theme!=Theme.JAPAN||slide<0||slide>1)throw new IllegalArgumentException("Unknown cultural chapter");
        String k="culture."+theme.name()+"."+slide+".";
        return new Narrative(data.getProperty(k+"title",""),data.getProperty(k+"author",""),data.getProperty(k+"source",""),data.getProperty(k+"text",""));
    }
    /** Save slideshow preferences without replacing any expert narrative. */
    public void saveRotation(Presentation p)throws IOException{
        Objects.requireNonNull(p);Properties next=copy();next.setProperty("culture.rotate",Boolean.toString(p.rotate()));next.setProperty("culture.seconds",Integer.toString(p.seconds()));save(next);
    }
    public void savePresentation(Presentation p,Theme theme,int slide,Narrative n)throws IOException{
        narrative(theme,slide);Objects.requireNonNull(n);
        Properties next=copy();next.setProperty("culture.rotate",Boolean.toString(p.rotate()));next.setProperty("culture.seconds",Integer.toString(p.seconds()));
        String k="culture."+theme.name()+"."+slide+".";
        next.setProperty(k+"title",n.title());next.setProperty(k+"author",n.author());next.setProperty(k+"source",n.source());next.setProperty(k+"text",n.text());
        save(next);
    }
    private Properties copy(){Properties p=new Properties();p.putAll(data);return p;}
    private void save(Properties next)throws IOException{
        next.setProperty("schema","1");
        if(file!=null){Files.createDirectories(file.getParent());Path tmp=Files.createTempFile(file.getParent(),".jato-lab-",".tmp");
            try{try(var w=Files.newBufferedWriter(tmp)){next.store(w,"Local educational lab settings; narratives are user-entered/unverified.");}
                Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(tmp);}
        }
        data=next;
    }
}
