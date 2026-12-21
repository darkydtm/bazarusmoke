package bazarusmoke.catalog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class Catalog {
	public enum Family {
		XROS("Vaporesso XROS"),
		AEGIS("Geekvape Aegis Boost"),
		CALIBURN("Uwell Caliburn"),
		ARGUS("VOOPOO Argus"),
		NOVO("SMOK Novo"),
		NORD("SMOK Nord"),
		LUXE("Vaporesso Luxe"),
		WENAX("Geekvape Wenax"),
		KNIGHT80("Smoant Knight 80"),
		UNIVERSAL("");

		private final String device;

		Family(String device) {
			this.device = device;
		}
	}

	public enum Kind {
		HOUSING, POD, CARTRIDGE, BATTERY, BOARD, TANK, COIL, SCREEN, MOUTHPIECE
	}

	public enum MaterialTier {
		WOOD("oak_planks"), COAL("coal"), COPPER("copper_ingot"), IRON("iron_ingot"), GOLD("gold_ingot"), DIAMOND("diamond");

		private final String material;

		MaterialTier(String material) {
			this.material = material;
		}

		public String ingredient() {
			return "minecraft:" + material;
		}

		public String translationKey() {
			return (this == WOOD ? "block" : "item") + ".minecraft." + material;
		}
	}

	public record Part(String id, Family family, Kind kind, String model, int capacity, int maxStep,
			List<Integer> steps, String sprite) {
		public Part {
			steps = List.copyOf(steps);
		}

		public Optional<MaterialTier> tier() {
			return Optional.ofNullable(switch (id) {
				case "battery_bx_24", "board_px_200", "tank_t06", "coil_cx_w2" -> MaterialTier.WOOD;
				case "battery_bx_32", "board_px_250", "tank_t08", "coil_cx_w2l" -> MaterialTier.COAL;
				case "battery_bx_48", "board_px_300", "tank_t12", "coil_cx_w2xl" -> MaterialTier.COPPER;
				case "battery_bx_48p", "board_px_350", "tank_t16", "coil_cx_m3", "coil_cx_m3l" -> MaterialTier.IRON;
				case "battery_bx_64p", "battery_bx_64x", "board_px_400", "tank_t18", "coil_cx_m4", "coil_cx_m4l" -> MaterialTier.GOLD;
				case "battery_bx_80x", "battery_bx_96x", "board_px_450", "tank_t24", "coil_cx_m4xl" -> MaterialTier.DIAMOND;
				default -> null;
			});
		}
	}

	private static final List<Part> PARTS = buildParts();
	private static final Map<String, String> LEGACY_IDS = buildLegacyIds();

	private Catalog() {}

	public static List<Part> parts() {
		return PARTS;
	}

	public static Map<String, String> legacyIds() {
		return LEGACY_IDS;
	}

	private static Map<String, String> buildLegacyIds() {
		Map<String, String> ids = new HashMap<>();
		for (String family : List.of("xros", "aegis", "caliburn", "argus", "novo", "nord", "luxe", "wenax")) {
			ids.put("cartridge_" + family, "cartridge");
			for (String id : List.of(
				"battery_bx_24", "battery_bx_32", "battery_bx_48", "battery_bx_48p", "battery_bx_64p", "battery_bx_64x", "battery_bx_80x", "battery_bx_96x",
				"board_px_200", "board_px_250", "board_px_300", "board_px_350", "board_px_400", "board_px_450",
				"tank_t06", "tank_t08", "tank_t12", "tank_t16", "tank_t18", "tank_t24",
				"coil_cx_w2", "coil_cx_w2l", "coil_cx_w2xl", "coil_cx_m3", "coil_cx_m3l", "coil_cx_m4", "coil_cx_m4l", "coil_cx_m4xl")) {
				int split = id.indexOf('_');
				ids.put(id.substring(0, split) + "_" + family + id.substring(split), id);
			}
		}
		return Map.copyOf(ids);
	}

	private static List<Part> buildParts() {
		List<Part> parts = new ArrayList<>();
		for (Family family : Family.values()) {
			if (family == Family.UNIVERSAL) {
				continue;
			}
			parts.add(part(family, Kind.HOUSING, family.device, 0, 0, List.of()));
			parts.add(part(family, Kind.POD, family.device, 0, 0, List.of()));
		}
		parts.add(part(Family.UNIVERSAL, Kind.CARTRIDGE, "Cartridge", 0, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-24", 96, 4, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-32", 128, 4, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-48", 192, 4, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-48P", 192, 6, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-64P", 256, 6, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-64X", 256, 8, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-80X", 320, 8, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.BATTERY, "BX-96X", 384, 8, List.of()));

		parts.add(board("PX-200", List.of(2, 4)));
		parts.add(board("PX-250", List.of(2, 3, 4)));
		parts.add(board("PX-300", List.of(2, 4, 6)));
		parts.add(board("PX-350", List.of(2, 3, 4, 5, 6)));
		parts.add(board("PX-400", List.of(2, 4, 6, 8)));
		parts.add(board("PX-450", List.of(2, 3, 4, 5, 6, 7, 8)));

		parts.add(part(Family.UNIVERSAL, Kind.TANK, "T06", 48, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.TANK, "T08", 64, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.TANK, "T12", 96, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.TANK, "T16", 128, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.TANK, "T18", 144, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.TANK, "T24", 192, 0, List.of()));

		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-W2", 160, 4, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-W2L", 256, 4, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-W2XL", 384, 4, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-M3", 256, 6, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-M3L", 384, 6, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-M4", 384, 8, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-M4L", 512, 8, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.COIL, "CX-M4XL", 640, 8, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.SCREEN, "Screen", 0, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.MOUTHPIECE, "Mouthpiece", 0, 0, List.of()));
		return List.copyOf(parts);
	}

	private static Part board(String model, List<Integer> steps) {
		return part(Family.UNIVERSAL, Kind.BOARD, model, 0, steps.get(steps.size() - 1), steps);
	}

	private static Part part(Family family, Kind kind, String model, int capacity, int maxStep, List<Integer> steps) {
		String stem = kind.name().toLowerCase(Locale.ROOT);
		if (family != Family.UNIVERSAL) {
			stem += "-" + family.name().toLowerCase(Locale.ROOT);
		}
		switch (kind) {
			case BATTERY, BOARD, TANK, COIL -> stem += "-" + model.toLowerCase(Locale.ROOT);
			default -> { }
		}
		String group = switch (kind) {
			case HOUSING, POD -> "pod-devices";
			default -> "pod-components";
		};
		return new Part(stem.replace('-', '_'), family, kind, model, capacity, maxStep, steps,
			"bazarusmoke:" + group + "/" + stem);
	}
}
