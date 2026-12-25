package org.jyaguchi.jato.core;

/** Synthetic recipe settings only; no particle-size or stone-gap calibration. */
public enum GrindingFineness {
    EXTRA_FINE("Extra fine",0.50,1.30,1.28),
    FINE("Fine",0.72,1.15,1.14),
    MEDIUM("Medium",1.00,1.00,1.00),
    COARSE("Coarse",1.22,0.90,0.82),
    EXTRA_COARSE("Extra coarse",1.45,0.80,0.68);
    private final String label;
    private final double throughputFactor,loadFactor,brightnessFactor;
    GrindingFineness(String label,double throughput,double load,double brightness){
        this.label=label;throughputFactor=throughput;loadFactor=load;brightnessFactor=brightness;
    }
    public double throughputFactor(){return throughputFactor;}
    public double loadFactor(){return loadFactor;}
    public double brightnessFactor(){return brightnessFactor;}
    @Override public String toString(){return label;}
}
