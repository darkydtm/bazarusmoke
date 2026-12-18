package bazarusmoke.catalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Catalog {
	public enum Family {
		XROS("XROS", "Vaporesso XROS"),
		AEGIS("Aegis", "Geekvape Aegis Boost"),
		CALIBURN("Caliburn", "Uwell Caliburn"),
		ARGUS("Argus", "VOOPOO Argus"),
		NOVO("Novo", "SMOK Novo"),
		NORD("Nord", "SMOK Nord"),
		LUXE("Luxe", "Vaporesso Luxe"),
		WENAX("Wenax", "Geekvape Wenax"),
		UNIVERSAL("", "");

		private final String format;
		private final String device;

		Family(String format, String device) {
			this.format = format;
			this.device = device;
		}
	}

	public enum Kind {
		HOUSING, POD, CARTRIDGE, BATTERY, BOARD, TANK, COIL, SCREEN, MOUTHPIECE
	}

	public record Part(String id, Family family, Kind kind, String model, int capacity, int maxStep,
			List<Integer> steps, String sprite) {
		public Part {
			steps = List.copyOf(steps);
		}
	}

	private static final List<Part> PARTS = buildParts();

	private Catalog() {}

	public static List<Part> parts() {
		return PARTS;
	}

	private static List<Part> buildParts() {
		List<Part> parts = new ArrayList<>();
		for (Family family : Family.values()) {
			if (family == Family.UNIVERSAL) {
				continue;
			}
			parts.add(part(family, Kind.HOUSING, family.device, 0, 0, List.of()));
			parts.add(part(family, Kind.POD, family.device, 0, 0, List.of()));
			parts.add(part(family, Kind.CARTRIDGE, family.format, 0, 0, List.of()));

			parts.add(part(family, Kind.BATTERY, "BX-24", 24, 4, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-32", 32, 4, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-48", 48, 4, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-48P", 48, 6, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-64P", 64, 6, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-64X", 64, 8, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-80X", 80, 8, List.of()));
			parts.add(part(family, Kind.BATTERY, "BX-96X", 96, 8, List.of()));

			parts.add(board(family, "PX-200", List.of(2, 4)));
			parts.add(board(family, "PX-250", List.of(2, 3, 4)));
			parts.add(board(family, "PX-300", List.of(2, 4, 6)));
			parts.add(board(family, "PX-350", List.of(2, 3, 4, 5, 6)));
			parts.add(board(family, "PX-400", List.of(2, 4, 6, 8)));
			parts.add(board(family, "PX-450", List.of(2, 3, 4, 5, 6, 7, 8)));

			parts.add(part(family, Kind.TANK, "T06", 6, 0, List.of()));
			parts.add(part(family, Kind.TANK, "T08", 8, 0, List.of()));
			parts.add(part(family, Kind.TANK, "T12", 12, 0, List.of()));
			parts.add(part(family, Kind.TANK, "T16", 16, 0, List.of()));
			parts.add(part(family, Kind.TANK, "T18", 18, 0, List.of()));
			parts.add(part(family, Kind.TANK, "T24", 24, 0, List.of()));

			parts.add(part(family, Kind.COIL, "CX-W2", 40, 4, List.of()));
			parts.add(part(family, Kind.COIL, "CX-W2L", 64, 4, List.of()));
			parts.add(part(family, Kind.COIL, "CX-W2XL", 96, 4, List.of()));
			parts.add(part(family, Kind.COIL, "CX-M3", 64, 6, List.of()));
			parts.add(part(family, Kind.COIL, "CX-M3L", 96, 6, List.of()));
			parts.add(part(family, Kind.COIL, "CX-M4", 96, 8, List.of()));
			parts.add(part(family, Kind.COIL, "CX-M4L", 128, 8, List.of()));
			parts.add(part(family, Kind.COIL, "CX-M4XL", 160, 8, List.of()));
		}
		parts.add(part(Family.UNIVERSAL, Kind.SCREEN, "Screen", 0, 0, List.of()));
		parts.add(part(Family.UNIVERSAL, Kind.MOUTHPIECE, "Mouthpiece", 0, 0, List.of()));
		return List.copyOf(parts);
	}

	private static Part board(Family family, String model, List<Integer> steps) {
		return part(family, Kind.BOARD, model, 0, steps.get(steps.size() - 1), steps);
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
