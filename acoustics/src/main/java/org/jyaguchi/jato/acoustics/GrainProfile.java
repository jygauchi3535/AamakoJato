package org.jyaguchi.jato.acoustics;

/** Illustrative material profiles shared by process, visuals and sound. Not calibrated measurements. */
public enum GrainProfile {
    COFFEE("Coffee",0.82,1.00,1.00,1.00,42,.34,13,680,.15,"Irregular crunchy impacts"),
    RICE("Rice",1.65,1.35,1.12,.88,108,.15,4,2200,.20,"Fast light, bright ticks"),
    WHEAT("Wheat",.90,.76,1.05,.93,67,.19,8,1150,.12,"Soft granular rustle"),
    CORN("Corn (maize)",.48,1.50,.77,1.18,21,.68,28,330,.13,"Sparse, heavier low thuds"),
    MASALA("Masala (spices)",1.60,1.18,.84,1.12,82,.23,6,1700,.23,"Fine, bright crackling"),
    OTHER("Others",1.00,1.00,1.00,1.00,54,.24,10,900,.15,"Generic granular grinding");
    private final String label,character;
    final double brightness,granularity,impactRate,impactAmplitude,decayMs,resonanceHz,scrape;
    private final double throughputFactor,loadFactor;
    GrainProfile(String label,double brightness,double granularity,double throughputFactor,double loadFactor,double impactRate,double impactAmplitude,double decayMs,double resonanceHz,double scrape,String character){
        this.label=label;this.brightness=brightness;this.granularity=granularity;this.throughputFactor=throughputFactor;this.loadFactor=loadFactor;
        this.impactRate=impactRate;this.impactAmplitude=impactAmplitude;this.decayMs=decayMs;this.resonanceHz=resonanceHz;this.scrape=scrape;this.character=character;
    }
    public double throughputFactor(){return throughputFactor;}
    public double loadFactor(){return loadFactor;}
    public String acousticCharacter(){return character;}
    @Override public String toString(){return label;}
}
