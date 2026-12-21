package bazarusmoke.use;

import static bazarusmoke.catalog.Catalog.MaterialTier.COPPER;
import static bazarusmoke.catalog.Catalog.MaterialTier.NETHERITE;

public final class PuffRulesCheck {
	private PuffRulesCheck() {}

	public static void main(String[] args) {
		if (!PuffRulesCheck.class.desiredAssertionStatus()) {
			throw new IllegalStateException("Run with -ea");
		}
		assert PuffRules.effectDuration(2, 0, 1, false) == 45;
		assert PuffRules.effectDuration(2, 0, 25, false) == 79;
		assert PuffRules.effectDuration(2, 0, 25, true) == 40;
		assert PuffRules.effectDuration(2, 4, 25, false) == 109;
		assert PuffRules.effectDuration(8, 0, 1, false) - PuffRules.effectDuration(2, 0, 1, false) == 50;
		var low = PuffRules.rates(2, COPPER, COPPER, COPPER);
		var high = PuffRules.rates(8, COPPER, COPPER, COPPER);
		assert low.equals(new PuffRules.Rates(3, 3, 3));
		assert high.equals(new PuffRules.Rates(17, 33, 33));
		var efficient = PuffRules.rates(8, NETHERITE, NETHERITE, NETHERITE);
		assert efficient.liquid() < high.liquid() && efficient.charge() < high.charge() && efficient.wear() < high.wear();
		var remaining = new PuffRules.Spend(12, 0);
		for (int tick = 1; tick <= 200; tick++) {
			remaining = PuffRules.Spend.from(remaining.units(), remaining.remainder(), low.liquid());
			assert remaining.units() == 12 - tick / 25;
			assert remaining.remainder() == (tick % 25) * 3;
		}
		assert PuffRules.Spend.from(1, 74, high.liquid()).equals(new PuffRules.Spend(0, 0));
		var noNicotine = new PuffRules.Draw(2, 0, false, false, 0, 0, 0);
		var nicotine = new PuffRules.Draw(2, 1, false, false, 0, 0, 0);
		var highPower = new PuffRules.Draw(8, 1, false, false, 0, 0, 0);
		assert noNicotine.at(25).strength() == 0 && noNicotine.at(25).ticks() == 0;
		assert nicotine.at(0).ticks() == 27 && nicotine.at(25).ticks() == 40;
		assert nicotine.at(1).particles() > 25;
		assert nicotine.at(25).particles() > nicotine.at(1).particles();
		assert nicotine.at(80).particles() > nicotine.at(25).particles();
		assert highPower.at(25).particles() > nicotine.at(25).particles();
		System.out.println("PuffRulesCheck passed");
	}
}
