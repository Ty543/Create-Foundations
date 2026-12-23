# Validation report for Create: Foundry 0.1.0-dev

**Disposition – development evaluation only.** The full specification has outstanding implementations, unverified interactions and missing compatibility evidence. Use disposable worlds. No Gears & Footsteps pack manifest, overrides, settings or existing profile was available. The additional profile below was assembled from the supplied list of mod names. It is a provisional compatibility check. No user installation or save was used.

## Environment

| Layer | Version used |
|---|---|
| JVM | Eclipse Adoptium Java 21.0.13+7, Linux x86-64 |
| Build | Gradle 9.2.1 wrapper, NeoForge ModDevGradle 2.0.151 |
| Game | Minecraft Java 1.21.1, NeoForge 21.1.268 |
| Factory | Create 6.0.10-280 slim, commit ac0c444d9828da3453ae8cc65338e8de063286fb |
| Libraries | Ponder 1.0.82+mc1.21.1, Flywheel 1.0.6, Registrate MC1.21-1.3.0+67 |
| Optional tools | JEI 19.21.0.247, Jade 15.11.0+neoforge, CC: Tweaked 1.122.0 |
| Movement profile | Create Aeronautics 1.3.3, Sable 2.0.6, Skin Deep 0.7.0, Let It Walk 1.0.0, Let It Create 1.0.0, Dashpanels 2.1, Copycats+ 3.0.11 |

The logs record the loaded mod list and bundled dependencies. Compare the pinned Modrinth IDs and CurseMaven file IDs in build.gradle before substituting anything. Development runs use NeoForge's expanded source classes and resources. The distributable JAR was built and its contents checked separately. A clean launcher installation of that archive has not been validated.

## Automated scope

Run the commands in the README from the project root with a JDK 21. GameTest runs use build/test-world and build/test-world-addons. Use fresh source copies for clean runs. Each test starts with the bay template. Inspect the summary at the end of evidence/gametest-base.log and evidence/gametest-addons.log. The relevant tests are in FoundryTests.java.

| GameTest | What it exercises |
|---|---|
| catalog | Serialize and parse each of 30 items, resolve module recipes and check bill entries |
| factory | Supply an Arachnid bill through the item handler, connect a Create motor, observe real progress, check input consumption, reject unauthorized extraction and export once |
| transformations | Switch an Omni core through all 22 indices with a stable serial. Transfer each of seven shells out of and back to a controller, comparing the resulting stack |
| authorization | Two fake pilots, cross-owner fit, controller selection and external extraction |
| recovery | Put a duplicate serial in the vault, retrieve exactly one frame and retry |
| interrupted | Check an incomplete bill, invalidate a post and round-trip controller inventory, job and owner through block entity data |
| activeSystems | Invoke each regular form's active operation once and check for negative energy or exceptions |
| remote | Reject unpowered remote transfer, then equip and recall one frame with rotation |
| noCharge | Reject empty Falcon activation |
| orphanedShell | Destroy the station, fail a normal return, recover Aegis manually, check independent damage, reserve and identity |
| waypoints | Store home and another point, select home, engage guidance, erase it and reject invalid guidance |

The suite calls internal actions with fake players and clears cooldowns when testing a sequence. It does not simulate every input, a real player's travel, shell ability behavior, packet latency, or two networked clients. The machine reload test is an in-memory serialization round trip. The active-system smoke test does not validate each environmental effect. The resource audit checks JSON parsing, internal ingredient references and cycles, geometry counts and dimensions, names, file signatures and packaged bytes. It cannot establish survival balance, visual fit, audio quality or that every external ingredient is accessible.

## Visual evidence

An actual Minecraft client ran under an isolated X virtual display using software OpenGL and a null OpenAL output. Captures are unedited game frames from multiple iterations. The selection captures under evidence/forms use zero-based order from design/forms.tsv. Recheck the updated build for differences in controls and framing.

* gantry.png, assembly.png, assembled.png and output.png show the machine and production sequence.
* hatch.png, pilot.png and arachnid.png cover stand entry and the equipped view.
* wheel.png and forms/0.png through forms/21.png show direct form selection and editor rendering. Some oversized geometry can clip at high zoom. The Titan preview scale was reduced after the earlier capture.
* dispatch-updated.png and aegis-updated.png show successive moments of one Aegis deployment. returned.png records the controller state following an earlier return.
* ponder-updated.png, jei.png and jade.png document individual integration views. They do not verify all 31 storyboards, every recipe view or Lua behavior.

## Observed issues

An early Jade integration failed while unloading the world. The title lookup was corrected and subsequent save-and-exit runs completed. Logs still include missing wdutils access-transformer metadata, unknown copycats:copycat_catwalk physics tags in Sable, Copycats mixin conflicts, an invalid Dashpanels sprite index, JEI empty creative-tab entries and failed Yggdrasil public-key requests. The exact source of the empty tab entries was not isolated. The test client could enter the world despite these messages. This is insufficient for pack certification. Software graphics and silent audio preclude physical laptop performance and listening conclusions.

## Reproduce the outstanding checks

1. Duplicate the actual Modrinth profile and compare manifest hashes and loader metadata. Start in a new world with only the mandatory dependencies and the built archive. Add the optional tools, then the movement stack, then overrides in separate copies. Record full logs. Do not load the same save after removing content mods.
2. Test the README manufacturing procedure with normal survival sources. Track each consumed stack before and after manual, belt and deployer routing. Pause shafts, remove a post, leave the chunk, reload the world and finish. Verify one distinct serial per result. Repeat with a full inventory and altered costs.
3. Use the creative commands in the README to cover each matrix row. Check all forms in the required environments, test locked and blocked dispatch, disconnect mid-transition and destroy a controller. Rejoin and check exact stack locations and shell state. Test unloaded and obstructed destinations before cross-dimension trial.
4. Start a separate NeoForge server in a new directory with the same mods and the server operator's accepted Minecraft EULA. Connect two licensed clients. Compare cloak and held objects, both player models, permissions, rescue accept/refuse/expiry, shared energy, stale menus, death drops, hostile input timing and reconnect behavior. Repeat over LAN.
5. Check all GUI scales, remap each key, enable narration and reduced motion, compare frame times with several distant rigs and monitor network traffic. Run CC methods from a computer beside the controller. Test seat mapping on a moving Create contraption before any aeronautics trials. Check camera collisions, feet, joint clipping, light, sounds and particles on physical hardware. Save evidence against each matrix ID.

Keep failures open until reproduced and resolved. The complete acceptance scope is in docs/requirements.csv.

## Current checkpoint

Both server profiles passed all eleven GameTests. The client was reopened in the same disposable world with Aegis still equipped (reload.png). The editor and map displayed correctly at the tested scale and recording the home position updated the on-screen destination (editor_aegis.png and map.png). The final navigation session log ends with autosaves. There is no clean-exit assertion for that session. The earlier final-client.log includes a normal save and shutdown.
