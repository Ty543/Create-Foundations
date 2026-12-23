"""Export exact shaped layouts and aggregate ingredient demand from Foundry recipe JSON."""
from collections import Counter
from pathlib import Path
import json, csv
from math import ceil
base=Path('src/main/resources/data/create_foundry/recipe')
docs=Path('docs')
recipes={}
rows=[]
def ident(ingredient):
    if 'item' in ingredient:return ingredient['item']
    if 'tag' in ingredient:return '#'+ingredient['tag']
    raise KeyError(ingredient)
def label(value):
    if value.startswith('#'):return value[1:]
    return value.split(':')[1].replace('_',' ')
for path in sorted(base.glob('*.json')):
    src=json.loads(path.read_text())
    method=src['type'].split(':')[1].replace('_',' ')
    inputs=Counter()
    if 'pattern' in src:
        pattern='/'.join(src['pattern']).replace(' ','·')
        mapping=src['key']
        for letter,ingredient in mapping.items():
            inputs[ident(ingredient)]+=pattern.count(letter)
        detail='\u0060'+pattern+'\u0060 '+', '.join(k+' = '+label(ident(x)) for k,x in mapping.items())
        result=src['result']
    elif 'sequence' in src:
        result=src['results'][0]
        inputs[ident(src['ingredient'])]+=1
        sequence=[]
        for op in src['sequence']:
            if op['type']=='create:pressing':sequence.append('press')
            else:
                item=ident(op['ingredients'][1])
                sequence.append('deploy '+label(item))
                inputs[item]+=src['loops']
        detail='Start with one joint. Repeat '+str(src['loops'])+' times in this order. '+' → '.join(sequence)
    else:
        result=src['results'][0]
        inputs.update(ident(ingredient) for ingredient in src['ingredients'])
        detail=' + '.join(label(i) for i in inputs.elements())
        if 'heat_requirement' in src:method+=' ('+src['heat_requirement']+')'
    assert result['id']=='create_foundry:'+path.stem
    recipes[result['id']]=(result['count'],inputs)
    rows.append('| '+path.stem.replace('_',' ')+' | '+str(result['count'])+' | '+method+' | '+detail+' |')
docs.joinpath('RECIPES.md').write_text("""# Manufacturing reference

Each row lists one production batch. A slash starts another row in the grid and a dot is an empty cell. Use mechanical crafters where indicated. For deploying, the first item is the base. For exact item identifiers and rounded batches per design see materials.csv.

| Output | Yield | Method | Layout or sequence |
|---|---:|---|---|
"""+'\n'.join(rows)+'\n')
def expand(wants):
    inputs=Counter()
    spare=Counter()
    def take(id,n,parents=()):
        assert id not in parents, id
        if not id.startswith('create_foundry:'):
            inputs[id]+=n
            return
        batch,parts=recipes[id]
        runs=max(0,ceil((n-spare[id])/batch))
        spare[id]+=runs*batch-n
        if runs:
            for sub,count in parts.items():take(sub,runs*count,parents+(id,))
    for key,count in wants.items():take('create_foundry:'+key,count)
    return inputs
forms=[row.split('\t') for row in Path('design/forms.tsv').read_text().splitlines()]
totals=[]
for j,(key,tint,weight,armor,module,material,hint) in enumerate(forms):
    tier=1 if j<22 else 2 if j==22 else 4
    bill={'frame':tier,'core':tier,'servo':2*tier,'cooling':tier,'reinforced_plate':max(2,ceil(int(weight)/8)),module:6 if j>22 else 4 if j==0 else 2 if j in [3,5] else 1}
    if j>=22:bill['nano_alloy']=2*tier
    totals.append((key,'Build',expand(bill)))
    if j!=22:totals.append((key,'Research',expand({'circuit':4 if j>22 else 1,module:1})))
for key in ['gantry','arm','frame_post','platform','component_bin','upgrade','locker','workbench','hangar','charging_pad','trial_gate','transmitter','beacon','portable_foundry','suitcase','firmware','blueprint','flux_core','cycle_core','maintenance']:
    totals.append((key,'Utility',expand({key:1})))
items=sorted(set().union(*(counts for _,_,counts in totals)))
with open(docs/'materials.csv','w',newline='') as stream:
    out=csv.writer(stream)
    out.writerow(['Design','Operation',*items])
    for name,stage,bill in totals:out.writerow([name,stage,*[bill[id] for id in items]])
print(len(rows),'component recipes and',len(totals),'individual purchase lists')
