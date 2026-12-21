package bazarusmoke.use;

import bazarusmoke.catalog.Catalog.MaterialTier;
import java.util.Optional;

public final class PuffRules {
	private PuffRules() {}

	public static final int LONG_PUFF_TICKS = 25;
	public static final int MAX_DRY_PUFFS = 3;
	public static final int LIQUID_CAPACITY_MULTIPLIER = 8;

	public record Puff(boolean longPuff, int spentLiquid, int spentCharge, int spentLife, int durationTicks, boolean burnt,
			int effectUnits) {
		public boolean dry() {
			return spentLiquid == 0;
		}
	}

	public record Strength(int particles, int strength, int ticks) {}

	public record Draw(int power, int nicotine, boolean smoke, boolean burnt, int coilTier, int coilCapacity, int coilLife) {
		public Strength at(int heldTicks) {
			int load = powerLoad(clamp(power, 2, 8));
			int dose = clamp(nicotine, 0, 3);
			int ramp = clamp(heldTicks, 0, LONG_PUFF_TICKS);
			int tier = clamp(coilTier, 0, 4);
			int condition = coilCapacity <= 0 ? 4 : (int) (4L * clamp(coilLife, 0, coilCapacity) / coilCapacity);
			int particles = 7 + load * 3 / 2 + dose * 2 + tier * 3 + condition + ramp * 2 / 3
				+ (smoke ? 4 : 0) - (burnt ? 5 : 0);
			if (dose == 0) {
				return new Strength(clamp(particles, 1, 64), 0, 0);
			}
			int hit = 26 + dose * 16 + load * 2 + tier * 2 + (4 - condition) * 2 + ramp
				+ (smoke ? 9 : 0) + (burnt ? 12 : 0);
			return new Strength(clamp(particles, 1, 64), clamp(hit, 1, 100), 50 + dose * 5 + ramp);
		}
	}

	private static int powerLoad(int step) {
		return step * step / 4;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	public record Hardware(MaterialTier battery, MaterialTier board, MaterialTier coil, MaterialTier tank) {
		public int chargeCost(int power) {
			return discounted(powerLoad(power), battery, 12);
		}
	}

	private static int discounted(int cost, MaterialTier tier, int perTier) {
		return (cost * (100 - tier.ordinal() * perTier) + 99) / 100;
	}

	public static Optional<Puff> planDry(int power, int charge, int coilLife, int burntPuffs, int used, Hardware hardware) {
		if (used < 0 || used >= MAX_DRY_PUFFS) {
			return Optional.empty();
		}
		return planPod(0, power, Integer.MAX_VALUE, charge, coilLife, burntPuffs, hardware)
			.map(normal -> new Puff(false, 0, normal.spentCharge(), normal.spentLife(), 0, true, 0));
	}

	public static Optional<Puff> planPod(int heldTicks, int power, int liquid, int charge, int coilLife, int burntPuffs,
			Hardware hardware) {
		return plan(heldTicks, power, liquid, charge, coilLife, burntPuffs, hardware);
	}

	public static Optional<Puff> plan(int heldTicks, int power, int liquid, int charge, int coilLife, int burntPuffs) {
		return plan(heldTicks, power, liquid, charge, coilLife, burntPuffs, null);
	}

	private static Optional<Puff> plan(int heldTicks, int power, int liquid, int charge, int coilLife, int burntPuffs,
			Hardware hardware) {
		if (heldTicks < 0 || power < 2 || power > 8 || coilLife < 0 || burntPuffs < 0 || burntPuffs > 3) {
			return Optional.empty();
		}

		int load = powerLoad(power);
		int chargeCost = hardware == null ? (power + 1) / 2 : hardware.chargeCost(power);
		int liquidCost = hardware == null ? (chargeCost + 1) / 2 : discounted((load + 1) / 2, hardware.tank(), 18);
		int wear = hardware == null ? chargeCost : discounted(load, hardware.coil(), 18);
		int effectUnits = hardware == null ? liquidCost : 3 + load / 2;
		boolean burnt = coilLife == 0;
		if (liquid < liquidCost || charge < chargeCost || (burnt && burntPuffs == 0)) {
			return Optional.empty();
		}

		boolean longPuff = heldTicks >= LONG_PUFF_TICKS && liquid >= liquidCost * 2 && charge >= chargeCost * 2
			&& (burnt || coilLife >= wear * 2);
		int multiplier = longPuff ? 2 : 1;
		int duration = 80 + load * 10 + (hardware == null ? 0 : hardware.board().ordinal() * 15)
			+ (longPuff ? 60 + load * 8 : 0);
		return Optional.of(new Puff(longPuff, liquidCost * multiplier, chargeCost * multiplier,
			Math.min(coilLife, wear * multiplier), burnt ? duration / 2 : duration, burnt, effectUnits * multiplier));
	}
}
