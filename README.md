# Create: Foundry

**Development build 0.1.0-dev for Minecraft Java 1.21.1. Use a disposable instance.** This build exercises the manufacturing and deployment loop. It does not meet the requested complete-release acceptance criteria. See [the matrix](docs/requirements.csv) for missing features, evidence and known gaps.

## Install in a copy

1. Duplicate your launcher profile and back up saves separately. Start a fresh world. For a standalone profile select Java 21, Minecraft 1.21.1 and NeoForge 21.1.268.
2. Install the official NeoForge Create 6.0.10 release (Modrinth version UjX6dr61). It includes the matching Ponder, Flywheel and Registrate libraries. Avoid installing duplicate copies.
3. Place the provided create_foundry development JAR in the copied profile's mods directory. For LAN or dedicated play install matching versions on each side. Dedicated two-person gameplay has not been validated.
4. The test profile in [the report](docs/TESTING.md) is provisional. Compare your actual exported manifest before enabling additional mods. Never downgrade an existing world to match these versions.

## First build

In creative, search the **Create: Foundry** tab. In survival, find the gantry recipe in JEI. Hold W over the controller or a frame to open Ponder. Search JEI for the part names in the recipe chart below.

Build along the world axes. Use F3 to read coordinates. The controller is origin (0,0,0). Each character below represents a block at controller height. North is up.

```text
          B        component bin
        — G —      shaft / gantry / shaft
        P S P      frame posts / platform
```

* Place the bin one north and the platform one south. Stack three posts high on each side of the platform, starting at its height. Cap each column with an assembly arm. For legendary production install the upgrade between the arms.
* Connect Create rotation on either east or west face. The controller has an impact of 8 SU per RPM. A 16 RPM motor needs about 38 seconds per job when the structure and supply are valid. Insert into the controller via automation or its nine input slots. The decorative bin is a required structure block. The actual storage lives in the controller.
* The first pilot opening the controller claims it. Select a design with the arrows. Research consumes one specialty module and one circuit, or four circuits for a legendary design. Research all 22 regular designs to unlock the Omni-Suit. Creative pilots can use Prototype to skip materials.
* Supply the displayed quantities and press **Build**. Inputs are checked again before consumption at completion. Missing inputs and stopped rotation pause progress. Cancel resets the job. Repeat or a redstone signal queues another job when the output clears. Export grants automated output extraction and peripheral start permission.
* **Equip** requires an empty chest slot, rotation and standing on the platform. Alternatively take the output, place it in clear space, right-click to open the rear, then walk straight in from behind within ten seconds. Sneak-interact to take the frame back. **Dock** deposits a worn frame in the controller. Rotation charges the output and consumes spare plates for repairs. **Salvage** dismantles it immediately for partial base materials.

## Controls and equipment

| Default | Action |
|---|---|
| Hold G | Command wheel. Point at an icon and release, or click. Tab changes the Omni page. |
| J | Editor, diagnostics, toggles, rescue and exit. Drag to turn the preview. Scroll to zoom. Without a worn frame, J opens Accept, Deny and Override for a pending consent request. |
| Semicolon | Toggle the drive. Rebind under Controls → Create: Foundry. |
| Shift | Controlled descent with flight, or release wall grip. |
| F5 | Minecraft camera cycle. |

The 22 forms start at Arachnid at twelve o'clock, proceeding clockwise in the order of the chart below. Each manual change spends 100 energy. Use the Omni item in air with an empty chest slot to deploy it. A worn core can call one linked outer shell. Put the shell in a completed upgraded gantry, wear the core, and choose **Link shell**. Keep the controller chunk loaded and the same dimension accessible. Clear a 3×4×3 area before summoning. Open the Shells tab and select a stored shell. **Return** requires the output to be empty. Use Eject to recover a shell if the controller disappears.

* Hold a donor frame in the offhand and choose **Exchange** to swap the selected section. Part identity affects geometry, mass and damage reduction. The drive belongs to the base chassis. Paint cycles tints. Store and Recall apply the finish and selected toggles for the current form.
* **Adapt** switches an Omni-Suit to Manta in water. **Set home** records one destination. **Autopilot** steers a powered flight form toward that destination and stops at obstacles. Wraith camo toggles a separate tinted mode. Server settings control full cloak and drain.
* **Rescue** offers transport to the closest visible player. The recipient accepts by sneaking and interacting with the inviting pilot within 15 seconds. Relocation approval stays bound to the approved actor. An owner whose frame is on a stand can still Accept, Deny or Override with J or the consent keys. Test locally before multiplayer use.
* Use a case while wearing a traditional frame to stow it, then use it on clear ground to place the frame. Sneak-use an empty case on a controller to link or unlink it. In air a linked case transfers gear between the owner and an idle powered gantry.
* Sneak-use a blueprint or firmware card in air to save paint or movement toggles. Use normally to restore. Sneak-use a blueprint against a block to scan nearby solid building materials. Architect scans 5 × 5 × 5; other frames scan 3 × 3 × 3. Put the plan in the offhand, look at the target, activate and supply matching material from the hand or inventory. Sneak to place.
* Portable Foundry opens a crafting grid. Sneak-use it with a plate to service the worn frame. Activate Atlas to access cargo. Use the Cell action with a crafted cell in inventory to charge. A charging pad beside a powered owned controller supplies energy while standing on it.
* Place a Create seat next to the hangar block before assembling a moving contraption. The moving-hangar handler seats a suited owner on an empty adjacent seat and can dismount to a clear landing. Optional Sable is detected at runtime and is not required. Live airship physics still need a client ride.
* Titan walks as a server-side frame: stance checks, one-block step-up, collision clamps, energy and heat. Fabricator Produce crafts the held result from inventory after recipe, capacity, energy, heat and cooldown checks. An Omni core can Detach a selected section, station it, and Recall it without changing serial or finish.
* CC: Tweaked can wrap a controller as `foundry_gantry`. Methods are `getRPM()`, `getProgress()`, `getDesign()`, `getFault()` and `start()`. The latter requires explicit export permission.

## Production chart

Press an iron sheet into plating. Deploy a brass sheet onto the result for reinforced plating. Make joints and circuits, and take joints through two cycles of cogwheel, copper sheet, electron tube and pressing for servos. Combine a copper backtank with cells, circuits and brass sheets to craft a core. Mechanically craft frames with plating, joints, a brass casing and reinforced plates. Mix brass, amethyst, netherite scrap, redstone and zinc under heat for nano-alloy. Endgame modules combine nano-alloy, reinforced plates, servos, circuits, precision mechanisms, cores and a specialty material via mechanical crafting.

The exact grids are in the generated [recipe files](src/main/resources/data/create_foundry/recipe). The following default bills exclude research and server multipliers. Columns give counts for frames, cores, servos, reinforced plates, specialty modules, cooling and nano-alloy, in that order.


| Design | Module | Specialty material | Bill |
|---|---|---|---|
| ARACHNID | leg assembly | spider eye | 1 / 1 / 2 / 3 / 4 / 1 / 0 |
| COLOSSUS | impact ram | iron block | 1 / 1 / 2 / 5 / 1 / 1 / 0 |
| STRIDER | hock joint | rabbit foot | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| WRAITH | optical array | tinted glass | 1 / 1 / 2 / 2 / 2 / 1 / 0 |
| MANTA | pump | prismarine shard | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| FALCON | wing | phantom membrane | 1 / 1 / 2 / 2 / 2 / 1 / 0 |
| MOLE | drill | diamond | 1 / 1 / 2 / 4 / 1 / 1 / 0 |
| ATLAS | cargo rack | barrel | 1 / 1 / 2 / 4 / 1 / 1 / 0 |
| GECKO | grip pad | slime ball | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| ENGINEER | manipulator | piston | 1 / 1 / 2 / 3 / 1 / 1 / 0 |
| INFERNO | heat shield | magma cream | 1 / 1 / 2 / 3 / 1 / 1 / 0 |
| GLACIER | skate | packed ice | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| TETHER | cable reel | chain | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| RAILRUNNER | roller | powered rail | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| SENTINEL | emitter | shield | 1 / 1 / 2 / 4 / 1 / 1 / 0 |
| HARVESTER | reaper | iron hoe | 1 / 1 / 2 / 3 / 1 / 1 / 0 |
| SPECTER | phase coil | ender pearl | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| NIMBUS | lift chamber | breeze rod | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| PATHFINDER | surveyor | compass | 1 / 1 / 2 / 2 / 1 / 1 / 0 |
| RELAY | conduit | lightning rod | 1 / 1 / 2 / 3 / 1 / 1 / 0 |
| SALVAGER | retriever | hopper | 1 / 1 / 2 / 3 / 1 / 1 / 0 |
| TITAN | walker drive | heavy core | 1 / 1 / 2 / 6 / 1 / 1 / 0 |
| OMNI | nano core | netherite ingot | 2 / 2 / 4 / 2 / 1 / 2 / 4 |
| ARCHITECT | projector | scaffolding | 4 / 4 / 8 / 6 / 6 / 4 / 8 |
| LEVIATHAN | ballast | heart of the sea | 4 / 4 / 8 / 7 / 6 / 4 / 8 |
| CELESTIAL | ion wing | elytra | 4 / 4 / 8 / 5 / 6 / 4 / 8 |
| VOIDWALKER | portal drive | ender eye | 4 / 4 / 8 / 5 / 6 / 4 / 8 |
| FABRICATOR | micro factory | crafter | 4 / 4 / 8 / 6 / 6 / 4 / 8 |
| OVERSEER | uplink | observer | 4 / 4 / 8 / 5 / 6 / 4 / 8 |
| AEGIS | bulwark | nether star | 4 / 4 / 8 / 8 / 6 / 4 / 8 |

## Navigation and recovery

In the editor choose **Map**. North is up. Use the plus and minus buttons to change the survey width from 40 to 320 blocks. Blue indicates surface fluid, darker teal marks lower elevations, and blank cells are outside the loaded area. Numbered marks appear for saved destinations in view. Select Home or WP 1–7 and record the current position. Recording replaces the old point and selects the new one. **Navigate** selects an existing point. **Erase** removes a point and disables guidance if it targeted that point. A beacon sets Home. The steering system needs a powered flight form and clear line of travel within the same dimension. It does not route around obstacles. Voidwalker uses the selected point on activation, subject to loaded destination, clearance and reserve checks. Same-world travel costs 1,000 FE and a dimension change costs 5,000 FE. Dimension travel needs independent validation.

While a shell is active, **Eject** releases it to an empty inventory slot. Use **Return** to move the shell to its original dock. The core and outer shell store separate armor condition and paint. On death the vault attempts to recover owned, serialized frames from player drops. Respawning and logging in try retrieval automatically. With a full inventory, free space and interact with a Foundry workbench. This does not protect arbitrary nested items, dropped cases, or interrupted disk writes.

With a scanned plan in the offhand, Engineer can also place blocks using its own charge and Leviathan can assist underwater. Activate with the blueprint already held. The placement check runs against the hand item and reachable, empty cells. The preview uses particles and wireframe outlines. Block entities and orientation are outside the scanner's current format.

## Settings and input

Use Mods → Create: Foundry → Config for the NeoForge configuration screen. The client options include reduced motion, visor rain, visibility, panel offsets as percentages, opacity, scale and the distance for simplified models. The HUD button also toggles visibility during the session. On a slower computer try reduced motion and 16 blocks of detail. Arrow keys cycle through the radial menu, Enter confirms and Tab switches pages. The editor’s Wheel button avoids holding a key. Menu clicks and direct actions are subject to server cooldowns during assembly.

Server options in the generated `create_foundry-server.toml` control energyMultiplier (0–20), cooling (1–100), componentMultiplier (1–8), unlimitedCloak, allowCloak and allowAutomatedMining. Multipliers affect continuous usage or the gantry bill. The JEI notes and chart use base costs. Reserve a disposable world for balance experiments. A frame must be active for most movement and environmental effects.

## Build and test

Use a JDK 21 installation and the included Gradle 9.2.1 wrapper. Initial dependency resolution and client asset downloads require network access. On Windows use gradlew.bat. Generated art and data are already tracked.

```sh
./gradlew build
python3 tools/audit.py build/libs/create_foundry-1.21.1-0.1.0-dev.jar
./gradlew runGameTestServer
./gradlew runGameTestServer -PwithTools -PwithFlight
./gradlew runClient -PwithTools -PwithFlight
```

Omit both properties for a Create-only runtime. The client uses the project’s `run` directory. Use separate project copies when switching a client world between profiles. The build writes the mod to `build/libs`. Run the GameTest tasks explicitly because the default build has no JUnit suite.

In a disposable world, player operators with permission level 2 can issue `/foundry research` to grant research. In creative mode use `/foundry prototype omni` or another lowercase catalog ID with an empty inventory slot. For an equipped frame, `/foundry energy 500`, `/foundry heat 95`, `/foundry integrity 50` and `/foundry form 3` exercise depletion, heat, hull and transformation. Valid ranges are 0–64,000 energy capped by the base frame, 0–100 heat or integrity, and 0–21 for Omni forms. Do not use these commands to measure survival costs.

### Troubleshooting

* If the gantry is idle, check the axis, post heights, number of inputs, available stress and output slot. Only the owner may change its controls. For a shell, check the crown upgrade.
* If the wheel fails to open, check for key conflicts in Controls and confirm a frame is in the chest slot. Wait for deployment to finish. Close container screens before toggling systems.
* If a return fails, visit the original dimension, load the controller and clear its output. Eject is available if the station was removed.
* If a third-party add-on fails at startup, keep the test save separate and reproduce against the baseline profile first. See [test evidence and limitations](docs/TESTING.md), [architecture and extension points](docs/ARCHITECTURE.md) and [asset credits](CREDITS.md).


## Service equipment

* **Gantry research** — Open Tree to inspect all 22 frames, the Omni prerequisite and seven shell unlocks. Select a design with its icon or arrow keys. Put its research bill in the controller, then choose Research or press Enter. Esc returns to assembly. Green underlines indicate unlocked designs.
* **Locker** — Right-click to claim. Shift-click or drag complete frames to the four bays. Swap exchanges a stored regular frame or core with the pilot's chest slot. Store outer shells as items after ejection. The locker cannot equip an outer shell directly.
* **Hangar** — Open the hangar block and choose Display to move a physical frame from your chest to a mannequin. Use Pose, Light, Retrieve or Open rear hatch. Entry still requires alignment from the back. An adjacent horizontal controller under rotation provides power and consumes plates for damage. The controller and hangar must share an owner.
* **Transmitter** — Place next to an owned powered controller. Enable it, adjust the radius from 2 to 12 blocks and select private or shared charging. A redstone signal cuts power. The readout shows twice the delivered half-second amount. The shared budget is 8 FE per RPM each half second, capped at 256 RPM.
* **Trial gate** — Prepare a clear lane, vertical climbing wall, pool or obstacle course. Facing along the lane, use the gate to set mode, checkpoint count (2–10) and spacing (2–6 blocks). Begin starts a three-minute run. The gate projects checkpoints into existing terrain and checks whether the pilot is airborne, pressing against a wall or submerged where required. The wall must be within reach of the checkpoint column one block forward from the gate. Cancel at the same gate. Terrain construction is manual.
* **Maintenance bay** — Place the bay beside your owned gantry and connect rotation. Wear the frame, then Repair, Charge, Clean, Paint or Refit. Arrow keys change the selected section. Plates come from your inventory or the adjacent controller.
* **Recovery** — Use a Foundry workbench to open the vault screen. Recover one frame or all stored frames, then Craft to open the workbench grid. Respawn and login still retrieve automatically when a slot is free.
* **Fitting** — Select a section under J and open Finish. Apply a badge and a digit. Use a named name tag in the offhand to label the section. The label is stored in the editor, with a maximum of 16 Latin letters, digits, spaces or simple punctuation. The rig displays the badge and digit. The blueprint and per-form recall include those details.
* **Core exchange** — Switch the drive off and eject any outer shell. Hold one unmodified replacement core in your offhand and click Fit core. The existing core goes into that hand. Charge stays in the frame. Discharge first if the incoming capacity is lower than the current charge.

| Core | Capacity | Continuous use | Charging |
|---|---:|---:|---:|
| Standard | 100% | 100% | 100% |
| Flux | 150% | 120% | 65% |
| Cycle | 80% | 70% | 140% |

The outer shell uses its own reserve. The core modifiers apply to the inner frame. Use JEI for exact grid arrangements of both replacements and each facility.

### Flight and utility controls

For Falcon, Nimbus and Celestial, J → Flight cycles cruise, hover and glide. Hover descends with sneak and rises while sprinting. Glide converts downward pitch to speed. Roll costs 180 FE and needs side clearance and active airborne drive. Under Controls, bind Cycle flight mode, Airborne roll and Hold for visor zoom. These three are initially unbound to reduce conflicts. Enable Visor for block readouts and zoom.

When wearing Overseer, choose Drones under J. Assign each of the three units independently. Power controls all drones. Recall all withdraws them and sets each assignment to Recall. Give them new jobs before powering up. The panel shows orders, available plates and shell charge. Retrieve attracts loose items. Repair consumes a plate to restore hull and section condition. Mine targets nearby pickaxe-mineable blocks while crouching with suitable tools. Build uses the same scanned plan and material controls as Architect. Deliver transfers one held item per operation to your own gantry when you aim and crouch. Mining, repair and successful delivery each cost 75 reserve energy, with construction costing 30 per placement. Test all world-changing functions in a disposable world.

### Additional recipes

All of these are shaped grid recipes. Spaces represent empty cells. Read each pattern from top to bottom with slashes separating rows.

| Output | Pattern | A | B | C | D |
|---|---|---|---|---|---|
| Flux core | ABA/CDC/ABA | Cell | Brass sheet | Precision mechanism | Core |
| Cycle core | ABA/CDC/ABA | Cooling | Copper sheet | Electron tube | Core |
| Locker | ABA/CDC/ABA | Plate | Joint | Brass sheet | Chest |
| Trial gate | ABA/CDC/ABA | Plate | Electron tube | Circuit | Target |
| Transmitter | ` A /BCB/DDD` | Lightning rod | Electron tube | Core | Brass sheet |
| Maintenance bay | ABA/CDC/ABA | Plate | Circuit | Brass sheet | Anvil |

For chassis-specific operation and limitations, see the [field guide](docs/FIELD-GUIDE.md).

[All 60 recipe layouts](docs/RECIPES.md) and the [materials spreadsheet](docs/materials.csv) are generated from the recipe files with `python3 tools/bills.py`. The spreadsheet lists the total Minecraft and Create items for each individual research action, build or utility at default cost. Quantities round up to whole batches and reuse spare parts within one row. Separate rows each assume an empty stockroom. Add the research entries for prerequisite frames separately. Producing Create inputs or running machines may require additional fuel, tools and infrastructure.

## Production orders

Use **Orders** in the gantry to queue up to eight waiting designs in addition to an active job. Arrows browse designs, Enter appends an unlocked design, Backspace removes the newest waiting order and Rotate sends the oldest to the back. Cancel job stops active production and repeat. Remove waiting orders separately. The machine can reserve an order before all its ingredients have arrived. Each job consumes a full bill only when complete.

Place up to two extra assembly arms directly north of the top arms, at (−1, 3, 0) and (1, 3, 0) relative to the gantry. Each adds 25% work per revolution. For parallel builds, put another complete controller exactly four blocks east or west. Claim both with the same pilot. Supply both independently, connect rotation and enable Parallel on both. Idle linked controllers with a complete bill and empty output can pick up surplus work. The research rights of the originating owner apply.

Enable Inspection to withhold automated exports until the item has a valid serial, the expected owner, full energy, no section wear, 100% hull, no attached shell and temperature at or below 50. Rotation powers cooldown and recharge. Supply plates for repairs. Manual retrieval is available throughout. Enable Export separately for belt or funnel pickup.

### Verify the packaged mod

```sh
./gradlew runPackagedTests
./gradlew runPackagedTests -PwithTools -PwithFlight
```

These targets place the built JAR in a dedicated test mods folder under build/installed-base or build/installed-addons. The launcher uses the NeoForge development runtime and explicitly excludes the Foundry class and resource directories. Check the mod list and the test count in the log. Running these in new project copies prevents unrelated world or mod changes from affecting the test. The source archive includes the existing generated assets. To build a new local development distribution from a clean Git checkout, run the build and tests, then `python3 tools/distribute.py ../distribution`. The packaging tool requires Git history and packages the evidence already committed to that revision. It does not generate new evidence.

The round-4 audit checkpoint recorded a Java 21 packaged verification of this tree: `./gradlew build`, the resource audit, `./gradlew runGameTestServer`, `./gradlew runPackagedTests` and `./gradlew runPackagedTests -PwithTools -PwithFlight` all succeeded. Each GameTest profile discovered 59 tests and reported `All 59 required tests passed`. The archive SHA-256 was `4954d9fda6228f61eeb0ba60d44dfb31e7bc55d3b5f7e0bc3a0e42618ea2c5c7` (1,362,983 bytes). The matrix contains 482 rows: 381 Partial, 101 Unverified, 0 Open and 0 Verified. Live client review, two-client multiplayer and the exact Gears & Footsteps pack export remain outstanding. See [the validation report](docs/TESTING.md).

See [contributing](CONTRIBUTING.md) for parallel development and review. The [assembly recording](evidence/strider-assembly.mp4) and [orders screen](evidence/orders.png) show the development build in Minecraft.

Hosted in [Create-Foundations](https://github.com/Ty543/Create-Foundations).
