#pragma once
#include <cstdint>
#include <cstddef>
#include <cstring>
namespace aj4 {
constexpr size_t MAX_PACKET=256;
constexpr uint32_t HEARTBEAT_MS=2000, REPLY_MS=1200, DISCOVER_MS=550, RETRY_MS=2000;
inline bool hex(const char *p) {
    if(!p || std::strlen(p)!=32)return false;
    for(;*p;++p) if(!(*p>='0'&&*p<='9')&&!(*p>='a'&&*p<='f'))return false;
    return true;
}
inline bool sequence(const char *p,uint32_t &out) {
    if(!p || !*p || (p[0]=='0'&&p[1]))return false;
    uint32_t n=0;
    for(;*p;++p) {
        if(*p<'0'||*p>'9')return false;
        unsigned digit=unsigned(*p-'0');
        if(n>(0xffffffffu-digit)/10u)return false;
        n=n*10u+digit;
    }
    out=n;return true;
}
// Mutates a bounded buffer, no allocation, rejects controls and noncanonical spaces.
inline size_t split(char *buf,size_t len,const char **parts,size_t capacity) {
    if(!buf||!len||len>MAX_PACKET||!capacity||buf[0]==' '||buf[len-1]==' ')return 0;
    size_t n=1;parts[0]=buf;
    for(size_t i=0;i<len;++i) {
        unsigned char c=static_cast<unsigned char>(buf[i]);
        if(c<32||c>126)return 0;
        if(c==' ') {
            if(n>=capacity||buf[i+1]==' ')return 0;
            buf[i]=0;parts[n++]=buf+i+1;
        }
    }
    buf[len]=0;return n;
}
inline bool same(const char *a,const char *b){return std::strcmp(a,b)==0;}
inline bool elapsed(uint32_t now,uint32_t then,uint32_t interval){return uint32_t(now-then)>=interval;}
inline bool privateIp(uint32_t n) {
    const unsigned a=n>>24,b=(n>>16)&255;
    return a==10||(a==172&&b>=16&&b<=31)||(a==192&&b==168);
}
inline bool validMask(uint32_t mask) {
    const uint32_t host=~mask;
    return mask!=0 && host>=3 && (host&(host+1u))==0;
}
inline bool peer(uint32_t local,uint32_t mask,uint32_t other) {
    if(!validMask(mask)||!privateIp(local)||!privateIp(other)||local==other)return false;
    const uint32_t network=local&mask;
    return (other&mask)==network && other!=network && other!=(network|~mask);
}
}
