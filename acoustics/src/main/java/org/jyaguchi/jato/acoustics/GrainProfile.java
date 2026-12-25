package org.jyaguchi.jato.acoustics;
/** Illustrative timbres only; not calibrated recordings or a grain recognizer. */
public enum GrainProfile {
    COFFEE(0.82,1.00), RICE(1.15,1.35), WHEAT(0.96,0.76);
    final double brightness,granularity;
    GrainProfile(double brightness,double granularity){this.brightness=brightness;this.granularity=granularity;}
}
