package bazarusmoke.use;

import static bazarusmoke.use.PuffRules.plan;

import java.util.Optional;

import bazarusmoke.use.PuffRules.Puff;

public final class PuffRulesCheck {
	private PuffRulesCheck() {}

	public static void main(String[] args) {
		if (!PuffRulesCheck.class.desiredAssertionStatus()) {
			throw new IllegalStateException("Run with -ea");
		}
		checkHoldTimes();
		checkLongFallback();
		checkCoilExhaustion();
		checkWetResourceRequirements();
		checkDryPuffs();
		checkInvalidInputs();
		checkLongerTorque();
		checkLiveStrength();
		System.out.println("PuffRulesCheck passed");
	}

	private static void checkHoldTimes() {
		Puff shortPuff = new Puff(false, 1, 1, 1, 20, false);
		expect(shortPuff, plan(0, 2, 8, 24, 40, 3));
		expect(shortPuff, plan(9, 2, 8, 24, 40, 3));
		expect(shortPuff, plan(24, 2, 8, 24, 40, 3));
		Puff longPuff = new Puff(true, 2, 2, 2, 40, false);
		expect(longPuff, plan(25, 2, 8, 24, 40, 3));
		expect(longPuff, plan(Integer.MAX_VALUE, 2, 8, 24, 40, 3));
		expect(new Puff(true, 4, 8, 8, 70, false), plan(25, 8, 4, 8, 8, 0));
		expect(new Puff(false, 2, 3, 3, 35, false), plan(10, 5, 2, 3, 3, 0));
	}

	private static void checkLongFallback() {
		expect(new Puff(false, 1, 2, 2, 25, false), plan(25, 3, 1, 24, 40, 3));
		expect(new Puff(false, 2, 4, 4, 50, false), plan(25, 8, 4, 8, 7, 3));
		expect(new Puff(false, 2, 4, 4, 50, false), plan(25, 8, 4, 7, 8, 3));
	}

	private static void checkCoilExhaustion() {
		Puff lastNormal = plan(25, 8, 10, 24, 1, 3).orElseThrow();
		assert lastNormal.equals(new Puff(false, 2, 4, 1, 50, false)) : lastNormal;
		int life = 1 - lastNormal.spentLife();
		int liquid = 10 - lastNormal.spentLiquid();
		int charge = 24 - lastNormal.spentCharge();
		for (int allowance = 3; allowance > 0; allowance--) {
			Puff burnt = plan(10, 8, liquid, charge, life, allowance).orElseThrow();
			assert burnt.equals(new Puff(false, 2, 4, 0, 25, true)) : burnt;
			liquid -= burnt.spentLiquid();
			charge -= burnt.spentCharge();
		}
		assert plan(10, 8, liquid, charge, life, 0).isEmpty() : "burnt allowance exhausted";
		expect(new Puff(false, 1, 2, 0, 12, true), plan(25, 3, 1, 4, 0, 1));
		expect(new Puff(true, 2, 4, 0, 22, true), plan(25, 3, 2, 4, 0, 1));
	}

	private static void checkDryPuffs() {
		for (int used = 0; used < 3; used++) {
			expect(new Puff(false, 0, 2, 2, 0, true), PuffRules.planDry(4, 8, 40, 3, used));
		}
		expect(new Puff(false, 0, 2, 0, 0, true), PuffRules.planDry(4, 8, 0, 1, 0));
		assert PuffRules.planDry(4, 8, 40, 3, 3).isEmpty() : "exhausted dry limit";
		assert PuffRules.planDry(4, 1, 40, 3, 0).isEmpty() : "low charge";
		assert PuffRules.planDry(4, 8, 0, 0, 0).isEmpty() : "exhausted coil";
		assert PuffRules.planDry(4, 8, 40, 3, -1).isEmpty() : "negative dry counter";
	}

	private static void checkLongerTorque() {
		var nicotineFree = new PuffRules.Draw(2, 0, false, false, 4, 40, 40);
		assert nicotineFree.at(0).ticks() == 50 : "Torque should last 2.5 seconds after a tap";
		assert nicotineFree.at(25).ticks() > nicotineFree.at(0).ticks() : "longer holds should extend Torque";
	}

	private static void checkWetResourceRequirements() {
		for (int life : new int[] {0, 1, 40}) {
			assert plan(25, 8, 0, 8, life, 3).isEmpty() : "empty tank";
			assert plan(25, 8, 4, 0, life, 3).isEmpty() : "empty battery";
			assert plan(25, 8, 1, 8, life, 3).isEmpty() : "insufficient liquid for short";
			assert plan(25, 8, 4, 3, life, 3).isEmpty() : "insufficient charge for short";
		}
	}

	private static void checkInvalidInputs() {
		assert plan(-1, 2, 8, 24, 40, 3).isEmpty() : "negative hold time";
		assert plan(25, 1, 8, 24, 40, 3).isEmpty() : "power below range";
		assert plan(25, 9, 8, 24, 40, 3).isEmpty() : "power above range";
		assert plan(25, 2, -1, 24, 40, 3).isEmpty() : "negative liquid";
		assert plan(25, 2, 8, -1, 40, 3).isEmpty() : "negative charge";
		assert plan(25, 2, 8, 24, -1, 3).isEmpty() : "negative coil life";
		assert plan(25, 2, 8, 24, 40, -1).isEmpty() : "negative burnt allowance";
		assert plan(25, 2, 8, 24, 0, 4).isEmpty() : "burnt allowance above range";
	}

	private static void checkLiveStrength() {
		var low = new PuffRules.Draw(2, 0, false, false, 4, 40, 40).at(0);
		var strong = new PuffRules.Draw(8, 3, false, false, 8, 160, 160);
		var start = strong.at(0);
		var mid = strong.at(10);
		var peak = strong.at(25);
		assert low.particles() > 8 : "low power vapor must beat the old one-shot count";
		assert start.particles() > 20 && start.strength() > 48 : "high power must beat the old short puff";
		assert peak.particles() > 40 && peak.strength() > 72 : "high power must beat the old long puff";
		assert start.particles() < mid.particles() && mid.particles() < peak.particles() : "vapor did not ramp up";
		assert start.strength() < mid.strength() && mid.strength() < peak.strength() : "throat hit did not ramp up";
		assert peak.equals(strong.at(Integer.MAX_VALUE)) : "hold intensity must stop growing";
		var morePower = new PuffRules.Draw(4, 0, false, false, 4, 40, 40).at(0);
		var moreNicotine = new PuffRules.Draw(2, 1, false, false, 4, 40, 40).at(0);
		var betterCoil = new PuffRules.Draw(2, 0, false, false, 8, 96, 96).at(0);
		var worn = new PuffRules.Draw(2, 0, false, false, 4, 40, 1).at(0);
		var burnt = new PuffRules.Draw(2, 0, false, true, 4, 40, 0).at(0);
		var smoke = new PuffRules.Draw(2, 0, true, false, 4, 40, 40).at(0);
		var cigarette = new PuffRules.Draw(2, 3, true, false, 0, 0, 0);
		assert cigarette.at(0).strength() > 64 && cigarette.at(25).strength() > 96 : "strong smoke must beat the old hit";
		for (var output : new PuffRules.Strength[] {morePower, moreNicotine, betterCoil, smoke}) {
			assert output.particles() > low.particles() && output.strength() > low.strength() : output;
		}
		assert worn.particles() < low.particles() && worn.strength() > low.strength() : worn;
		assert burnt.particles() < worn.particles() && burnt.strength() > worn.strength() : burnt;
		var extreme = new PuffRules.Draw(100, 100, true, true, 100, Integer.MAX_VALUE, Integer.MAX_VALUE).at(100);
		assert extreme.particles() > 0 && extreme.particles() <= 64 : extreme;
		assert extreme.strength() > 0 && extreme.strength() <= 100 && extreme.ticks() > 0 && extreme.ticks() <= 100 : extreme;
	}

	private static void expect(Puff expected, Optional<Puff> actual) {
		assert actual.equals(Optional.of(expected)) : "expected " + expected + ", got " + actual;
	}
}
