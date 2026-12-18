package bazarusmoke.use;

import bazarusmoke.net.ModNetwork;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class PuffVisuals {
	public enum Kind {
		VAPOR, SMOKE
	}

	private PuffVisuals() {
	}

	public static void emit(ServerLevel level, ServerPlayer player, Kind kind, int powerHalves,
		boolean longPuff, int nicotine, boolean burnt) {
		SimpleParticleType particle = burnt ? ModParticles.BURNT.get() : switch (kind) {
			case VAPOR -> ModParticles.VAPOR.get();
			case SMOKE -> ModParticles.SMOKE.get();
		};
		Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.55)).add(0, -0.15, 0);
		int count = (4 + powerHalves * 2) * (longPuff ? 2 : 1);
		level.sendParticles(particle, mouth.x, mouth.y, mouth.z, count, 0.12, 0.08, 0.12, 0.025);
		if (burnt) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.15F);
		}
		int dose = nicotine + (kind == Kind.SMOKE ? 1 : 0);
		if (dose > 0) {
			int strength = dose * (longPuff ? 24 : 16);
			int ticks = 10 + dose * 5 + (longPuff ? 10 : 0);
			ModNetwork.sendTorque(player, strength, ticks);
		}
	}
}
