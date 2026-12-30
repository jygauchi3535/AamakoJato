#include "../firmware/include/ProvisioningConfig.h"
#include <cstdio>
#include <cstdlib>
#include <string>
using namespace aj;
int n=0;
void check(bool ok,const char* name) {
    if(!ok){std::fprintf(stderr,"[FAIL] %s\n",name); std::exit(1);}
    ++n; std::printf("[PASS] %s\n",name);
}
int main() {
    Config c{};
    check(!valid(c),"Empty flash record not accepted");
    check(make(c,"Lab-WiFi","test-only-password","192.168.116.69","jato-001","8000"),"Valid private IPv4 configuration");
    check(valid(c),"Valid checksum and schema");
    check(!std::strcmp(c.ssid,"Lab-WiFi")&&c.port==8000,"SSID and port retained");
    check(!std::strcmp(c.device,"jato-001"),"Stable configured device ID retained");
    Config copy; std::memcpy(&copy,&c,sizeof(c));
    check(valid(copy),"Persisted byte round trip");
    copy.ssid[0]='X'; check(!valid(copy),"Corruption rejected");
    std::memcpy(&copy,&c,sizeof(c)); copy.schema++;copy.checksum=crc(copy);check(!valid(copy),"Unknown schema rejected");
    std::memcpy(&copy,&c,sizeof(c)); std::memset(copy.ssid,'x',sizeof(copy.ssid));copy.checksum=crc(copy);check(!valid(copy),"Unterminated SSID rejected");
    std::memcpy(&copy,&c,sizeof(c)); copy.port=0;copy.checksum=crc(copy);check(!valid(copy),"Stored port zero rejected");
    check(make(c,"Lab-WiFi","test-password","aj-gateway.local","jato-ABC_1","65535")&&valid(c),"Hostname and maximum port accepted");
    check(!make(c,"","test-password","lab.local","jato","8000"),"Empty SSID rejected");
    check(!make(c,std::string(33,'x').c_str(),"test-password","lab.local","jato","8000"),"Long SSID rejected");
    check(make(c,std::string(32,'x').c_str(),std::string(63,'x').c_str(),"lab.local",std::string(32,'A').c_str(),"1")&&valid(c),"Supported maximum sizes");
    check(!make(c,"a\n","test-password","lab.local","jato","8000"),"Control character in SSID rejected");
    check(!make(c,"Lab","short","lab.local","jato","8000"),"Short password rejected");
    check(!make(c,"Lab","","lab.local","jato","8000"),"Open Wi-Fi not accepted in this release");
    check(!make(c,"Lab",std::string(64,'x').c_str(),"lab.local","jato","8000"),"Unsupported overlong password rejected");
    check(!make(c,"Lab","test-password","http://lab.local","jato","8000"),"URL scheme rejected (host only)");
    check(!make(c,"Lab","test-password","lab.local/path","jato","8000"),"Path rejected");
    check(!validGateway("192.168.300.1"),"Invalid IPv4 rejected");
    check(!validGateway("192.168.1"),"Short IPv4 rejected");
    check(!validGateway("a..local"),"Empty hostname label rejected");
    check(!validGateway("-a.local"),"Leading hyphen rejected");
    check(!validGateway("a-.local"),"Trailing label hyphen rejected");
    check(validGateway("aj-gateway")&&validGateway("aj-gateway.local"),"Valid short and local hostnames");
    check(!make(c,"Lab","test-password","lab.local","bad id","8000"),"Invalid device ID rejected");
    check(!make(c,"Lab","test-password","lab.local","jato","0"),"Port zero rejected");
    check(!make(c,"Lab","test-password","lab.local","jato","65536"),"Port overflow rejected");
    check(!make(c,"Lab","test-password","lab.local","jato","8000x"),"Non-numeric port rejected");
    check(!make(c,"Lab","test-password","lab.local","jato",""),"Empty port rejected");
    check(valid(c),"Rejected submissions do not modify valid record");
    std::printf("RESULT: %d/%d PASS (native configuration logic only)\n",n,n);
}
