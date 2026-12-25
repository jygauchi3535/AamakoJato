package org.jyaguchi.jato.acoustics;

/** Illustrative material profiles shared by the synthetic process and sound models.
 * These are scenario coefficients, not measurements or food-product specifications. */
public enum GrainProfile {
    COFFEE("Coffee",0.82,1.00,1.00,1.00),
    RICE("Rice",1.15,1.35,1.12,0.88),
    WHEAT("Wheat",0.96,0.76,1.05,0.93),
    CORN("Corn (maize)",0.72,1.50,0.77,1.18),
    MASALA("Masala (spices)",1.36,1.18,0.84,1.12),
    OTHER("Others",1.00,1.00,1.00,1.00);
    private final String label;
    final double brightness,granularity;
    private final double throughputFactor,loadFactor;
    GrainProfile(String label,double brightness,double granularity,double throughputFactor,double loadFactor){
        this.label=label;this.brightness=brightness;this.granularity=granularity;
        this.throughputFactor=throughputFactor;this.loadFactor=loadFactor;
    }
    public double throughputFactor(){return throughputFactor;}
    public double loadFactor(){return loadFactor;}
    @Override public String toString(){return label;}
}
