# 0.1.0-dev

First development snapshot for NeoForge 1.21.1.

* Added a Create-powered gantry, material routing, research, queued and parallel processing, repair, docking and equipment transfer.
* Added a shared 30-entry catalog, modular rig and paint data, case storage, rear entry and server-controlled activation. Added one transformable Omni core and a shell dispatch path with separate reserve and hull data.
* Added a radial menu, editor, HUD, surface survey, eight waypoint slots, limited autopilot and optional UI integrations. Added original generated geometry, sounds, crafting recipes, advancements and shared Ponder lessons.
* Added GameTests, a resource audit, a feature matrix and captured client evidence.
* Corrected a Jade shutdown error, controller input validation and stale menu handling. Added emergency ejection for shells whose home controller is gone.

This snapshot is incomplete. Review docs/requirements.csv and docs/TESTING.md before evaluating individual features. World format compatibility with future changes is unproven.

## Facility revision

* Added four-slot lockers, powered display stands, charging transmitters, timed course controls and inspection screens.
* Added core exchange, equipment finishes, a research tree, drone job controls, flight modes, optic controls and blueprint outlines.
* Added eleven service storyboards and an automated bill-of-materials export. Extended the server suite to twenty-one tests.
* Added a maintenance bay, a workbench recovery screen, and Ponder lessons for gantry equip, modules, docking and contraptions.
* Added client motion cues for the remaining MOTION rows, then Sentinel/Aegis barriers, Wraith/Overseer stealth and survival, Architect 5×5×5 placement and Arachnid foot-contact climbing.
* Added Titan walker physics and safer contraption docking, Fabricator mobile production, and Omni detachable piece dispatch with recall.
* Added rescue consent, UUID ownership isolation, station contention claims, a crash-safe transaction journal, and optional JEI/CC/Jade/pack guards.
* Milestone 4 audited packaged resources, repaired tag-based bill export, added the maintenance-bay Ponder lesson, recorded 482 matrix rows with 0 Open, and verified 39 GameTests on the base and `-PwithTools -PwithFlight` packaged profiles.
* Bound relocation and rescue consent to the approved actor UUID, closed Fabricator Ledger reservations on cancel/logout/death, skipped empty shaped-grid cells when journaling reserved inputs, returned recipe leftover containers, flushed Ledger SavedData on critical transactions, allowed unworn owners to answer consent, and forgot Motion memories on disconnect. Extended the suite to 43 GameTests.
* Separated pending consent from approved relocation and rescue state, recovered Fabricator jobs from armor, inventory and offhand, refunded death-dropped Fabricator suits before vaulting, guarded uninitialized spare-suit serial reads, journaled Factory and Dispatch mutations before they happen, and stored Motion memories in a concurrent map. Extended the suite to 48 GameTests.
* Vaulted Fabricator death refunds for the replacement player, stopped interrupted dock transfers from duplicating suits, kept competing consent prompts from overwriting each other, bound Fabricator refunds to the job owner, recovered busy suits from ender chests and loaded stores, and logged Ledger flush failures. Extended the suite to 54 GameTests.
* Kept unloaded remote dock transfers pending, cancelled dock transfers after legitimate automation export, scanned every recovery vault for serials, preserved active Fabricator reservations while suits sit in unscanned containers, and refused to clear foreign legacy Fabricator jobs. Extended the suite to 59 GameTests.
* Matched cancelled source transfers by serial when both records have one, cancelled journals when docks break or menus extract suits, scanned Foundry suitcases for nested serials, restored recovery claims only after a full nested scan, and kept active Fabricator reservations from closing on a same-owner legacy suit. Extended the suite to 66 GameTests.
* Closed superseded pending transfer journals when a later dock or locker retry commits, scanned Omni `outer` shells during recovery, dropped stale vault deliveries when the serial already exists, and ignored `packed` NBT on items that are not Foundry suitcases. Extended the suite to 72 GameTests.
* Recorded both locker-swap serials, initialized fresh suits before journaling, refused serial-less journals from cancelling serialized ones, scanned nested vault stacks plus loaded chests and dropped items, read legacy suit-stack serials when superseding, and ignored `serial` tags on items that are not Foundry suits. Extended the suite to 80 GameTests.
