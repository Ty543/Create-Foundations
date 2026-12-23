import csv
from pathlib import Path
forms=[s.split('\t') for s in Path('design/forms.tsv').read_text().splitlines()]
rows=[]
def row(key,goal,source='',evidence='',limit=''):
    rows.append([key,goal,'Partial' if source and evidence else 'Unverified' if source else 'Open',source or '—',evidence or 'No runtime evidence',limit or 'Full requested behavior requires implementation and acceptance testing'])
game='evidence/installed-addons.log'
for j,(name,color,mass,armor,module,item,hint) in enumerate(forms):
    ref='evidence/forms/'+str(j)+'.png' if j<22 else 'fleet_done.png' if j==28 else 'aegis-updated.png' if j==29 else game
    note=['Foot contact solver, wall climb and server collision clamp. Live traversal capture pending','Resistance and knockback code','Boost effects and launch','Cloak targeting suppression, camo visibility, break cooldown and drain. Multiplayer fade pending','Air, conduit and thrust. No dynamic light','Thrust, glide, hover, lateral roll. Real client flight validation pending','Tunnel and ore polling. No automated tool selection','Three-row storage. Expansion pending','Collision adhesion. Orientation pending','Haste and plan placement. Contraption repair pending','Fire resistance','Ice boost and freeze clearing','Anchor pull and cable line. Swing physics need testing','Rail and path boost','Server barrier deploy, absorb, projectile intercept, energy, expiry. Live dome capture pending','Crop breaking and replanting. Planting empty farmland pending','Raycast and short shift','Pitch-controlled lift','Local depth report only','Proximity transfer for suits','Loose item attraction','Walker step-up, stance stability, energy/heat and contraption dismount. Live vehicle capture pending','Detachable pieces, station/collect, recall preserves serial, finish and owner. Live deploy capture pending','5x5x5 scan, inventory placement, bounds, rate and energy. Live preview capture pending','Cargo and propulsion. Underwater plan placement unverified','Flight, inertia and navigation. Hover tuning pending','Loaded waypoint travel. Dimension transit unverified','Server factory recipe, inputs, capacity, energy, heat, cooldown. Live production capture pending','Survival drone drain, heat, repair materials and resistance. Multiplayer pending','Aegis barrier plus reserve sharing. Live dome capture pending'][j]
    form_src='Catalog, Operations, Control, Field, Forms' if name in 'arachnid wraith sentinel architect overseer aegis'.split() else 'Catalog, Operations, Control, Field, Vehicles' if name=='titan' else 'Catalog, Operations, Control, Field, Pieces' if name=='omni' else 'Catalog, Operations, Control, Field, Factory' if name=='fabricator' else 'Catalog, Operations, Control, Field'
    form_ev={'arachnid':'installed-base.log arachnidFeet','wraith':'installed-base.log stealthSurvival','sentinel':'installed-base.log barriers','architect':'installed-base.log architectVolume','overseer':'installed-base.log stealthSurvival','aegis':'installed-base.log barriers','titan':'installed-base.log titanWalk movingDock','omni':'installed-base.log omniPieces','fabricator':'installed-base.log fabricatorMill'}.get(name,ref+' (selection or dispatch only)')
    row('FORM-'+name,hint,form_src,form_ev,note)
    for kind,src in [('model','design/models/'+name+'.geo.json'),('texture','textures/suit/'+name+'.png'),('rig','rigs/'+name+'.json'),('icon','textures/item/'+name+'.png')]:
        row(kind+'-'+name,'Inspect original '+kind+' at full detail and distance',src,'tools/audit.py; '+ref,'Shared procedural art. Coverage, independent visual identity and clipping require review')
    row('recipe-'+name,'Survival production with '+module,'recipe/'+module+'.json; Works',game,'Catalog loading and references tested. Full survival playthrough pending')
    row('ponder-'+name,'Demonstrate '+name+' abilities with correct timing and callouts','Tutorial; ponder/bay.nbt','evidence/ponder.png' if name=='aegis' else '','Shared assembly lesson. Unique ability demonstrations pending')
extra="""Display, charge and repair in a hangar|Works Depot|installed-addons.log|Requires adjacent powered owned controller for repair
Animate remote deployment|Dispatch Service||
Show helmet telemetry|Client|pilot.png|Additional alignment and scale tests pending
Autopilot to waypoints and base|Operations Control Survey|installed-base.log|Eight stored locations. Steering not flight-tested
Save and share suit plans|Service||Finish, digit and name
Emergency glide on power loss|Operations||Slow-fall effect
Indefinite cloak and adaptation|Operations Client Rig||Fade and multiplayer verification pending
Interchangeable core statistics|Power Control Works|flux.png installed-base.log|Three ratings. Advanced balance untested
Damage and restore individual sections|Operations Works Rig||Damage region selected randomly
Automate component production|tools/assets.py Works|assembly.png|Full automated belt line pending
Testing chamber and four configurable courses|Training Depot DepotScreen|trials.png course.png installed-base.log|Gate controller requires player-built terrain. Obstacle routing tested with teleportation
Status and low power warnings|Operations Client||No spoken status
First-person visor and entry|Client|pilot.png|Edge overlay and transition
Research prerequisites for every tier|Works Control|gantry.png|Mask-based research. Advanced branching pending
Paint finish and emissive controls|Control Dashboard Rig||Per-part tint cycle
Automatic charging and repair pads|Works Operations Service||Kinetic charging and controller maintenance
Dock on moving contraptions and airships|MovingDock Vehicles|installed-base.log movingDock|Requires adjacent Create seat. Live Sable/contraption ride pending
Swap modular backpacks|Control Rig||Exchange geometry on donor suit
Environmental modules for four hazards|Operations||Form effects only
Holographic structure map|Survey|map.png|Loaded terrain only. Structure detection pending
Recall to assigned storage|Dispatch Control|returned.png|Shell return observed. Case transfer covered by remote GameTest
Diagnostics for individual parts|Dashboard|forms/0.png|No consumption graph
Stabilized flight, cruise, hover and rolls|Operations Control Rig||Roll moves the frame and rotates the rig. Camera and skin alignment unverified
Distinct movement and deployment audio|tools/assets.py Operations||Shared synthesized sounds with pitch variation
Portable refitting and field repair|Service Control||Field plate repair and donor exchange
Rescue after explicit consent|Dispatch Consent Operations Control|FoundryTests.rescueConsent installed-base.log|Time-bounded request/accept/deny with owner override. Live two-client UI pending
Third-party chassis and attachment API|FoundryApi||Base-derived mechanics and offhand callback only
Automatic swimming and saved presets|Control Operations||Movement and paint subset
Reduce power use while idle|Operations||Economy halves drive cost
Visor, follow and cinematic cameras|Client||Vanilla third person. No cinematic camera
Program firmware presets|Service||Four toggles
Scan existing suits onto reusable plans|Service||Copies finish and badges
Store complete configurations in lockers|Depot DepotMenu|locker.png installed-base.log|Stores four frames with internal state. Does not store unrelated inventory
Parallel production, diagnostics and arm upgrades|Works Workshop Tooling|installed-base.log|One active job per controller and eight waiting. Separate stations run in parallel. Full belt trial pending
Deploy repair and supply drones|Field Fleet Control|fleet_start.png fleet_done.png delivery.png placed.png|Short-range operation verified. More complex tasks and routing untested
Weight impacts energy and mobility|Operations||Per-part combined mass
Creative prototyping in isolation|Works DebugCommands|dispatch.png|Separate test instance. Prototype items are transferable
Redstone and CC peripherals|Works Peripheral Integrations|FoundryTests.optionalIntegrations installed-addons.log|Lua telemetry and owner-gated control. Live CC runtime pending
Milestone advancements|tools/assets.py|addons-client.log|Acquisition triggers only
Helmet optics, zoom and block data|Operations Jade Client|jade.png|Night vision and machine overlays. Optical zoom unverified
Nano recovery with visible reforming|Operations Rig||Gradual repair and damage coloring
Maintenance, cleaning, repaint, refit|Works Dashboard Depot|FoundryTests.maintenance installed-base.log|Maintenance bay services a worn frame beside a powered gantry
Heat and cooling cycle|Operations Works||Cooling item used for manufacture
Exchange power cells|Control Dashboard||
Prevent unauthorized use|Works Suit Dispatch Depot Recovery Pieces Factory MovingDock|FoundryTests.ownershipIsolation installed-base.log|UUID ownership across stations, recovery, drones, factory and pieces. Live two-client session pending
Deploy traditional suit cases|Service||Creative duplication edge cases pending
Arcade and advanced flight inertia|Operations Control||
Underground scans|Field Operations||Bounded depth and ore probes
Navigate from expedition beacons|Service||Local home marking
Wireless charging zones|Depot DepotMenu Access Recovery Works|FoundryTests.contentionSafety installed-base.log|Single-writer claims and atomic recovery. Live concurrent clients pending
Transfer energy between suits|Operations||
Pose and light display stands|Operations Rig Depot|hangar.png falcon.png|Hangar pose and illumination states. Inspect all poses for clipping
Per-piece names, logos and decals|Dashboard Control Rig|finish.png flux.png|Original marks, single digit and named tags. No external upload path
Construction ghost previews|Field Client||Wireframe projection. Preview depth and occlusion untested
Transfer cargo with nearby storage|Service Operations||Backpack and loose pickup only
Accessible visor weather effects|Client||Optional rain overlay. Untested
JEI recipes and Jade status|Journal Jade Integrations|jei.png jade.png FoundryTests.optionalIntegrations installed-addons.log|Config-scaled gantry costs and optional classloading. Live JEI/Jade client views pending
Persist full identity, inventory and session|Suit Works Recovery|installed-addons.log|No universal location journal
Survive death, logout, crash and duplication attempts|Recovery Ledger Works Factory Pieces|FoundryTests.crashJournal installed-base.log|SavedData journal reconciles pending claims, factory reserves and pieces. Live crash/reload pending
Gameplay and visual configuration|Foundry Client||Server and client TOML options
Synchronize rendering, movement and permissions|Control Operations Consent Access|FoundryTests.multiplayerSession installed-base.log|Two fake-player session covers consent, ownership and journal. Live two-client session pending
Performance and accessibility presets|Client Rig||Distance cutoff and reduced movement only
Verify exact Gears & Footsteps pack|build.gradle Integrations recipes|FoundryTests.optionalIntegrations installed-addons.log|Tag recipes and optional-mod guards. Exact pack export still unavailable"""
assert len(extra.splitlines())==63
for i,line in enumerate(extra.splitlines(),1):row('EXTRA-%02d'%i,*line.split('|'))
for spec in """Workbench and advanced editor|Service Dashboard|forms/0.png
Assembly controller|Workshop Console|assembly.png
Legendary controller|Workshop Console|returned.png
Ability wheel|Dashboard|wheel.png
Nano form management|Dashboard Control|forms/5.png
Legendary dispatch|Dashboard Control|dispatch.png
HUD layout editor|Client|
First person HUD|Client|pilot.png
Hangar and stand manager|Depot DepotScreen|hangar.png falcon.png
Power station and cell controller|Depot DepotScreen Dashboard|transmitter.png
Research tree|Workshop Works|research.png installed-addons.log
Recipe and component manufacture|Journal|jei.png
Portable foundry|Service|
Maintenance bay|Depot DepotMenu DepotScreen|FoundryTests.maintenance installed-base.log
Paint shop|Dashboard|finish.png
Advanced assembly|Workshop|
Storage transfers|Service|
Production upgrades|Workshop Works|installed-base.log
Blueprint scanner and editor|Service|
Firmware card editor|Service|
Diagnostics|Dashboard|forms/2.png
Holographic map|Survey|map.png
Beacon and waypoint manager|Service Dashboard Survey|map.png
Flight and autopilot|Dashboard|
Emergency recovery|Recovery RecoveryMenu RecoveryScreen Service|FoundryTests.emergencyRecovery installed-base.log
Drone control|Fleet Control Field|fleet_done.png
Suit case|Service|
Locker|Depot DepotMenu DepotScreen|locker.png
Cargo inventory|Service|
Environmental controls|Dashboard|
Power sharing and rescue consent|Dispatch Consent Dashboard Control|FoundryTests.rescueConsent installed-base.log
Gameplay and rendering configuration|Client Foundry|
Creative test suite|Workshop DebugCommands|gantry.png""".splitlines():
    goal,src,ev=spec.split('|')
    row('GUI-'+str(sum(r[0].startswith('GUI') for r in rows)+1),goal+' — keyboard, mouse, scaling, validation and multiplayer',src,ev,'Check dedicated screen coverage and all interactions against section 8')
for path in sorted(Path('src/main/resources/assets/create_foundry').rglob('*')):
    if path.suffix in ('.ogg','.png') and 'suit' not in path.parts:
        row('ASSET-'+path.parent.name+'-'+path.stem,'Verify in game and audit UI or subtitle coverage',str(path),'tools/audit.py','Runtime inspection of each asset pending')
for i,label in enumerate('idle walk run jump fall landing crouch swim hover flight roll grapple climb assembly handoff rear-entry exit sealing dispatch case docking charging repair refit legs wings fins drill arms cargo rollers nano-deploy nano-retract transformation reform ejection cloak camouflage heat paint visor'.split()):
    src='Motion, Rig, Client'
    ev='dispatch.png' if label=='dispatch' else 'installed-base.log motionCues'
    row('MOTION-'+label,'Verify '+label+' motion in first and third person',src,ev,'Client cues implemented. In-game first- and third-person review of keyframes, timing and clipping pending')
for i,label in enumerate('assembly automation routing manufacture rear-entry gantry-equip wheel paint modules charging damage maintenance docking contraptions blueprints firmware transformations legendary-manufacture summoning'.split()):
    row('LESSON-'+label,'Demonstrate '+label+' via Ponder','Tutorial' if label in 'assembly automation routing manufacture rear-entry gantry-equip wheel paint modules charging damage maintenance docking contraptions blueprints firmware transformations legendary-manufacture summoning'.split() else '','ponder.png' if label=='summoning' else '')
for line in Path('design/lessons.tsv').read_text().splitlines():
    code,title,station,part,form,*steps=line.split('\t')
    row('SERVICE-'+code,title+' — '+ ' '.join(steps),'Tutorial, design/lessons.tsv, '+station+', '+part,'storage_lesson3.png' if code=='storage' else '','Verify in-game playback and pointing for each step')
row('ASSET-drone-geometry','Render 3D uplink as a controllable drone','models/item/uplink.json, tools/assets.py','project.png placed.png','Review first-person occlusion, interpolation and orientation')
for key in ['locker','transmitter','trial_gate','flux_core','cycle_core','maintenance']:
    row('recipe-'+key,'Produce '+key+' without prototype access','data/create_foundry/recipe/'+key+'.json','tools/audit.py installed-addons.log','In-game survival run pending')
with open('docs/requirements.csv','w',newline='') as f:
    out=csv.writer(f);out.writerow(['ID','Acceptance target','Status','Relevant source or assets','Evidence (relative to evidence/ unless noted)','Limitations']);out.writerows(rows)
print(len(rows),'acceptance rows')

