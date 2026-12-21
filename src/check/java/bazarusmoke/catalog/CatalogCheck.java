package bazarusmoke.catalog;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.Catalog.Part;

public final class CatalogCheck {
	private static final Map<String, String> FAMILIES = Map.of(
		"xros", "Vaporesso XROS", "aegis", "Geekvape Aegis Boost",
		"caliburn", "Uwell Caliburn", "argus", "VOOPOO Argus",
		"novo", "SMOK Novo", "nord", "SMOK Nord",
		"luxe", "Vaporesso Luxe", "wenax", "Geekvape Wenax",
		"knight80", "Smoant Knight 80"
	);

	private record Expected(String model, int capacity, int maxStep, List<Integer> steps) {}

	public static void main(String[] args) {
		List<Part> parts = Catalog.parts();
		require(parts.size() == 49, "expected 49 parts, got " + parts.size());
		Map<String, Expected> expected = expectedParts();
		for (Part part : parts) {
			String id = part.id();
			Expected stats = expected.remove(id);
			require(stats != null, "duplicate or unexpected ID: " + id);
			String[] fields = id.split("_", 3);
			require(part.kind() == Kind.valueOf(fields[0].toUpperCase(Locale.ROOT)), id + ": kind");
			Family family = part.kind() == Kind.HOUSING || part.kind() == Kind.POD ? Family.valueOf(fields[1].toUpperCase(Locale.ROOT)) : Family.UNIVERSAL;
			require(part.family() == family, id + ": family");
			require(stats.equals(new Expected(part.model(), part.capacity(), part.maxStep(), part.steps())), id + ": stats");
			String group = switch (part.kind()) {
				case HOUSING, POD -> "pod-devices";
				default -> "pod-components";
			};
			String sprite = group + "/" + id.replace('_', '-');
			require(part.sprite().equals("bazarusmoke:" + sprite), id + ": texture reference");
			if (args.length > 0) {
				require(Files.isRegularFile(Path.of(args[0], "textures", sprite + ".png")), id + ": missing PNG");
				require(Files.isRegularFile(Path.of(args[0], "models", "item", id + ".json")), id + ": missing item model");
			}
		}
		require(expected.isEmpty(), "missing parts: " + expected.keySet());
		Map<String, String> expectedLegacy = new HashMap<>();
		for (String family : FAMILIES.keySet()) {
			if (family.equals("knight80")) {
				continue;
			}
			for (String id : expectedParts().keySet()) {
				if (id.equals("cartridge")) {
					expectedLegacy.put("cartridge_" + family, id);
				} else if (id.startsWith("battery_") || id.startsWith("board_") || id.startsWith("tank_") || id.startsWith("coil_")) {
					int split = id.indexOf('_');
					expectedLegacy.put(id.substring(0, split) + "_" + family + id.substring(split), id);
				}
			}
		}
		require(expectedLegacy.size() == 232 && Catalog.legacyIds().equals(expectedLegacy), "wrong legacy mapping");
		immutable(parts);
		immutable(parts.stream().filter(part -> part.id().equals("board_px_450")).findFirst().orElseThrow().steps());
		System.out.println("CatalogCheck passed: " + parts.size() + " exact parts" + (args.length > 0 ? " with PNGs and item models" : ""));
	}

	private static Map<String, Expected> expectedParts() {
		Map<String, Expected> expected = new HashMap<>();
		for (var family : FAMILIES.entrySet()) {
			String key = family.getKey();
			expected.put("housing_" + key, new Expected(family.getValue(), 0, 0, List.of()));
			expected.put("pod_" + key, new Expected(family.getValue(), 0, 0, List.of()));
		}
		expected.put("cartridge", new Expected("Cartridge", 0, 0, List.of()));
		rows(expected, "battery", "BX-24:96:4 BX-32:128:4 BX-48:192:4 BX-48P:192:6 BX-64P:256:6 BX-64X:256:8 BX-80X:320:8 BX-96X:384:8");
		rows(expected, "board", "PX-200:0:4:24 PX-250:0:4:234 PX-300:0:6:246 PX-350:0:6:23456 PX-400:0:8:2468 PX-450:0:8:2345678");
		rows(expected, "tank", "T06:48:0 T08:64:0 T12:96:0 T16:128:0 T18:144:0 T24:192:0");
		rows(expected, "coil", "CX-W2:160:4 CX-W2L:256:4 CX-W2XL:384:4 CX-M3:256:6 CX-M3L:384:6 CX-M4:384:8 CX-M4L:512:8 CX-M4XL:640:8");
		expected.put("screen", new Expected("Screen", 0, 0, List.of()));
		expected.put("mouthpiece", new Expected("Mouthpiece", 0, 0, List.of()));
		return expected;
	}

	private static void rows(Map<String, Expected> expected, String kind, String data) {
		for (String row : data.split(" ")) {
			String[] fields = row.split(":");
			String model = fields[0];
			String id = kind + "_" + model.toLowerCase(Locale.ROOT).replace('-', '_');
			List<Integer> steps = fields.length == 4 ? fields[3].chars().mapToObj(ch -> ch - '0').toList() : List.of();
			expected.put(id, new Expected(model, Integer.parseInt(fields[1]), Integer.parseInt(fields[2]), steps));
		}
	}

	private static void immutable(List<?> list) {
		try {
			list.clear();
			throw new AssertionError("mutable catalog list");
		} catch (UnsupportedOperationException expected) {
			return;
		}
	}

	private static void require(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
