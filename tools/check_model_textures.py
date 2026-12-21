#!/usr/bin/env python3
import json
from pathlib import Path
import sys
from zipfile import Path as ZipPath, ZipFile


RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
MOD_ASSETS = "assets/bazarusmoke"
BLOCK_ATLAS = "assets/minecraft/atlases/blocks.json"


HANDS = tuple(f"{view}_{hand}hand" for view in ("firstperson", "thirdperson") for hand in ("left", "right"))


def resolve_item_model(models, name):
	display = {}
	elements = []
	seen = set()
	current = name
	while True:
		if current in seen or current not in models:
			raise SystemExit(f"Invalid item model inheritance: {name} -> {current}")
		seen.add(current)
		model = models[current]
		while model.get("loader") == "forge:separate_transforms":
			model = model["base"]
		elements = elements or model.get("elements", [])
		transforms = model.get("display", {})
		for context, transform in transforms.items():
			display.setdefault(context, transform)
			if context in ("firstperson_righthand", "thirdperson_righthand"):
				left = context.replace("right", "left")
				display.setdefault(left, transforms.get(left, transform))
		parent = model.get("parent", "")
		if not parent.startswith("bazarusmoke:item/"):
			return elements, display
		current = parent.removeprefix("bazarusmoke:item/")


def model_scale(display, name, context):
	scale = display.get(context, {}).get("scale", [])
	if len(scale) != 3 or min(scale) <= 0:
		raise SystemExit(f"Invalid display scale: {name} ({context})")
	return scale


def check_held_scale(models):
	devices = [name for name in models if name == "cigarette" or name.startswith(("cigarette_", "disposable_", "pod_"))]
	if not devices:
		raise SystemExit("No smoking device models found")
	for name in devices:
		elements, display = resolve_item_model(models, name)
		ground = model_scale(display, name, "ground")
		if not elements:
			raise SystemExit(f"Missing held model geometry: {name}")
		pod = name.startswith("pod_")
		if pod:
			if not all(0.03 <= value <= 0.065 for value in ground):
				raise SystemExit(f"Invalid pod drop scale: {name}")
			for context in ("gui", "fixed"):
				if not all(0.3 <= value <= 0.6 for value in model_scale(display, name, context)):
					raise SystemExit(f"Invalid pod display scale: {name} ({context})")
		height = (max(element["to"][1] for element in elements) - min(element["from"][1] for element in elements)) / 16
		first, third = {"cigarette_half": (0.3, 0.24), "cigarette_spent": (0.18, 0.14)}.get(name, (0.5, 0.4))
		if pod:
			first, third = 0.24, 0.19
		for context in HANDS:
			firstperson = context.startswith("firstperson")
			minimum = first if firstperson else third
			scale = model_scale(display, name, context)
			if height * min(scale) < minimum:
				raise SystemExit(f"Held model is too small: {name} ({context})")
			if pod and max(scale) > (0.35 if firstperson else 0.28):
				raise SystemExit(f"Held pod is too large: {name} ({context})")
			transform = display[context]
			rotation = [0, -90, 25] if firstperson else [0, 0, 0]
			translation = [1.13, 3.2, 1.13] if firstperson else [0, 3, 1]
			if transform.get("rotation", [0, 0, 0]) != rotation or transform.get("translation", [0, 0, 0]) != translation:
				raise SystemExit(f"Invalid held model position: {name} ({context})")


def check_component_scale(models):
	for name in models:
		if name not in {"cartridge", "mouthpiece", "screen"} and not name.startswith(("battery_", "board_", "coil_", "liquid_", "tank_")):
			continue
		elements, display = resolve_item_model(models, name)
		if not elements:
			raise SystemExit(f"Missing component geometry: {name}")
		for context in (*HANDS, "ground"):
			if min(model_scale(display, name, context)) < 0.12:
				raise SystemExit(f"Component is too small: {name} ({context})")


def texture_refs(model):
	yield from model.get("textures", {}).values()
	if model.get("loader") == "forge:separate_transforms":
		yield from texture_refs(model["base"])
		for perspective in model["perspectives"].values():
			yield from texture_refs(perspective)


def check_model_textures(resources):
	model_root = RESOURCES / MOD_ASSETS / "models"
	models = sorted(model_root.rglob("*.json"))
	if not models:
		raise SystemExit("No mod models found")

	textures = {}
	item_models = {}
	for path in models:
		name = path.relative_to(RESOURCES).as_posix()
		model = resources.joinpath(name)
		if not model.is_file():
			raise SystemExit(f"Missing model: {name}")
		data = json.loads(model.read_bytes())
		model_id = path.relative_to(model_root).with_suffix("").as_posix()
		if model_id.startswith("item/"):
			item_models[model_id.removeprefix("item/")] = data
		for reference in texture_refs(data):
			if reference.startswith("bazarusmoke:"):
				textures.setdefault(reference, name)
	check_held_scale(item_models)
	check_component_scale(item_models)
	if not textures:
		raise SystemExit("No mod model textures found")

	atlas = resources.joinpath(BLOCK_ATLAS)
	if not atlas.is_file():
		raise SystemExit(f"Missing blocks atlas: {BLOCK_ATLAS}")
	directories = {"block/", "item/"}
	for source in json.loads(atlas.read_bytes())["sources"]:
		if source["type"] in {"directory", "minecraft:directory"}:
			prefix = source["prefix"]
			if prefix == source["source"] + "/":
				directories.add(prefix)

	for reference, model in sorted(textures.items()):
		path = reference.split(":", 1)[1]
		if not resources.joinpath(f"{MOD_ASSETS}/textures/{path}.png").is_file():
			raise SystemExit(f"Missing texture {reference} in {model}")
		if not any(path.startswith(directory) for directory in directories):
			raise SystemExit(f"Texture {reference} in {model} is not in the blocks atlas")
	print(f"Verified {len(textures)} textures from {len(models)} mod models in the blocks atlas")


if __name__ == "__main__":
	if len(sys.argv) == 1:
		check_model_textures(RESOURCES)
	elif len(sys.argv) == 2:
		with ZipFile(sys.argv[1]) as archive:
			check_model_textures(ZipPath(archive))
	else:
		raise SystemExit(f"Usage: {sys.argv[0]} [production.jar]")
