import json
from pathlib import Path


resources = Path(__file__).resolve().parents[2] / 'main' / 'resources' / 'data'
modifier_path = resources / 'bazarusmoke' / 'loot_modifiers' / 'village_disposable.json'
assert modifier_path.is_file(), f'Missing village loot modifier: {modifier_path}'
modifier = json.loads(modifier_path.read_text(encoding='ascii'))

assert modifier['type'] == 'bazarusmoke:village_disposable'
assert modifier['item'] == 'bazarusmoke:disposable_bc5000'
tables, chance = modifier['conditions']
assert tables['condition'] == 'minecraft:any_of'
assert chance == {'condition': 'minecraft:random_chance', 'chance': 0.15}

terms = tables['terms']
allowed = {f'minecraft:chests/village/village_{biome}_house'
	for biome in ('plains', 'desert', 'savanna', 'snowy', 'taiga')}
assert len(terms) == len(allowed)
assert {term['loot_table_id'] for term in terms} == allowed
assert all(term['condition'] == 'forge:loot_table_id' for term in terms)
assert not any((resources / 'minecraft' / 'loot_tables').glob('chests/village/*.json'))

print('Village loot resource: five exact vanilla house IDs, one 15% roll, no table overrides')
