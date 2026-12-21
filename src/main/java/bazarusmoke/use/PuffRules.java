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
	public static final int UNIT = BASE_RATE * LONG_PUFF_TICKS;

	public record Spend(int units, int remainder) {
		public static Spend from(int units, int remainder, int rate) {
			int used = Math.min(units * UNIT, remainder + rate);
			return new Spend(units - used / UNIT, used % UNIT);
		}
	}

	public record Strength(int particles, int lifetime, int strength, int ticks) {}

	public record Draw(int power, int nicotine, boolean smoke, boolean burnt, int coilTier, int coilCapacity, int coilLife) {
		public Strength at(int heldTicks) {
			double load = powerSpread(powerLoad(clamp(power, 2, 8)));
			int dose = clamp(nicotine, 0, 3);
			int ramp = clamp(heldTicks, 0, LONG_PUFF_TICKS);
			int tier = clamp(coilTier, 0, 4);
			int condition = coilCapacity <= 0 ? 4 : (int) (4L * clamp(coilLife, 0, coilCapacity) / coilCapacity);
			int particles = 2 * (22 + (int) Math.round(load * 1.5) + dose * 3 + tier * 4 + condition
				+ Math.max(heldTicks, 0) * 4 / 5 + (smoke ? 4 : 0) - (burnt ? 5 : 0));
			int lifetime = 28 + (int) Math.round(load * 3) + tier * 2 + condition + Math.max(heldTicks, 0) / 4;
			if (dose == 0 || ramp == 0) {
				return new Strength(particles, lifetime, 0, 0);
			}
			int hit = 26 + dose * 16 + (int) Math.round(load * 2) + tier * 2 + (4 - condition) * 2 + ramp
				+ (smoke ? 9 : 0) + (burnt ? 12 : 0);
			int fullDuration = (50 + dose * 5 + LONG_PUFF_TICKS) / 2;
			int duration = Math.round(fullDuration * ramp / (float) LONG_PUFF_TICKS);
			return new Strength(particles, lifetime, clamp(hit, 1, 100), duration);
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

	public static Rates rates(int power, MaterialTier battery, MaterialTier coil, MaterialTier tank) {
		int load = powerLoad(power);
		return new Rates(rate(discounted((load + 1) / 2, tank, 18)) * 2 / 3,
			rate(discounted(load, battery, 12)) / 2, rate(discounted(load, coil, 18)));
	}

	private static int rate(int previous) {
		return (3 + 2 * (previous - 1)) * PROGRESS_SCALE;
	}

	private static int discounted(int cost, MaterialTier tier, int perTier) {
		return (cost * (100 - tier.ordinal() * perTier) + 99) / 100;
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
