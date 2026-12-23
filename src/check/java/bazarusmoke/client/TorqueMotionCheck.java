package bazarusmoke.client;

public final class TorqueMotionCheck {
	private static final float EPSILON = 0.001F;

	public static void main(String[] args) {
		boundsAndExpiry();
		passiveExposure();
		fade();
		wrappedAngles();
		frameTime();
		System.out.println("TorqueMotionCheck: 5 checks passed");
	}

	private static void boundsAndExpiry() {
		TorqueMotion motion = new TorqueMotion();
		check(!motion.pulse(0, 10, false), "zero strength must not start a pulse");
		check(!motion.pulse(10, -1, false), "negative duration must not start a pulse");
		check(!motion.active(), "invalid pulses must leave torque inactive");
		check(motion.pulse(Integer.MAX_VALUE, Integer.MAX_VALUE, false), "positive pulse must start");
		near(motion.amount(0), 1, "strength cap");
		for (int tick = 0; tick < 100; tick++) {
			motion.tick();
		}
		check(motion.active(), "pulse must last through the penultimate tick");
		motion.tick();
		check(!motion.active(), "duration cap must expire the pulse");
		near(motion.amount(0), 0, "expired pulse");
		motion.pulse(100, 50, false);
		motion.pulse(40, 1, false);
		check(!motion.pulse(-1, 90, false), "invalid input must not replace the pulse");
		near(motion.amount(0), 0.4F, "valid pulse must replace rather than accumulate");
		motion.tick();
		check(motion.active(), "a one-tick pulse must survive its delivery tick");
		motion.tick();
		check(!motion.active(), "replacement duration must take effect");
		motion.pulse(50, 20, false);
		motion.clear();
		check(!motion.active(), "clear must cancel active torque");
	}

	private static void passiveExposure() {
		TorqueMotion motion = new TorqueMotion();
		check(motion.pulse(15, 2, true), "passive exposure must start while idle");
		motion.tick();
		check(!motion.pulse(20, 8, true), "another cloud must not refresh active passive torque");
		near(motion.amount(0), 0.15F, "overlap must preserve passive strength");
		motion.tick();
		motion.tick();
		check(!motion.active(), "overlap must preserve passive expiry");
		check(motion.pulse(15, 2, true), "passive exposure must start again after expiry");
		check(motion.pulse(90, 30, false), "direct hit must replace active passive torque");
		check(!motion.pulse(20, 8, true), "passive exposure must not replace active direct torque");
		near(motion.amount(0), 0.9F, "overlap must preserve direct strength");
	}

	private static void fade() {
		TorqueMotion motion = new TorqueMotion();
		motion.pulse(50, 20, false);
		near(motion.amount(0), 0.5F, "half strength");
		for (int tick = 0; tick < 20; tick++) {
			motion.tick();
		}
		check(motion.amount(0.5F) < motion.amount(0), "interpolate the fade within the final tick");
		near(motion.amount(1), 0, "end of final tick");
	}

	private static void wrappedAngles() {
		float right = TorqueMotion.dampAngle(179, -179, 0.05, 1);
		float left = TorqueMotion.dampAngle(-179, 179, 0.05, 1);
		check(right < -179 && right > -181, "wrap right along the short arc");
		check(left > 179 && left < 181, "wrap left along the short arc");
		near(TorqueMotion.dampAngle(0, 100, 0.01, 0), 100, "no lag at zero strength");
		check(TorqueMotion.dampAngle(0, 150, 0.001, 1) >= 130, "large turns must bound camera lag");
	}

	private static void frameTime() {
		float single = TorqueMotion.dampAngle(0, 10, 0.04, 1);
		float first = TorqueMotion.dampAngle(0, 10, 0.02, 1);
		float split = TorqueMotion.dampAngle(first, 10, 0.02, 1);
		near(split, single, "equal elapsed time must give equal convergence");
		check(single < TorqueMotion.dampAngle(0, 10, 0.04, 0.5F), "stronger pulse must lag more");
	}

	private static void near(float actual, float expected, String message) {
		check(Math.abs(actual - expected) < EPSILON, message + ": " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
