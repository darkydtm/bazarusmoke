package bazarusmoke.use;

import java.util.Optional;

public final class PuffRules {
	private PuffRules() {}

	public record Puff(boolean longPuff, int spentLiquid, int spentCharge, int spentLife, int durationTicks, boolean burnt) {}

	public static Optional<Puff> plan(int heldTicks, int stepInHalves, int liquid, int charge, int coilLife, int burntPuffs) {
		if (heldTicks < 10 || stepInHalves < 2 || stepInHalves > 8 || coilLife < 0 || burntPuffs < 0 || burntPuffs > 3) {
			return Optional.empty();
		}

		int chargeCost = (stepInHalves + 1) / 2;
		int liquidCost = (chargeCost + 1) / 2;
		boolean burnt = coilLife == 0;
		if (liquid < liquidCost || charge < chargeCost || (burnt && burntPuffs == 0)) {
			return Optional.empty();
		}

		boolean longPuff = heldTicks >= 25 && liquid >= liquidCost * 2 && charge >= chargeCost * 2
			&& (burnt || coilLife >= chargeCost * 2);
		int multiplier = longPuff ? 2 : 1;
		int duration = stepInHalves * 5 + 10 + (longPuff ? 20 : 0);
		return Optional.of(new Puff(longPuff, liquidCost * multiplier, chargeCost * multiplier,
			Math.min(coilLife, chargeCost * multiplier), burnt ? duration / 2 : duration, burnt));
	}
}
