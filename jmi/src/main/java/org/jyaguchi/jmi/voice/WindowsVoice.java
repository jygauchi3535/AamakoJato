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
    /** Only a final HEARD record may dispatch or consume a reply. Other records are diagnostics. */
    public static Event decodeLine(String line){
        String[] f=line.split(" ",4);
        if(f[0].equals("READY")&&f.length>=3&&Set.of("true","false").contains(f[2].toLowerCase(Locale.ROOT)))return new Event("ready",f[1],0,f[2]);
        if(f[0].equals("NO_MATCH")&&f.length==2)return new Event("noMatch","",0,f[1]);
        if(f[0].equals("NO_MATCH_SPEECH")&&f.length==2)return new Event("noMatchSpeech","",0,f[1]);
        if(line.equals("LISTENING"))return new Event("listening","",0,"");
        if(line.equals("SPEAKING"))return new Event("speaking","",0,"");
        if(line.equals("SPOKEN"))return new Event("spoken","",0,"");
        if(line.equals("TTS_ERROR"))return new Event("ttsError","",0,"");
        if(line.equals("SPEECH"))return new Event("speech","",0,"");
        if(f[0].equals("AUDIO_PROBLEM")&&f.length==2)return new Event("audioProblem","",0,f[1]);
        if(f[0].equals("LEVEL")&&f.length==2){
            int level=score(f[1]);if(level>=0)return new Event("level","",level,"");
        }
        if(f[0].equals("PARTIAL")||f[0].equals("REJECTED")){
            String[] x=line.split(" ",3);
            if(x.length==3){int score=score(x[1]);if(score>=0)return new Event(f[0].equals("PARTIAL")?"partial":"rejected","",score,x[2].equals("-")?"":x[2]);}
        }
        if(f[0].equals("HEARD")&&f.length==4&&f[1].matches("[A-Z][A-Z0-9_]{0,39}")&&!f[3].isBlank()){
            int score=score(f[2]);if(score>=0)return new Event("heard",f[1],score,f[3]);
        }
        return new Event("error","",0,line);
    }
    private static int score(String s){try{int v=Integer.parseInt(s);return v>=0&&v<=100?v:-1;}catch(NumberFormatException e){return -1;}}
    public void listen(String locale,List<CommandRegistry.Command> commands,boolean speak,Consumer<Process> started,Function<Event,String> event) throws Exception {
        if(!supports(locale))throw new UnsupportedOperationException();
        StringJoiner grammar=new StringJoiner("\n");
        for(var c:commands){String phrase=c.phrase(locale);if(phrase.contains("\n")||phrase.contains("\r")||phrase.contains("\t"))throw new IllegalArgumentException("Invalid phrase");grammar.add(c.id()+"\t"+phrase);}
        if(commands.stream().anyMatch(c->c.id().equals("OFF")))throw new IllegalArgumentException("OFF reserved");
        grammar.add("OFF\t"+(locale.equals("ja")?"音声終了":"stop listening"));
        var argv=new ArrayList<>(List.of("powershell.exe","-NoLogo","-NoProfile","-NonInteractive","-File",script.toString(),"-Language",locale,"-OwnerId",Long.toString(ProcessHandle.current().pid()),"-Grammar64",Base64.getEncoder().encodeToString(grammar.toString().getBytes(StandardCharsets.UTF_8))));
        if(speak)argv.add("-Speak");
        runProcess(new ProcessBuilder(argv).redirectErrorStream(true),started,event);
    }
    /** Local pipe transport also used by deterministic process fixtures. */
    public static void runProcess(ProcessBuilder builder,Consumer<Process> started,Function<Event,String> event)throws Exception {
        Process p=builder.start();
        try{
            started.accept(p);
            try(var in=p.inputReader(StandardCharsets.UTF_8);var out=p.outputWriter(StandardCharsets.UTF_8)){
                String line;
                while((line=in.readLine())!=null){
                    Event e=decodeLine(line);
                    String response=event.apply(e);
                    if("EXIT".equals(response))return;
                    if(e.kind().equals("heard")){out.write(Objects.toString(response,"-").replaceAll("[\\r\\n]+"," "));out.newLine();out.flush();}
                }
            }
            throw new java.io.IOException("Speech process closed");
        }finally{p.destroyForcibly();}
    }
}
