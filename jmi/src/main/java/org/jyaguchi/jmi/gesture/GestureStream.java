package org.jyaguchi.jmi.gesture;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/** Continuous local preview and inference, independent of the application. */
public interface GestureStream {
    record Frame(BufferedImage image,String gesture,int confidence,double fps,boolean aiReady) {}
    void run(int camera, Consumer<Process> started, Consumer<Frame> frames, Consumer<String> status) throws Exception;
}
