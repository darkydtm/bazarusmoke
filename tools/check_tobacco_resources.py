#!/usr/bin/env python3
import json
from pathlib import Path
import unittest


RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = RESOURCES / "assets/bazarusmoke"


class TobaccoResources(unittest.TestCase):
	def load_json(self, path):
		self.assertTrue(path.is_file(), f"Missing {path.relative_to(RESOURCES)}")
		return json.loads(path.read_text(encoding="ascii"))

	def check_model(self, model, parent="minecraft:block/block", slot="parts", sprite="item/parts"):
		self.assertEqual(model["parent"], parent)
		self.assertEqual(model["textures"][slot], f"bazarusmoke:{sprite}")
		texture = ASSETS / "textures" / f"{sprite}.png"
		with texture.open("rb") as image:
			self.assertEqual(image.read(8), b"\x89PNG\r\n\x1a\n", str(texture))
		self.assertTrue(model["elements"])
		for element in model["elements"]:
			self.assertEqual(len(element["from"]), 3)
			self.assertEqual(len(element["to"]), 3)
			for lower, upper in zip(element["from"], element["to"]):
				self.assertTrue(-16 <= lower < upper <= 32)
			self.assertTrue(element["faces"])
			for face in element["faces"].values():
				self.assertEqual(face["texture"], f"#{slot}")
				self.assertEqual(len(face["uv"]), 4)
				self.assertTrue(all(0 <= value <= 16 for value in face["uv"]))
		return model

	def check_item_model(self, name):
		model = self.load_json(ASSETS / "models/item" / f"{name}.json")
		if name.rsplit("/", 1)[-1].startswith("cigarette"):
			self.check_model(model, "bazarusmoke:item/held_cigarette", "material", "tobacco/cigarette-materials")
		elif name == "filter":
			self.check_model(model, "minecraft:block/block", "material", "tobacco/cigarette-materials")
		else:
			self.check_model(model, "bazarusmoke:item/held_device")
		ground_scale = model["display"]["ground"]["scale"]
		self.assertEqual(len(ground_scale), 3)
		self.assertTrue(all(0 < scale < 1 for scale in ground_scale))
		return model

	def test_crop_ages_resolve_to_four_3d_models(self):
		heights = {}
		state = self.load_json(ASSETS / "blockstates/tobacco_crop.json")
		self.assertEqual(set(state["variants"]), {f"age={age}" for age in range(8)})
		for age in range(8):
			with self.subTest(age=age):
				stage = (0, 0, 1, 1, 2, 2, 2, 3)[age]
				ref = state["variants"][f"age={age}"]["model"]
				self.assertEqual(ref, f"bazarusmoke:block/tobacco_crop_stage{stage}")
				model = self.check_model(self.load_json(ASSETS / "models" / f"{ref.split(':')[1]}.json"))
				heights[stage] = max(element["to"][1] for element in model["elements"])
		self.assertEqual(len(heights), 4)
		self.assertTrue(all(heights[stage] < heights[stage + 1] for stage in range(3)))

	def test_harvest_always_has_seeds_but_only_mature_has_a_leaf(self):
		loot = self.load_json(RESOURCES / "data/bazarusmoke/loot_tables/blocks/tobacco_crop.json")
		self.assertEqual(loot["type"], "minecraft:block")
		seed_pool, leaf_pool = loot["pools"]
		for pool, item in ((seed_pool, "tobacco_seeds"), (leaf_pool, "leaf_fresh")):
			self.assertEqual(pool["rolls"], 1)
			self.assertEqual(pool["entries"], [{"type": "minecraft:item", "name": f"bazarusmoke:{item}"}])
			self.assertIn({"condition": "minecraft:survives_explosion"}, pool["conditions"])
		self.assertEqual(len(seed_pool["conditions"]), 1)
		self.assertEqual(len(leaf_pool["conditions"]), 2)
		self.assertIn({
			"condition": "minecraft:block_state_property",
			"block": "bazarusmoke:tobacco_crop",
			"properties": {"age": "7"},
		}, leaf_pool["conditions"])

	def check_sprite_model(self, model, name):
		self.assertEqual(model["parent"], "minecraft:item/generated")
		self.assertEqual(model["textures"]["layer0"], f"bazarusmoke:tobacco/item/{name.replace('_', '-')}")

	def test_tobacco_materials_use_inventory_sprites(self):
		for name in ("tobacco_seeds", "leaf_fresh", "leaf_dried", "capsule_empty", "capsule_filled"):
			with self.subTest(item=name):
				model = self.load_json(ASSETS / "models/item" / f"{name}.json")
				self.check_sprite_model(model, name)
		self.check_item_model("filter")

	def test_cigarette_capsule_uses_a_sprite_only_in_the_inventory(self):
		model = self.load_json(ASSETS / "models/item/cigarette_capsule.json")
		self.assertEqual(model.get("loader"), "forge:separate_transforms")
		self.assertEqual(set(model["perspectives"]), {"gui"})
		self.check_sprite_model(model["perspectives"]["gui"], "cigarette_capsule")
		self.assertEqual(model["base"], {"parent": "bazarusmoke:item/geometry/cigarette_capsule"})
		self.check_item_model("geometry/cigarette_capsule")

	def test_cigarette_appearance_thresholds_are_in_order(self):
		model = self.check_item_model("cigarette")
		states = ("capsule", "lit", "half", "spent")
		self.assertEqual(model["overrides"], [
			{"predicate": {"bazarusmoke:appearance": value / 4}, "model": f"bazarusmoke:item/cigarette_{state}"}
			for value, state in enumerate(states, 1)
		])
		for state in ("lit", "half", "spent"):
			with self.subTest(state=state):
				self.check_item_model(f"cigarette_{state}")

	def test_disposable_appearance_resolves_active_and_empty_models(self):
		for variant in ("bc5000", "os5000"):
			with self.subTest(variant=variant):
				item = f"disposable_{variant}"
				model = self.check_item_model(item)
				self.assertEqual(model["overrides"], [
					{"predicate": {"bazarusmoke:appearance": 1}, "model": f"bazarusmoke:item/{item}_empty"},
				])
				self.check_item_model(f"{item}_empty")


if __name__ == "__main__":
	unittest.main()
