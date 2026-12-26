package org.jyaguchi.jato.core.lab;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Portable, local per-device graph store. Explicit save; no connection to device hardware. */
public final class AssemblyRepository {
    private final Path file;
    private final Map<UUID,AssemblyGraph> graphs=new HashMap<>();
    public AssemblyRepository(){file=null;}
    public AssemblyRepository(Path path)throws IOException {
        file=path.toAbsolutePath().normalize();if(!Files.exists(file))return;
        Properties p=new Properties();try(var in=Files.newBufferedReader(file)){p.load(in);}
        if(!"1".equals(p.getProperty("schema")))throw new IOException("Unsupported assembly schema");
        try{
            for(String k:p.stringPropertyNames())if(k.endsWith(".nodes")){
                UUID id=UUID.fromString(k.substring(0,k.length()-6));String prefix=id+".";
                var nodes=new ArrayList<AssemblyGraph.Node>();var links=new ArrayList<AssemblyGraph.Link>();
                for(String item:p.getProperty(k).split(","))if(!item.isBlank()){
                    UUID n=UUID.fromString(item);String q=prefix+n+".";
                    nodes.add(new AssemblyGraph.Node(n,AssemblyGraph.Part.valueOf(p.getProperty(q+"part")),Integer.parseInt(p.getProperty(q+"x")),Integer.parseInt(p.getProperty(q+"y")),p.getProperty(q+"note",""),Integer.parseInt(p.getProperty(q+"quarterTurns","0")),AssemblyGraph.MotorType.valueOf(p.getProperty(q+"motorType","GENERIC"))));
                }
                for(String item:p.getProperty(prefix+"links","").split(","))if(!item.isBlank()){
                    String[] f=item.split(":");if(f.length!=3)throw new IllegalArgumentException("Invalid link");
                    links.add(new AssemblyGraph.Link(UUID.fromString(f[0]),UUID.fromString(f[1]),AssemblyGraph.Signal.valueOf(f[2])));
                }
                graphs.put(id,new AssemblyGraph(nodes,links));
            }
        }catch(RuntimeException e){throw new IOException("Invalid assembly data; original unchanged",e);}
    }
    public AssemblyGraph get(UUID id){return graphs.getOrDefault(id,AssemblyGraph.empty());}
    public void save(UUID id,AssemblyGraph graph)throws IOException{
        Objects.requireNonNull(id);Objects.requireNonNull(graph);
        Map<UUID,AssemblyGraph> copy=new HashMap<>(graphs);copy.put(id,graph);
        if(file!=null){
            Properties p=new Properties();p.setProperty("schema","1");
            for(var e:copy.entrySet()){
                String k=e.getKey()+".";var g=e.getValue();
                p.setProperty(k+"nodes",String.join(",",g.nodes().stream().map(n->n.id().toString()).toList()));
                p.setProperty(k+"links",String.join(",",g.links().stream().map(l->l.from()+":"+l.to()+":"+l.signal().name()).toList()));
                for(var n:g.nodes()){String q=k+n.id()+".";p.setProperty(q+"part",n.part().name());p.setProperty(q+"x",""+n.x());p.setProperty(q+"y",""+n.y());p.setProperty(q+"note",n.note());p.setProperty(q+"quarterTurns",""+n.quarterTurns());if(n.part()==AssemblyGraph.Part.MOTOR)p.setProperty(q+"motorType",n.motorType().name());}
            }
            Files.createDirectories(file.getParent());Path tmp=Files.createTempFile(file.getParent(),".jato-assembly-",".tmp");
            try{try(var w=Files.newBufferedWriter(tmp)){p.store(w,"Virtual conceptual engineering assemblies, not wiring diagrams");}Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
        }
        graphs.put(id,graph);
    }
}
