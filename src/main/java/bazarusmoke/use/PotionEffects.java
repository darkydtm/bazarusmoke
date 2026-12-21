package bazarusmoke.use;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.Potion;

public final class PotionEffects {
	private PotionEffects() {}

	public static void apply(ServerLevel level, LivingEntity target, Potion potion, int durationTicks, double spentUnits, boolean burnt) {
		double dose = spentUnits / (burnt ? 24.0 : 12.0);
		for (var effect : potion.getEffects()) {
			var type = effect.getEffect();
			if (type.isInstantenous()) {
				if (dose > 0) {
					applyInstant(level, target, type, effect.getAmplifier(), dose);
				}
				continue;
			}
			if (durationTicks <= 0) {
				continue;
			}
			var active = target.getEffect(type);
			int amplifier = effect.getAmplifier();
			if (active != null && (active.getAmplifier() > amplifier || (active.getAmplifier() == amplifier
				&& (active.isInfiniteDuration() || active.getDuration() >= durationTicks)))) {
				continue;
			}
			target.addEffect(new MobEffectInstance(type, durationTicks, amplifier, effect.isAmbient(), effect.isVisible(), effect.showIcon()));
		}
	}

	private static void applyInstant(ServerLevel level, LivingEntity target, MobEffect type, int amplifier, double dose) {
		if (type != MobEffects.HEAL && type != MobEffects.HARM) {
			type.applyInstantenousEffect(null, null, target, amplifier, dose);
			return;
		}

		// keep fractional amounts that the vanilla instant effect rounds to whole points
		boolean inverted = target.isInvertedHealAndHarm();
		boolean heals = type == MobEffects.HEAL ? !inverted : inverted;
		if (heals) {
			target.heal((float) ((4 << amplifier) * dose));
		} else {
			target.hurt(level.damageSources().magic(), (float) ((6 << amplifier) * dose));
		}
	}
}
