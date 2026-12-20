import json
import re
from collections import Counter
from pathlib import Path


LANG = Path(__file__).resolve().parents[2] / 'main' / 'resources' / 'assets' / 'bazarusmoke' / 'lang'
LOCALES = ('en_us', 'ru_ru', 'fr_fr', 'es_es', 'zh_cn', 'ar_sa')
FORMAT = re.compile(r'%%|%(?:([1-9][0-9]*)\$)?s|%')
JEI_FORMATS = {
	'gui.bazarusmoke.jei.charge': 0,
	'tooltip.bazarusmoke.jei.assembly_example': 0,
	'tooltip.bazarusmoke.jei.optional_screen': 0,
	'tooltip.bazarusmoke.jei.returned_parts': 0,
	'tooltip.bazarusmoke.jei.if_installed': 0,
	'tooltip.bazarusmoke.jei.liquid': 3,
	'tooltip.bazarusmoke.jei.charge': 2,
	'tooltip.bazarusmoke.jei.needs_charge': 0,
	'tooltip.bazarusmoke.jei.charge_example': 2,
}
ITEM_FORMATS = {
	'tooltip.bazarusmoke.contents.liquid': 2,
	'tooltip.bazarusmoke.contents.composition': 2,
	'tooltip.bazarusmoke.contents.strong': 1,
	'tooltip.bazarusmoke.contents.extended': 1,
	'tooltip.bazarusmoke.contents.tobacco': 2,
	'tooltip.bazarusmoke.device.charge': 2,
	'tooltip.bazarusmoke.device.coil_life': 2,
	'tooltip.bazarusmoke.device.power': 1,
	'tooltip.bazarusmoke.device.unassembled': 0,
	'tooltip.bazarusmoke.device.no_cartridge': 0,
}


def unique_keys(pairs):
	result = {}
	for key, value in pairs:
		if key in result:
			raise ValueError(f'duplicate key: {key}')
		result[key] = value
	return result


def placeholders(value):
	arguments = Counter()
	implicit = 1
	for match in FORMAT.finditer(value):
		if match[0] == '%':
			raise ValueError('invalid format specifier')
		if match[0] == '%%':
			continue
		index = match[1]
		arguments[int(index) if index else implicit] += 1
		if not index:
			implicit += 1
	return arguments


def read_locale(locale):
	path = LANG / f'{locale}.json'
	try:
		entries = json.loads(path.read_text(encoding='ascii'), object_pairs_hook=unique_keys)
		if not isinstance(entries, dict) or not entries:
			raise ValueError('expected a non-empty JSON object')
		formats = {}
		for key, value in entries.items():
			if not isinstance(value, str) or not value.strip():
				raise ValueError(f'{key}: expected a non-empty string')
			try:
				formats[key] = placeholders(value)
			except ValueError as error:
				raise ValueError(f'{key}: {error}') from error
		return formats
	except (OSError, ValueError) as error:
		raise SystemExit(f'{locale}: {error}') from error


def main():
	missing = [locale for locale in LOCALES if not (LANG / f'{locale}.json').is_file()]
	if missing:
		raise SystemExit(f'Missing localization files: {", ".join(missing)}')
	reference = read_locale('en_us')
	for key, count in (JEI_FORMATS | ITEM_FORMATS).items():
		expected = Counter(range(1, count + 1))
		if reference.get(key) != expected:
			raise SystemExit(f'en_us: {key}: missing or does not have {count} format arguments')
	for locale in LOCALES[1:]:
		entries = read_locale(locale)
		missing = reference.keys() - entries.keys()
		extra = entries.keys() - reference.keys()
		if missing or extra:
			raise SystemExit(f'{locale}: missing keys {sorted(missing)}; extra keys {sorted(extra)}')
		for key, expected in reference.items():
			if entries[key] != expected:
				raise SystemExit(f'{locale}: {key}: expected argument counts {dict(expected)}, got {dict(entries[key])}')
	print(f'Localization: {len(LOCALES)} locales, {len(reference)} keys each, matching format arguments')


if __name__ == '__main__':
	main()
