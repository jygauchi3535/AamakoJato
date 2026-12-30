#pragma once
#include <Arduino.h>
#include <bearssl/bearssl.h>
#include "PresenceProtocol.h"

// Unloaded relay demonstration only. No motor or load-side power connected.
// Firmware timing is not an independent safety interlock.
class BenchOutput {
    uint8_t key[32]={}; bool haveKey=false,enabled=false,on=false,authenticated=false;
    uint32_t armedAt=0,lastAuth=0,onAt=0,ack=0;
    char arm[33]="-";
    static constexpr uint8_t PIN=14; // confirmed D5 active-HIGH, unloaded relay only
    static constexpr uint32_t ARM_MS=30000,ON_MS=60000,AUTH_MS=2200;
    static int digit(char c){if(c>='0'&&c<='9')return c-'0';if(c>='a'&&c<='f')return c-'a'+10;if(c>='A'&&c<='F')return c-'A'+10;return -1;}
    void set(bool v){if(!enabled)return;digitalWrite(PIN,v?HIGH:LOW);on=v;}
public:
    // Confirmed active-HIGH relay: request OFF at startup. No key or arm survives reboot.
    void begin(){digitalWrite(PIN,LOW);pinMode(PIN,OUTPUT);enabled=true;set(false);}
    void off(){if(enabled)set(false);strcpy(arm,"-");}
    void clearSession(){off();authenticated=false;ack=0;}
    void disarm(){off();authenticated=false;}
    bool hasKey()const{return haveKey;}
    bool installKey(const char *s) {
        if(strlen(s)!=64)return false;
        uint8_t temp[32];for(unsigned i=0;i<32;++i){int a=digit(s[2*i]),b=digit(s[2*i+1]);if(a<0||b<0)return false;temp[i]=uint8_t((a<<4)|b);}
        off();memcpy(key,temp,32);memset(temp,0,sizeof(temp));haveKey=true;authenticated=false;ack=0;
        // Low-first initialisation. Boot/electrical transients still not guaranteed.
        digitalWrite(PIN,LOW);pinMode(PIN,OUTPUT);enabled=true;set(false);
        return true;
    }
    void forget(){off();memset(key,0,sizeof(key));haveKey=false;authenticated=false;ack=0;}
    void mac(const char *s,char tag[65])const{
        br_hmac_key_context kc;br_hmac_context hc;uint8_t out[32];
        br_hmac_key_init(&kc,&br_sha256_vtable,key,sizeof(key));
        br_hmac_init(&hc,&kc,0);br_hmac_update(&hc,s,strlen(s));br_hmac_out(&hc,out);
        static const char h[]="0123456789abcdef";
        for(unsigned i=0;i<32;++i){tag[2*i]=h[out[i]>>4];tag[2*i+1]=h[out[i]&15];}tag[64]=0;
    }
    bool verify(char *raw,size_t size)const{
        if(!haveKey||!size||strlen(raw)!=size)return false;
        char *sep=strrchr(raw,' ');if(!sep||strlen(sep+1)!=64)return false;
        *sep=0;char expected[65];mac(raw,expected);*sep=' ';
        unsigned diff=0;for(unsigned i=0;i<64;++i)diff|=unsigned(uint8_t(expected[i])^uint8_t(sep[1+i]));
        return diff==0;
    }
    bool armOnce(){
        guard();
        if(!haveKey||!enabled||!authenticated||on||strcmp(arm,"-")!=0)return false;
        snprintf(arm,sizeof(arm),"%08lx%08lx%08lx%08lx",(unsigned long)ESP.random(),(unsigned long)ESP.random(),
            (unsigned long)ESP.random(),(unsigned long)ESP.random());armedAt=millis();return true;
    }
    void guard() {
        uint32_t now=millis();
        if(authenticated&&aj4::elapsed(now,lastAuth,AUTH_MS)){disarm();Serial.println(F("BENCH AUTH LOST; OUTPUT REQUESTED OFF"));}
        if(on&&aj4::elapsed(now,onAt,ON_MS)){off();Serial.println(F("BENCH LEASE EXPIRED; OUTPUT REQUESTED OFF"));}
        else if(!on&&strcmp(arm,"-")!=0&&aj4::elapsed(now,armedAt,ARM_MS))off();
    }
    const char *armToken()const{return arm;}
    const char *output()const{return on?"ON":"OFF";}
    uint32_t lastAck()const{return ack;}
    void signedReply(const char *returnedArm,uint32_t command,const char *action){
        guard();authenticated=true;lastAuth=millis();
        if(command<=ack)return;
        if(strcmp(action,"OFF")==0){off();ack=command;Serial.println(F("BENCH APPLIED OFF"));return;}
        if(strcmp(action,"ON")!=0||strcmp(returnedArm,arm)!=0||strcmp(arm,"-")==0||on||
           aj4::elapsed(millis(),armedAt,ARM_MS))return;
        set(true);onAt=millis();ack=command;Serial.println(F("BENCH APPLIED ON; MAX 60s; UNLOADED RELAY ONLY"));
    }
    void report()const{
        Serial.printf("BENCH_KEY=%s AUTH=%s ARMED=%s OUTPUT=%s ACK=%lu MEASURED=UNAVAILABLE\n",
            haveKey?"SET":"NOT_SET",authenticated?"FRESH":"UNAVAILABLE",
            strcmp(arm,"-")!=0&&!on?"YES":"NO",enabled?output():"NOT_ENABLED",(unsigned long)ack);
    }
};
