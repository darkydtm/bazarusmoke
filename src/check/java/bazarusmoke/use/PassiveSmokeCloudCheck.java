package bazarusmoke.use;

import java.util.UUID;

public final class PassiveSmokeCloudCheck {
	private static final UUID OWNER = new UUID(0, 1);
	private static final UUID NEARBY = new UUID(0, 2);
	private static final UUID OTHER = new UUID(0, 3);
	private static final long BORN = 100;

	public static void main(String[] args) {
		overlapUsesEyeRadius();
		scaleKeepsPositiveTorque();
		exposureEligibility();
		expiryTracksParticles();
		System.out.println("PassiveSmokeCloudCheck: 4 checks passed");
	}

	private static void overlapUsesEyeRadius() {
		var cloud = cloud(50, 20);
		assert !cloud.expose(BORN, NEARBY, true, false, 1.01, 0, 0) : "outside radius must not overlap";
		assert !cloud.expose(BORN, NEARBY, true, false, 0.8, 0.8, 0) : "overlap must use a sphere";
		assert cloud.expose(BORN, NEARBY, true, false, 1, 0, 0) : "one block must overlap";
		assert cloud.expose(BORN + 20, OTHER, true, false, 0.6, 1.1, 0) : "the cloud must rise with its particles";
	}

	private static void scaleKeepsPositiveTorque() {
		assert cloud(4, 3).strength() == 1 : "positive strength must have a minimum";
		assert cloud(4, 3).ticks() == 1 : "positive duration must have a minimum";
		assert cloud(50, 20).strength() == 10 : "strength must scale down by five";
		assert cloud(50, 20).ticks() == 5 : "duration must scale down by four";
		assert cloud(100, 40).ticks() == 8 : "duration must cap at eight ticks";
		assert !cloud(0, 20).expose(BORN, NEARBY, true, false, 0, 0, 0) : "zero nicotine must not trigger torque";
		assert !cloud(50, 0).expose(BORN, NEARBY, true, false, 0, 0, 0) : "zero duration must not trigger torque";
	}

	private static void exposureEligibility() {
		var cloud = cloud(50, 20);
		assert cloud.expose(BORN, OWNER, true, false, 0, 0, 0) : "the source player also qualifies in the cloud";
		assert !cloud.expose(BORN, NEARBY, false, false, 0, 0, 0) : "dead targets must be excluded";
		assert !cloud.expose(BORN, NEARBY, true, true, 0, 0, 0) : "spectators must be excluded";
		assert cloud.expose(BORN, NEARBY, true, false, 0, 0, 0) : "live non-spectator targets qualify";
		assert !cloud.expose(BORN + 1, new UUID(0, 2), true, false, 0, 0, 0) : "each UUID qualifies only once per cloud";
		assert cloud.expose(BORN + 1, OTHER, true, false, 0, 0, 0) : "other UUIDs must still qualify";
		assert cloud(50, 20).expose(BORN + 1, NEARBY, true, false, 0, 0, 0) : "a separate cloud tracks exposures independently";
	}

	private static void expiryTracksParticles() {
		var cloud = cloud(50, 20);
		assert !cloud.expired(BORN + 37) : "cloud must live through the last visible tick";
		assert cloud.expired(BORN + 38) : "cloud must expire with the last particles";
	}

	private static PassiveSmokeCloud cloud(int strength, int ticks) {
		return new PassiveSmokeCloud(0, 0, 0, BORN, 30, strength, ticks);
	}
}
