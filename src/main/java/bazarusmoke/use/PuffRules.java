package bazarusmoke.use;

import bazarusmoke.catalog.Catalog.MaterialTier;

public final class PuffRules {
	private PuffRules() {}

	public static final int LONG_PUFF_TICKS = 25;
	public static final int MAX_DRY_PUFFS = 3;
	public static final int LIQUID_CAPACITY_MULTIPLIER = 8;

	public static final int COUGH_TICKS = 80;
	static final int PROGRESS_SCALE = 6;
	public static final int BASE_RATE = 3 * PROGRESS_SCALE;
	private static final int POD_REFERENCE_VAPOR = new Draw(2, 0, false, false, 2, 0, 0).vaporRate();
	static final int DRY_REFERENCE_VAPOR = new Draw(2, 0, false, true, 2, 0, 0).vaporRate();
	public static final int UNIT = BASE_RATE * LONG_PUFF_TICKS;

	public record Spend(int units, int remainder) {
		public static Spend from(int units, int remainder, int rate) {
			int used = Math.min(units * UNIT, remainder + rate);
			return new Spend(units - used / UNIT, used % UNIT);
		}
	}

	public record Strength(int lifetime, int strength, int ticks) {}

	public record Draw(int power, int nicotine, boolean smoke, boolean burnt, int coilTier, int coilCapacity, int coilLife) {
		public int vaporRate() {
			double load = powerSpread(powerLoad(clamp(power, 2, 8)));
			return 2 * (22 + (int) Math.round(load * 1.5) + clamp(nicotine, 0, 3) * 3
				+ clamp(coilTier, 0, 4) * 4 + condition() + (smoke ? 4 : 0) - (burnt ? 5 : 0));
		}

		public int resourceRate(int baseRate, int referenceVapor) {
			return (baseRate * vaporRate() + referenceVapor / 2) / referenceVapor;
		}

		private int condition() {
			return coilCapacity <= 0 ? 4 : (int) ((4L * clamp(coilLife, 0, coilCapacity) + coilCapacity - 1) / coilCapacity);
		}

		public Strength at(int heldTicks) {
			double load = powerSpread(powerLoad(clamp(power, 2, 8)));
			int dose = clamp(nicotine, 0, 3);
			int ramp = clamp(heldTicks, 0, LONG_PUFF_TICKS);
			int tier = clamp(coilTier, 0, 4);
			int condition = coilCapacity <= 0 ? 4 : (int) (4L * clamp(coilLife, 0, coilCapacity) / coilCapacity);
			int lifetime = 28 + (int) Math.round(load * 3) + tier * 2 + condition + Math.max(heldTicks, 0) / 4;
			if (dose == 0 || ramp == 0) {
				return new Strength(lifetime, 0, 0);
			}
			int hit = 26 + dose * 16 + (int) Math.round(load * 2) + tier * 2 + (4 - condition) * 2 + ramp
				+ (smoke ? 9 : 0) + (burnt ? 12 : 0);
			int fullDuration = (50 + dose * 5 + LONG_PUFF_TICKS) / 2;
			int duration = Math.round(fullDuration * ramp / (float) LONG_PUFF_TICKS);
			return new Strength(lifetime, clamp(hit, 1, 100), duration);
		}
	}

	private static int powerLoad(int step) {
		return step * step / 4;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static double powerSpread(int previous) {
		return 1 + (previous - 1) * (2.0 / 3.0);
	}

	public record Rates(int liquid, int charge, int wear) {}

	public static Rates rates(Draw draw, MaterialTier battery, MaterialTier coil, MaterialTier tank) {
		return new Rates(discounted(draw.resourceRate(BASE_RATE * 2 / 3, POD_REFERENCE_VAPOR), BASE_RATE * 2 / 3, tank, 18),
			discounted(draw.resourceRate(BASE_RATE / 2, POD_REFERENCE_VAPOR), BASE_RATE / 2, battery, 12),
			discounted(draw.resourceRate(BASE_RATE, POD_REFERENCE_VAPOR), BASE_RATE, coil, 18));
	}

	private static int discounted(int rate, int baseline, MaterialTier tier, int perTier) {
		return rate - Math.max(0, rate - baseline) * tier.ordinal() * perTier / 100;
	}

	public static int effectDuration(int power, int boardTier, int heldTicks, boolean burnt) {
		double load = powerSpread(powerLoad(power));
		double ramp = clamp(heldTicks, 0, LONG_PUFF_TICKS) / (double) LONG_PUFF_TICKS;
		return (int) Math.round(ramp * (140 + load * 18 + boardTier * 15) / (burnt ? 4 : 2));
	}

	public static double effectUnitsPerTick(int power, boolean pod) {
		return (pod ? 3 + (powerSpread(powerLoad(power)) - 1) / 2 : 1) / LONG_PUFF_TICKS;
	}
}
