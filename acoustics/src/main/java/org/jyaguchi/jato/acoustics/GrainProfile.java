package org.jyaguchi.jato.acoustics;

/** Illustrative material profiles shared by process, visuals and sound. Not calibrated measurements. */
public enum GrainProfile {
    COFFEE("Coffee",0.82,1.00,1.00,1.00,.85,"Coarse continuous stone-and-bean friction"),
    RICE("Rice",1.65,1.35,1.12,.88,1.02,"Fine, dry, bright continuous abrasive rasp"),
    WHEAT("Wheat",.90,.76,1.05,.93,.72,"Soft continuous granular friction"),
    CORN("Corn (maize)",.48,1.50,.77,1.18,1.12,"Dense, lower-pitched crushing and stone friction"),
    MASALA("Masala (spices)",1.60,1.18,.84,1.12,.90,"Fine, bright abrasive friction"),
    OTHER("Others",1.00,1.00,1.00,1.00,.80,"Generic continuous granular grinding");
    private final String label,character;
    final double brightness,granularity,scrape;
    private final double throughputFactor,loadFactor;
    GrainProfile(String label,double brightness,double granularity,double throughputFactor,double loadFactor,double scrape,String character){
        this.label=label;this.brightness=brightness;this.granularity=granularity;this.throughputFactor=throughputFactor;this.loadFactor=loadFactor;
        this.scrape=scrape;this.character=character;
    }
    public double throughputFactor(){return throughputFactor;}
    public double loadFactor(){return loadFactor;}
    public String acousticCharacter(){return character;}
    @Override public String toString(){return label;}
}
