package bazarusmoke.use;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class PassiveSmokeCloud {
	private static final double RADIUS = 1.0;
	private static final int MAX_TICKS = 8;
	private static final int PARTICLE_TAIL_TICKS = 8;
	private static final double PARTICLE_RISE = 0.035;
	private static final double PARTICLE_FRICTION = 0.96F;

	private final UUID owner;
	private final double x;
	private final double y;
	private final double z;
	private final long born;
	private final long expires;
	private final int strength;
	private final int ticks;
	private final Set<UUID> exposed = new HashSet<>();

	PassiveSmokeCloud(UUID owner, double x, double y, double z, long born, int particleLifetime, int directStrength, int directTicks) {
		this.owner = owner;
		this.x = x;
		this.y = y;
		this.z = z;
		this.born = born;
		expires = born + particleLifetime + PARTICLE_TAIL_TICKS;
		strength = directStrength <= 0 ? 0 : Math.max(1, directStrength / 5);
		ticks = directTicks <= 0 ? 0 : Math.min(MAX_TICKS, Math.max(1, directTicks / 4));
	}

	int strength() {
		return strength;
	}

	int ticks() {
		return ticks;
	}

	boolean expired(long now) {
		return now >= expires;
	}

	boolean expose(long now, UUID player, boolean alive, boolean spectator, double eyeX, double eyeY, double eyeZ) {
		if (strength == 0 || ticks == 0 || expired(now) || !alive || spectator || owner.equals(player)) {
			return false;
		}
		// follow the mean vertical drift from vapor particle velocity and friction
		double rise = PARTICLE_RISE * (1 - Math.pow(PARTICLE_FRICTION, now - born)) / (1 - PARTICLE_FRICTION);
		double dx = eyeX - x;
		double dy = eyeY - y - rise;
		double dz = eyeZ - z;
		return dx * dx + dy * dy + dz * dz <= RADIUS * RADIUS && exposed.add(player);
	}
}
