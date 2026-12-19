#!/usr/bin/env python3
import json
from pathlib import Path
import sys
from zipfile import Path as ZipPath, ZipFile


RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
MOD_ASSETS = "assets/bazarusmoke"
BLOCK_ATLAS = "assets/minecraft/atlases/blocks.json"


def check_model_textures(resources):
	models = sorted((RESOURCES / MOD_ASSETS / "models").rglob("*.json"))
	if not models:
		raise SystemExit("No mod models found")

	textures = {}
	for path in models:
		name = path.relative_to(RESOURCES).as_posix()
		model = resources.joinpath(name)
		if not model.is_file():
			raise SystemExit(f"Missing model: {name}")
		for reference in json.loads(model.read_bytes()).get("textures", {}).values():
			if reference.startswith("bazarusmoke:"):
				textures.setdefault(reference, name)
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
