"""Package a local development snapshot. Run in a clean, built Git checkout."""
import hashlib, os, subprocess, sys
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
from shutil import copyfile

project=Path(__file__).resolve().parents[1]
destination=Path(sys.argv[1]).resolve()
os.chdir(project)
def run(*cmd):
    return subprocess.run(cmd,check=True,capture_output=True,text=True).stdout.strip()
if run('git','status','--porcelain'):
    raise SystemExit('Commit changes before creating a versioned snapshot')
jar=project/'build/libs/create_foundry-1.21.1-0.1.0-dev.jar'
print(run(sys.executable,'tools/audit.py',str(jar)))
compiled=project/'build/classes/java/main'
with ZipFile(jar) as mod:
    expected={path.relative_to(compiled).as_posix():path.read_bytes() for path in compiled.rglob('*.class')}
    assert expected and set(expected)=={path for path in mod.namelist() if path.endswith('.class')}
    assert all(mod.read(path)==value for path,value in expected.items())
    assert mod.read('META-INF/neoforge.mods.toml')
destination.mkdir(parents=True,exist_ok=True)
source=destination/'create-foundry-source.zip'
bundle=destination/'create-foundry.bundle'
captures=destination/'in-game-evidence.zip'
run('git','archive','--format=zip','--prefix=create-foundry/','-o',str(source),'HEAD')
run('git','bundle','create',str(bundle),'--all')
run('git','bundle','verify',str(bundle))
artifacts=[source,bundle,captures]
with ZipFile(captures,'w',ZIP_DEFLATED) as out:
    for path in sorted(Path('evidence').rglob('*')):
        if path.is_file():out.write(path)
    for path in sorted(Path('docs').rglob('*')):
        if path.is_file():out.write(path)
for file in [jar,Path('README.md'),*sorted(Path('docs').glob('*')),Path('CREDITS.md'),Path('CHANGELOG.md')]:
    output=destination/file.name
    copyfile(file,output)
    artifacts.append(output)
with ZipFile(source) as contents:
    for file in ('gradlew','gradle/wrapper/gradle-wrapper.jar','src/main/java/dev/foundry/Foundry.java','design/lessons.tsv','evidence/gametest-base.log','evidence/gametest-addons.log'):
        assert contents.read('create-foundry/'+file)==Path(file).read_bytes()
for archive in [source,captures]:
    with ZipFile(archive) as zipped:assert zipped.testzip() is None
revision=destination/'REVISION.txt'
revision.write_text(run('git','rev-parse','HEAD')+'\n')
artifacts.append(revision)
digest=destination/'SHA256SUMS.txt'
digest.write_text(''.join(hashlib.sha256(file.read_bytes()).hexdigest()+'  '+file.name+'\n' for file in artifacts))
print(revision.read_text(),digest.read_text())
