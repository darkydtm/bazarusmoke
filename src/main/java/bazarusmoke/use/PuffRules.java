package bazarusmoke.use;

import java.util.Optional;

public final class PuffRules {
	private PuffRules() {}

	public static final int LONG_PUFF_TICKS = 25;
	public static final int MAX_DRY_PUFFS = 3;
	public static final int LIQUID_CAPACITY_MULTIPLIER = 8;

	public record Puff(boolean longPuff, int spentLiquid, int spentCharge, int spentLife, int durationTicks, boolean burnt) {
		public boolean dry() {
			return spentLiquid == 0;
		}
	}

	public record Strength(int particles, int strength, int ticks) {}

	public record Draw(int power, int nicotine, boolean smoke, boolean burnt, int coilMax, int coilCapacity, int coilLife) {
		public Strength at(int heldTicks) {
			int powerStep = clamp(power, 2, 8);
			int dose = clamp(nicotine, 0, 3);
			int ramp = clamp(heldTicks, 0, LONG_PUFF_TICKS);
			int tier = clamp(coilMax, 4, 8) - 4 + clamp(coilCapacity, 0, 640) / 96;
			int condition = coilCapacity <= 0 ? 4 : (int) (4L * clamp(coilLife, 0, coilCapacity) / coilCapacity);
			int particles = 8 + powerStep * 3 + dose * 2 + tier + condition + ramp * 3 / 5
				+ (smoke ? 4 : 0) - (burnt ? 5 : 0);
			int hit = 5 + powerStep * 2 + dose * 15 + tier + (4 - condition) * 2 + ramp
				+ (smoke ? 19 : 0) + (burnt ? 20 : 0);
			return new Strength(clamp(particles, 1, 64), clamp(hit, 1, 100),
				50 + dose * 3 + ramp / 5 + (burnt ? 4 : 0));
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	public static Optional<Puff> planDry(int stepInHalves, int charge, int coilLife, int burntPuffs, int used) {
		if (used < 0 || used >= MAX_DRY_PUFFS) {
			return Optional.empty();
		}
		return plan(0, stepInHalves, Integer.MAX_VALUE, charge, coilLife, burntPuffs)
			.map(normal -> new Puff(false, 0, normal.spentCharge(), normal.spentLife(), 0, true));
	}

	public static Optional<Puff> plan(int heldTicks, int stepInHalves, int liquid, int charge, int coilLife, int burntPuffs) {
		if (heldTicks < 0 || stepInHalves < 2 || stepInHalves > 8 || coilLife < 0 || burntPuffs < 0 || burntPuffs > 3) {
			return Optional.empty();
		}

		int chargeCost = (stepInHalves + 1) / 2;
		int liquidCost = (chargeCost + 1) / 2;
		boolean burnt = coilLife == 0;
		if (liquid < liquidCost || charge < chargeCost || (burnt && burntPuffs == 0)) {
			return Optional.empty();
		}

		boolean longPuff = heldTicks >= LONG_PUFF_TICKS && liquid >= liquidCost * 2 && charge >= chargeCost * 2
			&& (burnt || coilLife >= chargeCost * 2);
		int multiplier = longPuff ? 2 : 1;
		int duration = stepInHalves * 5 + 10 + (longPuff ? 20 : 0);
		return Optional.of(new Puff(longPuff, liquidCost * multiplier, chargeCost * multiplier,
			Math.min(coilLife, chargeCost * multiplier), burnt ? duration / 2 : duration, burnt));
	}
}
