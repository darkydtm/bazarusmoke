#!/usr/bin/env python3
from itertools import product
import json
from math import cos, radians, sin, tan
from pathlib import Path
import sys
from zipfile import Path as ZipPath, ZipFile


RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
MOD_ASSETS = "assets/bazarusmoke"
BLOCK_ATLAS = "assets/minecraft/atlases/blocks.json"


HANDS = tuple(f"{view}_{hand}hand" for view in ("firstperson", "thirdperson") for hand in ("left", "right"))


def resolve_item_model(models, name, context=None):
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
			model = model["perspectives"].get(context, model["base"])
		elements = elements or model.get("elements", [])
		transforms = model.get("display", {})
		for slot, transform in transforms.items():
			display.setdefault(slot, transform)
			if slot in ("firstperson_righthand", "thirdperson_righthand"):
				left = slot.replace("right", "left")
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


def display_corners(elements, transform, side):
	rx, ry, rz = transform.get("rotation", (0, 0, 0))
	tx, ty, tz = transform.get("translation", (0, 0, 0))
	# apply minecraft's scale, rotationXYZ, and mirrored left-hand translation
	turns = [(radians(angle), j, k) for angle, j, k in ((side * rz, 0, 1), (side * ry, 2, 0), (rx, 1, 2))]
	for element in elements:
		if element.get("rotation", {}).get("angle", 0):
			raise SystemExit("Display bounds require unrotated elements")
		for corner in product(*zip(element["from"], element["to"])):
			point = [(value - 8) * scale for value, scale in zip(corner, transform["scale"])]
			for angle, j, k in turns:
				a, b = point[j], point[k]
				point[j], point[k] = a * cos(angle) - b * sin(angle), a * sin(angle) + b * cos(angle)
			yield point[0] + side * tx, point[1] + ty, point[2] + tz


def firstperson_edge(corners, side):
	# project the resting vanilla hand with a 70-degree vertical fov and 4:3 aspect
	maximum = 0
	for x, y, z in corners:
		half_height = (0.72 - z / 16) * tan(radians(35))
		if half_height <= 0:
			return float("inf")
		maximum = max(maximum, abs(side * 0.56 + x / 16) / (half_height * 4 / 3), abs(-0.52 + y / 16) / half_height)
	return maximum


def check_item_display(models):
	errors = []
	for name in sorted(models):
		device = name.startswith(("pod_", "disposable_", "cigarette"))
		component = name in {"cartridge", "filter", "mouthpiece", "screen"} or name.startswith((
			"battery_", "board_", "coil_", "housing_", "liquid_", "tank_",
		))
		if not (device or component):
			continue
		elements, display = resolve_item_model(models, name)
		if not elements:
			raise SystemExit(f"Missing item geometry: {name}")
		electronic = name.startswith(("pod_", "disposable_"))
		for context in (*HANDS, "ground", "fixed"):
			model_scale(display, name, context)
			if not (device or context.endswith("hand")):
				continue
			side = -1 if context.endswith("lefthand") else 1
			corners = list(display_corners(elements, display[context], side))
			if electronic and context == "ground":
				y = [point[1] for point in corners]
				if not 2.2 <= max(y) - min(y) <= 4 or min(y) < 0:
					errors.append(f"{name} (ground): drop is too small, too large, or below its anchor")
			if electronic and context == "fixed":
				x, y, _ = zip(*corners)
				if max(max(x) - min(x), max(y) - min(y)) < 7.5 or max(map(abs, (*x, *y))) > 7.8:
					errors.append(f"{name} (fixed): projection is outside frame bounds")
			if device and context.startswith("firstperson"):
				edge = firstperson_edge(corners, side)
				if not 0.80 <= edge <= 0.95:
					errors.append(f"{name} ({context}): projected edge {edge:.2f} outside 0.80-0.95")
			if device and context.startswith("thirdperson"):
				y = [point[1] for point in corners]
				if not min(y) <= 0 <= max(y):
					errors.append(f"{name} ({context}): held mesh misses the palm plane")
			if device and context.endswith("hand"):
				span = max(max(axis) - min(axis) for axis in zip(*corners))
				minimum = 6 if electronic else 2.5 if name == "cigarette_spent" else 4
				if not minimum <= span <= 9:
					errors.append(f"{name} ({context}): held span {span:.2f} outside {minimum}-9 model units")

		gui_elements, gui_display = resolve_item_model(models, name, "gui")
		if not gui_elements and name == "cigarette_capsule":
			continue
		model_scale(gui_display, name, "gui")
		x, y, _ = zip(*display_corners(gui_elements, gui_display["gui"], 1))
		width, height = max(x) - min(x), max(y) - min(y)
		minimum = 12.5 if electronic else 7.8 if name == "cigarette_spent" else 9 if name == "cigarette_half" else 10
		if max(width, height) < minimum or max(map(abs, (*x, *y))) > 7.8:
			errors.append(f"{name} (gui): {width:.2f} x {height:.2f} pixels outside slot bounds")
		if any(abs(min(axis) + max(axis)) / 2 > 0.8 for axis in (x, y)):
			errors.append(f"{name} (gui): projection is not centered")
	if errors:
		raise SystemExit("\n".join(errors))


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
	check_item_display(item_models)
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
