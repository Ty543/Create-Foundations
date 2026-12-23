"""Source and packaged-resource checks plus evidence matrix. No runtime pass is inferred from existence."""
from pathlib import Path
import csv, json, zipfile, sys
root=Path(__file__).resolve().parents[1]
resource=root/'src/main/resources'
art=resource/'assets/create_foundry'
data=resource/'data/create_foundry'
forms=[s.split('\t') for s in (root/'design/forms.tsv').read_text().splitlines()]
assert len(forms)==30 and len({r[0] for r in forms})==30 and forms[22][0]=='omni'
for path in resource.rglob('*.json'):json.loads(path.read_text())
lang=json.loads((art/'lang/en_us.json').read_text())
def ids(d):
    if type(d)==dict:
        for k,v in d.items():
            if k=='item':yield v
            else:yield from ids(v)
    if type(d)==list:
        for v in d:yield from ids(v)
recipes={f.stem:json.loads(f.read_text()) for f in (data/'recipe').glob('*.json')}
def reachable(key,trail=()):
    if key=='unfinished_servo':return
    assert key not in trail and key in recipes,(key,trail)
    for item in ids(recipes[key]):
        if item.startswith('create_foundry:'):reachable(item.split(':')[1],trail+(key,))
for key in recipes:reachable(key)
for i,row in enumerate(forms):
    key,col,mass,armor,module,mat,hint=row
    assert (art/'textures/suit'/(key+'.png')).read_bytes()[1:4]==b'PNG'
    rig=json.loads((art/'rigs'/(key+'.json')).read_text())
    geo=json.loads((root/'design/models'/(key+'.geo.json')).read_text())['minecraft:geometry'][0]
    assert len(rig)==len(geo['bones']) and {b[1] for b in rig}==set(range(8))
    assert sum(len(b[-1]) for b in rig)==sum(len(b['cubes']) for b in geo['bones'])
    assert all(c[4]>0 and c[5]>0 and c[6]>0 and 2*(c[4]+c[6])<=64 and c[5]+c[6]<=40 for b in rig for c in b[-1])
    for key2 in ('header','text_1','text_2','text_3'):assert 'create_foundry.ponder.fit_'+key+'.'+key2 in lang
    for k in (module,'frame','servo','core','cooling','reinforced_plate','nano_alloy'):reachable(k)
for path in (art/'models/item').glob('*.json'):
    k=path.stem
    assert any(prefix+'.create_foundry.'+k in lang for prefix in ('block','item')),k
    assert k in recipes or k=='unfinished_servo' or k in {r[0] for r in forms},k
for sound,v in json.loads((art/'sounds.json').read_text()).items():
    assert (art/'sounds'/(sound+'.ogg')).read_bytes()[:4]==b'OggS' and v['subtitle'] in lang
lessons=(root/'design/lessons.tsv').read_text().splitlines()
assert len(lessons)==11
for line in lessons:
    code,title,station,part,form,*steps=line.split('\t')
    assert len(steps)==3
    assert lang['create_foundry.ponder.lesson_'+code+'.header']==title
    assert all(lang['create_foundry.ponder.lesson_'+code+'.text_'+str(i+1)]==msg for i,msg in enumerate(steps))
    for item in (station,part,form):assert (art/'models/item'/(item+'.json')).is_file(),item
for path in (art/'blockstates').glob('*.json'):
    key=path.stem
    for folder in (art/'models/block',art/'models/item',data/'loot_table/blocks'):
        assert (folder/path.name).is_file(),(key,folder)
    assert (art/'textures/block'/(key+'.png')).read_bytes()[1:4]==b'PNG'
assert (art/'ponder/bay.nbt').read_bytes()==(data/'structure/bay.nbt').read_bytes()
with open(root/'docs/requirements.csv') as source:
    checks=list(csv.DictReader(source))
    assert len(set(x['ID'] for x in checks))==len(checks)
    assert len([x for x in checks if x['ID'].startswith('EXTRA-')])==63
    assert all(all(x.values()) for x in checks)
print('Checked',len(lessons),'service lessons and',len(checks),'distinct acceptance records')
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as jar:
        assert jar.testzip() is None
        assert jar.read('lessons.tsv')==(root/'design/lessons.tsv').read_bytes()
        assert jar.read('forms.tsv')==(root/'design/forms.tsv').read_bytes()
        for path in resource.rglob('*'):
            if path.is_file():assert jar.read(str(path.relative_to(resource)))==path.read_bytes(),path
        assert all(path.startswith(('dev/foundry/','META-INF/','assets/','data/','forms.tsv','lessons.tsv','dev/')) for path in jar.namelist())
        print('Packaged resources match the source tree')
print(f'{len(recipes)} acyclic Foundry recipes, {len(forms)} complete eight-slot rig file sets, {len(lang)} localization keys')

