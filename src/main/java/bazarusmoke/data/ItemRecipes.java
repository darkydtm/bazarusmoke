package bazarusmoke.data;

import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.MaterialTier;
import bazarusmoke.catalog.Catalog.Part;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public final class ItemRecipes {
	private static final String MOD = "bazarusmoke:";
	private static final String COPPER = "minecraft:copper_ingot";
	private static final String IRON = "minecraft:iron_ingot";
	private static final String GOLD = "minecraft:gold_ingot";
	private static final String REDSTONE = "minecraft:redstone";
	private static final String STONE = "minecraft:stone";
	private static final String PANE = "minecraft:glass_pane";
	private static final String COAL = "minecraft:coal";
	private static final String NUGGET = "minecraft:iron_nugget";
	private static final String STICK = "minecraft:stick";
	private static final String PAPER = "minecraft:paper";

	record Shaped(List<List<String>> grid, int count, String unlock) {}

	private ItemRecipes() {}

	public static void main(String[] args) throws IOException {
		if (args.length != 1) {
			throw new IllegalArgumentException("Usage: ItemRecipes <resource-root>");
		}
		generate(Path.of(args[0]));
	}

	public static void generate(Path resourceRoot) throws IOException {
		Path data = resourceRoot.resolve("data/bazarusmoke");
		Path recipes = Files.createDirectories(data.resolve("recipes"));
		Path advancements = Files.createDirectories(data.resolve("advancements/recipes"));
		for (var entry : shapedRecipes().entrySet()) {
			String id = entry.getKey();
			Shaped recipe = entry.getValue();
			write(recipes, id, shapedJson(id, recipe));
			write(advancements, id, advancementJson(id, recipe.unlock()));
		}
		write(recipes, "leaf_dried", """
			{
				"type": "minecraft:smelting",
				"category": "misc",
				"ingredient": {"item": "bazarusmoke:leaf_fresh"},
				"result": "bazarusmoke:leaf_dried",
				"experience": 0.0,
				"cookingtime": 200
			}
			""");
		write(advancements, "leaf_dried", advancementJson("leaf_dried", MOD + "leaf_fresh"));
	}

	static Map<String, Shaped> shapedRecipes() {
		var recipes = new LinkedHashMap<String, Shaped>();
		var used = new HashSet<String>();
		for (var part : Catalog.parts().stream().sorted(Comparator.comparing(Part::id)).toList()) {
			String material = part.tier().map(MaterialTier::ingredient).orElse(null);
			var items = componentBudget(part, material);
			if (!items.isEmpty()) {
				add(recipes, used, part.id(), 1, items, material);
			}
		}
		add(recipes, used, "assembly", 1, List.of("minecraft:crafting_table", COPPER, COPPER, IRON, IRON));
		add(recipes, used, "mixer", 1, List.of("minecraft:barrel", COPPER, COPPER, IRON, IRON, "minecraft:glass", REDSTONE));
		add(recipes, used, "charger", 1, List.of(COPPER, COPPER, IRON, IRON, "minecraft:redstone_block"));
		add(recipes, used, "filter", 4, List.of(PAPER));
		add(recipes, used, "capsule_empty", 4, List.of(PAPER, PANE));
		add(recipes, used, "cigarette", 1, List.of(MOD + "leaf_dried", PAPER, MOD + "filter"));
		return recipes;
	}

	private static List<String> componentBudget(Part part, String material) {
		return switch (part.kind()) {
			case HOUSING -> part.family() == Family.KNIGHT80
				? List.of(COPPER, COPPER, IRON, IRON, IRON) : List.of(COPPER, COPPER, COPPER, IRON, IRON);
			case POD, CARTRIDGE -> List.of();
			case SCREEN -> List.of(PANE, REDSTONE);
			case MOUTHPIECE -> List.of(PANE);
			case BATTERY -> switch (part.model()) {
				case "BX-24" -> List.of(material, STONE, STONE);
				case "BX-32" -> List.of(material, material, STONE, STONE);
				case "BX-48" -> List.of(material, material, COAL, COAL);
				case "BX-48P" -> List.of(material, COPPER, COPPER, REDSTONE, REDSTONE);
				case "BX-64P" -> List.of(material, COPPER, COPPER, REDSTONE, REDSTONE, REDSTONE);
				case "BX-64X" -> List.of(material, GOLD, COPPER, COPPER, REDSTONE, REDSTONE, REDSTONE);
				case "BX-80X" -> List.of(material, GOLD, COPPER, COPPER, REDSTONE, REDSTONE);
				case "BX-96X" -> List.of(material, material, GOLD, COPPER, COPPER, REDSTONE, REDSTONE);
				default -> throw missingBudget(part);
			};
			case BOARD -> switch (part.model()) {
				case "PX-200" -> List.of(material, STONE);
				case "PX-250" -> List.of(material, COPPER, REDSTONE);
				case "PX-300" -> List.of(material, COAL, STONE, STONE);
				case "PX-350" -> List.of(material, COPPER, REDSTONE, REDSTONE, STONE);
				case "PX-400" -> List.of(material, IRON, REDSTONE, REDSTONE, REDSTONE);
				case "PX-450" -> List.of(material, GOLD, GOLD, REDSTONE, REDSTONE, REDSTONE);
				default -> throw missingBudget(part);
			};
			case TANK -> switch (part.model()) {
				case "T06" -> List.of(material, PANE, PANE);
				case "T08" -> List.of(material, PANE, PANE, PANE);
				case "T12", "T16" -> List.of(material, PANE, PANE, PANE);
				case "T18" -> List.of(material, PANE, PANE, PANE, PANE);
				case "T24" -> List.of(material, GOLD, PANE, PANE, PANE, PANE);
				default -> throw missingBudget(part);
			};
			case COIL -> switch (part.model()) {
				case "CX-W2", "CX-W2XL" -> List.of(material, STICK, STICK);
				case "CX-W2L" -> List.of(material, material, STICK, STICK);
				case "CX-M3" -> List.of(material, NUGGET, NUGGET, NUGGET);
				case "CX-M3L" -> List.of(material, material, NUGGET, NUGGET, NUGGET);
				case "CX-M4" -> List.of(material, IRON, NUGGET, NUGGET);
				case "CX-M4L" -> List.of(material, material, IRON, NUGGET, NUGGET);
				case "CX-M4XL" -> List.of(material, material, GOLD, IRON, NUGGET, NUGGET);
				default -> throw missingBudget(part);
			};
		};
	}

	private static IllegalArgumentException missingBudget(Part part) {
		return new IllegalArgumentException("No recipe budget for " + part.id());
	}

	private static void add(Map<String, Shaped> recipes, Set<String> used, String id, int count, List<String> items) {
		add(recipes, used, id, count, items, null);
	}

	private static void add(Map<String, Shaped> recipes, Set<String> used, String id, int count, List<String> items,
			String unlock) {
		var costs = new TreeMap<String, Integer>();
		for (String item : items) {
			costs.merge(item, 1, Integer::sum);
		}
		for (int area = items.size(); area <= 9; area++) {
			for (int width = 3; width >= 1; width--) {
				if (area % width != 0 || area / width > 3) {
					continue;
				}
				var remaining = new LinkedHashMap<>(costs);
				remaining.put("", area - items.size());
				var grid = fill(new ArrayList<>(), area, width, remaining, used);
				if (grid != null) {
					if (recipes.putIfAbsent(id, new Shaped(grid, count, unlock == null ? costs.firstKey() : unlock)) != null) {
						throw new IllegalStateException("Duplicate recipe ID: " + id);
					}
					return;
				}
			}
		}
		throw new IllegalStateException("No unique 3x3 layout for " + id + " with budget " + costs);
	}

	private static List<List<String>> fill(List<String> cells, int area, int width, Map<String, Integer> remaining,
			Set<String> used) {
		if (cells.size() == area) {
			var grid = trim(IntStream.range(0, area / width)
				.mapToObj(row -> cells.subList(row * width, (row + 1) * width)).toList());
			return used.add(signature(grid)) ? grid : null;
		}
		for (var entry : remaining.entrySet()) {
			int count = entry.getValue();
			if (count == 0) {
				continue;
			}
			entry.setValue(count - 1);
			cells.add(entry.getKey());
			var grid = fill(cells, area, width, remaining, used);
			if (grid != null) {
				return grid;
			}
			cells.remove(cells.size() - 1);
			entry.setValue(count);
		}
		return null;
	}

	static String canonical(List<List<String>> grid) {
		return signature(trim(grid));
	}

	private static List<List<String>> trim(List<List<String>> grid) {
		int top = grid.size(), bottom = -1, left = grid.get(0).size(), right = -1;
		for (int y = 0; y < grid.size(); y++) {
			for (int x = 0; x < grid.get(y).size(); x++) {
				if (!grid.get(y).get(x).isEmpty()) {
					top = Math.min(top, y);
					bottom = Math.max(bottom, y);
					left = Math.min(left, x);
					right = Math.max(right, x);
				}
			}
		}
		if (bottom < 0) {
			throw new IllegalArgumentException("Empty recipe pattern");
		}
		var rows = new ArrayList<List<String>>();
		for (int y = top; y <= bottom; y++) {
			rows.add(List.copyOf(grid.get(y).subList(left, right + 1)));
		}
		return List.copyOf(rows);
	}

	private static String signature(List<List<String>> grid) {
		String normal = grid.stream().map(row -> String.join(",", row)).collect(Collectors.joining(";"));
		String mirror = grid.stream().map(row -> {
			var reversed = new ArrayList<>(row);
			Collections.reverse(reversed);
			return String.join(",", reversed);
		}).collect(Collectors.joining(";"));
		return normal.compareTo(mirror) <= 0 ? normal : mirror;
	}

	private static String shapedJson(String id, Shaped recipe) {
		var symbols = new LinkedHashMap<String, Character>();
		symbols.put("", ' ');
		var rows = new ArrayList<String>();
		for (var row : recipe.grid()) {
			var pattern = new StringBuilder();
			for (String item : row) {
				pattern.append(symbols.computeIfAbsent(item, unused -> (char) ('A' + symbols.size() - 1)));
			}
			rows.add("\"" + pattern + "\"");
		}
		symbols.remove("");
		String key = symbols.entrySet().stream()
			.map(entry -> "\t\t\"" + entry.getValue() + "\": {\"item\": \"" + entry.getKey() + "\"}")
			.collect(Collectors.joining(",\n"));
		return """
			{
				"type": "minecraft:crafting_shaped",
				"category": "misc",
				"pattern": [%s],
				"key": {
			%s
				},
				"result": {"item": "%s", "count": %s}
			}
			""".formatted(String.join(", ", rows), key, MOD + id, recipe.count());
	}

	private static String advancementJson(String id, String ingredient) {
		String recipe = MOD + id;
		return """
			{
				"parent": "minecraft:recipes/root",
				"criteria": {
					"has_ingredient": {
						"trigger": "minecraft:inventory_changed",
						"conditions": {"items": [{"items": ["%s"]}]}
					},
					"has_the_recipe": {
						"trigger": "minecraft:recipe_unlocked",
						"conditions": {"recipe": "%s"}
					}
				},
				"requirements": [["has_ingredient", "has_the_recipe"]],
				"rewards": {"recipes": ["%s"]}
			}
			""".formatted(ingredient, recipe, recipe);
	}

	private static void write(Path directory, String id, String content) throws IOException {
		Files.writeString(directory.resolve(id + ".json"), content);
	}
}
