package org.jyaguchi.jmi.voice;
import org.jyaguchi.jmi.core.CommandRegistry;
import java.util.List;
import java.util.function.Function;
import java.util.function.Consumer;
public interface VoiceEngine {
    record Event(String kind,String value,int confidence,String detail){}
    boolean supports(String language);
    /** Blocking session; callbacks must serialize onto application UI thread. */
    void listen(String locale,List<CommandRegistry.Command> commands,boolean speak,Consumer<Process> started,Function<Event,String> event) throws Exception;
}
