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

	static void emit(ServerLevel level, ServerPlayer player, PuffRules.Draw draw, int heldTicks) {
		SimpleParticleType particle = draw.burnt() ? ModParticles.BURNT.get()
			: draw.smoke() ? ModParticles.SMOKE.get() : ModParticles.VAPOR.get();
		Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.55)).add(0, -0.15, 0);
		PuffRules.Strength strength = draw.at(heldTicks);
		level.sendParticles(particle, mouth.x, mouth.y, mouth.z, strength.particles(), 0.12, 0.08, 0.12, 0.025);
		if (draw.burnt() && heldTicks == 0) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.15F);
		}
		ModNetwork.sendTorque(player, strength.strength(), strength.ticks());
	}
}
