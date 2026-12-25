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
        CLIENT("Jyaguchi client","Networking","Conceptual application endpoint");
        public final String title,category,description;
        Part(String title,String category,String description){this.title=title;this.category=category;this.description=description;}
        public String toString(){return title;}
    }
    public enum Signal {
        POWER("Power"), CONTROL("Control"), MECHANICAL("Rotation"), MATERIAL("Grain"), OBSERVATION("Observation"), TELEMETRY("Telemetry"), NETWORK("Network");
        public final String title;Signal(String t){title=t;}public String toString(){return title;}
    }
    public record Node(UUID id,Part part,int x,int y,String note,int quarterTurns){
        public Node(UUID id,Part part,int x,int y,String note){this(id,part,x,y,note,0);}
        public Node{Objects.requireNonNull(id);Objects.requireNonNull(part);Objects.requireNonNull(note);if(x<70||x>WIDTH-70||y<42||y>HEIGHT-42||note.length()>300||quarterTurns<0||quarterTurns>3)throw new IllegalArgumentException("Invalid component position or note");}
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
    public AssemblyGraph move(UUID id,int x,int y){return edit(id,n->new Node(id,n.part(),Math.max(70,Math.min(WIDTH-70,x)),Math.max(42,Math.min(HEIGHT-42,y)),n.note(),n.quarterTurns()));}
    public AssemblyGraph note(UUID id,String text){return edit(id,n->new Node(id,n.part(),n.x(),n.y(),text,n.quarterTurns()));}
    /** Change only visual orientation in 90-degree steps; labels and graph links stay fixed. */
    public AssemblyGraph rotate(UUID id,int steps){return edit(id,n->new Node(id,n.part(),n.x(),n.y(),n.note(),Math.floorMod(n.quarterTurns()+Math.floorMod(steps,4),4)));}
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
        if(a==Part.MOTOR&&b==Part.STONE)return Optional.of(Signal.MECHANICAL);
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
        if(!has(Part.MOTOR,Part.STONE))issues.add("Connect motor → stone (rotation)");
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
        if(hoppers.size()>1||motors.size()>1)throw new IllegalArgumentException("Ambiguous attachment: use one hopper and motor per stone.");
        if(hoppers.isEmpty()&&motors.isEmpty())throw new IllegalArgumentException("Connect a hopper or motor to the stone first.");
        int y=Math.max(132,Math.min(HEIGHT-132,stone.y()));
        AssemblyGraph g=move(stone.id(),stone.x(),y);
        if(!hoppers.isEmpty())g=g.move(hoppers.getFirst().from(),stone.x(),y-90);
        if(!motors.isEmpty())g=g.move(motors.getFirst().from(),stone.x(),y+90);
        return g;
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
