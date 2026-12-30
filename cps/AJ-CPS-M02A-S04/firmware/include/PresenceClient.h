#pragma once
#include <Arduino.h>
#include <ESP8266WiFi.h>
#include <WiFiUdp.h>
#include "ProvisioningConfig.h"
#include "PresenceProtocol.h"

// Network presence only: no commands received, no output pins configured.
class PresenceClient {
    enum State { DOWN, PREFERRED, DISCOVERY, REGISTER, ACTIVE, WAIT_ACK, RETRY };
    State state=DOWN;
    WiFiUDP udp;
    IPAddress local, mask, chosen;
    bool bound=false, offered=false, ambiguous=false;
    char boot[33]={}, nonce[33]={}, instance[33]={}, session[33]={};
    uint32_t since=0, seq=0;
    unsigned failures=0;
    static uint32_t bits(const IPAddress &ip) {
        return (uint32_t(ip[0])<<24)|(uint32_t(ip[1])<<16)|(uint32_t(ip[2])<<8)|uint32_t(ip[3]);
    }
    static IPAddress address(uint32_t n){return IPAddress(n>>24,(n>>16)&255,(n>>8)&255,n&255);}
    static void randomHex(char *out) {
        snprintf(out,33,"%08lx%08lx%08lx%08lx",(unsigned long)ESP.random(),
            (unsigned long)ESP.random(),(unsigned long)ESP.random(),(unsigned long)ESP.random());
    }
    bool acceptable(const IPAddress &ip) const {return aj4::peer(bits(local),bits(mask),bits(ip));}
    void change(State s) {state=s;since=millis();}
    bool send(const IPAddress &ip,uint16_t port,const char *data) {
        if(!udp.beginPacket(ip,port))return false;
        if(udp.write(reinterpret_cast<const uint8_t*>(data),strlen(data))!=strlen(data)){
            udp.endPacket();return false;
        }
        return udp.endPacket()==1;
    }
    void retry(const char *why) {
        Serial.printf("CPS_PRESENCE=SEARCHING reason=%s ACTUATION=DISABLED\n",why);
        session[0]=0;seq=0;failures=0;change(RETRY);
    }
    void discover(const aj::Config &c,bool preferred) {
        randomHex(nonce);offered=false;ambiguous=false;instance[0]=0;
        IPAddress target;
        // Numeric saved address receives precedence. Hostname profiles use broadcast
        // in S04, avoiding DNS/cross-network lookups.
        if(preferred && target.fromString(c.gateway) && acceptable(target)) {
            chosen=target;change(PREFERRED);
        } else {
            target=address(bits(local)|~bits(mask));change(DISCOVERY);
        }
        char msg[128];snprintf(msg,sizeof(msg),"AJ4 DISCOVER %s %s",c.device,nonce);
        if(!send(target,c.port,msg))retry("DISCOVERY_SEND_FAILED");
    }
    void registration(const aj::Config &c) {
        char msg[192];snprintf(msg,sizeof(msg),"AJ4 REGISTER %s %s %s %s",c.device,boot,nonce,instance);
        change(REGISTER);if(!send(chosen,c.port,msg))retry("REGISTER_SEND_FAILED");
    }
    void receive(const aj::Config &c) {
        // Bounded number of datagrams per loop; no unbounded waiting for a peer.
        for(unsigned k=0;k<8;++k) {
            int n=udp.parsePacket();if(n<=0)break;
            IPAddress from=udp.remoteIP();uint16_t remote=udp.remotePort();
            char buf[aj4::MAX_PACKET+1];
            if(n>int(aj4::MAX_PACKET)) {udp.stop();bound=false;retry("OVERSIZED_PACKET");return;}
            int size=udp.read(reinterpret_cast<unsigned char*>(buf),n);
            if(size!=n || remote!=c.port || !acceptable(from))continue;
            const char *p[8];size_t count=aj4::split(buf,size,p,8);
            if(count<3 || !aj4::same(p[0],"AJ4")||!aj4::same(p[2],c.device))continue;
            if((state==PREFERRED||state==DISCOVERY)&&count==5&&aj4::same(p[1],"OFFER")
                    &&aj4::same(p[3],nonce)&&aj4::hex(p[4])) {
                if(state==PREFERRED && from!=chosen)continue;
                if(!offered) {chosen=from;strcpy(instance,p[4]);offered=true;}
                else if(from!=chosen || !aj4::same(p[4],instance)) ambiguous=true;
            } else if(state==REGISTER && from==chosen && count==8 && aj4::same(p[1],"REGISTERED")
                    &&aj4::same(p[3],boot)&&aj4::same(p[4],nonce)&&aj4::same(p[5],instance)&&aj4::hex(p[6])) {
                uint32_t last;
                if(!aj4::sequence(p[7],last)||last==0xffffffffu)continue;
                strcpy(session,p[6]);seq=last;failures=0;change(ACTIVE);
                Serial.print(F("CPS_REGISTERED gateway="));Serial.print(chosen);
                Serial.printf(":%u transport=UDP ACTUATION=DISABLED\n",unsigned(c.port));
            } else if(state==WAIT_ACK && from==chosen&&count==6&&aj4::same(p[1],"ACK")&&
                      aj4::same(p[3],boot)&&aj4::same(p[4],session)) {
                uint32_t ack;
                if(!aj4::sequence(p[5],ack)||ack!=seq)continue;
                failures=0;change(ACTIVE);Serial.printf("CPS_HEARTBEAT_ACK sequence=%lu\n",(unsigned long)seq);
            }
        }
    }
public:
    void reset() {
        if(bound)udp.stop();
        bound=false;state=DOWN;session[0]=0;seq=0;failures=0;
    }
    void report() const {
        const char *status=(state==ACTIVE||state==WAIT_ACK)?(failures?"DEGRADED":"REGISTERED"):
            state==DOWN?"DISCONNECTED":"SEARCHING";
        Serial.printf("CPS_PRESENCE=%s sequence=%lu ACTUATION=DISABLED\n",status,(unsigned long)seq);
    }
    void tick(const aj::Config &c) {
        IPAddress ip=WiFi.localIP(),sub=WiFi.subnetMask();
        if(!aj4::privateIp(bits(ip))||!aj4::validMask(bits(sub))) {reset();return;}
        if(!bound||ip!=local||sub!=mask) {
            reset();local=ip;mask=sub;
            if(!boot[0])randomHex(boot);
            // Select one ephemeral source port; retain it for the presence session.
            for(unsigned i=0;i<4&&!bound;++i)bound=udp.begin(uint16_t(49152u+ESP.random()%16384u))==1;
            if(!bound)return;
            discover(c,true);
        }
        receive(c);if(!bound)return;
        uint32_t now=millis();
        switch(state) {
            case PREFERRED: case DISCOVERY:
                if(aj4::elapsed(now,since,aj4::DISCOVER_MS)) {
                    if(ambiguous)retry("MULTIPLE_GATEWAYS");
                    else if(offered)registration(c);
                    else if(state==PREFERRED)discover(c,false);
                    else retry("NO_GATEWAY");
                } break;
            case REGISTER:
                if(aj4::elapsed(now,since,aj4::REPLY_MS))retry("REGISTRATION_TIMEOUT");
                break;
            case ACTIVE:
                if(aj4::elapsed(now,since,aj4::HEARTBEAT_MS)) {
                    if(seq==0xffffffffu){reset();randomHex(boot);break;}
                    ++seq;char msg[192];snprintf(msg,sizeof(msg),"AJ4 HEARTBEAT %s %s %s %lu",
                        c.device,boot,session,(unsigned long)seq);
                    change(WAIT_ACK);if(!send(chosen,c.port,msg))retry("HEARTBEAT_SEND_FAILED");
                } break;
            case WAIT_ACK:
                if(aj4::elapsed(now,since,aj4::REPLY_MS)) {
                    if(++failures>=2)retry("HEARTBEAT_TIMEOUT");
                    else change(ACTIVE);
                } break;
            case RETRY: if(aj4::elapsed(now,since,aj4::RETRY_MS))discover(c,true);break;
            case DOWN: break;
        }
    }
};
