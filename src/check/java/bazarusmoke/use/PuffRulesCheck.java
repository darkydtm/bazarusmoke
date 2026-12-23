package bazarusmoke.use;

import static bazarusmoke.catalog.Catalog.MaterialTier.COPPER;
import static bazarusmoke.catalog.Catalog.MaterialTier.NETHERITE;

public final class PuffRulesCheck {
	private PuffRulesCheck() {}

	public static void main(String[] args) {
		if (!PuffRulesCheck.class.desiredAssertionStatus()) {
			throw new IllegalStateException("Run with -ea");
		}
		assert PuffRules.effectDuration(8, 4, 0, false) == 0 : "a zero-tick draw must not give an effect";
		assert PuffRules.effectDuration(2, 0, 1, false) == 3 : "one-tick draws must not get a minimum duration";
		assert PuffRules.effectDuration(2, 0, 2, false) == 6;
		assert PuffRules.effectDuration(2, 0, 25, false) == 79;
		assert PuffRules.effectDuration(2, 0, 25, true) == 40;
		assert PuffRules.effectDuration(2, 4, 25, false) == 109;
		assert PuffRules.effectDuration(8, 0, 25, false) == 169;
		var normalDraw = new PuffRules.Draw(2, 0, false, false, 2, 96, 96);
		var highDraw = new PuffRules.Draw(8, 0, false, false, 2, 96, 96);
		var low = PuffRules.rates(normalDraw, COPPER, COPPER, COPPER);
		var high = PuffRules.rates(highDraw, COPPER, COPPER, COPPER);
		assert low.liquid() * 75 == 2 * PuffRules.UNIT : "75 low-power ticks must spend exactly two liquid units";
		assert low.charge() * 50 == PuffRules.UNIT : "50 low-power ticks must spend exactly one charge unit";
		assert low.wear() * 25 == PuffRules.UNIT;
		assert highDraw.vaporRate() > normalDraw.vaporRate();
		assert high.liquid() > low.liquid() && high.charge() > low.charge() && high.wear() > low.wear();
		assert Math.abs(high.liquid() * normalDraw.vaporRate() - low.liquid() * highDraw.vaporRate()) <= normalDraw.vaporRate() / 2;
		assert Math.abs(high.charge() * normalDraw.vaporRate() - low.charge() * highDraw.vaporRate()) <= normalDraw.vaporRate() / 2;
		assert Math.abs(high.wear() * normalDraw.vaporRate() - low.wear() * highDraw.vaporRate()) <= normalDraw.vaporRate() / 2;
		var efficient = PuffRules.rates(highDraw, NETHERITE, NETHERITE, NETHERITE);
		assert efficient.liquid() < high.liquid() && efficient.charge() < high.charge() && efficient.wear() < high.wear();
		var remaining = new PuffRules.Spend(12, 0);
		for (int tick = 1; tick <= 200; tick++) {
			remaining = PuffRules.Spend.from(remaining.units(), remaining.remainder(), low.liquid());
			assert remaining.units() == 12 - tick * 2 / 75;
			assert remaining.remainder() == tick * low.liquid() % PuffRules.UNIT;
		}
		assert PuffRules.Spend.from(1, PuffRules.UNIT - 1, high.liquid()).equals(new PuffRules.Spend(0, 0));
		var noNicotine = new PuffRules.Draw(2, 0, false, false, 0, 0, 0);
		var nicotine = new PuffRules.Draw(2, 1, false, false, 0, 0, 0);
		var highPower = new PuffRules.Draw(8, 1, false, false, 0, 0, 0);
		assert noNicotine.at(25).strength() == 0 && noNicotine.at(25).ticks() == 0;
		assert nicotine.at(0).ticks() == 0 && nicotine.at(1).ticks() == 2 && nicotine.at(25).ticks() == 40
			: "camera effect duration must scale from zero";
		assert nicotine.vaporRate() > noNicotine.vaporRate();
		assert highPower.vaporRate() > nicotine.vaporRate();
		var smoke = new PuffRules.Draw(2, 0, true, false, 0, 0, 0);
		var nicotineSmoke = new PuffRules.Draw(2, 3, true, false, 0, 0, 0);
		assert nicotineSmoke.resourceRate(PuffRules.BASE_RATE, smoke.vaporRate()) > PuffRules.BASE_RATE;
		assert nicotine.at(1).lifetime() > 26 : "even low-power vapor must linger longer than before";
		assert highPower.at(25).lifetime() > nicotine.at(25).lifetime();
		assert nicotine.at(25).lifetime() > nicotine.at(1).lifetime();
		System.out.println("PuffRulesCheck passed");
	}
}
