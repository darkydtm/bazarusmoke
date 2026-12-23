package bazarusmoke.use;

import bazarusmoke.net.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class PuffVisuals {
	private PuffVisuals() {}

	static void exhale(ServerLevel level, ServerPlayer player, PuffRules.Draw draw, int heldTicks) {
		var type = draw.burnt() ? ModParticles.BURNT.get()
			: draw.smoke() ? ModParticles.SMOKE.get() : ModParticles.VAPOR.get();
		var strength = draw.at(heldTicks);
		var particle = new ModParticles.Cloud(type, strength.lifetime());
		Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.55)).add(0, -0.15, 0);
		level.sendParticles(particle, mouth.x, mouth.y, mouth.z, strength.particles(), 0.12, 0.08, 0.12, 0.025);
		PassiveSmoke.add(level, player.getUUID(), mouth, particle.lifetime(), strength.strength(), strength.ticks());
	}

	static void burn(ServerLevel level, ServerPlayer player) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.15F);
	}

	static void startDraw(ServerLevel level, ServerPlayer player) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			ModSounds.DRAW.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
	}

	static void cough(ServerLevel level, ServerPlayer player) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			ModSounds.COUGH.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
	}

	static void draw(ServerPlayer player, PuffRules.Draw draw, int heldTicks) {
		PuffRules.Strength strength = draw.at(heldTicks);
		if (strength.strength() > 0) {
			ModNetwork.sendTorque(player, strength.strength(), strength.ticks(), false);
		}
	}
}
