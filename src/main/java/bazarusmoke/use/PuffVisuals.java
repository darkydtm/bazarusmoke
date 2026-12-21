package bazarusmoke.use;

import bazarusmoke.net.ModNetwork;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class PuffVisuals {
	private PuffVisuals() {}

	static void exhale(ServerLevel level, ServerPlayer player, PuffRules.Draw draw, int heldTicks) {
		SimpleParticleType particle = draw.burnt() ? ModParticles.BURNT.get()
			: draw.smoke() ? ModParticles.SMOKE.get() : ModParticles.VAPOR.get();
		Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.55)).add(0, -0.15, 0);
		level.sendParticles(particle, mouth.x, mouth.y, mouth.z, draw.at(heldTicks).particles(), 0.12, 0.08, 0.12, 0.025);
	}

	static void draw(ServerLevel level, ServerPlayer player, PuffRules.Draw draw, int heldTicks) {
		if (draw.burnt() && heldTicks == 0) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.15F);
		}
		PuffRules.Strength strength = draw.at(heldTicks);
		if (strength.strength() > 0) {
			ModNetwork.sendTorque(player, strength.strength(), strength.ticks());
		}
	}
}
