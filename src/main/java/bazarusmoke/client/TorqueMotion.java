package bazarusmoke.client;

final class TorqueMotion {
	private static final int MAX_STRENGTH = 100;
	private static final int MAX_TICKS = 100;
	private static final int FADE_TICKS = 6;
	private static final int MAX_RADIUS = 6;

	private float strength;
	private int ticks;
	private int fadeTicks;
	private boolean fresh;

	boolean pulse(int strength, int ticks) {
		if (strength <= 0 || ticks <= 0) {
			return false;
		}
		this.strength = Math.min(strength, MAX_STRENGTH) / (float) MAX_STRENGTH;
		this.ticks = Math.min(ticks, MAX_TICKS);
		fadeTicks = Math.min(this.ticks, FADE_TICKS);
		fresh = true;
		return true;
	}

	boolean active() {
		return ticks > 0;
	}

	void tick() {
		if (fresh) {
			fresh = false;
		} else if (active()) {
			ticks--;
		}
	}

	void clear() {
		ticks = 0;
		fresh = false;
	}

	float amount(float partialTick) {
		float progress = fresh ? 0 : Math.max(0, Math.min(partialTick, 1));
		return active() ? strength * Math.min((ticks - progress) / fadeTicks, 1) : 0;
	}

	static int blurRadius(float amount) {
		return (int) Math.ceil(amount * MAX_RADIUS);
	}

	static float dampAngle(float previous, float target, double seconds, float amount) {
		if (amount <= 0) {
			return target;
		}
		float delta = (target - previous) % 360;
		if (delta >= 180) {
			delta -= 360;
		} else if (delta < -180) {
			delta += 360;
		}
		float limit = 20 * amount;
		float lag = (float) (delta * Math.exp(-seconds / (0.16 * amount)));
		return target - Math.max(-limit, Math.min(lag, limit));
	}
}
