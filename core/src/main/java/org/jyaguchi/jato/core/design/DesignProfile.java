package org.jyaguchi.jato.core.design;

import java.util.Objects;

/** Display geometry only. No effect on motor, fineness, load, throughput or real hardware. */
public record DesignProfile(Theme theme,StoneColor color,double diameterCm,double thicknessCm,Layout layout,String story) {
    public enum Theme {
        AUTO("Device location"), NEPAL("Nepal"), JAPAN("Japan"), TECHNICAL("Technical view");
        private final String label;Theme(String s){label=s;}public String toString(){return label;}
        public Theme resolve(String country){return this!=AUTO?this:"Nepal".equalsIgnoreCase(country)?NEPAL:"Japan".equalsIgnoreCase(country)?JAPAN:TECHNICAL;}
    }
    public enum StoneColor {
        GRANITE("Granite",0xA6ADA5), DARK_STONE("Dark stone",0x575C60), SANDSTONE("Sandstone",0xC5A37E), BLACK("Black stone",0x393E43);
        private final String label;private final int rgb;StoneColor(String s,int c){label=s;rgb=c;}public String toString(){return label;}public int rgb(){return rgb;}
    }
    public enum Layout {
        GRINDER_LEFT("Grinder on left"), GRINDER_RIGHT("Grinder on right");
        private final String label;Layout(String s){label=s;}public String toString(){return label;}
    }
    public DesignProfile {
        Objects.requireNonNull(theme);Objects.requireNonNull(color);Objects.requireNonNull(layout);Objects.requireNonNull(story);
        validateGeometry(diameterCm,thicknessCm);
        if(story.length()>240||story.codePoints().anyMatch(c->Character.isISOControl(c)&&c!='\n'))throw new IllegalArgumentException("Story must be at most 240 characters.");
    }
    public static void validateGeometry(double diameter,double thickness){
        if(!Double.isFinite(diameter)||diameter<20||diameter>60||!Double.isFinite(thickness)||thickness<4||thickness>18)
            throw new IllegalArgumentException("Preview bounds: diameter 20–60 cm, thickness 4–18 cm.");
    }
    public static DesignProfile defaults(){return new DesignProfile(Theme.AUTO,StoneColor.GRANITE,32,8,Layout.GRINDER_LEFT,"");}
    public DesignProfile withGeometry(Measurement m){return new DesignProfile(theme,m.color(),m.diameterCm(),m.thicknessCm(),layout,story);}
    public String culturalStory(String country){
        if(!story.isBlank())return story;
        return switch(theme.resolve(country)){
            case NEPAL -> "A Himalayan-inspired setting with terraced hills and traditional temple architecture. A cultural scene, not the device's actual location.";
            case JAPAN -> "A Japanese-inspired setting with rural fields, a temple and distant Mount Fuji. A cultural scene, not the device's actual location.";
            default -> "Technical visualization of the selected Jato. The dimensions are proposed virtual design values.";
        };
    }
    /** Manually entered reference, not a verified survey or sensor reading. */
    public record Measurement(StoneColor color,double diameterCm,double thicknessCm){
        public Measurement{Objects.requireNonNull(color);validateGeometry(diameterCm,thicknessCm);}
    }
}
