# AJ-M02-S02G · 2.0.0-dev.10

Use Operation & Simulation → Digital Twins to select a material for a fresh batch. Compare rice, corn, coffee, wheat, masala and other. The hopper and impact sounds use the same material profile. Enable sound and use Acoustics for a three-second comparison. The sounds are procedural and have not been calibrated against physical recordings.

Use Design & Learning → JatoLab Studio → New virtual Jato → Transmission example. The example replaces the current draft after confirmation. In Physical view select the motor and choose ZD / NERVE geared DC, generic DC or another geared DC in Inspector. Rotate the selected part or use Align grinder. Save assembly, check the assembly and start a test. Reset the test to edit again. Existing designs default to generic DC if no motor type is stored.

The explicit drive connects motor → shaft coupling → drive spindle → grinding stone. Bearing support, bracket and guard links model design intent. Earlier direct links remain supported. The simulation checks connections and uses synthetic operating values. It cannot verify geometry, loading, electrical compatibility, guarding or fitness for use.

The ZD drawing is based on the supplied photograph. The motor label reads 24 V, 120 W, 7.0 A and 2600 rpm. The gearhead marking appears to read 5UV 3.6SK. Confirm the exact part numbers, output speed, torque and dimensions separately. The selected motor profile changes the Studio representation only. No physical commands are sent.

Fleet & Devices holds the registry and events. Culture & Settings holds music and preferences. The simulation and design groups share the selected device while Studio tests remain isolated.

Run python tools/python/run_jato_twin.py --verify-only --render from the version directory for regression checks and previews.
