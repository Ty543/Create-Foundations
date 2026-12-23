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
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as jar:
        assert jar.testzip() is None
        assert jar.read('forms.tsv')==(root/'design/forms.tsv').read_bytes()
        for path in resource.rglob('*'):
            if path.is_file():assert jar.read(str(path.relative_to(resource)))==path.read_bytes(),path
        assert all(path.startswith(('dev/foundry/','META-INF/','assets/','data/','forms.tsv','dev/')) for path in jar.namelist())
        print('Packaged resources match the source tree')
print(f'{len(recipes)} acyclic Foundry recipes, {len(forms)} complete eight-slot rig file sets, {len(lang)} localization keys')

