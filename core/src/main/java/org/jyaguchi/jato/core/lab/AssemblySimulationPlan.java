package org.jyaguchi.jato.core.lab;

import java.util.*;
import org.jyaguchi.jato.core.lab.AssemblyGraph.*;

/** Compiles a local, single-grinder teaching graph. No physical or network I/O. */
public record AssemblySimulationPlan(Set<Link> powerControl,Set<Link> mechanical,
        Set<Link> material,Map<Part,Set<Link>> sensors,Set<Link> network,Set<UUID> activeNodes){
    public AssemblySimulationPlan{
        powerControl=Set.copyOf(powerControl);mechanical=Set.copyOf(mechanical);
        material=Set.copyOf(material);network=Set.copyOf(network);activeNodes=Set.copyOf(activeNodes);
        var copy=new EnumMap<Part,Set<Link>>(Part.class);sensors.forEach((p,links)->copy.put(p,Set.copyOf(links)));sensors=Map.copyOf(copy);
    }
    public record Result(AssemblySimulationPlan plan,List<String> errors,List<String> warnings){
        public Result{errors=List.copyOf(errors);warnings=List.copyOf(warnings);}
        public boolean runnable(){return plan!=null&&errors.isEmpty();}
    }
    public static Result compile(AssemblyGraph g){
        var errors=new ArrayList<String>();var warnings=new ArrayList<String>();
        var ids=new EnumMap<Part,UUID>(Part.class);
        for(Node n:g.nodes())if(ids.putIfAbsent(n.part(),n.id())!=null)errors.add("Multiple "+n.part().title+" components: this test supports one of each type.");
        for(Part p:List.of(Part.STONE,Part.HOPPER,Part.MOTOR,Part.DRIVER,Part.CONTROLLER,Part.POWER))
            if(!ids.containsKey(p))errors.add("Add "+p.title);
        if(!errors.isEmpty())return new Result(null,errors,warnings);
        Set<Link> power=new LinkedHashSet<>(),motion=new LinkedHashSet<>(),material=new LinkedHashSet<>(),network=new LinkedHashSet<>();
        var sensorPaths=new EnumMap<Part,Set<Link>>(Part.class);
        require(g,ids,Part.POWER,Part.CONTROLLER,power,errors);
        require(g,ids,Part.DRIVER,Part.MOTOR,power,errors);
        boolean explicit=ids.containsKey(Part.COUPLING)||ids.containsKey(Part.SPINDLE);
        if(explicit){
            if(find(g,ids,Part.MOTOR,Part.STONE)!=null)errors.add("Remove direct motor → stone link when using the explicit transmission.");
            require(g,ids,Part.MOTOR,Part.COUPLING,motion,errors);
            require(g,ids,Part.COUPLING,Part.SPINDLE,motion,errors);
            require(g,ids,Part.SPINDLE,Part.STONE,motion,errors);
            if(find(g,ids,Part.BEARING,Part.SPINDLE)==null)warnings.add("No conceptual spindle bearing support.");
            if(find(g,ids,Part.MOUNT,Part.MOTOR)==null)warnings.add("No conceptual motor bracket.");
            if(find(g,ids,Part.GUARD,Part.SPINDLE)==null||find(g,ids,Part.GUARD,Part.COUPLING)==null)warnings.add("No complete conceptual transmission guard.");
        }else{
            require(g,ids,Part.MOTOR,Part.STONE,motion,errors);
            warnings.add("Simplified direct-drive model; use coupling and spindle for mechanical design.");
        }
        require(g,ids,Part.HOPPER,Part.STONE,material,errors);
        Link directPower=find(g,ids,Part.POWER,Part.DRIVER),directControl=find(g,ids,Part.CONTROLLER,Part.DRIVER);
        Link relayIn=find(g,ids,Part.POWER,Part.RELAY),relayOut=find(g,ids,Part.RELAY,Part.DRIVER),relayCommand=find(g,ids,Part.CONTROLLER,Part.RELAY);
        boolean relayPath=relayIn!=null&&relayOut!=null&&relayCommand!=null;
        if(directPower!=null&&relayPath)errors.add("Choose one power path: direct or relay-controlled, not both.");
        else if(relayPath){power.add(relayIn);power.add(relayOut);power.add(relayCommand);}
        else if(directPower!=null){
            power.add(directPower);
            if(directControl!=null)power.add(directControl);else errors.add("Connect controller → driver for direct power.");
            if(ids.containsKey(Part.RELAY))warnings.add("Relay is not in a complete active power path.");
        }else errors.add("Connect supply → driver, or supply → relay → driver with controller → relay.");
        // A direct control signal is optional when a complete relay-controlled path exists.
        if(relayPath&&directControl!=null)power.add(directControl);
        for(Part p:List.of(Part.RPM,Part.MIC,Part.LOAD)){
            if(!ids.containsKey(p)){warnings.add(p.title+" not installed; no sensor reading.");continue;}
            Link observation=find(g,ids,p==Part.LOAD?Part.HOPPER:Part.STONE,p),telemetry=find(g,ids,p,Part.CONTROLLER);
            if(observation!=null&&telemetry!=null)sensorPaths.put(p,Set.of(observation,telemetry));
            else warnings.add(p.title+" is not connected to both its source and controller; no sensor reading.");
        }
        Link gway=find(g,ids,Part.CONTROLLER,Part.GATEWAY),client=find(g,ids,Part.GATEWAY,Part.CLIENT);
        if(gway!=null&&client!=null){network.add(gway);network.add(client);}
        else warnings.add("No complete controller → gateway → client telemetry path.");
        if(!errors.isEmpty())return new Result(null,errors,warnings);
        var active=new HashSet<UUID>();var used=new HashSet<Link>();used.addAll(power);used.addAll(motion);used.addAll(material);used.addAll(network);sensorPaths.values().forEach(used::addAll);
        for(Link l:used){active.add(l.from());active.add(l.to());}
        return new Result(new AssemblySimulationPlan(power,motion,material,sensorPaths,network,active),errors,warnings);
    }
    private static Link find(AssemblyGraph g,Map<Part,UUID> ids,Part from,Part to){
        UUID a=ids.get(from),b=ids.get(to);if(a==null||b==null)return null;
        return g.links().stream().filter(l->l.from().equals(a)&&l.to().equals(b)).findFirst().orElse(null);
    }
    private static void require(AssemblyGraph g,Map<Part,UUID> ids,Part from,Part to,Set<Link> target,List<String> errors){
        Link l=find(g,ids,from,to);if(l==null)errors.add("Connect "+from.title+" → "+to.title);else target.add(l);
    }
}
