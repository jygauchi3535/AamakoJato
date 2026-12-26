package org.jyaguchi.jmi.media;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
/** Replaceable local camera backend; probe only, no dispatch. */
public interface CameraProbe {
    record Result(String code, BufferedImage image){}
    Result test(int index, Consumer<Process> started) throws Exception;
}
