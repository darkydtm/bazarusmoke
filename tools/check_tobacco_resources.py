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

	def check_texture(self, reference, name, category="tobacco"):
		self.assertEqual(reference, f"bazarusmoke:{category}/{name}")
		texture = ASSETS / "textures" / f"{reference.split(':')[1]}.png"
		with texture.open("rb") as image:
			self.assertEqual(image.read(8), b"\x89PNG\r\n\x1a\n", str(texture))

	def check_item_model(self, name, texture, category="tobacco"):
		model = self.load_json(ASSETS / "models/item" / f"{name}.json")
		parent = "minecraft:item/generated"
		if name == "cigarette" or name.startswith(("cigarette_", "disposable_")):
			parent = "bazarusmoke:item/held_device"
			base = self.load_json(ASSETS / "models/item/held_device.json")
			self.assertEqual(base["parent"], "minecraft:item/generated")
		self.assertEqual(model["parent"], parent)
		self.check_texture(model["textures"]["layer0"], texture, category)
		return model

	def test_crop_ages_resolve_to_four_cutout_models(self):
		state = self.load_json(ASSETS / "blockstates/tobacco_crop.json")
		self.assertEqual(set(state["variants"]), {f"age={age}" for age in range(8)})
		for age in range(8):
			with self.subTest(age=age):
				stage = (0, 0, 1, 1, 2, 2, 2, 3)[age]
				ref = state["variants"][f"age={age}"]["model"]
				self.assertEqual(ref, f"bazarusmoke:block/tobacco_crop_stage{stage}")
				model = self.load_json(ASSETS / "models" / f"{ref.split(':')[1]}.json")
				self.assertEqual(model["parent"], "minecraft:block/crop")
				self.assertEqual(model["render_type"], "minecraft:cutout")
				self.check_texture(model["textures"]["crop"], f"crop-{stage}")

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

	def test_material_models_use_supplied_textures(self):
		for name in ("tobacco_seeds", "leaf_fresh", "leaf_dried", "filter", "capsule_empty", "capsule_filled"):
			with self.subTest(item=name):
				self.check_item_model(name, name.replace("_", "-"))

	def test_cigarette_appearance_thresholds_are_in_order(self):
		model = self.check_item_model("cigarette", "cigarette-unlit")
		states = ("capsule", "lit", "half", "spent")
		self.assertEqual(model["overrides"], [
			{"predicate": {"bazarusmoke:appearance": value / 4}, "model": f"bazarusmoke:item/cigarette_{state}"}
			for value, state in enumerate(states, 1)
		])
		for state in states:
			with self.subTest(state=state):
				self.check_item_model(f"cigarette_{state}", f"cigarette-{state}")

	def test_disposable_appearance_resolves_active_and_empty_models(self):
		for variant in ("bc5000", "os5000"):
			with self.subTest(variant=variant):
				item = f"disposable_{variant}"
				model = self.check_item_model(item, f"{variant}-active", "disposables")
				self.assertEqual(model["overrides"], [
					{"predicate": {"bazarusmoke:appearance": 1}, "model": f"bazarusmoke:item/{item}_empty"},
				])
				self.check_item_model(f"{item}_empty", f"{variant}-empty", "disposables")


if __name__ == "__main__":
	unittest.main()
