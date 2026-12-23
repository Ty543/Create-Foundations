"""Foundry asset compiler. Run from project root with Python 3.11, Pillow and ffmpeg."""
from pathlib import Path
import json, math, random, subprocess, wave, struct, io
from PIL import Image,ImageDraw
M='create_foundry'
R=Path('src/main/resources')
A=R/'assets'/M
D=R/'data'/M
forms=[row.split('\t') for row in Path('design/forms.tsv').read_text().splitlines()]
components='plate reinforced_plate joint circuit servo core frame cooling nano_alloy unfinished_servo cell blueprint firmware suitcase portable_foundry flux_core cycle_core'.split()
blocks='gantry frame_post platform arm component_bin upgrade hangar charging_pad workbench beacon locker transmitter trial_gate maintenance'.split()
lang={'group.create_foundry':'Create: Foundry','key.categories.create_foundry':'Create: Foundry','key.create_foundry.wheel':'Suit command wheel','key.create_foundry.power':'Toggle drive','key.create_foundry.editor':'Inspect suit'}
lang.update({'key.create_foundry.optics':'Hold for visor zoom','key.create_foundry.flight':'Cycle flight mode','key.create_foundry.roll':'Airborne roll'})
def put(p,data):
    p.parent.mkdir(exist_ok=True,parents=True)
    p.write_text(json.dumps(data,indent=2)+'\n')
def name(i):return M+':'+i
def rgb(v):return tuple(bytes.fromhex(v))
def tint(c,k):return tuple(max(0,min(255,round(n*k))) for n in c)
def png(im,path):
    p=A/'textures'/(path+'.png');p.parent.mkdir(exist_ok=True,parents=True);im.save(p)
steel=rgb('576575');dark=rgb('202831');gold=rgb('e0ac58');copper=rgb('aa5938');white=rgb('fce7be')
def panel(draw,x,y,w,h,c):
    draw.rectangle((x,y,x+w-1,y+h-1),dark)
    draw.rectangle((x+1,y+1,x+w-2,y+h-2),tint(c,.58))
    draw.rectangle((x+1,y+1,x+w-3,y+h-3),c)
    draw.line((x+1,y+1,x+w-3,y+1),tint(c,1.42))
def icon(i,idx,c,kind):
    im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
    if kind=='suit':
        shell=idx>22
        for x in (1,22):
            panel(d,x,10,9,12,gold if shell else steel);panel(d,x+1,16,7,6,c)
            if shell:panel(d,x,4,7,8,c)
        panel(d,7,6,18,19,tint(steel,.63));panel(d,9,19,14,10,copper if idx%2 else steel)
        panel(d,6,4,20,13,c if idx%3==0 else steel)
        panel(d,6,11+idx%3,20,7,dark);d.rectangle((8,13+idx%3,23,14+idx%3),c)
        for x in (9,19):panel(d,x,18,4,8,gold)
        panel(d,12,2,8,7,gold if shell else c)
        for j in range(5):
            if idx+1 & 1<<j:d.point((14+j,22),white);d.point((14+j,23),c)
        for x in (4,26):d.point((x,12),white)
    elif kind=='module':
        d.regular_polygon((16,16,15),6,30,dark);d.regular_polygon((16,16,13),6,30,tint(c,.65))
        panel(d,7,7,18,18,steel);panel(d,10,10,12,12,dark)
        for j in range(5):
            if idx+1 & 1<<j:d.rectangle((11+2*j,12,12+2*j,19),c)
        for x in (7,23):d.line((x,12,x,18),gold,2)
    else:
        for j in range(3):panel(d,3+j*2,14-j*4,22,12,[dark,steel,c][j])
        panel(d,10,9,15,9,dark)
        for j in range(4):
            if idx+1 & 1<<j:d.line((13+3*j,11,13+3*j,15),white,2)
        if idx%3==2:panel(d,3,4,7,23,gold)
    png(im,'item/'+i)
    put(A/'models/item'/(i+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':name('item/'+i)}})
    lang['item.'+M+'.'+i]=i.replace('_',' ').title()
for j,i in enumerate(components):icon(i,j,[steel,gold,copper,rgb('63dacc')][j%4],'part')
for j,(i,col,weight,armor,module,material,hint) in enumerate(forms):
    icon(i,j,rgb(col),'suit');icon(module,j,rgb(col),'module')
    lang['item.'+M+'.'+i]=('Omni-Suit' if j==22 else i.upper()+('  /  Shell' if j>22 else '  /  Frame'))
for idx,i in enumerate(blocks):
    im=Image.new('RGB',(32,32),dark);d=ImageDraw.Draw(im)
    panel(d,0,0,32,32,steel);panel(d,3,3,26,26,tint(dark,1.45));panel(d,6,6,20,20,[copper,steel,gold][idx%3])
    if i=='locker':
        panel(d,5,4,22,24,steel)
        for x in [7,17]:
            panel(d,x,6,9,20,tint(steel,.72))
            for y in range(8,15,3):d.line((x+2,y,x+6,y),dark)
            d.line((x+3,17,x+4,21),gold,2)
    elif i=='trial_gate':
        panel(d,5,5,22,22,dark)
        for y in [7,14,21]:
            d.line([(8,y+3),(15,y),(23,y+3)],rgb("79e8ca"),3)
    elif i in ['gantry','charging_pad','beacon','upgrade','transmitter']:
        for rad,c in [(9,dark),(8,gold),(6,copper),(5,dark),(3,rgb('7cfced'))]:d.ellipse((16-rad,16-rad,16+rad,16+rad),c)
    else:
        for y in range(9,23,4):panel(d,8,y,16,4,dark)
    for x in (2,27):
        for y in (2,27):d.rectangle((x,y,x+2,y+2),gold);d.point((x+1,y+1),dark)
    png(im,'block/'+i)
    def box(a,b):return {'from':a,'to':b,'faces':{face:{'texture':'#all','uv':[0,0,16,16]} for face in 'up down west east north south'.split()}}
    geo=[box([0,0,0],[16,16,16])]
    if i in ('gantry','frame_post','arm','upgrade','beacon'):
        geo=[box([0,0,0],[16,3,16]),box([0,13,0],[16,16,16]),box([2,3,2],[14,13,14])]
        if i=='gantry':geo.extend([box([0,5,5],[16,11,11]),box([4,4,0],[12,12,16])])
        if i=='frame_post':geo.extend(box([x,3,z],[x+3,13,z+3]) for x in [0,13] for z in [0,13])
    if i=='transmitter':
        geo=[box([0,0,0],[16,3,16]),box([5,3,5],[11,16,11])]
        for y in (4,8,12):geo.append(box([2,y,2],[14,y+2,14]))
    if i=='trial_gate':
        geo=[box([0,0,0],[16,4,16]),box([2,4,2],[14,12,14]),box([1,12,1],[15,15,15])]
    if i=='locker':
        geo=[box([0,0,1],[16,16,15]),box([1,1,0],[7.9,15,1]),box([8.1,1,0],[15,15,1])]
    put(A/'models/block'/(i+'.json'),{'parent':'minecraft:block/block','textures':{'all':name('block/'+i),'particle':'#all'},'elements':geo})
    put(A/'models/item'/(i+'.json'),{'parent':name('block/'+i)})
    put(A/'blockstates'/(i+'.json'),{'variants':{'':{'model':name('block/'+i)}}})
    put(D/'loot_table/blocks'/(i+'.json'),{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':name(i)}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
    lang['block.'+M+'.'+i]=i.replace('_',' ').title()
put(R/'data/minecraft/tags/block/mineable/pickaxe.json',{'replace':False,'values':list(map(name,blocks))})
def rid(s):return 'create:'+s[1:] if s.startswith('+') else 'minecraft:'+s[1:] if s.startswith('@') else name(s)
def recipe(key,doc):put(D/'recipe'/(key+'.json'),doc)
def ing(x):return {'item':rid(x)}
def out(x,count=1):return {'id':name(x),'count':count}
def shaped(key,pattern,items,amount=1,mechanical=False):
    chars=sorted(set(pattern.replace(' ','').replace('/','')))
    assert len(chars)==len(items.split()),key
    recipe(key,{**({'accept_mirrored':False} if mechanical else {}),'type':'create:mechanical_crafting' if mechanical else 'minecraft:crafting_shaped','pattern':pattern.split('/'),'key':dict(zip(chars,map(ing,items.split()))),'result':out(key,amount)})
def process(key,typ,items,count=1,**kwargs):
    recipe(key,{'type':'create:'+typ,'ingredients':list(map(ing,items.split())),'results':[out(key,count)],**kwargs})
process('plate','pressing','+iron_sheet')
process('reinforced_plate','deploying','plate +brass_sheet')
process('nano_alloy','mixing','+brass_ingot @amethyst_shard @netherite_scrap @redstone +zinc_ingot',2,heat_requirement='heated')
shaped('joint',' A /BCB/ A ','+andesite_alloy +iron_sheet +cogwheel',2)
shaped('circuit',' A /BCB/ D ','+electron_tube +copper_sheet @redstone @amethyst_shard',2)
shaped('cooling','ABA/CDC/ABA','+copper_sheet @ice +iron_sheet @water_bucket')
shaped('cell','ABA/CDC/ABA','+copper_sheet @redstone @iron_nugget @amethyst_shard',2)
shaped('core','ABA/CDC/ABA','+brass_sheet circuit cell +copper_backtank')
shaped('frame',' A A /ABCBA/ D D / B B ','plate joint +brass_casing reinforced_plate',1,True)
seq=[{'type':'create:deploying','ingredients':[ing('unfinished_servo'),ing(i)],'results':[out('unfinished_servo')]} for i in ['+cogwheel','+copper_sheet','+electron_tube']]
seq.append({'type':'create:pressing','ingredients':[ing('unfinished_servo')],'results':[out('unfinished_servo')]})
recipe('servo',{'type':'create:sequenced_assembly','ingredient':ing('joint'),'loops':2,'results':[out('servo')],'sequence':seq,'transitional_item':out('unfinished_servo')})
for j,(i,col,w,armor,module,material,hint) in enumerate(forms):
    if j<22:shaped(module,' A /BCB/ D ','circuit plate @'+material+' joint')
    else:shaped(module,' ABC /BDEDB/CFHFC/BDEDB/ CBA ','nano_alloy reinforced_plate servo circuit +precision_mechanism core @'+material,1,True)
for j,key in enumerate(blocks[:10]+components[11:15]):
    middle=['+precision_mechanism','+andesite_casing','@smooth_stone','servo','@barrel','nano_core','@armor_stand','cell','@crafting_table','@compass','@paper','@repeater','@chest','@anvil'][j]
    shaped(key,'ABA/BCB/ABA',('plate +andesite_alloy ' if j<5 else '+brass_sheet circuit ')+middle,3 if key=='frame_post' else 1)
shaped('flux_core','ABA/CDC/ABA','cell +brass_sheet +precision_mechanism core')
shaped('cycle_core','ABA/CDC/ABA','cooling +copper_sheet +electron_tube core')
shaped('locker','ABA/CDC/ABA','plate joint +brass_sheet @chest')
shaped('transmitter',' A /BCB/DDD','@lightning_rod +electron_tube core +brass_sheet')
shaped('trial_gate','ABA/CDC/ABA','plate +electron_tube circuit @target')
shaped('maintenance','ABA/CDC/ABA','plate circuit +brass_sheet @anvil')
sounds={}
for key,dur,hz,end,noise in [('seal',.83,125,36,.23),('thrust',1.15,70,112,.46),('click',.095,740,267,.06),('alarm',.54,670,490,.01),('servo',.43,145,535,.14),('step',.16,138,27,.22)]:
    rand=random.Random(key);samples=[];phase=0
    for k in range(round(24000*dur)):
        t=k/(24000*dur);phase+=2*math.pi*(hz+(end-hz)*t)/24000
        env=min(1,t*30,(1-t)*7)
        if key=='alarm' and .36<t<.53:env=0
        sample=env*(.24*math.sin(phase)+.11*math.sin(phase*2.02)+noise*rand.uniform(-1,1)+.26*math.sin(phase*.42)*math.exp(-25*t))
        samples.append(round(29500*sample))
    path=A/'sounds'/(key+'.ogg');path.parent.mkdir(exist_ok=True)
    subprocess.run(['ffmpeg','-fflags','+bitexact','-loglevel','error','-y','-f','s16le','-ar','24000','-i','pipe:0','-c:a','libvorbis','-fflags','+bitexact','-flags:a','+bitexact',str(path)],input=struct.pack('<%dh'%len(samples),*samples),check=True)
    sounds[key]={'sounds':[name(key)],'subtitle':'subtitle.foundry.'+key}
    lang['subtitle.foundry.'+key]='Foundry | '+key.title()
put(A/'sounds.json',sounds)
put(A/'lang/en_us.json',lang)

# Bedrock geometry doubles as Blockbench source. Store socket transforms in local Java-model pixels.
for idx,(i,col,mass,armor,module,material,hint) in enumerate(forms):
    mats=[dark,tint(steel,.68+idx%6*.074),gold,copper,rgb(col),rgb('ebf6ff')]
    atlas=Image.new('RGB',(128,128),dark);rng=random.Random(i)
    for j,c in enumerate(mats):
        for x in range(64):
            for y in range(40):
                s=1+rng.uniform(-.05,.05)
                if x%8==0 or y%8==0:s*=.78
                if x%8==1 or y%8==1:s*=1.16
                if x%8==6 and y%8==6 and j in (0,1,2):s*=1.65
                atlas.putpixel((j%2*64+x,j//2*40+y),tint(c,s))
    png(atlas,'suit/'+i)
    sockets={'head':(0,0,0),'body':(0,0,0),'left_arm':(5,2,0),'right_arm':(-5,2,0),'left_leg':(1.9,12,0),'right_leg':(-1.9,12,0)}
    bones=[];runtime=[]
    def bone(tag,slot,socket,pivot=(0,0,0),rot=(0,0,0)):
        global group,current,origin
        origin=sockets[socket]
        x,y,z=[a+b for a,b in zip(origin,pivot)]
        group={'name':tag,'pivot':[x,24-y,z],'rotation':list(rot),'cubes':[]}
        bones.append(group);current=[tag,slot,socket,list(pivot),list(rot),[]];runtime.append(current)
    def cube(c,x,y,z,w,h,d):
        # first three coordinates describe cube centre
        x-=w/2;y-=h/2;z-=d/2
        group['cubes'].append({'origin':[origin[0]+x,24-y-origin[1]-h,origin[2]+z],'size':[w,h,d],'uv':[64*(c%2),40*(c//2)]})
        current[-1].append([c,x,y,z,w,h,d])
    heavy=int(mass)>26
    shell=idx>22
    plate=2 if idx in (1,9,22,23,25) else 1
    bone('helmet',0,'head')
    cube(0,0,-4,0,9,9,9);cube(plate,0,-7.5,0,10,2,10)
    cube(1,0,-5,-4.4,10,2,2);cube(4,0,-3.5,-4.9,8 if idx%2 else 6,1,1)
    cube(1,0,-1.5,-4.4,6,2,2);cube(2,0,-1,-5.6,3,1,1)
    for k in [-1,1]:
        cube(2,k*4.6,-3,0,1,5,4);cube(0,k*5.3,-3,0,1,3,2)
        cube(3,k*3,-2,-4.6,1,3,2)
        if idx%4==0 or shell:cube(plate,k*4,-8,2,1,5+idx%3,2)
    if idx%4==1:cube(2,0,-8,0,2,3,10)
    if idx%4==2:cube(4,0,-6,-5.3,3,1,1)
    if idx%4==3:cube(1,0,-6.8,-5,9,1,3)
    bone('breast',1,'body')
    cube(0,0,6,0,9,12,5)
    for k in [-1,1]:
        cube(plate,k*2.65,3,-2.8,5,5,2);cube(2,k*3,1,-4,4,1,1)
        cube(3,k*4.2,7,0,1,5,5);cube(1,k*3,10,0,4,2,6)
    cube(0,0,4,-4,4,4,2);cube(2,0,4,-5,3,3,1);cube(4,0,4,-5.6,2,2,1)
    for y in (7,9,11):cube(1,0,y,-2.65,6,1,1.5)
    for k,side in [(-1,'right'),(1,'left')]:
        x=k
        arm=side+'_arm';leg=side+'_leg'
        bone('pauldron_'+side,7,arm)
        cube(plate,x,0,0,7+heavy,5+heavy,7);cube(2,x,-2,0,6+heavy,1,7)
        cube(4,x*4,0,0,1,1,5)
        bone('piston_'+side,2 if k>0 else 3,arm)
        cube(0,x,4,0,4.5,11,4.5);cube(2,x,3,0,5,1,5)
        cube(1,x,7,0,5+2*heavy,5,6+heavy);cube(3,x,9,0,6,1,6)
        cube(4,x*3.6,7,0,1,2,3)
        bone('thigh_'+side,4,leg)
        cube(0,0,5,0,4.2,10,4.6);cube(1,k*.25,2,0,4.5,4,5);cube(2,k*.25,5,-2.4,4,3,1.5)
        cube(1,k*.25,7.5,0,4.5,3,5.5)
        bone('boot_'+side,5,leg)
        cube(1,k*.3,10,-.65,4.6,4,6.5);cube(0,k*.3,11.5,-.7,4.6,1,7);cube(2,k*.3,10,-3.7,4,1,1)
        if idx in (2,21):cube(3,k*2.3,6,3,2,8,2);cube(2,k*2.3,4,3,3,2,3)
        if idx in (8,11,13):cube(4,k*.35,12,-.8,2,1,8)
        if idx==13:
            for z in (-2,2):cube(0,k*2.4,11,z,1,3,3);cube(2,k*3,11,z,1,1,1)
        bone('hatch_'+side,6,'body',(4*k,2,3))
        cube(plate,2.35*k,5.3,3.2,4.5,10,2.5);cube(2,k*3.6,5,4.6,1,7,1)
        if idx in (0,9,20,28):
            for j in (-1,1):
                bone('claw_'+side+str(j),6,'body',(k*3,5+j*3,4),(0,-k*j*21,0))
                cube(2,k*6,5+j*3,5,7,2,2);cube(0,k*10,5+j*3,5,3,3,3)
                cube(4,k*10,5+j*3,6.7,2,2,1)
                cube(1,k*10,9+j*3,5,2,8,2);cube(3,k*10,13+j*3,5,3,2,3)
                cube(1,k*10,16+j*3,5,1,6,1)
        elif idx in (4,5,23,24,25):
            bone('wing_'+side,6,'body',(k*3,3,4),(0,0,k*10))
            for j in range(5 if idx!=4 else 3):
                cube(plate,k*(5.5+3*j),5-j*.85,5,3,11-j,1.5)
                cube(4,k*(5.5+3*j),10-j*1.35,5,3,1,2)
                cube(2,k*(5.5+3*j),-j*.35,5,3,1,2)
        elif idx in (6,12,15,19):
            bone('tool_'+side,2 if k>0 else 3,arm,(k,8,-2))
            for step in range(3):cube([1,2,4][step],k,8,-4-step*2,5-step,5-step,2)
            if idx==15:cube(2,k,9,-9,7,1,1)
        elif idx in (7,10,17,27):
            bone('tank_'+side,6,'body',(k*3,4,4))
            cube(1,k*3,6,6,5,11,4)
            for y in (1,9):cube(3,k*3,y,6,6,2,5)
            cube(4,k*3,5,8.5,2,5,1)
        else:
            bone('vane_'+side,6,'body',(k*3,2,4),(0,0,k*(idx%5)*5))
            cube(1,k*4,3,5,2,6+idx%7,2);cube(4,k*4,2-idx%3,6,1,4,1)
            if idx in (14,29):cube(2,k*6,4,4,4,12,2)
        # Chassis tooling and eye protection are independent of the shared rig.
        bone("sensor_"+side,0,"head")
        if idx in (4,10,24):
            cube(0,k*3,-2,-5.2,2,2,2);cube(3,k*3,-2,-6.3,1.5,1.5,.75)
            cube(4,k*2,-4,-5.6,3,2,1)
        if idx in (6,9,18,20,23,27,28):
            cube(2,k*2.5,-7,-4.7,3,2,2);cube(4,k*2.5,-7,-5.8,2,1,1)
            cube(1,k*4.8,-6,3,1,idx%4+5,1)
        if idx in (3,16,26):
            cube(0,k*3.5,-3,-4.8,2,5,1);cube(4,k*3.5,-2,-5.5,1,2,1)
        if idx in (0,8):
            for z in (1,3):cube(4,k*z,-5.3,-5.45,1,1,1)
        if idx in (5,13,17,25):
            cube(2,k*4.5,-6,2,1.5,2,9);cube(4,k*4.5,-6,6,1,1,3)
        if idx in (1,21) or shell:
            bone("rampart_"+side,7,arm)
            cube(1,k*4,1,0,3,5,8);cube(3,k*4,-1,0,3,1,9);cube(2,k*4,2,0,3,1,9)
            cube(4,k*4,0,-4.4,2,2,1)
        bone("brace_"+side,4,leg)
        if idx in (2,8,11,13,15,21):
            cube(3,k*2.35,6,1,1,6,2);cube(4,k*2.4,5,-1,1,2,2)
        if idx in (10,16,17,26):
            cube(plate,k*2,6,0,1.5,8,3);cube(4,k*2.85,6,0,.5,5,1)
        if shell or idx==21:
            bone("skirt_"+side,1,"body")
            cube(1,k*4,9,0,3,6,6);cube(2,k*4,9,-3.3,3,1,1)
            cube(1,k*2.7,4,-4.6,4,4,1.7);cube(4,k*3,4,-5.6,2,1,1)
        if idx in (14,29):
            bone("guard_"+side,2 if k>0 else 3,arm)
            cube(plate,k*3.7,6,0,2,9,8);cube(4,k*4.85,6,0,1,7,1)
        if idx in (7,19,27):
            bone("belt_"+side,1,"body")
            cube(3,k*3,9,-3,3,4,3);cube(2,k*3,8,-4.6,3,1,1)
    geo={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.foundry.'+i,'texture_width':128,'texture_height':128,'visible_bounds_width':5,'visible_bounds_height':5,'visible_bounds_offset':[0,1,0]},'bones':bones}]}
    put(Path('design/models')/(i+'.geo.json'),geo)
    put(A/'rigs'/(i+'.json'),runtime)


lang['config.jade.plugin_create_foundry.production']='Gantry status'
lang['create_foundry.ponder.tag.frames']='Foundry'
lang['create_foundry.ponder.tag.frames.description']='Kinetic assembly, chassis and shells'
def scene(key,title,lines):
    prefix='create_foundry.ponder.'+key+'.'
    lang[prefix+'header']=title
    for j,text in enumerate(lines):lang[prefix+'text_'+str(j+1)]=text
scene('gantry','Building an assembly gantry',[
    'From north to south, place a bin, the controller and a platform.',
    'Flank the platform with two columns of three posts. Cap both with assembly arms.',
    'Connect rotation on the east or west face. The controller consumes 8 SU per RPM.',
    'Feed components into the controller. Research a frame, then select Build.',
    'Install a crown upgrade between the arms to manufacture outer shells.'])
for j,(i,col,w,armor,module,material,hint) in enumerate(forms):
    qty=4 if j==0 else 6 if j>22 else 2 if j in (3,5) else 1
    scene('fit_'+i,i.upper()+' deployment',[
        f"Fabricate {qty} × {module.replace('_',' ')} for the gantry.",
        'Link the docked shell while wearing the Omni-Suit. Call it from the Shells tab.' if j>22 else 'Use the core with an empty chest slot. Hold the wheel key to select a form.' if j==22 else 'Place the frame. Interact to open its rear hatch, then walk forward into it.',
        hint])
put(A/'lang/en_us.json',lang)
def advancement(key,title,desc,parent):
    doc={'display':{'title':title,'description':desc,'icon':out(key),'frame':'task','show_toast':True,'announce_to_chat':False},'criteria':{'item':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':name(key)}]}}}}
    if parent:doc['parent']=name(parent)
    else:doc['display'].update(background='minecraft:textures/block/deepslate_tiles.png')
    put(D/'advancement'/(key+'.json'),doc)
advancement('plate','Sheet metal','Press an iron sheet into armor plating.',None)
advancement('gantry','Assembly line','Craft the kinetic gantry controller.','plate')
advancement('frame','Load bearing','Build a suit frame on mechanical crafters.','gantry')
advancement('nano_core','A finer machine','Manufacture a nano-core.','frame')
advancement('upgrade','Clear overhead','Make a crown upgrade.','nano_core')
for j,(i,*_) in enumerate(forms):advancement(i,i.upper(),'Acquire the '+i+' design.','upgrade' if j>22 else 'nano_core' if j==22 else 'frame')


lang['create_foundry.configuration.title']='Foundry controls'
for k,title in {'hudLeftPercent': 'HUD horizontal offset (%)', 'hudTopPercent': 'HUD vertical offset (%)', 'hudPanelOpacity': 'HUD panel opacity (%)', 'visorRain': 'Draw rain on the visor','energyMultiplier':'Energy consumption multiplier','cooling':'Cooling per half second','componentMultiplier':'Assembly cost multiplier','unlimitedCloak':'Unlimited cloaking energy','allowCloak':'Allow optical cloaking','allowAutomatedMining':'Allow powered tunnelling','reducedMotion':'Reduce animated motion','showHud':'Show helmet diagnostics','detailDistance':'Full detail range in blocks','hudScale':'Helmet display scale'}.items():
    lang['create_foundry.configuration.'+k]=title
put(A/'lang/en_us.json',lang)
for line in Path('design/lessons.tsv').read_text().splitlines():
    key,title,station,part,form,*callouts=line.split('\t')
    assert len(callouts)==3
    scene('lesson_'+key,title,callouts)
lang['create_foundry.ponder.tag.service']='Field operations'
lang['create_foundry.ponder.tag.service.description']='Equipment, logistics, training and power'
put(A/'lang/en_us.json',lang)

# The uplink is also the physical drone carried by an Overseer.
# Model units are sixteenths of a block, centred on the display entity pivot.
palette=[dark,steel,gold,copper,rgb('b9fa56'),rgb('83e0fe'),rgb('f9edd1'),rgb('2c3b48')]
metal=Image.new('RGB',(64,32))
for k,c in enumerate(palette):
    bx=k%4*16;by=k//4*16
    for y in range(16):
        for x in range(16):
            factor=1.15 if y==0 or x==0 else .64 if x==15 or y==15 else .83 if y%6==0 else 1
            metal.putpixel((bx+x,by+y),tint(c,factor))
png(metal,'item/scout_atlas')
shell=[]
def piece(label,mat,a,b):
    x=mat%4*4;y=mat//4*8
    uv=[x,y,x+4,y+8]
    shell.append({'name':label,'from':a,'to':b,'faces':{face:{'texture':'#panel','uv':uv} for face in 'up down west east north south'.split()}})
piece('equipment deck',0,[4,6,4],[12,10,12])
piece('canopy',1,[4.5,9,3.5],[11.5,11,11.5])
piece('battery',3,[6,10,5],[10,11.5,10])
piece('rear power bank',2,[5,6.5,11],[11,9.5,13])
piece('optic rail',2,[5,6.5,3],[11,9.5,4])
piece('lens hood',0,[6,6,2],[10,10,3.5])
piece('lens',4,[6.5,6.5,1.8],[9.5,9.5,2])
piece('pupil',0,[7.5,7,1.6],[8.5,9,1.8])
for side in [-1,1]:
    x=8+side*5
    piece('outrigger',2,[min(x,8),7,7],[max(x,8),8.5,9])
    for z in (4,12):
        piece('turbine housing',7,[x-2,7,z-2],[x+2,10,z+2])
        piece('stator',2,[x-1.65,9.5,z-1.65],[x+1.65,10.5,z+1.65])
        piece('intake',0,[x-1,10,z-1],[x+1,10.7,z+1])
        piece('motor',3,[x-.5,10.6,z-.5],[x+.5,11.2,z+.5])
        piece('thrust nozzle',5,[x-1.2,6.4,z-1.2],[x+1.2,7,z+1.2])
    piece('actuator',1,[x-.75,4,5],[x+.75,7,8])
    piece('clamp',2,[x-.6,3,4],[x+.6,5,6])
    piece('jaw',0,[min(x,x-side*2),2.6,3],[max(x,x-side*2),3.7,5])
    piece('signal',4,[x-.55,7,1.75],[x+.55,8,2])
    piece('rear vent',0,[x-.5,7,13],[x+.5,9,14])
piece('aerial',0,[9.5,11,8.5],[10.1,14,9.1])
piece('locator',4,[9.2,14,8.2],[10.4,15.2,9.4])
put(A/'models/item/uplink.json',{'parent':'minecraft:block/block','textures':{'panel':name('item/scout_atlas'),'particle':'#panel'},'elements':shell,'display':{'gui':{'rotation':[25,210,0],'scale':[.86,.86,.86]},'ground':{'scale':[.5,.5,.5]},'fixed':{'scale':[.72,.72,.72]}}})
