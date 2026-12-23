"""Build an original 5x5 Ponder structure."""
from pathlib import Path
from nbtlib import File, Compound, List, Int, String
states=[];blocks=[]
def place(x,y,z,kind,**props):
    state=Compound(Name=String(kind if ':' in kind else 'create_foundry:'+kind))
    if props:state['Properties']=Compound({k:String(v) for k,v in props.items()})
    if state not in states:states.append(state)
    blocks.append(Compound(state=Int(states.index(state)),pos=List[Int]([x,y,z])))
for x in range(5):
    for z in range(5):place(x,0,z,'minecraft:polished_deepslate')
place(2,1,1,'component_bin')
place(2,1,2,'gantry')
place(2,1,3,'platform')
for x in [1,3]:
    for y in range(1,4):place(x,y,3,'frame_post')
    place(x,4,3,'arm')
place(2,4,3,'upgrade')
place(1,1,2,'create:shaft',axis='x')
place(0,1,2,'create:cogwheel',axis='x')
dest=Path('src/main/resources/assets/create_foundry/ponder/bay.nbt')
dest.parent.mkdir(parents=True,exist_ok=True)
File({'size':List[Int]([5,5,5]),'palette':List[Compound](states),'blocks':List[Compound](blocks),'entities':List[Compound]([]),'DataVersion':Int(3955)},gzipped=True).save(dest)

test=Path('src/main/resources/data/create_foundry/structure/bay.nbt')
test.parent.mkdir(parents=True,exist_ok=True)
test.write_bytes(dest.read_bytes())

# Two staffed bays on a common axis, with separate motors installed by the test.
from copy import deepcopy
paired=list(blocks)
for cell in blocks:
    x,y,z=cell['pos']
    if x==0:continue
    extra=deepcopy(cell)
    extra['pos'][0]=Int(x+4)
    paired.append(extra)
File({'size':List[Int]([9,5,5]),'palette':List[Compound](states),'blocks':List[Compound](paired),'entities':List[Compound]([]),'DataVersion':Int(3955)},gzipped=True).save(test.with_name('factory_pair.nbt'))
