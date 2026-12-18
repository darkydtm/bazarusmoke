import json
from pathlib import Path


resources = Path(__file__).resolve().parents[2] / 'main' / 'resources' / 'data'
allowed = {f'minecraft:chests/village/village_{biome}_house'
	for biome in ('plains', 'desert', 'savanna', 'snowy', 'taiga')}
modifiers = {
	'village_disposable': ('disposable_bc5000', 0.15),
	'village_seeds': ('tobacco_seeds', 0.25),
}
for name, (item, probability) in modifiers.items():
	path = resources / 'bazarusmoke' / 'loot_modifiers' / f'{name}.json'
	modifier = json.loads(path.read_text(encoding='ascii'))
	assert modifier['type'] == 'bazarusmoke:village_disposable'
	assert modifier['item'] == f'bazarusmoke:{item}'
	tables, chance = modifier['conditions']
	assert tables['condition'] == 'minecraft:any_of'
	assert chance == {'condition': 'minecraft:random_chance', 'chance': probability}
	terms = tables['terms']
	assert len(terms) == len(allowed)
	assert {term['loot_table_id'] for term in terms} == allowed
	assert all(term['condition'] == 'forge:loot_table_id' for term in terms)

index = resources / 'forge' / 'loot_modifiers' / 'global_loot_modifiers.json'
assert json.loads(index.read_text(encoding='ascii')) == {
	'replace': False,
	'entries': [f'bazarusmoke:{name}' for name in modifiers],
}
assert not any((resources / 'minecraft' / 'loot_tables').glob('chests/village/*.json'))

print('Village loot resources: five exact house IDs, separate disposable and seed rolls, no table overrides')
