#pragma once
#include <cstddef>
#include <cstdint>
#include <cstring>

namespace aj {
constexpr uint32_t Magic = 0x414a5031u;
constexpr uint16_t Schema = 1;
constexpr size_t StorageBytes = 512;

struct Config {
    uint32_t magic;
    uint16_t schema;
    uint16_t port;
    char ssid[33];
    char password[64];
    char gateway[64];
    char device[33];
    uint32_t checksum;
};
static_assert(sizeof(Config) <= StorageBytes, "Config fits reserved EEPROM buffer");

inline bool between(char c, char a, char b) { return c>=a && c<=b; }
inline bool alphaNum(char c) {
    return between(c,'a','z') || between(c,'A','Z') || between(c,'0','9');
}
inline bool text(const char *s, size_t max, size_t min, bool ascii) {
    if (!s) return false;
    size_t n=0;
    while (n<=max && s[n]) {
        unsigned char c=static_cast<unsigned char>(s[n]);
        if (c<32 || c==127 || (ascii && c>126)) return false;
        ++n;
    }
    return n>=min && n<=max;
}
inline bool validDevice(const char *s) {
    if (!text(s,32,1,true) || !alphaNum(*s)) return false;
    for (const char *p=s; *p; ++p)
        if (!alphaNum(*p) && *p!='-' && *p!='_') return false;
    return true;
}
inline bool validGateway(const char *s) {
    if (!text(s,63,1,true)) return false;
    const char *p=s;
    bool numeric=true;
    for (;*p;++p) if (!between(*p,'0','9') && *p!='.') numeric=false;
    if (numeric) {
        int n=0;
        p=s;
        while (*p) {
            unsigned value=0,digits=0;
            while(between(*p,'0','9')) {
                if (++digits>3) return false;
                value=value*10+unsigned(*p-'0'); ++p;
            }
            if(!digits || value>255 || ++n>4) return false;
            if(!*p) break;
            if(*p++!='.' || !*p) return false;
        }
        return n==4;
    }
    p=s;
    size_t label=0;
    char last=0;
    for(;*p;++p) {
        if(*p=='.') {
            if(!label || last=='-') return false;
            label=0;
        } else {
            if(!alphaNum(*p) && *p!='-') return false;
            if(!label && *p=='-') return false;
            if(++label>63) return false;
        }
        last=*p;
    }
    return label>0 && last!='-';
}
inline bool parsePort(const char *s, uint16_t &port) {
    if (!s || !*s) return false;
    unsigned n=0, count=0;
    for (;*s;++s) {
        if(!between(*s,'0','9') || ++count>5) return false;
        n=n*10+unsigned(*s-'0');
    }
    if(n<1 || n>65535) return false;
    port=static_cast<uint16_t>(n);
    return true;
}
inline uint32_t crc(const Config &c) {
    const auto *p=reinterpret_cast<const unsigned char *>(&c);
    uint32_t n=0xffffffffu;
    for(size_t i=0;i<offsetof(Config,checksum);++i) {
        n ^= p[i];
        for(int k=0;k<8;++k) n=(n>>1) ^ (0xedb88320u & (0u-(n&1u)));
    }
    return n^0xffffffffu;
}
template<size_t N> inline bool terminated(const char (&s)[N]) {
    return std::memchr(s,0,N)!=nullptr;
}
inline bool valid(const Config &c) {
    return c.magic==Magic && c.schema==Schema && c.port!=0 &&
        terminated(c.ssid) && terminated(c.password) && terminated(c.gateway) &&
        terminated(c.device) && c.checksum==crc(c) &&
        text(c.ssid,32,1,false) && text(c.password,63,8,true) &&
        validGateway(c.gateway) && validDevice(c.device);
}
inline bool make(Config &out,const char *ssid,const char *password,
                 const char *gateway,const char *device,const char *portText) {
    uint16_t port;
    if (!text(ssid,32,1,false)||!text(password,63,8,true)||
        !validGateway(gateway)||!validDevice(device)||!parsePort(portText,port)) return false;
    Config c;
    std::memset(&c,0,sizeof(c));
    c.magic=Magic; c.schema=Schema; c.port=port;
    std::strcpy(c.ssid,ssid); std::strcpy(c.password,password);
    std::strcpy(c.gateway,gateway); std::strcpy(c.device,device);
    c.checksum=crc(c);
    std::memcpy(&out,&c,sizeof(c));
    return true;
}
}
