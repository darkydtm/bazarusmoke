package bazarusmoke.data;

import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.Catalog.MaterialTier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

public final class ItemRecipesCheck {
	public static void main(String[] args) throws Exception {
		checkCanonicalLayouts();
		check(Arrays.stream(MaterialTier.values()).map(Enum::name).toList()
			.equals(List.of("COPPER", "IRON", "GOLD", "DIAMOND", "NETHERITE")), "Expected five material classes in progression order");
		var recipes = ItemRecipes.shapedRecipes();
		var layouts = new HashSet<String>();
		var variants = new TreeMap<String, List<String>>();
		var tiers = new EnumMap<Kind, EnumSet<MaterialTier>>(Kind.class);
		var tieredKinds = EnumSet.of(Kind.BATTERY, Kind.BOARD, Kind.TANK, Kind.COIL);
		var availableAt = Map.ofEntries(
			Map.entry("minecraft:oak_planks", MaterialTier.COPPER), Map.entry("minecraft:stick", MaterialTier.COPPER),
			Map.entry("minecraft:stone", MaterialTier.COPPER), Map.entry("minecraft:glass_pane", MaterialTier.COPPER),
			Map.entry("minecraft:coal", MaterialTier.COPPER), Map.entry("minecraft:copper_ingot", MaterialTier.COPPER),
			Map.entry("minecraft:iron_ingot", MaterialTier.IRON), Map.entry("minecraft:iron_nugget", MaterialTier.IRON),
			Map.entry("minecraft:redstone", MaterialTier.IRON), Map.entry("minecraft:gold_ingot", MaterialTier.GOLD),
			Map.entry("minecraft:diamond", MaterialTier.DIAMOND),
			Map.entry("minecraft:netherite_ingot", MaterialTier.NETHERITE));
		for (var recipe : recipes.values()) {
			var grid = recipe.grid();
			check(grid.size() <= 3 && grid.get(0).size() <= 3, "Oversized grid: " + grid);
			check(layouts.add(ItemRecipes.canonical(grid)), "Duplicate layout: " + grid);
		}
		for (var part : Catalog.parts()) {
			var recipe = recipes.get(part.id());
			if (part.kind() == Kind.POD || part.kind() == Kind.CARTRIDGE) {
				check(recipe == null, "Unexpected assembly recipe: " + part.id());
				continue;
			}
			check(recipe != null && recipe.count() == 1, "Missing single-output recipe: " + part.id());
			var ingredients = ingredients(recipe);
			check(availableAt.keySet().containsAll(ingredients), "Unknown ingredient: " + part.id());
			check(part.tier().isPresent() == tieredKinds.contains(part.kind()), "Wrong tier assignment: " + part.id());
			part.tier().ifPresent(tier -> {
				check(ingredients.contains(tier.ingredient()), "Missing tier material: " + part.id());
				check(ingredients.stream().map(availableAt::get).allMatch(required -> required.compareTo(tier) <= 0),
					"Ingredient requires a later material tier: " + part.id());
				check(recipe.unlock().equals(tier.ingredient()), "Wrong tier unlock: " + part.id());
				tiers.computeIfAbsent(part.kind(), unused -> EnumSet.noneOf(MaterialTier.class)).add(tier);
			});
			String variant = part.kind() == Kind.HOUSING && part.family() != Family.KNIGHT80 ? "" : part.model();
			var other = variants.putIfAbsent(part.kind() + ":" + variant, ingredients);
			check(other == null || other.equals(ingredients), "Different family cost: " + part.id());
		}
		for (var kind : tieredKinds) {
			check(EnumSet.allOf(MaterialTier.class).equals(tiers.get(kind)), "Missing material tier: " + kind);
		}
		check(recipes.size() == 45, "Expected 9 housings, 30 universal components and six simple recipes: " + recipes.size());
		budget(recipes, "housing_xros", 1, "copper_ingot copper_ingot copper_ingot iron_ingot iron_ingot");
		budget(recipes, "housing_knight80", 1, "copper_ingot copper_ingot iron_ingot iron_ingot iron_ingot");
		budget(recipes, "battery_bx_24", 1, "copper_ingot stone stone");
		budget(recipes, "battery_bx_96x", 1, "copper_ingot copper_ingot netherite_ingot netherite_ingot gold_ingot redstone redstone");
		budget(recipes, "board_px_200", 1, "copper_ingot stone");
		budget(recipes, "board_px_450", 1, "netherite_ingot gold_ingot gold_ingot redstone redstone redstone");
		budget(recipes, "tank_t08", 1, "copper_ingot glass_pane glass_pane glass_pane");
		budget(recipes, "tank_t24", 1, "netherite_ingot gold_ingot glass_pane glass_pane glass_pane glass_pane");
		budget(recipes, "coil_cx_w2", 1, "copper_ingot stick stick");
		budget(recipes, "coil_cx_m4xl", 1, "netherite_ingot netherite_ingot gold_ingot iron_ingot iron_nugget iron_nugget");
		budget(recipes, "screen", 1, "glass_pane redstone");
		budget(recipes, "mouthpiece", 1, "glass_pane");
		budget(recipes, "assembly", 1, "crafting_table copper_ingot copper_ingot iron_ingot iron_ingot");
		budget(recipes, "mixer", 1, "barrel copper_ingot copper_ingot iron_ingot iron_ingot glass redstone");
		budget(recipes, "charger", 1, "copper_ingot copper_ingot iron_ingot iron_ingot redstone_block");
		budget(recipes, "filter", 4, "paper");
		budget(recipes, "capsule_empty", 4, "paper glass_pane");
		budget(recipes, "cigarette", 1, "bazarusmoke:leaf_dried paper bazarusmoke:filter");
		checkFiles(Path.of(args[0]), args.length > 1 ? Path.of(args[1]) : null, recipes);
		System.out.println("Recipe checks passed: " + recipes.size() + " shaped and 1 smelting");
	}

	private static void budget(Map<String, ItemRecipes.Shaped> recipes, String output, int count, String items) {
		var recipe = recipes.get(output);
		var expected = Arrays.stream(items.split(" ")).map(id -> id.contains(":") ? id : "minecraft:" + id).sorted().toList();
		check(recipe != null && recipe.count() == count && ingredients(recipe).equals(expected), "Wrong budget: " + output);
	}

	private static List<String> ingredients(ItemRecipes.Shaped recipe) {
		return recipe.grid().stream().flatMap(List::stream).filter(id -> !id.isEmpty()).sorted().toList();
	}

	private static void checkFiles(Path scratch, Path committed, Map<String, ItemRecipes.Shaped> recipes) throws Exception {
		Path first = scratch.resolve("first");
		Path second = scratch.resolve("second");
		ItemRecipes.generate(first);
		Locale locale = Locale.getDefault(Locale.Category.FORMAT);
		try {
			Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar-EG"));
			ItemRecipes.generate(second);
		} finally {
			Locale.setDefault(Locale.Category.FORMAT, locale);
		}
		var grids = new TreeMap<String, List<List<String>>>();
		var outputs = new HashSet<>(recipes.keySet());
		outputs.add("leaf_dried");
		for (String id : outputs) {
			Path recipe = Path.of("data/bazarusmoke/recipes", id + ".json");
			Path advancement = Path.of("data/bazarusmoke/advancements/recipes", id + ".json");
			for (Path file : List.of(recipe, advancement)) {
				check(Files.mismatch(first.resolve(file), second.resolve(file)) == -1, "Nondeterministic output: " + file);
				if (committed != null) {
					check(Files.mismatch(first.resolve(file), committed.resolve(file)) == -1, "Stale generated file: " + file);
				}
			}
			String recipeJson = Files.readString(first.resolve(recipe));
			String result = "bazarusmoke:" + id;
			if (id.equals("leaf_dried")) {
				check(recipeJson.contains("\"type\": \"minecraft:smelting\"")
					&& recipeJson.contains("\"item\": \"bazarusmoke:leaf_fresh\"")
					&& recipeJson.contains("\"result\": \"" + result + "\""), "Wrong smelting JSON");
			} else {
				check(recipeJson.contains("\"type\": \"minecraft:crafting_shaped\"")
					&& recipeJson.contains("\"result\": {\"item\": \"" + result + "\", \"count\": " + recipes.get(id).count() + "}"),
					"Wrong shaped recipe JSON: " + id);
				var grid = readGrid(recipeJson);
				check(grid.equals(recipes.get(id).grid()), "Wrong serialized grid: " + id);
				grids.put(id, grid);
			}
			String unlock = Files.readString(first.resolve(advancement));
			String unlockItem = id.equals("leaf_dried") ? "bazarusmoke:leaf_fresh" : recipes.get(id).unlock();
			check(unlock.contains("\"parent\": \"minecraft:recipes/root\"")
				&& unlock.contains("\"trigger\": \"minecraft:inventory_changed\"")
				&& unlock.contains("\"items\": [\"" + unlockItem + "\"]")
				&& unlock.contains("\"trigger\": \"minecraft:recipe_unlocked\"")
				&& unlock.contains("\"rewards\": {\"recipes\": [\"" + result + "\"]}"), "Wrong recipe book unlock: " + id);
		}
		for (var entry : grids.entrySet()) {
			var input = new ArrayList<List<String>>();
			for (var row : entry.getValue()) {
				var padded = new ArrayList<>(row);
				while (padded.size() < 3) {
					padded.add("");
				}
				input.add(padded);
			}
			while (input.size() < 3) {
				input.add(List.of("", "", ""));
			}
			checkMatchingGrid(grids, entry.getKey(), input);
		}
		var materials = Map.of('C', "minecraft:copper_ingot", 'N', "minecraft:netherite_ingot", 'G', "minecraft:gold_ingot",
			'R', "minecraft:redstone", 'S', "minecraft:stone");
		checkMatchingGrid(grids, "battery_bx_24", resolve(materials, "   ", "SSC", "   "));
		checkMatchingGrid(grids, "battery_bx_96x", resolve(materials, "GCC", "RNN", "  R"));
	}

	private static void checkMatchingGrid(Map<String, List<List<String>>> recipes, String output, List<List<String>> input) {
		var matches = recipes.entrySet().stream().filter(entry -> matches(entry.getValue(), input)).map(Map.Entry::getKey).toList();
		check(matches.equals(List.of(output)), "Wrong generated matches for " + output + ": " + matches);
	}

	private static boolean matches(List<List<String>> recipe, List<List<String>> input) {
		int width = recipe.get(0).size();
		for (int dy = 0; dy <= 3 - recipe.size(); dy++) {
			for (int dx = 0; dx <= 3 - width; dx++) {
				for (boolean mirror : List.of(false, true)) {
					boolean matches = true;
					for (int y = 0; y < 3; y++) {
						for (int x = 0; x < 3; x++) {
							int row = y - dy;
							int col = x - dx;
							String item = row >= 0 && row < recipe.size() && col >= 0 && col < width
								? recipe.get(row).get(mirror ? width - 1 - col : col) : "";
							matches &= item.equals(input.get(y).get(x));
						}
					}
					if (matches) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static List<List<String>> readGrid(String json) {
		var pattern = Pattern.compile("\"pattern\": \\[([^]]+)\\]").matcher(json);
		check(pattern.find(), "Missing shaped pattern");
		var key = new TreeMap<Character, String>();
		key.put(' ', "");
		Pattern.compile("\"([A-Z])\": \\{\"item\": \"([^\"]+)\"}").matcher(json).results()
			.forEach(match -> key.put(match.group(1).charAt(0), match.group(2)));
		return Pattern.compile("\"([^\"]+)\"").matcher(pattern.group(1)).results()
			.map(match -> match.group(1).chars().mapToObj(ch -> key.get((char) ch)).toList()).toList();
	}

	private static void checkCanonicalLayouts() {
		var key = Map.of('A', "minecraft:copper_ingot", 'B', "minecraft:iron_ingot",
			'X', "minecraft:copper_ingot", 'Y', "minecraft:iron_ingot");
		String line = canonical(key, " AB", "   ", "   ");
		check(line.equals(canonical(key, "   ", " BA", "   ")), "Ignore translations and horizontal mirrors");
		check(line.equals(canonical(key, "YX")), "Compare ingredient IDs rather than key letters");
		check(!line.equals(canonical(key, "A B")), "Preserve internal blanks");
		check(!line.equals(canonical(key, "A", "B")), "Do not normalize rotation");
		check(!canonical(key, "A", "B").equals(canonical(key, "B", "A")), "Do not normalize vertical mirrors");
		check(!line.equals(canonical(key, "AA")), "Distinguish different ingredient IDs");
	}

	private static String canonical(Map<Character, String> key, String... rows) {
		return ItemRecipes.canonical(resolve(key, rows));
	}

	private static List<List<String>> resolve(Map<Character, String> key, String... rows) {
		return Arrays.stream(rows)
			.map(row -> row.chars().mapToObj(ch -> key.getOrDefault((char) ch, "")).toList()).toList();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
