// AJ-CPS-M02A-S05C, unloaded active-HIGH D5 relay bench only.
// ESP8266 NodeMCU, Arduino core. Do not connect any motor/relay/load.
#include <Arduino.h>
#include <ESP8266WiFi.h>
#include <ESP8266WebServer.h>
#include <EEPROM.h>
#include "ProvisioningConfig.h"
#include "PresenceClient.h"

namespace {
aj::Config config;
PresenceClient presence;
bool saved=false, portal=false, restartPending=false, connected=false;
unsigned long opened=0, restartAt=0, reportAt=0, retryAt=0;
constexpr unsigned long SETUP_MS=300000, REPORT_MS=10000, RETRY_MS=15000;
constexpr uint32_t EEPROM_SIZE=aj::StorageBytes;
const IPAddress apIP(192,168,4,1);
ESP8266WebServer server(apIP,80);
String csrf;
String serialLine;
bool serialOverflow=false;

String hexRandom() {
    char s[33];
    snprintf(s,sizeof(s),"%08lx%08lx%08lx%08lx",
        (unsigned long)ESP.random(),(unsigned long)ESP.random(),
        (unsigned long)ESP.random(),(unsigned long)ESP.random());
    return String(s);
}
String defaultDevice() {
    String s=WiFi.macAddress(); s.replace(":",""); s.toLowerCase();
    return String("jato-")+s;
}
String htmlEscape(const String &s) {
    String out; out.reserve(s.length()+16);
    for (size_t i=0;i<s.length();++i) {
        switch(s[i]){
            case '&': out+="&amp;";break;
            case '<': out+="&lt;";break;
            case '>': out+="&gt;";break;
            case '"': out+="&quot;";break;
            case '\'': out+="&#39;";break;
            default: out+=s[i];
        }
    }
    return out;
}
void reply(int status,const String &body) {
    server.sendHeader("Cache-Control","no-store");
    server.sendHeader("X-Content-Type-Options","nosniff");
    server.sendHeader("Referrer-Policy","no-referrer");
    server.send(status,"text/html; charset=utf-8",body);
}
bool allowPortal() {
    if(!portal || restartPending || millis()-opened>=SETUP_MS ||
       server.client().localIP()!=apIP) {
        reply(403,"Setup is not available on this interface.");return false;
    }
    return true;
}
void page() {
    if(!allowPortal())return;
    String h=F("<!doctype html><html lang='en'><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'><title>Aamako Jato Device Setup</title><style>body{font:16px system-ui;max-width:650px;margin:24px auto;padding:0 20px;color:#182c32;background:#f1f5f4}form,section{background:white;border:1px solid #d8e1df;border-radius:14px;padding:20px;margin:16px 0}label{display:block;font-weight:600;margin:16px 0 5px}input,select,button{box-sizing:border-box;width:100%;font:inherit;padding:10px;border:1px solid #b6c9c4;border-radius:8px}button{background:#174d46;color:white;margin-top:18px;border:0}small{color:#536963}</style><h1>Aamako Jato</h1><p>Device provisioning / DHCP / gateway presence. Unloaded relay bench only.</p><form method='post' action='/save'><input type='hidden' name='token' value='");
    h+=htmlEscape(csrf);h+=F("'><label>Available Wi-Fi networks</label><select id='nets'><option value=''>Choose or enter manually below</option>");
    int n=WiFi.scanComplete();
    if(n>=0) {
        for(int i=0;i<n && i<24;++i) {
            String ssid=WiFi.SSID(i);
            if(!ssid.length()||ssid.length()>32)continue;
            h+=F("<option value='");h+=htmlEscape(ssid);h+=F("'>");
            h+=htmlEscape(ssid);h+=String(" (")+WiFi.RSSI(i)+" dBm)";h+=F("</option>");
        }
    }
    h+=F("</select><small>Refresh the page if scanning is in progress. Hidden networks can be entered manually.</small><label for='ssid'>Wi-Fi SSID</label><input id='ssid' name='ssid' required maxlength='32' value='");
    if(saved)h+=htmlEscape(String(config.ssid));
    h+=F("'><label for='password'>Wi-Fi password</label><input id='password' name='password' type='password' required minlength='8' maxlength='63' autocomplete='new-password'><small>Enter the password again when changing settings. Never displayed from storage.</small><label>Device ID</label><input name='device' required maxlength='32' value='");
    h+=htmlEscape(saved?String(config.device):defaultDevice());
    h+=F("'><label>IP assignment</label><input value='DHCP (automatic)' readonly><label>Preferred CPS Gateway host or IP</label><input name='gateway' required maxlength='63' placeholder='Gateway hostname or IPv4 address' value='");
    if(saved)h+=htmlEscape(String(config.gateway));
    h+=F("'><label>Gateway port</label><input name='port' type='number' required min='1' max='65535' value='");
    h+=String(saved?config.port:8000);
    h+=F("'><button type='submit'>Save and restart</button></form><script>document.getElementById('nets').addEventListener('change',function(){if(this.value)document.getElementById('ssid').value=this.value})</script><p><small>Gateway port is UDP for S04. A saved local IPv4 address is preferred; otherwise local discovery is attempted. Relay bench commands require USB key and local arm; no motor loads. Setup expires after five minutes.</small></p></html>");
    reply(200,h);
}
void savePage() {
    if(!allowPortal())return;
    if(!server.hasArg("token") || server.arg("token")!=csrf ||
       !server.hasArg("ssid")||!server.hasArg("password")||
       !server.hasArg("gateway")||!server.hasArg("device")||!server.hasArg("port")) {
        reply(400,"Invalid configuration submission. Reopen the setup page.");return;
    }
    String ssid=server.arg("ssid"),password=server.arg("password"),
        gateway=server.arg("gateway"),device=server.arg("device"),port=server.arg("port");
    // Embedded NUL bytes must not be silently accepted as shorter strings.
    if(ssid.length()!=strlen(ssid.c_str()) || password.length()!=strlen(password.c_str()) ||
       gateway.length()!=strlen(gateway.c_str()) || device.length()!=strlen(device.c_str()) ||
       port.length()!=strlen(port.c_str())) {
        reply(400,"Invalid input encoding.");return;
    }
    aj::Config candidate;
    if(!aj::make(candidate,ssid.c_str(),password.c_str(),gateway.c_str(),
                 device.c_str(),port.c_str())) {
        reply(400,"Invalid configuration. Use a 1-32 byte SSID, 8-63 character password, valid device ID, host/IP and port.");return;
    }
    EEPROM.put(0,candidate);
    if(!EEPROM.commit()) {
        reply(500,"Flash save failed. Do not assume configuration is retained.");return;
    }
    Serial.println(F("CONFIG_SAVED; restarting. Credentials not printed."));
    reply(200,"<h1>Configuration saved</h1><p>Device will restart and request a DHCP address. Watch the serial console.</p>");
    restartPending=true;restartAt=millis();
}
void printStatus() {
    Serial.printf("PROFILE=%s MODE=%s WIFI=%s ACTUATION=BENCH_ONLY\n",saved?"SAVED":"UNCONFIGURED",
        portal?"SETUP":"STATION",WiFi.status()==WL_CONNECTED?"CONNECTED":"DISCONNECTED");
    if(!portal && WiFi.status()==WL_CONNECTED) {
        Serial.print(F("DHCP_IP="));Serial.println(WiFi.localIP());
        Serial.print(F("ROUTER="));Serial.println(WiFi.gatewayIP());
        Serial.print(F("SUBNET="));Serial.println(WiFi.subnetMask());
        Serial.print(F("DNS="));Serial.println(WiFi.dnsIP(0));
    }
    if(saved) {
        Serial.printf("DEVICE_ID=%s PREFERRED_GATEWAY=%s:%u (UDP presence)\n",
                      config.device,config.gateway,(unsigned)config.port);
        presence.report();
    }
}
void startStation() {
    presence.reset();
    connected=false; retryAt=millis();
    WiFi.mode(WIFI_STA);
    WiFi.setAutoConnect(false);
    WiFi.setAutoReconnect(false);
    WiFi.disconnect(false);
    if(!saved) {
        Serial.println(F("No valid profile. Type SETUP in USB serial console."));
        return;
    }
    if(!WiFi.config(0U,0U,0U)) {
        Serial.println(F("DHCP configuration failed; not connecting. Type SETUP."));
        return;
    }
    WiFi.setAutoReconnect(true);
    WiFi.begin(config.ssid,config.password);
    Serial.println(F("Connecting using saved profile and DHCP..."));
}
void stopPortal() {
    server.stop();
    WiFi.scanDelete();
    WiFi.softAPdisconnect(true);
    portal=false;csrf="";
    startStation();
}
void openPortal() {
    if(portal) {Serial.println(F("Setup already active."));return;}
    presence.reset();
    WiFi.setAutoReconnect(false);
    WiFi.setAutoConnect(false);
    WiFi.disconnect(false);
    WiFi.mode(WIFI_AP_STA);
    delay(50);
    if(!WiFi.softAPConfig(apIP,apIP,IPAddress(255,255,255,0))) {
        Serial.println(F("SETUP_AP_CONFIG_FAILED"));startStation();return;
    }
    String name=String("AJ-SETUP-")+String(ESP.getChipId(),HEX);
    String password=hexRandom().substring(0,24);
    csrf=hexRandom();
    if(!WiFi.softAP(name.c_str(),password.c_str(),1,false,1)) {
        Serial.println(F("SETUP_AP_FAILED"));startStation();return;
    }
    portal=true;opened=millis();
    WiFi.scanNetworks(true,false);
    server.begin();
    Serial.println(F("SETUP active for five minutes; connect to protected setup Wi-Fi."));
    Serial.print(F("SETUP_SSID="));Serial.println(name);
    Serial.print(F("SETUP_PASSWORD="));Serial.println(password);
    Serial.println(F("SETUP_URL=http://192.168.4.1 (keep setup password private)"));
}
void commands() {
    unsigned budget=128;
    while(budget--&&Serial.available()) {
        presence.guard();
        char c=static_cast<char>(Serial.read());
        if(c=='\r'||c=='\n') {
            if(serialOverflow) {serialOverflow=false;serialLine="";continue;}
            if(!serialLine.length())continue;
            serialLine.trim(); String raw=serialLine; serialLine.toUpperCase();
            if(serialLine=="SETUP"&&!restartPending)openPortal();
            else if(serialLine=="STATUS")printStatus();
            else if(serialLine.startsWith("BENCHKEY ")&&!portal&&!restartPending)presence.localKey(raw.substring(9).c_str());
            else if(serialLine=="ARM"&&!portal&&!restartPending)presence.localArm();
            else if(serialLine=="OFF")presence.localOff();
            else if(serialLine=="FORGET")presence.localForget();
            else if(serialLine=="CANCEL"&&portal&&!restartPending)stopPortal();
            else Serial.println(F("Commands: SETUP | STATUS | CANCEL | BENCHKEY <private key> | ARM | OFF | FORGET"));
            serialLine="";
        } else if(!serialOverflow) {
            if(serialLine.length()<96)serialLine+=c;
            else {serialOverflow=true;serialLine="";}
        }
    }
}
}
void setup() {
    presence.begin(); // active-HIGH D5 requested LOW before Wi-Fi setup
    Serial.begin(115200);
    WiFi.persistent(false); // Do not save credentials into SDK settings automatically.
    EEPROM.begin(EEPROM_SIZE);
    EEPROM.get(0,config);
    saved=aj::valid(config);
    server.on("/",HTTP_GET,page);
    server.on("/save",HTTP_POST,savePage);
    server.onNotFound([](){reply(404,"Open http://192.168.4.1 during setup.");});
    Serial.println(F("AJ-CPS-M02A-S05C UNLOADED RELAY BENCH ONLY; MOTOR/LOAD POWER MUST BE ISOLATED"));
    Serial.println(F("Commands: SETUP | STATUS | CANCEL | BENCHKEY <private key> | ARM | OFF | FORGET"));
    startStation();
}
void loop() {
    presence.guard();commands();
    if(restartPending) {
        if(millis()-restartAt>=1200)ESP.restart();
    } else if(portal) {
        if(millis()-opened>=SETUP_MS) {Serial.println(F("Setup expired."));stopPortal();}
        else server.handleClient();
    } else if(saved) {
        bool current=WiFi.status()==WL_CONNECTED;
        if(current&&!connected)printStatus();
        if(!current&&connected)Serial.println(F("Wi-Fi disconnected; reconnecting (no actuation)."));
        connected=current;
        if(current)presence.tick(config);else presence.reset();
        if(!current&&millis()-retryAt>=RETRY_MS) {
            retryAt=millis();
            if(WiFi.config(0U,0U,0U))WiFi.begin(config.ssid,config.password);
        }
        if(millis()-reportAt>=REPORT_MS) {reportAt=millis(); printStatus();}
    }
    delay(10);
}
