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
		checkDryPuffs();
		checkInvalidInputs();
		System.out.println("PuffRulesCheck passed");
	}

	private static void checkHoldTimes() {
		assert plan(9, 2, 8, 24, 40, 3).isEmpty() : "release before 10 ticks";
		Puff shortPuff = new Puff(false, 1, 1, 1, 20, false);
		expect(shortPuff, plan(10, 2, 8, 24, 40, 3));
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

	private static void expect(Puff expected, Optional<Puff> actual) {
		assert actual.equals(Optional.of(expected)) : "expected " + expected + ", got " + actual;
	}
}
