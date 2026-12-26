package org.jyaguchi.jmi.i18n;
import java.nio.file.*;
import java.io.*;
import java.util.*;
public final class Texts {
    public static final List<String> LOCALES=List.of("en","ne","ja","hi","id","zh-Hans");
    private final Map<String,Properties> packs=new HashMap<>();
    public Texts(Path languages) throws IOException {
        for(String tag:LOCALES){var p=new Properties();try(var r=Files.newBufferedReader(languages.resolve(tag+".properties"))){p.load(r);}packs.put(tag,p);}
        for(String tag:LOCALES)if(!packs.get(tag).stringPropertyNames().equals(packs.get("en").stringPropertyNames()))throw new IOException("Incomplete locale "+tag);
    }
    public String get(String language,String key){return packs.getOrDefault(language,packs.get("en")).getProperty(key,packs.get("en").getProperty(key,key));}
    public Set<String> keys(){return Set.copyOf(packs.get("en").stringPropertyNames());}
}
