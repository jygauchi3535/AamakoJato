#include "../firmware/include/PresenceProtocol.h"
#include <cstdio>
#include <cstdlib>
#include <cstring>
unsigned n=0;
void ck(bool pass,const char *label) {
    if(!pass){std::printf("[FAIL] %s\n",label);std::exit(1);}
    ++n;std::printf("[PASS] %s\n",label);
}
size_t split(const char *str) {
    char b[aj4::MAX_PACKET+1];const char *p[8];
    std::strcpy(b,str);return aj4::split(b,std::strlen(str),p,8);
}
int main(){
    using namespace aj4;
    uint32_t seq=0;
    ck(hex("0123456789abcdef0123456789abcdef"),"32 lowercase hex");
    ck(!hex("0123456789abcdef0123456789abcdeF"),"uppercase rejected");
    ck(!hex("abc"),"short token rejected");
    ck(sequence("0",seq)&&seq==0,"zero registration sequence");
    ck(sequence("4294967295",seq)&&seq==0xffffffffu,"maximum sequence");
    ck(!sequence("4294967296",seq),"overflow rejected");
    ck(!sequence("01",seq),"leading zero rejected");
    ck(!sequence("-1",seq),"negative rejected");
    ck(!sequence("",seq),"empty sequence rejected");
    ck(split("AJ4 OFFER jato-test nonce instance")==5,"offer token count");
    ck(split("AJ4 REGISTERED dev boot nonce instance session 0")==8,"registered token count");
    ck(split("AJ4 ACK dev boot session 1")==6,"ACK token count");
    ck(!split("AJ4  OFFER"),"double space rejected");
    ck(!split(" AJ4"),"leading space rejected");
    ck(!split("AJ4 "),"trailing space rejected");
    ck(!split("AJ4\tOFFER"),"control rejected");
    ck(!split("a b c d e f g h i"),"too many tokens rejected");
    ck(privateIp(0xc0a87445),"private 192.168");
    ck(privateIp(0x0a010101),"private 10");
    ck(privateIp(0xac100101),"private 172.16");
    ck(!privateIp(0xac200101),"public 172.32 excluded");
    ck(!privateIp(0x08080808),"public 8.8 excluded");
    ck(validMask(0xffffff00),"valid /24");
    ck(!validMask(0xff00ff00),"noncontiguous mask rejected");
    ck(!validMask(0xffffffff),"host-only mask rejected");
    ck(peer(0xc0a87445,0xffffff00,0xc0a8744b),"same subnet peer accepted");
    ck(!peer(0xc0a87445,0xffffff00,0xc0a8754b),"other subnet rejected");
    ck(!peer(0xc0a87445,0xffffff00,0xc0a87445),"self rejected");
    ck(!peer(0xc0a87445,0xffffff00,0xc0a874ff),"broadcast rejected as peer");
    ck(!peer(0xc0a87445,0xffffff00,0xc0a87400),"network rejected as peer");
    ck(elapsed(0x10,0xfffffff0,32),"millis wraparound elapsed");
    ck(!elapsed(0x10,0xfffffff0,33),"millis wraparound pending");
    std::printf("RESULT: %u/%u PASS; native protocol helpers only\n",n,n);
}
