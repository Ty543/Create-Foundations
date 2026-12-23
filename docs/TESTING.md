# Validation report for Create: Foundry 0.1.0-dev

**Disposition – development evaluation only.** The full specification has outstanding implementations, unverified interactions and missing compatibility evidence. Use disposable worlds. No Gears & Footsteps pack manifest, overrides, settings or existing profile was available. The additional profile below was assembled from the supplied list of mod names. It is a provisional compatibility check. No user installation or save was used.

## Environment

| Layer | Version used |
|---|---|
| JVM | OpenJDK 21.0.13.0.3, Linux x86-64 (M4 run). Earlier captures used Eclipse Adoptium 21.0.13+7. |
| Build | Gradle 9.2.1 wrapper, NeoForge ModDevGradle 2.0.151 |
| Game | Minecraft Java 1.21.1, NeoForge 21.1.268 |
| Factory | Create 6.0.10-280 slim, commit ac0c444d9828da3453ae8cc65338e8de063286fb |
| Libraries | Ponder 1.0.82+mc1.21.1, Flywheel 1.0.6, Registrate MC1.21-1.3.0+67 |
| Optional tools | JEI 19.21.0.247, Jade 15.11.0+neoforge, CC: Tweaked 1.122.0 |
| Movement profile | Create Aeronautics 1.3.3, Sable 2.0.6, Skin Deep 0.7.0, Let It Walk 1.0.0, Let It Create 1.0.0, Dashpanels 2.1, Copycats+ 3.0.11 |

The logs record the loaded mod list and bundled dependencies. Compare the pinned Modrinth IDs and CurseMaven file IDs in build.gradle before substituting anything. Development runs use NeoForge's expanded source classes and resources. Separate packaged GameTest runs use the mod archive in a disposable mods directory and exclude loose Foundry classes and resources. No normal launcher profile installation has been validated.

## Automated scope

Run the commands in the README from the project root with a JDK 21. GameTest runs use build/test-world and build/test-world-addons. Use fresh source copies for clean runs. The tests start with the bay template or the paired factory template. Inspect the summary at the end of evidence/gametest-base.log and evidence/gametest-addons.log. The relevant tests are in FoundryTests.java.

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
| storageAndFinish | Paint and recall a badge and digit, deny another pilot, save and reload a locker, verify serial after re-equipping |
| coreHandling | Reject a lower capacity with excess charge, exchange Flux and Cycle cores, verify capacity, drain and recharge |
| transmitter | Connect a motor, test range, owner and budget with direct supply calls, check redstone shutdown state |
| course | Generate four distinct checkpoint paths and complete the obstacle path with a fake player positioned at the targets |
| researchTree | Deny premature shell research, reject partial bills and charge exact research inputs for all regular and shell designs |
| hangar | Transfer a Gecko, change pose and light, apply powered charge and one plate, guard second retrieval |
| flightModes | Check hover, glide descent, lateral roll cost and cooldown on a fake player |
| droneJobs | Deny issuing commands outside Overseer, assign the three units separately and recall all |
| transferOnce | Check empty source hand after core deployment and count a single returned serial after exit |
| parallelFactory | Restore two queued orders, dispatch to two separately powered gantries, compare boosted progress, check distinct serials and inspect a damaged export before and after repairs |
| maintenance | Deny a foreign pilot, require rotation, then charge, clean, repair, paint and refit a worn Gecko at the maintenance bay |
| emergencyRecovery | List vault frames, reject another pilot, recover one serial, recover the rest and enforce workbench distance |
| lessonIndex | Confirm the maintenance bay, recovery menu, specialty modules and Ponder lesson keys resolve |
| motionCues | Classify the 21 M1B motion cues, reduced-motion damping and a live Falcon observe path |
| barriers | Deploy Sentinel and Aegis barriers, absorb damage, intercept a projectile, expire and clean up |
| stealthSurvival | Check Wraith cloak/camo, break cooldown and Overseer survival drain plus repair materials |
| architectVolume | Scan a 5×5×5 Architect volume and place a survival block from inventory |
| arachnidFeet | Detect foot/wall contact and apply a server climb impulse that sneak releases |
| titanWalk | Plant a Titan, step up one block, spend energy and heat, then damp an unstable airborne frame |
| movingDock | Reject missing contraptions and unsuited pilots, keep owner lock, and probe optional Sable without requiring it |
| fabricatorMill | Craft an iron block from reserved ingots, reject incomplete bills, low energy and cooldown, and restore inputs on cancel |
| omniPieces | Detach and recall an Omni piece, preserve serial and finish, deny a foreign recall, and recover deployed pieces |
| rescueConsent | Offer, deny, accept, expire and override a two-player rescue, and require consent before relocating another pilot's frame |
| ownershipIsolation | Deny a visitor locker, hangar, maintenance, vault, controller, Omni recall and Fabricator actions |
| contentionSafety | Hold a station writer claim, reject a second writer, and claim a recovery serial only once |
| crashJournal | Leave recovery, Fabricator and Omni piece transactions pending, then reconcile without loss or duplication |
| multiplayerSession | Run consent, ownership, contention and journal checks with two distinct fake players |
| optionalIntegrations | Probe JEI, CC, Jade and Sable without requiring them, and confirm tag-based recipes still load |
| secondRequest | Approve Player A's relocation, then reject Player B's two retries without a second owner approval |
| logoutRefund | Start a Fabricator iron-block job, log out, reconcile, and keep exactly nine iron ingots |
| shapedRecipe | Craft a vanilla bucket from a shaped grid with empty cells and finish the Fabricator cycle |
| factoryLeftovers | Craft cake and return the three empty buckets from `getRemainingItems` |
| differentFrame | Approve relocation of frame X, deny a later request for frame Y, and keep the X approval without authorizing Y |
| competingRescue | Keep two rescuers from hijacking each other's pending offer, timer or approval |
| rawSpare | Recover a Fabricator job twice with an uninitialized spare suit in inventory and keep nine iron ingots |
| offhandRecovery | Move a busy Fabricator suit to the offhand, log out and back in, and refund the job |
| deathDrop | Drop a busy Fabricator suit into the death vault, respawn, and recover a refunded suit with nine iron ingots |
| replacementDeath | Kill a Fabricator pilot, restore a replacement player, and deliver the vaulted suit plus nine refunded ingots |
| interruptedDock | Leave a docked suit in the gantry after an interrupted transfer journal and reconcile without duplicating the serial |
| pendingSwap | Reject a competing relocation while another request is pending, keep Accept bound to the first actor, and block relocation from overwriting a rescue |
| foreignJob | Log out a carrier holding another pilot's busy Fabricator suit without refunding the carrier or closing the owner's journal |
| storedJob | Store a busy Fabricator suit in the ender chest, log out and back in, and keep the job refundable or still journaled |
| beforeConsume | Replay an unconsumed Fabricator reservation and close it without refunding extra ingots |
| remoteUnload | Leave a source-aware dock transfer pending while the remote gantry chunk unloads, reconcile without duplicating the suit, then reload the chunk |
| exportedDock | Extract a docked suit through controller automation during a pending transfer and reconcile without restoring a second copy |
| otherVault | Store a transferred suit in the owner's recovery vault, reconcile the mover, and retrieve exactly one serial for the owner |
| storedContainers | Keep a busy Fabricator journal pending while the suit sits in a chest, hopper, shulker box, nested container, bundle or offline carrier inventory |
| legacyForeign | Refuse to clear or refund a foreign legacy Fabricator job when reconciling an empty or genuine reservation |
| reusedSlot | Export suit B from a reused dock slot and keep suit A's pending transfer recoverable |
| breakDock | Break a docked controller, drop one suit, and reconcile without duplicating the serial |
| menuChest | Shift-click a docked suit out of the controller menu into a chest and reconcile without duplication |
| menuCase | Shift-click a docked suit into a Foundry suitcase and reconcile without duplication |
| lockerMenu | Shift-click locker slot 3 out of the locker menu into a chest and reconcile without duplication |
| claimNested | Replay a recovery claim while the suit sits in a shulker box and retrieve without duplication |
| sameOwnerLegacy | Keep an active Fabricator reservation pending beside a same-owner legacy suit, then recover both jobs |
| retryDock | Leave a dock `suit_transfer` pending, retry with `Dispatch.remote`, pack and archive the suit, relog, and keep one serial |
| retryLocker | Leave a locker `locker_swap` pending, retry with `Depot.action`, pack and archive the suit, relog, and keep one serial |
| unloadedRetry | Unload a locker with a pending `locker_swap`, defer login, reload, retry the swap, archive, relog, and keep one serial |
| shellClaim | Keep a pending `recovery_claim` from duplicating a shell deployed in an Omni core `outer` compound |
| staleVault | Drop a stale vault entry on login when the original suit is already packed in a suitcase |
| unrelatedPacked | Ignore `packed` NBT on ordinary paper so a missing suit still vaults from `recovery_claim` |
| twoFrames | Swap two locker suits after a pending journal for the stored frame, pack and archive the retrieved suit, relog, and keep one serial |
| freshLocker | Take a fresh uninitialized locker suit and keep an older pending serialized journal for that slot |
| legacyMismatch | Commit a serial-less locker transfer and leave an older pending serialized journal at the same slot |
| legacyRetry | Retry a locker take whose older pending journal stores the serial only inside the saved suit stack |
| vaultOuter | Store an Omni core with a deployed outer shell in the recovery vault and refuse a duplicate shell claim |
| droppedCase | Drop a suitcase holding a suit and refuse stale vault delivery of that serial |
| chestVault | Store a suitcase holding a suit in a loaded chest and refuse stale vault delivery of that serial |
| unrelatedSerial | Ignore a matching `serial` tag on ordinary paper so vault retrieval still returns the legitimate suit |

The suite calls internal actions with fake players and clears cooldowns when testing a sequence. It does not simulate every input, a real player's travel, shell ability behavior, packet latency, or two networked clients. The machine reload test is an in-memory serialization round trip. The active-system smoke test does not validate each environmental effect. The resource audit checks JSON parsing, internal ingredient references and cycles, geometry counts and dimensions, names, file signatures and packaged bytes. It cannot establish survival balance, visual fit, audio quality or that every external ingredient is accessible.

## Visual evidence

An actual Minecraft client ran under an isolated X virtual display using software OpenGL and a null OpenAL output. Captures are unedited game frames from multiple iterations. The selection captures under evidence/forms use zero-based order from design/forms.tsv. Recheck the updated build for differences in controls and framing.

* gantry.png, assembly.png, assembled.png and output.png show the machine and production sequence.
* hatch.png, pilot.png and arachnid.png cover stand entry and the equipped view.
* wheel.png and forms/0.png through forms/21.png show direct form selection and editor rendering. Some oversized geometry can clip at high zoom. The Titan preview scale was reduced after the earlier capture.
* dispatch-updated.png and aegis-updated.png show successive moments of one Aegis deployment. returned.png records the controller state following an earlier return.
* ponder-updated.png, jei.png and jade.png document individual integration views. They do not verify all 42 storyboards, every recipe view or Lua behavior.

## Observed issues

An early Jade integration failed while unloading the world. The title lookup was corrected and subsequent save-and-exit runs completed. Logs still include missing wdutils access-transformer metadata, unknown copycats:copycat_catwalk physics tags in Sable, Copycats mixin conflicts, an invalid Dashpanels sprite index, JEI empty creative-tab entries and failed Yggdrasil public-key requests. The exact source of the empty tab entries was not isolated. The test client could enter the world despite these messages. This is insufficient for pack certification. Software graphics and silent audio preclude physical laptop performance and listening conclusions.

## Reproduce the outstanding checks

1. Duplicate the actual Modrinth profile and compare manifest hashes and loader metadata. Start in a new world with only the mandatory dependencies and the built archive. Add the optional tools, then the movement stack, then overrides in separate copies. Record full logs. Do not load the same save after removing content mods.
2. Test the README manufacturing procedure with normal survival sources. Track each consumed stack before and after manual, belt and deployer routing. Pause shafts, remove a post, leave the chunk, reload the world and finish. Verify one distinct serial per result. Repeat with a full inventory and altered costs.
3. Use the creative commands in the README to cover each matrix row. Check all forms in the required environments, test locked and blocked dispatch, disconnect mid-transition and destroy a controller. Rejoin and check exact stack locations and shell state. Test unloaded and obstructed destinations before cross-dimension trial.
4. Start a separate NeoForge server in a new directory with the same mods and the server operator's accepted Minecraft EULA. Connect two licensed clients. Compare cloak and held objects, both player models, permissions, rescue accept/refuse/expiry, shared energy, stale menus, death drops, hostile input timing and reconnect behavior. Repeat over LAN.
5. Check all GUI scales, remap each key, enable narration and reduced motion, compare frame times with several distant rigs and monitor network traffic. Run CC methods from a computer beside the controller. Test seat mapping on a moving Create contraption before any aeronautics trials. Check camera collisions, feet, joint clipping, light, sounds and particles on physical hardware. Save evidence against each matrix ID.

Keep failures open until reproduced and resolved. The complete acceptance scope is in docs/requirements.csv.

## Earlier navigation checkpoint

Both server profiles passed all eleven GameTests. The client was reopened in the same disposable world with Aegis still equipped (reload.png). The editor and map displayed correctly at the tested scale and recording the home position updated the on-screen destination (editor_aegis.png and map.png). The final navigation session log ends with autosaves. There is no clean-exit assertion for that session. The earlier final-client.log includes a normal save and shutdown.


## Facility and control checks

A later in-game session used the locker to store and re-equip a core, applied a chevron and digit, and installed a Flux core in the editor. Compare finish.png with flux.png. Stored charge remained 27,088 FE and capacity increased from 32,000 to 48,000 FE. The transmitter UI accepted enabling, sharing and a change to 7 metres. Its missing rotation notice was visible in transmitter.png. The trial gate accepted obstacle mode and six checkpoints. The first objective and running timer appeared in course.png. See locker.png, trials.png and facilities-client.log. That client saved and exited.

The raw logs include startup warnings while server and client processes shared the same two virtual CPUs. These runs were intended for functionality. Their timing cannot predict performance in a full pack.


## Research and support session

Opening the research page initially called the assembly renderer with cleared controls, causing the failure recorded in research-before-fix.txt. The corrected renderer skips drawing the assembly page when the tree is visible. After relaunching, the client opened the tree, selected Overseer and returned to assembly. The controller produced the creative prototype, linked it, and the player summoned it from the wheel using Tab, arrow keys and Enter. See research.png, shellwheel.png and research-client.log.

* Damage was set to 50 and the pilot received eight plates. A repair assignment consumed five plates and restored full hull. The first capture shows the first repair step at 62% and seven plates. Compare fleet_start.png and fleet_done.png.
* With the player aiming and crouching at the controller, two of the three remaining plates moved into its input. See delivery.png. A mining unit removed a targeted stone block while the pilot held a diamond pickaxe. See mine_before.png and mine_after.png.
* The drone model was replaced with a 3D uplink and reloaded with F3+T. The earlier screenshots show the old model. The pilot scanned one brick block, held the plan offhand and bricks in the main hand, assigned Build, then crouched. Compare scout.png, project.png and placed.png. The run used creative mode. It does not establish survival material consumption. Recall was followed by a shell return and a switch back to Titan.
* The locker Ponder lesson displayed all three callouts and the animated model (storage_lesson.png through storage_lesson3.png). A physical Falcon was equipped through the locker, deposited on the hangar and set to pose 2 with lighting enabled. See hangar.png and falcon.png. The world then saved and the client exited.

Two later rendering adjustments moved the servicing drone behind the camera and enabled construction outlines for Overseer. Those adjustments have not been visually retested. The original status and selection captures predate some UI changes. No individual screenshot proves all behaviors in a requirement row.

## Production and packaged archive checkpoint

All 21 required GameTests passed in four runs. The development classpath runs are logged in gametest-base.log and gametest-addons.log. The independent archive runs are in installed-base.log and installed-addons.log. Both used the same built archive with SHA-256 bc23e2ad1a9c401d03b290577a545f8917604218b942f2fbcc4d27921752becb. The launcher excluded the project class and resource directories and loaded the archive from its test mods directory. This remains a NeoForge development test harness.

The Orders screen showed three queued designs during active Arachnid manufacture, inspection and parallel settings and two extra arms (orders.png). A subsequent Strider assembly was recorded directly from the game at 854 × 480 with the HUD hidden (strider-assembly.mp4). The clip is silent. Its initial frames follow the controller interaction. Materials for this live test came from creative commands. The paired factory test used two powered gantries and checked separate serials, speed boost, export rejection and repair.

## Milestone 4 packaged release checkpoint

This checkpoint was recorded on 23 December 2026 from `grok/m4-assets-release-verification` after M1A–M3. Java 21 ran the five required commands, then the README add-on GameTest profile and a second packaged add-on run. Every required GameTest suite discovered 39 tests and reported `All 39 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 432 localization keys |
| `./gradlew runGameTestServer` | 39 tests, all passed. Log: evidence/gametest-base.log |
| `./gradlew runPackagedTests` | 39 tests, all passed. Archive loaded from build/installed-base/mods. Log: evidence/installed-base.log |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 39 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded. Log: evidence/installed-addons.log |

The same archive was also exercised with `./gradlew runGameTestServer -PwithTools -PwithFlight` (evidence/gametest-addons.log) and a second packaged add-on run. Both reported 39/39. Archive SHA-256: `5fb0e39f64eedf6dbf5fe063dcf4b148473c3adffbf7640b7898effc358e7118`.

The matrix now has 482 rows: 0 Verified, 381 Partial, 101 Unverified, 0 Open. No row is marked Verified because live graphical-client review, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

Audit repairs in this checkpoint: `tools/bills.py` now reads `c:` tag ingredients, the maintenance bay has a Ponder storyboard, `recipe-maintenance` is in the matrix, and the resource audit checks those keys. A roll cooldown treated an unset timestamp as active during the first 25 world ticks; Control now ignores a zero timestamp so the first airborne roll can spend 180 FE.

The add-on logs still include the historical Sable warning `Unknown block: copycats:copycat_catwalk`, missing wdutils access-transformer metadata and Copycats mixin discards. Those messages did not fail GameTest. Live client flight, Ponder playback, GUI scales, two-client consent and the supplied pack export were not run in this environment.

## Audit-fix packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `grok/fix-codex-audit-bugs` after the independent audit of `634d8c2`. Java 21 ran the five required commands. Every required GameTest suite discovered 43 tests and reported `All 43 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 43 tests, all passed. Log: evidence/gametest-base.log |
| `./gradlew runPackagedTests` | 43 tests, all passed. Archive loaded from build/installed-base/mods. Log: evidence/installed-base.log |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 43 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded. Log: evidence/installed-addons.log |

The same archive was also exercised with `./gradlew runGameTestServer -PwithTools -PwithFlight` (evidence/gametest-addons.log). It reported 43/43. Archive SHA-256: `1ee2934457736151139328f2cebd1d31ba7dcfcb598dda75b71a5af561428d97`. Archive size: 1,338,174 bytes.

The four new GameTests cover a second relocation request after approval, Fabricator logout refund idempotence, shaped recipes with empty grid cells, and recipe leftover containers. Consent approval is bound to the approved actor UUID. Fabricator cancel, logout and death close the Ledger reservation before reconcile. Empty crafting cells are omitted from `fabHold`. Ledger SavedData is flushed when a critical transaction opens or closes. Unworn owners can accept, deny or override consent from J and the new consent keys. Motion memories are forgotten on disconnect, entity removal and client level unload.

Live client review of the unworn consent screen, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

## Round-2 audit packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `grok/fix-codex-round2-bugs` after the expanded adversarial re-test of `67dd0f5`. Java 21 ran the five required commands. Every required GameTest suite discovered 48 tests and reported `All 48 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 48 tests, all passed. Log: evidence/gametest-base.log |
| `./gradlew runPackagedTests` | 48 tests, all passed. Archive loaded from build/installed-base/mods. Log: evidence/installed-base.log |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 48 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded. Log: evidence/installed-addons.log |

The same archive was also exercised with `./gradlew runGameTestServer -PwithTools -PwithFlight` (evidence/gametest-addons.log). It reported 48/48. Archive SHA-256: `3799be020e09fa7e169bb9a4d3fa31f09cc11d16238d5c950a45505d8d1b3646`. Archive size: 1,342,179 bytes.

The five new GameTests cover a second-frame relocation denial that must leave the first approval intact, competing rescue offers, recovery beside an uninitialized spare suit, Fabricator logout while the suit is in the offhand, and death-drop vaulting of a busy Fabricator suit. Pending consent is stored separately from approved relocation and rescue state. Denial clears only the pending request. Recovery scans worn armor, main inventory and offhand. Death recovery refunds a dropped Fabricator job before vaulting, and respawn retrieves vaulted suits before ledger reconciliation. Factory and remote dispatch open the Ledger transaction before consuming inputs or equipping a suit. Motion memories use a concurrent map.

Live client review of consent, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

## Round-3 audit packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `cursor/fix-round3-audit-bugs-27ed` after the independent Codex CLI re-test of `d48129f`. Java 21 ran the five required commands. Every required GameTest suite discovered 54 tests and reported `All 54 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 54 tests, all passed. Log: evidence/gametest-base.log |
| `./gradlew runPackagedTests` | 54 tests, all passed. Archive loaded from build/installed-base/mods. Log: evidence/installed-base.log |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 54 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded. Log: evidence/installed-addons.log |

Archive SHA-256: `ff06fb5b332c7d05d194cd185a541d0f1128f10a87bdb373fc8ce488bf5ff485`. Archive size: 1,354,135 bytes.

The six new GameTests cover replacement-player death refunds, interrupted dock journal replay, competing relocation and rescue prompts, foreign Fabricator carriers, ender-chest Fabricator jobs, and unconsumed reservation replay. Death recovery vaults Fabricator refunds for the replacement player. Interrupted suit transfers restore a copy only when the serial is gone from players, ender chests, loaded docks, lockers and hangars. Consent rejects a second pending prompt. Fabricator refunds stay with the job owner. Busy suits in ender chests or other loaded stores keep their journal entries. Ledger flush failures are logged.

Live client review of consent, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

## Round-4 audit packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `cursor/round4-bugfixes-4412` after the independent Codex CLI re-test of `078d4ec`. Java 21 ran the five required commands. Every required GameTest suite discovered 59 tests and reported `All 59 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 59 tests, all passed |
| `./gradlew runPackagedTests` | 59 tests, all passed. Archive loaded from build/installed-base/mods |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 59 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded |

Archive SHA-256: `4954d9fda6228f61eeb0ba60d44dfb31e7bc55d3b5f7e0bc3a0e42618ea2c5c7`. Archive size: 1,362,983 bytes.

The five new GameTests cover unloaded remote docks, automated dock export during a pending transfer, another player's recovery vault, busy Fabricator suits stored in unscanned containers, and foreign legacy Fabricator jobs. Unloaded source docks keep transfer journals pending. Automation extraction cancels the matching transfer. Recovery serial scans cover every vault. Active Fabricator reservations stay pending when the suit is stored outside scanned containers. Legacy refunds require job ownership and prefer an exact `fabTx` match. Repeated identical consent requests keep the original expiry. `reconcileAll` no longer applies online players twice.

Live client review of consent, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

## Round-5 audit packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `cursor/round5-audit-fixes-0ac2` after the independent Codex CLI re-test of `340ccb3`. Java 21 ran the five required commands. Every required GameTest suite discovered 66 tests and reported `All 66 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 66 tests, all passed |
| `./gradlew runPackagedTests` | 66 tests, all passed. Archive loaded from build/installed-base/mods |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 66 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded |

Archive SHA-256: `2468516501f0c0ca8cc1154157e9deba86fa5459e6029599a22a27b4824262ac`. Archive size: 1,369,551 bytes.

The seven new GameTests cover reused dock slots, controller break drops, controller and locker menu extraction, nested recovery claims, and same-owner legacy Fabricator jobs. Source-transfer cancellation matches serials when both records have one. Dock and locker inventories cancel journals after menu, automation, or break removal, including in-place shift-click mutations. SuitStores inspects Foundry suitcase `packed` NBT. Recovery claims use the full nested serial scan. Active keyed Fabricator reservations ignore same-owner legacy suits. Login and respawn retrieve and reconcile once. Serial and transaction scans walk each online player once.

Live client review of consent, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

## Round-6 audit packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `cursor/round6-audit-fixes-8b15` after the independent Codex CLI re-test of `87d00d2`. Java 21 ran the five required commands. Every required GameTest suite discovered 72 tests and reported `All 72 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 72 tests, all passed |
| `./gradlew runPackagedTests` | 72 tests, all passed. Archive loaded from build/installed-base/mods |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 72 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded |

Archive SHA-256: `e3ecb81102257185006ac069fda7637e29173f6faf9e1720ad34db918be26ee7`. Archive size: 1,374,134 bytes.

The six new GameTests cover dock and locker transfer retries that supersede older pending journals, an unloaded locker retry after login, Omni outer-shell recovery, stale vault delivery, and unrelated `packed` NBT. Committing a transfer journal also removes other pending transfer records for the same serial. SuitStores inspects Omni `outer` compounds and only reads `packed` data from Foundry suitcases. Recovery drops a vault entry when that serial already exists outside the vault.

Live client review of consent, two networked clients and the exact Gears & Footsteps pack export remain outstanding.

## Round-7 audit packaged checkpoint

This checkpoint was recorded on 23 December 2026 from `cursor/round7-audit-fixes-95b7` after the independent Codex CLI re-test of `df5d2a1`. Java 21 ran the five required commands. Every required GameTest suite discovered 80 tests and reported `All 80 required tests passed`.

| Command | Result |
|---|---|
| `./gradlew build` | BUILD SUCCESSFUL |
| `python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar` | 11 service lessons, 482 acceptance records, packaged resources match, 60 recipes, 30 rigs, 435 localization keys |
| `./gradlew runGameTestServer` | 80 tests, all passed |
| `./gradlew runPackagedTests` | 80 tests, all passed. Archive loaded from build/installed-base/mods |
| `./gradlew runPackagedTests -PwithTools -PwithFlight` | 80 tests, all passed. JEI, Jade, CC: Tweaked and Sable loaded |

Archive SHA-256: `3e784d9c0ab43e02395f247359403e92a12c3c91cae85ade02c8123b68967029`. Archive size: 1,381,338 bytes.

The eight new GameTests cover two-suit locker retries, fresh uninitialized locker takes, serial-less versus serialized journal matching, legacy suit-stack serials, vaulted Omni outer shells, dropped suitcases, chest-stored suitcases, and unrelated `serial` tags. Locker swaps journal both involved serials. Fresh suits receive a serial before the transfer payload is written. Serial-less commits and cancels no longer erase serialized journals. Recovery inspects nested vault stacks. SuitStores scans loaded dropped items and vanilla containers without loading chunks. `FoundryApi.serial` reads identities only from Foundry suits.

Live client review of consent, two networked clients and the exact Gears & Footsteps pack export remain outstanding.
