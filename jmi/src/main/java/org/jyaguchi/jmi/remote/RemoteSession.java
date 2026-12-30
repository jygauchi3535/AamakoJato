package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;
import java.util.function.BooleanSupplier;

/** A single explicitly authorized, target-pinned, expiring simulation session.
 * Use dispatch on the service's serialized execution thread (EDT for Swing). */
public final class RemoteSession implements AutoCloseable {
    public static final long FRESHNESS_MS=30_000, TTL_MS=30*60_000;
    private static final int MAX_IDS=4096;
    private final String token,target;
    private final CommandRegistry registry;
    private final BooleanSupplier allowed;
    private final Clock clock;
    private final long born;
    private final boolean multimodal;
    private final Set<UUID> seen=new HashSet<>();
    private volatile boolean closed;
    public RemoteSession(String target,CommandRegistry registry,BooleanSupplier allowed){
        this(target,registry,allowed,Clock.systemUTC(),false);
    }
    public RemoteSession(String target,CommandRegistry registry,BooleanSupplier allowed,Clock clock){
        this(target,registry,allowed,clock,false);
    }
    public RemoteSession(String target,CommandRegistry registry,BooleanSupplier allowed,Clock clock,boolean multimodal){
        this.multimodal=multimodal;
        if(target==null||target.isBlank()||target.length()>128)throw new IllegalArgumentException("Select a target");
        this.target=target;this.registry=Objects.requireNonNull(registry);this.allowed=Objects.requireNonNull(allowed);
        this.clock=Objects.requireNonNull(clock);born=clock.millis();
        byte[] secret=new byte[32];new SecureRandom().nextBytes(secret);token=HexFormat.of().formatHex(secret);
    }
    public String token(){return token;}
    public String target(){return target;}
    public boolean active(){long age=clock.millis()-born;return !closed&&age>=0&&age<TTL_MS;}
    private static Response reject(String code,String detail){return new Response(false,code,detail);}
    public Response dispatch(Request r){
        if(!active())return reject("SESSION_CLOSED","Session closed or expired.");
        if(r==null||r.token()==null||!MessageDigest.isEqual(token.getBytes(StandardCharsets.US_ASCII),r.token().getBytes(StandardCharsets.UTF_8)))
            return reject("AUTH","Invalid session key.");
        long now=clock.millis();
        if(r.sentAtMillis()<now-FRESHNESS_MS||r.sentAtMillis()>now+FRESHNESS_MS)return reject("STALE","Request outside 30-second clock window.");
        if(r.id()==null)return reject("INVALID","Missing request ID.");
        if(seen.contains(r.id()))return reject("REPLAY","Request already processed.");
        if(seen.size()>=MAX_IDS)return reject("SESSION_LIMIT","Restart session to renew request capacity.");
        seen.add(r.id());
        if(!active()||!allowed.getAsBoolean())return reject("POLICY","Target no longer authorized for remote simulation.");
        if(!target.equals(r.target()))return reject("TARGET","Selected target does not match.");
        if(r.operation()==Operation.PING)return new Response(true,"CONNECTED","Remote simulation session ready: "+target);
        if(!Texts.LOCALES.contains(r.language()))return reject("INVALID","Unsupported language.");
        if(r.operation()==Operation.PROFILE){
            try{return new Response(true,"PROFILE",RemoteProfile.from(registry,r.language(),multimodal).encode());}
            catch(Exception e){return reject("PROFILE_LIMIT","Command profile exceeds protocol limits.");}
        }
        Modality modality=switch(r.operation()){case TEXT->Modality.TEXT;case VOICE->Modality.VOICE;case GESTURE->Modality.GESTURE;default->null;};
        if(modality==null)return reject("UNSUPPORTED","Unsupported operation.");
        if(modality!=Modality.TEXT&&!multimodal)return reject("MODALITY_DISABLED","Host has not authorized remote voice/gesture.");
        if(modality==Modality.VOICE&&!Set.of("en","ja").contains(r.language()))return reject("INVALID","Voice language is not supported.");
        if(r.confidence()<0||r.confidence()>100||r.phrase()==null||r.phrase().isBlank()||r.phrase().length()>RemoteProtocol.MAX_PHRASE)
            return reject("INVALID","Invalid evidence or phrase.");
        var command=modality==Modality.GESTURE?Optional.ofNullable(registry.gestures().get(r.phrase())):registry.resolve(r.language(),r.phrase());
        if(command.isEmpty())return reject("UNKNOWN_COMMAND","No exact registered phrase or gesture.");
        int score=modality==Modality.TEXT?100:r.confidence();
        if(modality==Modality.VOICE&&score<registry.voiceThreshold()||modality==Modality.GESTURE&&score<registry.gestureThreshold())
            return reject("LOW_CONFIDENCE","Confidence below host policy.");
        var result=registry.dispatch(new Intent(target,command.get(),modality,score,false,r.language()));
        return new Response(result.accepted(),result.accepted()?"ACCEPTED":"DECLINED",result.message()+" | "+result.detail(),result.reply());
    }
    @Override public void close(){closed=true;}
}
