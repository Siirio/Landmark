"""Lists block, feature and biome ids our data names that a Minecraft version no longer has: python ports/check_ids.py 1.21.1"""
import json, re, sys, zipfile
from pathlib import Path

MOD = Path(__file__).resolve().parent.parent
z = zipfile.ZipFile(Path.home() / '.gradle/caches/fabric-loom' / sys.argv[1] / 'minecraft-client.jar')
names = z.namelist()
def ids(prefix):
    return {n[len(prefix):-5] for n in names if n.startswith(prefix) and n.endswith('.json')}
blocks = ids('assets/minecraft/blockstates/')
placed = ids('data/minecraft/worldgen/placed_feature/')
configured = ids('data/minecraft/worldgen/configured_feature/')
biomes = ids('data/minecraft/worldgen/biome/')
missing = {}
def walk(node, key, file):
    if isinstance(node, dict):
        if str(node.get('Name', '')).startswith('minecraft:') and node['Name'][10:] not in blocks:
            missing.setdefault('block ' + node['Name'], file)
        if key == 'features' and 'features' in node:
            pass
        for k, v in node.items():
            walk(v, k, file)
    elif isinstance(node, list):
        for v in node:
            walk(v, key, file)
    elif isinstance(node, str) and node.startswith('minecraft:'):
        name = node[10:]
        if key == 'features' and name not in placed:
            missing.setdefault('placed feature ' + node, file)
        if key == 'feature' and name not in configured and name not in placed:
            missing.setdefault('feature ' + node, file)
        if key == 'biomes' and name not in biomes:
            missing.setdefault('biome ' + node, file)
for root in (MOD / 'ports' / sys.argv[1]).glob('*/src/main/resources'):
    for f in root.rglob('*.json'):
        walk(json.loads(f.read_text(encoding='utf-8')), None, f.name)
java = ''.join(f.read_text(encoding='utf-8') for f in (MOD / 'ports' / sys.argv[1] / 'common/src/main/java').rglob('*.java'))
for name in set(re.findall(r'"minecraft:([a-z_]+)(?:\[[^"]*)?"', java)):
    if name not in blocks and name not in placed and name not in biomes and name not in configured:
        missing.setdefault('name in code minecraft:' + name, 'java')
print(len(missing), 'missing')
for k, v in sorted(missing.items()):
    print(' ', k, '<-', v)
