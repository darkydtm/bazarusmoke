#!/usr/bin/env python3
import json
from pathlib import Path
import sys
from zipfile import Path as ZipPath, ZipFile


RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
MOD_ASSETS = "assets/bazarusmoke"
BLOCK_ATLAS = "assets/minecraft/atlases/blocks.json"


def check_held_scale(models):
	devices = [name for name in models if name == "cigarette" or name.startswith(("cigarette_", "disposable_", "pod_"))]
	if not devices:
		raise SystemExit("No smoking device models found")
	for name in devices:
		display = {}
		seen = set()
		current = name
		while True:
			if current in seen or current not in models:
				raise SystemExit(f"Invalid item model inheritance: {name} -> {current}")
			seen.add(current)
			model = models[current]
			transforms = model.get("display", {})
			if "ground" in transforms:
				display.setdefault("ground", transforms["ground"])
			for view in ("firstperson", "thirdperson"):
				right = f"{view}_righthand"
				left = f"{view}_lefthand"
				if right in transforms:
					display.setdefault(right, transforms[right])
					display.setdefault(left, transforms.get(left, transforms[right]))
				elif left in transforms:
					display.setdefault(left, transforms[left])
			parent = model.get("parent", "")
			if not parent.startswith("bazarusmoke:item/"):
				break
			current = parent.removeprefix("bazarusmoke:item/")
		ground = display.get("ground", {}).get("scale", [])
		if len(ground) != 3 or min(ground) <= 0:
			raise SystemExit(f"Invalid ground scale: {name}")
		for view, minimum in (("firstperson", 1.2), ("thirdperson", 1.1)):
			for hand in ("left", "right"):
				context = f"{view}_{hand}hand"
				transform = display.get(context, {})
				scale = transform.get("scale", [])
				if len(scale) != 3 or any(value + 1e-8 < base * minimum for value, base in zip(scale, ground)):
					raise SystemExit(f"Held model is too small: {name} ({context})")
				rotation = [0, -90, 25] if view == "firstperson" else [0, 0, 0]
				translation = [1.13, 3.2, 1.13] if view == "firstperson" else [0, 3, 1]
				if transform.get("rotation", [0, 0, 0]) != rotation or transform.get("translation", [0, 0, 0]) != translation:
					raise SystemExit(f"Invalid held model position: {name} ({context})")


def check_model_textures(resources):
	models = sorted((RESOURCES / MOD_ASSETS / "models").rglob("*.json"))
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
		if path.parent.name == "item":
			item_models[path.stem] = data
		for reference in data.get("textures", {}).values():
			if reference.startswith("bazarusmoke:"):
				textures.setdefault(reference, name)
	check_held_scale(item_models)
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
