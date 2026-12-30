# S04 — Bench acceptance checklist
All hardware rows pending; no motor, relay or load operation permitted.

| Check | Expected result |
|---|---|
| Linux native protocol and config tests | PASS (helpers only) |
| Java loopback test | PASS (software-only UDP emulation) |
| Windows PlatformIO compile | SUCCESS |
| Fresh full current firmware backup | Both 4 MB reads identical |
| No physical loads attached | Manually confirmed |
| Guarded release upload | Verified source + device identity; no erase |
| Existing saved profile | DHCP connection without provisioning again |
| Gateway initial status | UNKNOWN |
| Device registration | Matching device ID, actual DHCP peer IP |
| Gateway status | ONLINE with sequence increasing |
| Gateway restart | New instance, automatic rediscovery and registration |
| Network/device loss | Gateway OFFLINE after freshness period |
| Network/device restore | ONLINE; no physical action |
| Preferred address unavailable | Same-subnet discovery if network permits |
| Multiple responding gateways | Reject observed ambiguity (best effort) |
| SETUP/CANCEL | Existing provisioning behavior retained |
| Endpoint scope | Authorized isolated LAN, no WAN exposure |
| UI / physical commands | Not implemented in S04 |
