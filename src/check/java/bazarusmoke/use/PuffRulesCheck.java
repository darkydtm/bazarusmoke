package bazarusmoke.use;

import static bazarusmoke.use.PuffRules.plan;
import static bazarusmoke.catalog.Catalog.MaterialTier.COPPER;
import static bazarusmoke.catalog.Catalog.MaterialTier.NETHERITE;

import java.util.Optional;

import bazarusmoke.use.PuffRules.Hardware;
import bazarusmoke.use.PuffRules.Puff;

public final class PuffRulesCheck {
	private PuffRulesCheck() {}

	public static void main(String[] args) {
		if (!PuffRulesCheck.class.desiredAssertionStatus()) {
			throw new IllegalStateException("Run with -ea");
		}
		checkMeaningfulDuration();
		checkHardwareAndPower();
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

	private static void checkMeaningfulDuration() {
		var tap = plan(0, 2, 8, 24, 40, 3).orElseThrow();
		var held = plan(PuffRules.LONG_PUFF_TICKS, 2, 8, 24, 40, 3).orElseThrow();
		assert tap.durationTicks() >= 80 : "a first puff must last at least four seconds";
		assert held.durationTicks() >= tap.durationTicks() + 40 : "a long puff must extend the effect by at least two seconds";
	}

	private static void checkHardwareAndPower() {
		var copper = new Hardware(COPPER, COPPER, COPPER, COPPER);
		var top = new Hardware(NETHERITE, NETHERITE, NETHERITE, NETHERITE);
		var base = pod(0, 4, copper);
		var battery = pod(0, 4, new Hardware(NETHERITE, COPPER, COPPER, COPPER));
		var board = pod(0, 4, new Hardware(COPPER, NETHERITE, COPPER, COPPER));
		var coil = pod(0, 4, new Hardware(COPPER, COPPER, NETHERITE, COPPER));
		var tank = pod(0, 4, new Hardware(COPPER, COPPER, COPPER, NETHERITE));
		assert battery.spentCharge() < base.spentCharge() : battery;
		assert board.durationTicks() >= base.durationTicks() + 40 : board;
		assert coil.spentLife() * 2 <= base.spentLife() : coil;
		assert tank.spentLiquid() < base.spentLiquid() && tank.effectUnits() == base.effectUnits() : tank;
		var low = pod(0, 2, top);
		var high = pod(0, 8, top);
		assert high.spentCharge() >= low.spentCharge() * 8 && high.spentLiquid() >= low.spentLiquid() * 3 : high;
		assert high.durationTicks() >= low.durationTicks() * 2 && high.effectUnits() >= low.effectUnits() * 3 : high;
		var longPuff = pod(PuffRules.LONG_PUFF_TICKS, 8, top);
		assert longPuff.effectUnits() - high.effectUnits() == high.effectUnits() : longPuff;
		assert longPuff.spentCharge() == high.spentCharge() * 2 : longPuff;
		assert longPuff.durationTicks() - PuffRules.LONG_PUFF_TICKS > high.durationTicks() + 100 : longPuff;
		var last = PuffRules.planPod(25, 2, 1, 1, 1, 3, copper).orElseThrow();
		assert !last.longPuff() && last.spentCharge() == 1 && last.spentLife() == 1 : last;
		var dry = PuffRules.planDry(2, 1, 1, 3, 0, copper).orElseThrow();
		assert dry.dry() && dry.burnt() && !dry.longPuff() && dry.effectUnits() == 0 && dry.durationTicks() == 0 : dry;
	}

	private static Puff pod(int heldTicks, int power, Hardware hardware) {
		return PuffRules.planPod(heldTicks, power, 64, 96, 160, 3, hardware).orElseThrow();
	}

	private static void checkHoldTimes() {
		Puff shortPuff = new Puff(false, 1, 1, 1, 90, false, 1);
		expect(shortPuff, plan(0, 2, 8, 24, 40, 3));
		expect(shortPuff, plan(9, 2, 8, 24, 40, 3));
		expect(shortPuff, plan(24, 2, 8, 24, 40, 3));
		Puff longPuff = new Puff(true, 2, 2, 2, 158, false, 2);
		expect(longPuff, plan(25, 2, 8, 24, 40, 3));
		expect(longPuff, plan(Integer.MAX_VALUE, 2, 8, 24, 40, 3));
		expect(new Puff(true, 4, 8, 8, 428, false, 4), plan(25, 8, 4, 8, 8, 0));
		expect(new Puff(false, 2, 3, 3, 140, false, 2), plan(10, 5, 2, 3, 3, 0));
	}

	private static void checkLongFallback() {
		expect(new Puff(false, 1, 2, 2, 100, false, 1), plan(25, 3, 1, 24, 40, 3));
		expect(new Puff(false, 2, 4, 4, 240, false, 2), plan(25, 8, 4, 8, 7, 3));
		expect(new Puff(false, 2, 4, 4, 240, false, 2), plan(25, 8, 4, 7, 8, 3));
	}

	private static void checkCoilExhaustion() {
		Puff lastNormal = plan(25, 8, 10, 24, 1, 3).orElseThrow();
		assert lastNormal.equals(new Puff(false, 2, 4, 1, 240, false, 2)) : lastNormal;
		int life = 1 - lastNormal.spentLife();
		int liquid = 10 - lastNormal.spentLiquid();
		int charge = 24 - lastNormal.spentCharge();
		for (int allowance = 3; allowance > 0; allowance--) {
			Puff burnt = plan(10, 8, liquid, charge, life, allowance).orElseThrow();
			assert burnt.equals(new Puff(false, 2, 4, 0, 120, true, 2)) : burnt;
			liquid -= burnt.spentLiquid();
			charge -= burnt.spentCharge();
		}
		assert plan(10, 8, liquid, charge, life, 0).isEmpty() : "burnt allowance exhausted";
		expect(new Puff(false, 1, 2, 0, 50, true, 1), plan(25, 3, 1, 4, 0, 1));
		expect(new Puff(true, 2, 4, 0, 88, true, 2), plan(25, 3, 2, 4, 0, 1));
	}

	private static void checkDryPuffs() {
		var copper = new Hardware(COPPER, COPPER, COPPER, COPPER);
		for (int used = 0; used < 3; used++) {
			expect(new Puff(false, 0, 4, 4, 0, true, 0), PuffRules.planDry(4, 8, 40, 3, used, copper));
		}
		expect(new Puff(false, 0, 4, 0, 0, true, 0), PuffRules.planDry(4, 8, 0, 1, 0, copper));
		assert PuffRules.planDry(4, 8, 40, 3, 3, copper).isEmpty() : "exhausted dry limit";
		assert PuffRules.planDry(4, 1, 40, 3, 0, copper).isEmpty() : "low charge";
		assert PuffRules.planDry(4, 8, 0, 0, 0, copper).isEmpty() : "exhausted coil";
		assert PuffRules.planDry(4, 8, 40, 3, -1, copper).isEmpty() : "negative dry counter";
	}

	private static void checkLongerTorque() {
		for (int power = 2; power <= 8; power++) {
			for (boolean burnt : new boolean[] {false, true}) {
				for (boolean smoke : new boolean[] {false, true}) {
					var nicotineFree = new PuffRules.Draw(power, 0, smoke, burnt, 4, 640, burnt ? 0 : 640);
					for (int held : new int[] {0, 10, PuffRules.LONG_PUFF_TICKS}) {
						var output = nicotineFree.at(held);
						assert output.particles() > 0 && output.strength() == 0 && output.ticks() == 0 : output;
					}
				}
			}
		}
		var nicotine = new PuffRules.Draw(2, 1, false, false, 0, 160, 160);
		assert nicotine.at(0).strength() >= 40 && nicotine.at(0).ticks() >= 50 : "first nicotine puff must be noticeable";
		assert nicotine.at(25).ticks() > nicotine.at(0).ticks() : "longer holds should extend torque";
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
		var low = new PuffRules.Draw(2, 1, false, false, 0, 160, 160).at(0);
		var strong = new PuffRules.Draw(8, 1, false, false, 4, 640, 640);
		var start = strong.at(0);
		var mid = strong.at(10);
		var peak = strong.at(25);
		assert low.particles() > 8 : "low power vapor must beat the old one-shot count";
		assert start.particles() > 20 && start.strength() > 48 : "high power must beat the old short puff";
		assert peak.particles() > 40 && peak.strength() > 72 : "high power must beat the old long puff";
		assert start.particles() < mid.particles() && mid.particles() < peak.particles() : "vapor did not ramp up";
		assert start.strength() < mid.strength() && mid.strength() < peak.strength() : "throat hit did not ramp up";
		assert peak.equals(strong.at(Integer.MAX_VALUE)) : "hold intensity must stop growing";
		var morePower = new PuffRules.Draw(4, 1, false, false, 0, 160, 160).at(0);
		var moreNicotine = new PuffRules.Draw(2, 2, false, false, 0, 160, 160).at(0);
		var betterCoil = new PuffRules.Draw(2, 1, false, false, 4, 640, 640).at(0);
		var worn = new PuffRules.Draw(2, 1, false, false, 0, 160, 1).at(0);
		var burnt = new PuffRules.Draw(2, 1, false, true, 0, 160, 0).at(0);
		var smoke = new PuffRules.Draw(2, 1, true, false, 0, 160, 160).at(0);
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
