package org.jyaguchi.jato.core;

import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** Immutable local demo registry. No physical device address or control credential exists. */
public final class JatoRegistry {
    public record Descriptor(String id, UUID uuid, String twinId, UUID twinUuid,
                             String country, String site, String endpoint, boolean endpointAvailable) {
        public Descriptor {
            Objects.requireNonNull(uuid); Objects.requireNonNull(twinUuid);
            for(String value:List.of(id,twinId,country,site)) if(value.isBlank()) throw new IllegalArgumentException("Blank registry field");
            if(!id.startsWith("JATO-")||!twinId.startsWith("TWIN-")||(!endpoint.isEmpty()&&!endpoint.startsWith("EMU-")))
                throw new IllegalArgumentException("Unknown ID namespace");
            if(endpointAvailable&&endpoint.isBlank())throw new IllegalArgumentException("Missing emulated endpoint");
        }
        public boolean exact(String q) {
            return List.of(id,uuid.toString(),twinId,twinUuid.toString(),endpoint).stream()
                .filter(x->!x.isEmpty()).anyMatch(x->x.equalsIgnoreCase(q.strip()));
        }
        public boolean matches(String query) {
            String q=query.strip().toLowerCase(Locale.ROOT);
            String hay=String.join(" ",id,uuid.toString(),twinId,twinUuid.toString(),country,site,endpoint,
                    endpointAvailable?"available emulated":"offline unavailable").toLowerCase(Locale.ROOT);
            return Arrays.stream(q.split("\\s+")).allMatch(hay::contains);
        }
        public String endpointStatus(){return endpoint.isBlank()?"No demo endpoint":endpointAvailable?"Emulated available":"Emulated offline";}
    }
    private final List<Descriptor> devices;
    public JatoRegistry(List<Descriptor> devices){
        Set<String> ids=new HashSet<>();
        for(Descriptor x:devices){
            for(String id:List.of(x.id(),x.uuid().toString(),x.twinId(),x.twinUuid().toString(),x.endpoint()))
                if(!id.isEmpty()&&!ids.add(id.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Duplicate identifier: "+id);
        }
        this.devices=List.copyOf(devices);
    }
    public List<Descriptor> devices(){return devices;}
    public List<Descriptor> search(String query){return devices.stream().filter(d->d.matches(query)).toList();}
    public Optional<Descriptor> exact(String query){return devices.stream().filter(d->d.exact(query)).findFirst();}
    public static JatoRegistry load(Path path)throws IOException{
        Properties p=new Properties();try(var r=Files.newBufferedReader(path)){p.load(r);}
        List<Descriptor> records=new ArrayList<>();
        for(String name:p.getProperty("devices","").split(",")){
            String k=name.strip()+".";if(name.isBlank())continue;
            records.add(new Descriptor(p.getProperty(k+"id"),UUID.fromString(p.getProperty(k+"uuid")),
                p.getProperty(k+"twinId"),UUID.fromString(p.getProperty(k+"twinUuid")),p.getProperty(k+"country"),
                p.getProperty(k+"site"),p.getProperty(k+"endpoint",""),Boolean.parseBoolean(p.getProperty(k+"endpointAvailable","false"))));
        }
        if(records.isEmpty())throw new IllegalArgumentException("No demo records");
        return new JatoRegistry(records);
    }
}
