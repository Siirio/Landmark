"""Writes a port's common resources from the 1.20.1 mod's: python ports/resources.py 1.21.1
Data folders that Minecraft renamed are renamed, and each loader gets the biome changes in its own form."""
import json, re, shutil, subprocess, sys, zipfile
from pathlib import Path

MOD = Path(__file__).resolve().parent.parent
port = MOD / 'ports' / sys.argv[1]
source, out = MOD / 'src/main/resources', port / 'common/src/main/resources'
shutil.rmtree(out, ignore_errors=True)
RENAMED = {'tags/blocks/': 'tags/block/', 'loot_tables/': 'loot_table/'}
MODIFIERS = {}
for file in source.rglob('*'):
    path = file.relative_to(source).as_posix()
    if file.is_dir() or path.startswith('META-INF/') or path in ('pack.mcmeta', 'landmark.mixins.json') \
            or path.startswith('data/minecraft/worldgen/noise_settings/') or path.startswith('data/minecraft/dimension_type/'):
        continue
    if '/forge/biome_modifier/' in path:
        MODIFIERS[file.name] = file.read_text(encoding='utf-8')
        continue
    for old, new in RENAMED.items():
        path = path.replace('/' + old, '/' + new)
    (out / path).parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(file, out / path)

def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding='utf-8', newline='\n')

mixins = json.loads((source / 'landmark.mixins.json').read_text(encoding='utf-8'))
mixins['compatibilityLevel'] = 'JAVA_21'
del mixins['refmap']
mixins['refmap'] = 'landmark.refmap.json'
write(out / 'landmark.mixins.json', json.dumps(mixins, indent=2))
write(out / 'pack.mcmeta', json.dumps({'pack': {'description': 'Landmark', 'pack_format': 48}}))
access = ('net.minecraft.world.level.levelgen.SurfaceRules$Context', 'net.minecraft.world.level.levelgen.SurfaceRules$SurfaceRule')
write(out / 'META-INF/accesstransformer.cfg', ''.join(f'public {name}\n' for name in access))
version = sys.argv[1]
write(out / 'landmark.accesswidener', ('accessWidener v2 named\n' if version.startswith('1.') else 'accessWidener v2 official\n') + ''.join(
    f'accessible class {name.replace(".", "/")}\n' for name in access))
for loader in ('forge', 'neoforge'):
    folder = port / loader / 'src/main/resources/data/landmark' / loader / 'biome_modifier'
    shutil.rmtree(folder, ignore_errors=True)
    for name, text in MODIFIERS.items():
        write(folder / name, text.replace('"forge:', f'"{loader}:'))
for name, text in MODIFIERS.items():
    write(port / 'fabric/src/main/resources/landmark_biomes' / name, text)

def vanilla(version, path):
    jar = Path.home() / '.gradle/caches/fabric-loom' / version / 'minecraft-client.jar'
    with zipfile.ZipFile(jar) as z:
        return json.loads(z.read(path))

CLASHES = []

def merge(base, ours, theirs, where):
    """Our changes to the 1.20.1 file, replayed on the new version's file."""
    if ours == base:
        return theirs
    if theirs == base or ours == theirs:
        return ours
    if isinstance(base, dict) and isinstance(ours, dict) and isinstance(theirs, dict):
        merged = {}
        for key in list(theirs) + [k for k in ours if k not in theirs]:
            absent = object()
            b, o, t = base.get(key, absent), ours.get(key, absent), theirs.get(key, absent)
            value = merge(b, o, t, f'{where}/{key}')
            if value is not absent:
                merged[key] = value
        return merged
    if isinstance(base, list) and isinstance(ours, list) and isinstance(theirs, list) and len(base) == len(ours) == len(theirs):
        return [merge(b, o, t, f'{where}/{i}') for i, (b, o, t) in enumerate(zip(base, ours, theirs))]
    CLASHES.append(where)
    return ours

version = sys.argv[1]
for kind in ('noise_settings', 'dimension_type'):
    folder = f'data/minecraft/worldgen/noise_settings' if kind == 'noise_settings' else 'data/minecraft/dimension_type'
    for file in (source / folder).glob('*.json'):
        path = f'{folder}/{file.name}'
        merged = merge(vanilla('1.20.1', path), json.loads(file.read_text(encoding='utf-8')), vanilla(version, path), file.stem)
        write(out / path, json.dumps(merged))
subprocess.run(['node', str(MOD / 'bake/biomes.mjs'), '--surface', str(out / 'data/minecraft/worldgen/noise_settings/overworld.json')], check=True, cwd=MOD)
print(sorted(MODIFIERS), 'clashes:', CLASHES)
