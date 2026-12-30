package org.jyaguchi.jato.twin;

/** Software-reported GPIO state, never a measurement of a contact or motor. */
public interface BenchControl {
    record Observation(String device, boolean fresh, boolean armed, String requested,
                       String acknowledged, boolean reconciled) {
        public boolean off(){return fresh&&reconciled&&"OFF".equals(requested)&&"OFF".equals(acknowledged);}
        public boolean on(){return fresh&&"ON".equals(acknowledged);}
        public boolean ready(){return off()&&armed;}
        public String status(){return device+" | requested="+requested+" | GPIO ack="+(fresh?acknowledged:"UNKNOWN")+" | measured=UNAVAILABLE";}
    }
    Observation observation();
    boolean request(boolean on);
    boolean busy();
}
