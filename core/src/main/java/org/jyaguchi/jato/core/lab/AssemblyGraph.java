package org.jyaguchi.jato.core.lab;

import java.util.*;

/** Conceptual engineering blocks, not electrical pin wiring or an actuator model. */
public record AssemblyGraph(List<Node> nodes,List<Link> links) {
    public static final int WIDTH=900,HEIGHT=540,MAX_NODES=80,MAX_LINKS=160;
    public enum Part {
        STONE("Grinding stone","Mechanical","Rotating/fixed stone assembly"),
        HOPPER("Grain hopper","Mechanical","Material input to the grinder"),
        MOTOR("DC motor","Mechanical","Converts electrical power into rotation"),
        DRIVER("Motor driver","Electronics","Conceptual motor power interface"),
        RELAY("Relay board","Electronics","Conceptual switching block"),
        CONTROLLER("Arduino / ESP32","Electronics","Embedded logic and sensor interface"),
        POWER("DC supply","Electronics","Conceptual power source"),
        RPM("RPM sensor","Sensing","Synthetic rotation measurement"),
        MIC("Acoustic sensor","Sensing","Acoustic observation (not measured AE)"),
        LOAD("Load sensor","Sensing","Grain mass observation"),
        GATEWAY("Edge gateway","Networking","Local edge/OTO service candidate"),
        CLIENT("Jyaguchi client","Networking","Conceptual application endpoint"),
        COUPLING("Shaft coupling","Mechanical","Illustrative connection between motor and spindle; actual sizing unverified"),
        SPINDLE("Drive spindle","Mechanical","Conceptual drive shaft; no length, torque or load rating implied"),
        BEARING("Bearing support","Mechanical","Conceptual support for drive spindle"),
        MOUNT("Motor bracket","Mechanical","Conceptual mounting support; no structural calculation"),
        GUARD("Shaft guard","Mechanical","Conceptual protective enclosure, not a validated guard");
        public final String title,category,description;
        Part(String title,String category,String description){this.title=title;this.category=category;this.description=description;}
        public String toString(){return title;}
    }
    public enum Signal {
        POWER("Power"), CONTROL("Control"), MECHANICAL("Rotation"), MATERIAL("Grain"), OBSERVATION("Observation"), TELEMETRY("Telemetry"), NETWORK("Network"), SUPPORT("Support"), PROTECTION("Guard");
        public final String title;Signal(String t){title=t;}public String toString(){return title;}
    }
    public enum MotorType {
        GENERIC("Generic DC motor","Generic illustrative motor"),
        ZD_NERVE("ZD / NERVE geared DC","Photo reference · 24 V · 120 W · 7.0 A · 2600 rpm motor. Gearhead 5UV 3.6SK (reading provisional). Output speed unverified."),
        GEARED("Other geared DC","Placeholder for additional geared motors");
        public final String label,detail;
        MotorType(String label,String detail){this.label=label;this.detail=detail;}
        public String toString(){return label;}
    }
    public record Node(UUID id,Part part,int x,int y,String note,int quarterTurns,MotorType motorType){
        public Node(UUID id,Part part,int x,int y,String note,int quarterTurns){this(id,part,x,y,note,quarterTurns,MotorType.GENERIC);}
        public Node(UUID id,Part part,int x,int y,String note){this(id,part,x,y,note,0);}
        public Node{Objects.requireNonNull(motorType);if(part!=Part.MOTOR&&motorType!=MotorType.GENERIC)throw new IllegalArgumentException("Motor profile on non-motor");Objects.requireNonNull(id);Objects.requireNonNull(part);Objects.requireNonNull(note);if(x<70||x>WIDTH-70||y<42||y>HEIGHT-42||note.length()>300||quarterTurns<0||quarterTurns>3)throw new IllegalArgumentException("Invalid component position or note");}
    }
    public record Link(UUID from,UUID to,Signal signal){public Link{Objects.requireNonNull(from);Objects.requireNonNull(to);Objects.requireNonNull(signal);}}
    public AssemblyGraph{
        nodes=List.copyOf(nodes);links=List.copyOf(links);
        if(nodes.size()>MAX_NODES||links.size()>MAX_LINKS)throw new IllegalArgumentException("Assembly size limit");
        Map<UUID,Part> index=new HashMap<>();
        for(Node n:nodes)if(index.put(n.id(),n.part())!=null)throw new IllegalArgumentException("Duplicate component ID");
        Set<Link> unique=new HashSet<>();
        for(Link l:links)if(l.from().equals(l.to())||index.get(l.from())==null||index.get(l.to())==null||signal(index.get(l.from()),index.get(l.to())).orElse(null)!=l.signal()||!unique.add(l))throw new IllegalArgumentException("Invalid or duplicate link");
    }
    public static AssemblyGraph empty(){return new AssemblyGraph(List.of(),List.of());}
    public Optional<Node> node(UUID id){return nodes.stream().filter(n->n.id().equals(id)).findFirst();}
    public AssemblyGraph add(Part p,int x,int y){var ns=new ArrayList<>(nodes);ns.add(new Node(UUID.randomUUID(),p,Math.max(70,Math.min(WIDTH-70,x)),Math.max(42,Math.min(HEIGHT-42,y)),""));return new AssemblyGraph(ns,links);}
    public AssemblyGraph move(UUID id,int x,int y){return edit(id,n->new Node(id,n.part(),Math.max(70,Math.min(WIDTH-70,x)),Math.max(42,Math.min(HEIGHT-42,y)),n.note(),n.quarterTurns(),n.motorType()));}
    public AssemblyGraph note(UUID id,String text){return edit(id,n->new Node(id,n.part(),n.x(),n.y(),text,n.quarterTurns(),n.motorType()));}
    /** Change only visual orientation in 90-degree steps; labels and graph links stay fixed. */
    public AssemblyGraph rotate(UUID id,int steps){return edit(id,n->new Node(id,n.part(),n.x(),n.y(),n.note(),Math.floorMod(n.quarterTurns()+Math.floorMod(steps,4),4),n.motorType()));}
    public AssemblyGraph motorType(UUID id,MotorType type){
        if(node(id).orElseThrow().part()!=Part.MOTOR)throw new IllegalArgumentException("Select a motor first");
        return edit(id,n->new Node(id,n.part(),n.x(),n.y(),n.note(),n.quarterTurns(),type));
    }
    private AssemblyGraph edit(UUID id,java.util.function.UnaryOperator<Node> op){node(id).orElseThrow();var ns=nodes.stream().map(n->n.id().equals(id)?op.apply(n):n).toList();return new AssemblyGraph(ns,links);}
    public AssemblyGraph remove(UUID id){return new AssemblyGraph(nodes.stream().filter(n->!n.id().equals(id)).toList(),links.stream().filter(l->!l.from().equals(id)&&!l.to().equals(id)).toList());}
    public AssemblyGraph disconnect(Link l){return new AssemblyGraph(nodes,links.stream().filter(x->!x.equals(l)).toList());}
    public AssemblyGraph connect(UUID a,UUID b){
        Signal s=signal(node(a).orElseThrow().part(),node(b).orElseThrow().part()).orElseThrow(()->new IllegalArgumentException("Incompatible blocks or direction. Choose a valid source and target."));
        var ls=new ArrayList<>(links);ls.add(new Link(a,b,s));return new AssemblyGraph(nodes,ls);
    }
    public static Optional<Signal> signal(Part a,Part b){
        if(a==b)return Optional.empty();
        if(a==Part.POWER&&(b==Part.DRIVER||b==Part.RELAY||b==Part.CONTROLLER))return Optional.of(Signal.POWER);
        if(a==Part.RELAY&&b==Part.DRIVER||a==Part.DRIVER&&b==Part.MOTOR)return Optional.of(Signal.POWER);
        if(a==Part.CONTROLLER&&(b==Part.RELAY||b==Part.DRIVER))return Optional.of(Signal.CONTROL);
        if(a==Part.MOTOR&&(b==Part.STONE||b==Part.COUPLING)||a==Part.COUPLING&&b==Part.SPINDLE||a==Part.SPINDLE&&b==Part.STONE)return Optional.of(Signal.MECHANICAL);
        if(a==Part.BEARING&&b==Part.SPINDLE||a==Part.MOUNT&&b==Part.MOTOR)return Optional.of(Signal.SUPPORT);
        if(a==Part.GUARD&&(b==Part.SPINDLE||b==Part.COUPLING))return Optional.of(Signal.PROTECTION);
        if(a==Part.HOPPER&&b==Part.STONE)return Optional.of(Signal.MATERIAL);
        if(a==Part.STONE&&(b==Part.RPM||b==Part.MIC)||a==Part.HOPPER&&b==Part.LOAD)return Optional.of(Signal.OBSERVATION);
        if((a==Part.RPM||a==Part.MIC||a==Part.LOAD)&&b==Part.CONTROLLER)return Optional.of(Signal.TELEMETRY);
        if(a==Part.CONTROLLER&&b==Part.GATEWAY||a==Part.GATEWAY&&b==Part.CLIENT)return Optional.of(Signal.NETWORK);
        return Optional.empty();
    }
    /** Only conceptual topology completeness; does not establish electrical validity or safety. */
    public List<String> validate(){
        List<String> issues=new ArrayList<>();
        for(Part p:List.of(Part.STONE,Part.HOPPER,Part.MOTOR,Part.DRIVER,Part.CONTROLLER,Part.POWER))if(nodes.stream().noneMatch(n->n.part()==p))issues.add("Missing "+p.title);
        for(Node n:nodes){if(links.stream().noneMatch(l->l.from().equals(n.id())||l.to().equals(n.id())))issues.add("Unconnected: "+n.part().title);}
        boolean explicit=nodes.stream().anyMatch(n->n.part()==Part.COUPLING||n.part()==Part.SPINDLE);
        if(explicit){if(has(Part.MOTOR,Part.STONE)||!has(Part.MOTOR,Part.COUPLING)||!has(Part.COUPLING,Part.SPINDLE)||!has(Part.SPINDLE,Part.STONE))issues.add("Use one complete motor → coupling → spindle → stone rotation path");}
        else if(!has(Part.MOTOR,Part.STONE))issues.add("Connect motor → stone (rotation)");
        if(!has(Part.HOPPER,Part.STONE))issues.add("Connect hopper → stone (grain)");
        if(!has(Part.DRIVER,Part.MOTOR))issues.add("Connect driver → motor (power)");
        if(!has(Part.POWER,Part.DRIVER)&&!(has(Part.POWER,Part.RELAY)&&has(Part.RELAY,Part.DRIVER)))issues.add("Add conceptual power path to driver");
        if(!has(Part.CONTROLLER,Part.DRIVER)&&!(has(Part.CONTROLLER,Part.RELAY)&&has(Part.RELAY,Part.DRIVER)))issues.add("Add conceptual controller path to driver");
        return List.copyOf(issues);
    }
    private boolean has(Part a,Part b){return links.stream().anyMatch(l->node(l.from()).orElseThrow().part()==a&&node(l.to()).orElseThrow().part()==b);}
    /** Visual arrangement only; links, identity, and actual hardware are unchanged. */
    public AssemblyGraph alignMechanics(UUID preferred){
        var stones=nodes.stream().filter(n->n.part()==Part.STONE).toList();
        Node stone=node(preferred).filter(n->n.part()==Part.STONE).orElseGet(()->{
            if(stones.size()!=1)throw new IllegalArgumentException("Select a grinding stone to align.");
            return stones.getFirst();
        });
        var hoppers=links.stream().filter(l->l.to().equals(stone.id())&&l.signal()==Signal.MATERIAL).toList();
        var motors=links.stream().filter(l->l.to().equals(stone.id())&&l.signal()==Signal.MECHANICAL).toList();
        if(motors.size()==1&&node(motors.getFirst().from()).orElseThrow().part()==Part.SPINDLE){
            Node spindle=node(motors.getFirst().from()).orElseThrow();
            var couplings=links.stream().filter(l->l.to().equals(spindle.id())&&l.signal()==Signal.MECHANICAL).toList();
            if(couplings.size()!=1||hoppers.size()>1)throw new IllegalArgumentException("Connect coupling → spindle and use one hopper.");
            Node coupling=node(couplings.getFirst().from()).orElseThrow();
            var drive=links.stream().filter(l->l.to().equals(coupling.id())&&l.signal()==Signal.MECHANICAL).toList();
            if(drive.size()!=1)throw new IllegalArgumentException("Connect motor → coupling first.");
            Node motor=node(drive.getFirst().from()).orElseThrow();
            int y=Math.max(128,Math.min(245,stone.y())),x=stone.x();
            AssemblyGraph g=move(stone.id(),x,y);
            if(!hoppers.isEmpty())g=g.move(hoppers.getFirst().from(),x,y-84);
            g=g.move(spindle.id(),x,y+84).move(coupling.id(),x,y+168).move(motor.id(),x,y+252);
            for(Node n:List.of(spindle,coupling,motor))g=g.rotate(n.id(),3-n.quarterTurns());
            return g;
        }
        if(hoppers.size()>1||motors.size()>1)throw new IllegalArgumentException("Ambiguous attachment: use one hopper and motor per stone.");
        if(hoppers.isEmpty()&&motors.isEmpty())throw new IllegalArgumentException("Connect a hopper or motor to the stone first.");
        int y=Math.max(132,Math.min(HEIGHT-132,stone.y()));
        AssemblyGraph g=move(stone.id(),stone.x(),y);
        if(!hoppers.isEmpty())g=g.move(hoppers.getFirst().from(),stone.x(),y-90);
        if(!motors.isEmpty())g=g.move(motors.getFirst().from(),stone.x(),y+90);
        return g;
    }
    /** Explicit teaching transmission; all distances are canvas units, not real dimensions. */
    public static AssemblyGraph mechanicalExample(){
        AssemblyGraph g=example();UUID motor=g.nodes.stream().filter(n->n.part()==Part.MOTOR).findFirst().orElseThrow().id(),stone=g.nodes.stream().filter(n->n.part()==Part.STONE).findFirst().orElseThrow().id();
        g=g.disconnect(new Link(motor,stone,Signal.MECHANICAL)).move(stone,665,155);
        Part[] extra={Part.COUPLING,Part.SPINDLE,Part.BEARING,Part.MOUNT,Part.GUARD};
        int[][] positions={{665,323},{665,239},{825,240},{825,417},{475,325}};
        for(int i=0;i<extra.length;i++)g=g.add(extra[i],positions[i][0],positions[i][1]);
        UUID coupling=g.nodes.get(12).id(),spindle=g.nodes.get(13).id(),bearing=g.nodes.get(14).id(),mount=g.nodes.get(15).id(),guard=g.nodes.get(16).id();
        g=g.connect(motor,coupling).connect(coupling,spindle).connect(spindle,stone).connect(bearing,spindle).connect(mount,motor).connect(guard,coupling).connect(guard,spindle);
        // Reposition nearby sensors to keep clear of the illustrated drive stack.
        g=g.move(g.nodes.get(7).id(),475,430).move(g.nodes.get(8).id(),825,150).move(g.nodes.get(11).id(),825,60);
        return g.motorType(motor,MotorType.ZD_NERVE).alignMechanics(stone);
    }
    public static AssemblyGraph example(){
        AssemblyGraph g=empty();Part[] kinds={Part.POWER,Part.CONTROLLER,Part.RELAY,Part.DRIVER,Part.MOTOR,Part.HOPPER,Part.STONE,Part.RPM,Part.MIC,Part.GATEWAY,Part.CLIENT,Part.LOAD};
        int[][] positions={{90,70},{295,105},{90,192},{295,245},{665,320},{665,140},{665,230},{475,425},{825,330},{295,425},{90,425},{825,110}};
        for(int i=0;i<kinds.length;i++)g=g.add(kinds[i],positions[i][0],positions[i][1]);
        int[][] edges={{0,2},{1,2},{2,3},{3,4},{4,6},{5,6},{6,7},{6,8},{7,1},{8,1},{1,9},{9,10},{5,11},{11,1},{0,1}};
        for(int[] e:edges)g=g.connect(g.nodes.get(e[0]).id(),g.nodes.get(e[1]).id());
        return g;
    }
}
