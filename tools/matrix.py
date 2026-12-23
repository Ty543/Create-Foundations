import csv
from pathlib import Path
forms=[s.split('\t') for s in Path('design/forms.tsv').read_text().splitlines()]
rows=[]
def row(key,goal,source='',evidence='',limit=''):
    rows.append([key,goal,'Partial' if source and evidence else 'Unverified' if source else 'Open',source or '—',evidence or 'No runtime evidence',limit or 'Full requested behavior requires implementation and acceptance testing'])
game='evidence/gametest-addons.log'
for j,(name,color,mass,armor,module,item,hint) in enumerate(forms):
    ref='evidence/forms/'+str(j)+'.png' if j<22 else game
    note=['Spring and wall assist. No foot contact solver','Resistance and knockback code','Boost effects and launch','Cloak and tint. Multiplayer stealth, edge cases and fading pending','Air, conduit and thrust. No dynamic light','Thrust, inertia and descent. Rolls and free glide pending','Tunnel and ore polling. No automated tool selection','Three-row storage. Expansion pending','Collision adhesion. Orientation pending','Haste and plan placement. Contraption repair pending','Fire resistance','Ice boost and freeze clearing','Anchor pull. Cable visuals pending','Rail and path boost','Resistance aura. No barrier geometry','Crop breaking and replanting. Planting empty farmland pending','Raycast and short shift','Pitch-controlled lift','Local depth report only','Proximity transfer for suits','Loose item attraction','Scaled armor and combat buffs. Vehicle physics pending','Direct forms, preset subset and adaptation. No detachable pieces','3x3x3 scan and projected placement subset','Cargo and propulsion. Underwater plan placement unverified','Flight, inertia and navigation. Hover tuning pending','Loaded waypoint travel. Dimension transit unverified','Portable crafting. Field factory production pending','Display drones seek loose items. Assignments pending','Resistance and reserve sharing. Barrier geometry pending'][j]
    row('FORM-'+name,hint,'Catalog, Operations, Control, Field',ref+' (selection or dispatch only)',note)
    for kind,src in [('model','design/models/'+name+'.geo.json'),('texture','textures/suit/'+name+'.png'),('rig','rigs/'+name+'.json'),('icon','textures/item/'+name+'.png')]:
        row(kind+'-'+name,'Inspect original '+kind+' at full detail and distance',src,'tools/audit.py; '+ref,'Shared procedural art. Coverage, independent visual identity and clipping require review')
    row('recipe-'+name,'Survival production with '+module,'recipe/'+module+'.json; Works',game,'Catalog loading and references tested. Full survival playthrough pending')
    row('ponder-'+name,'Demonstrate '+name+' abilities with correct timing and callouts','Tutorial; ponder/bay.nbt','evidence/ponder.png' if name=='aegis' else '','Shared assembly lesson. Unique ability demonstrations pending')
extra="""Display, charge and repair in a hangar|Works Service|gantry.png|Service split across hangar and gantry
Animate remote deployment|Dispatch Service||
Show helmet telemetry|Client|pilot.png|Additional alignment and scale tests pending
Autopilot to waypoints and base|Operations Control Survey|gametest-base.log|Eight stored locations. Steering not flight-tested
Save and share suit plans|Service||Paint only
Emergency glide on power loss|Operations||Slow-fall effect
Indefinite cloak and adaptation|Operations Client Rig||Fade and multiplayer verification pending
Interchangeable core statistics|||
Damage and restore individual sections|Operations Works Rig||Damage region selected randomly
Automate component production|tools/assets.py Works|assembly.png|Full automated belt line pending
Testing chamber and four configurable courses|||
Status and low power warnings|Operations Client||No spoken status
First-person visor and entry|Client|pilot.png|Edge overlay and transition
Research prerequisites for every tier|Works Control|gantry.png|Mask-based research. Full tree pending
Paint finish and emissive controls|Control Dashboard Rig||Per-part tint cycle
Automatic charging and repair pads|Works Operations Service||Kinetic charging and controller maintenance
Dock on moving contraptions and airships|MovingDock||Requires adjacent Create seat. Sable coordinate integration pending
Swap modular backpacks|Control Rig||Exchange geometry on donor suit
Environmental modules for four hazards|Operations||Form effects only
Holographic structure map|Survey|map.png|Loaded terrain only. Structure detection pending
Recall to assigned storage|Dispatch Control|returned.png|Shell return observed. Case transfer covered by remote GameTest
Diagnostics for individual parts|Dashboard|forms/0.png|No consumption graph
Stabilized flight, cruise, hover and rolls|Operations||Roll and full stabilization pending
Distinct movement and deployment audio|tools/assets.py Operations||Shared synthesized sounds with pitch variation
Portable refitting and field repair|Service Control||Field plate repair and donor exchange
Rescue after explicit consent|Dispatch Operations||Chat invitation and sneak interaction
Third-party chassis and attachment API|FoundryApi||Base-derived mechanics and offhand callback only
Automatic swimming and saved presets|Control Operations||Movement and paint subset
Reduce power use while idle|Operations||Economy halves drive cost
Visor, follow and cinematic cameras|Client||Vanilla third person. No cinematic camera
Program firmware presets|Service||Four toggles
Scan existing suits onto reusable plans|Service||Copies paint
Store complete configurations in lockers|||
Parallel production, diagnostics and arm upgrades|Works||Single job and repeat control
Deploy repair and supply drones|Field||Item recovery only
Weight impacts energy and mobility|Operations||Per-part combined mass
Creative prototyping in isolation|Works DebugCommands|dispatch.png|Separate test instance. Prototype items are transferable
Redstone and CC peripherals|Works Peripheral||Startup tested. Lua and signal tests pending
Milestone advancements|tools/assets.py|addons-client.log|Acquisition triggers only
Helmet optics, zoom and block data|Operations Jade|jade.png|Night vision and machine overlays. Zoom missing
Nano recovery with visible reforming|Operations Rig||Gradual repair and damage coloring
Maintenance, cleaning, repaint, refit|Works Dashboard||No cleaning bay
Heat and cooling cycle|Operations Works||Cooling item used for manufacture
Exchange power cells|Control Dashboard||
Prevent unauthorized use|Works Suit Dispatch|gametest-addons.log|Owner check tested with two fake players
Deploy traditional suit cases|Service||Creative duplication edge cases pending
Arcade and advanced flight inertia|Operations Control||
Underground scans|Field Operations||Bounded depth and ore probes
Navigate from expedition beacons|Service||Local home marking
Wireless charging zones|||
Transfer energy between suits|Operations||
Pose and light display stands|Operations Rig|hatch.png|Rear entry stand. No pose manager
Per-piece names, logos and decals|||
Construction ghost previews|Field||Particles only
Transfer cargo with nearby storage|Service Operations||Backpack and loose pickup only
Accessible visor weather effects|Client||Optional rain overlay. Untested
JEI recipes and Jade status|Journal Jade|jei.png jade.png|Base costs shown. Config overrides require review
Persist full identity, inventory and session|Suit Works Recovery|gametest-addons.log|No universal location journal
Survive death, logout, crash and duplication attempts|Recovery Works|gametest-addons.log|Vault deduplication and machine reload tested. No crash-safe transaction log
Gameplay and visual configuration|Foundry Client||Server and client TOML options
Synchronize rendering, movement and permissions|Control Operations|gametest-addons.log|Live two-client session pending
Performance and accessibility presets|Client Rig||Distance cutoff and reduced movement only
Verify exact Gears & Footsteps pack|build.gradle|addons-client.log|No supplied pack. Provisional profile smoke tested"""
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
Hangar and stand manager||
Power station and cell controller||
Research tree|Workshop|gantry.png
Recipe and component manufacture|Journal|jei.png
Portable foundry|Service|
Maintenance bay||
Paint shop|Dashboard|
Advanced assembly|Workshop|
Storage transfers|Service|
Production upgrades||
Blueprint scanner and editor|Service|
Firmware card editor|Service|
Diagnostics|Dashboard|forms/2.png
Holographic map|Survey|map.png
Beacon and waypoint manager|Service Dashboard Survey|map.png
Flight and autopilot|Dashboard|
Emergency recovery||
Drone control||
Suit case|Service|
Locker||
Cargo inventory|Service|
Environmental controls|Dashboard|
Power sharing and rescue consent|Dispatch Dashboard|
Gameplay and rendering configuration|Client Foundry|
Creative test suite|Workshop DebugCommands|gantry.png""".splitlines():
    goal,src,ev=spec.split('|')
    row('GUI-'+str(sum(r[0].startswith('GUI') for r in rows)+1),goal+' — keyboard, mouse, scaling, validation and multiplayer',src,ev,'Check dedicated screen coverage and all interactions against section 8')
for path in sorted(Path('src/main/resources/assets/create_foundry').rglob('*')):
    if path.suffix in ('.ogg','.png') and 'suit' not in path.parts:
        row('ASSET-'+path.parent.name+'-'+path.stem,'Verify in game and audit UI or subtitle coverage',str(path),'tools/audit.py','Runtime inspection of each asset pending')
for i,label in enumerate('idle walk run jump fall landing crouch swim hover flight roll grapple climb assembly handoff rear-entry exit sealing dispatch case docking charging repair refit legs wings fins drill arms cargo rollers nano-deploy nano-retract transformation reform ejection cloak camouflage heat paint visor'.split()):
    src='Rig, Client' if label in 'walk run crouch swim assembly rear-entry sealing dispatch legs wings drill arms nano-deploy transformation camouflage paint visor'.split() else ''
    row('MOTION-'+label,'Verify '+label+' motion in first and third person',src,'dispatch.png' if label=='dispatch' else '','Review keyframes, timing and clipping. Some movement inherits player animation')
for i,label in enumerate('assembly automation routing manufacture rear-entry gantry-equip wheel paint modules charging damage maintenance docking contraptions blueprints firmware transformations legendary-manufacture summoning'.split()):
    row('LESSON-'+label,'Demonstrate '+label+' via Ponder','Tutorial' if label in 'assembly routing manufacture rear-entry wheel legendary-manufacture summoning'.split() else '','ponder.png' if label=='summoning' else '')
with open('docs/requirements.csv','w',newline='') as f:
    out=csv.writer(f);out.writerow(['ID','Acceptance target','Status','Relevant source or assets','Evidence (relative to evidence/ unless noted)','Limitations']);out.writerows(rows)
print(len(rows),'acceptance rows')

