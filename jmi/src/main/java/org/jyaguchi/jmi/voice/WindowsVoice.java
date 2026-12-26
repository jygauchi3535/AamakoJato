package org.jyaguchi.jmi.voice;
import org.jyaguchi.jmi.core.CommandRegistry;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.*;
public final class WindowsVoice implements VoiceEngine {
    private final Path script;
    public WindowsVoice(Path script){this.script=script.toAbsolutePath();}
    public boolean supports(String language){return System.getProperty("os.name","").startsWith("Windows")&&Set.of("en","ja").contains(language);}
    public void listen(String locale,List<CommandRegistry.Command> commands,boolean speak,Consumer<Process> started,Function<Event,String> event) throws Exception {
        if(!supports(locale))throw new UnsupportedOperationException();
        StringJoiner grammar=new StringJoiner("\n");
        for(var c:commands){String phrase=c.phrase(locale);if(phrase.contains("\n")||phrase.contains("\r")||phrase.contains("\t"))throw new IllegalArgumentException("Invalid phrase");grammar.add(c.id()+"\t"+phrase);}
        if(commands.stream().anyMatch(c->c.id().equals("OFF")))throw new IllegalArgumentException("OFF reserved");
        grammar.add("OFF\t"+(locale.equals("ja")?"音声終了":"stop listening"));
        var argv=new ArrayList<>(List.of("powershell.exe","-NoLogo","-NoProfile","-NonInteractive","-File",script.toString(),"-Language",locale,"-OwnerId",Long.toString(ProcessHandle.current().pid()),"-Grammar64",Base64.getEncoder().encodeToString(grammar.toString().getBytes(StandardCharsets.UTF_8))));
        if(speak)argv.add("-Speak");
        Process p=new ProcessBuilder(argv).redirectErrorStream(true).start();
        try{
            started.accept(p);
            try(var in=p.inputReader(StandardCharsets.UTF_8);var out=p.outputWriter(StandardCharsets.UTF_8)){
                String line;
                while((line=in.readLine())!=null){
                    String[] f=line.split(" ",4);Event e;
                    if(f[0].equals("READY")&&f.length>=3)e=new Event("ready",f[1],0,f[2]);
                    else if(f[0].equals("HEARD")&&f.length==4)e=new Event("heard",f[1],Integer.parseInt(f[2]),f[3]);
                    else e=new Event("error","",0,line);
                    String response=event.apply(e);
                    if("EXIT".equals(response))return;
                    if(response!=null){out.write(response.replaceAll("[\\r\\n]+"," "));out.newLine();out.flush();}
                }
            }
            throw new java.io.IOException("Speech process closed");
        }finally{p.destroyForcibly();}
    }
}
