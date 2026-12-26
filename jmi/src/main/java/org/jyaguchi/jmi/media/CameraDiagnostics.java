package org.jyaguchi.jmi.media;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
/** Optional local OpenCV adapter. One frame only; no persistence or network. */
public final class CameraDiagnostics implements CameraProbe {
    private final Path script;
    public CameraDiagnostics(Path script){this.script=script.toAbsolutePath();}
    public Result test(int index,java.util.function.Consumer<Process> started) throws Exception {
        String python=System.getenv("JMI_PYTHON");if(python==null||python.isBlank())python=System.getProperty("os.name").startsWith("Windows")?"python":"python3";
        Process p=new ProcessBuilder(python,script.toString(),Integer.toString(index)).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try{
            started.accept(p);
            var reader=CompletableFuture.supplyAsync(()->{try{return p.getInputStream().readNBytes(4_000_000);}catch(IOException e){throw new CompletionException(e);}});
            if(!p.waitFor(12,TimeUnit.SECONDS))return new Result("cameraTimeout",null);
            String s=new String(reader.get(2,TimeUnit.SECONDS),java.nio.charset.StandardCharsets.US_ASCII).strip();
            if(!s.startsWith("FRAME "))return new Result(s.equals("NO_OPENCV")?"cameraDependency":"cameraFailed",null);
            var img=ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(s.substring(6))));
            return new Result(img==null?"cameraFailed":"cameraReady",img);
        }finally{p.destroyForcibly();}
    }
}
