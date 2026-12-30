package org.jyaguchi.jmi.gesture;

import java.io.*;
import java.nio.file.*;
import java.util.Base64;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/** Local process protocol. Bounded JPEG records, watchdog, no files/network for frames. */
public final class MediaPipeStream implements GestureStream {
    private final Path root;
    public MediaPipeStream(Path root){this.root=root.toAbsolutePath();}
    public static String python(Path root){
        String env=System.getenv("JMI_PYTHON");
        if(env!=null&&!env.isBlank())return env;
        boolean win=System.getProperty("os.name").startsWith("Windows");
        Path local=root.resolve(win?".venv/Scripts/python.exe":".venv/bin/python");
        return Files.isRegularFile(local)?local.toString():win?"python":"python3";
    }
    public void run(int camera,Consumer<Process> started,Consumer<Frame> frames,Consumer<String> status)throws Exception{
        runProcess(new ProcessBuilder(python(root),"-u",root.resolve("tools/python/gesture_stream.py").toString(),Integer.toString(camera))
            .redirectError(ProcessBuilder.Redirect.DISCARD),started,frames,status);
    }
    public static void runProcess(ProcessBuilder builder,Consumer<Process> started,Consumer<Frame> frames,Consumer<String> status)throws Exception{
        Process p=builder.start();AtomicLong last=new AtomicLong(System.nanoTime());AtomicBoolean received=new AtomicBoolean(),expired=new AtomicBoolean();
        Thread watchdog=Thread.ofPlatform().daemon().start(()->{
            try{while(p.isAlive()){
                Thread.sleep(250);if(System.nanoTime()-last.get()>(received.get()?6:25)*1_000_000_000L){
                    expired.set(true);p.destroyForcibly();break;
                }
            }}catch(InterruptedException ignored){}
        });
        try{
            started.accept(p);
            try(var in=new BufferedInputStream(p.getInputStream())){
                while(true){
                    String line=readBounded(in);if(line==null)break;
                    String[] s=line.split(" ",6);
                    if(s[0].equals("STATUS")&&s.length==2&&s[1].matches("[A-Za-z]+")){status.accept(s[1]);continue;}
                    if(s.length!=6||!s[0].equals("FRAME")||!s[1].matches("[A-Za-z_]{1,32}"))throw new IOException("Invalid frame");
                    int score=Integer.parseInt(s[2]);double fps=Double.parseDouble(s[3]);
                    if(score<0||score>100||!Double.isFinite(fps)||fps<0||fps>300||!s[4].matches("[01]"))throw new IOException("Invalid metadata");
                    var image=ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(s[5])));
                    if(image==null||image.getWidth()>640||image.getHeight()>480)throw new IOException("Invalid preview");
                    last.set(System.nanoTime());received.set(true);
                    frames.accept(new Frame(image,s[1],score,fps,s[4].equals("1")));
                }
            }
            if(expired.get())status.accept("cameraTimeout");
        }finally{watchdog.interrupt();p.destroyForcibly();}
    }
    private static String readBounded(InputStream in)throws IOException{
        var bytes=new ByteArrayOutputStream();int b;
        while((b=in.read())!=-1){if(b=='\n')return bytes.toString(java.nio.charset.StandardCharsets.US_ASCII).strip();if(bytes.size()>=300_000)throw new IOException("Oversized record");bytes.write(b);}
        if(bytes.size()!=0)throw new EOFException("Truncated record");return null;
    }
}
