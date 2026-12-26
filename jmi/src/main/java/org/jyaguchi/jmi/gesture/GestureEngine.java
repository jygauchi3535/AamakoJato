package org.jyaguchi.jmi.gesture;
import java.awt.image.BufferedImage;
import java.util.Optional;
/** Future engine SPI; camera tests do not claim gesture detection. */
public interface GestureEngine {
    record Detection(String gesture,int confidence) {}
    Optional<Detection> detect(BufferedImage frame);
}
