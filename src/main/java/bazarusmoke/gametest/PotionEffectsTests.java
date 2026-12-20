package bazarusmoke.gametest;

import bazarusmoke.use.PotionEffects;
import bazarusmoke.use.PuffRules;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class PotionEffectsTests {
	@GameTest(template = "empty")
	public static void timedEffectsKeepAmplifierAndUseSuppliedDuration(GameTestHelper helper) {
		var target = helper.spawn(EntityType.PIG, 1, 1, 1);
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0));
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_SWIFTNESS, 15, 1, true);
		assertEffect(helper, target, MobEffects.MOVEMENT_SPEED, 1, 15);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void strongerTimedEffectIsNotReplaced(GameTestHelper helper) {
		var target = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 1, 1);
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 10, 2));
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_SWIFTNESS, 30, 1, false);
		assertEffect(helper, target, MobEffects.MOVEMENT_SPEED, 2, 10);
		helper.runAfterDelay(15, () -> {
			helper.assertTrue(!target.hasEffect(MobEffects.MOVEMENT_SPEED), "Weaker effect was queued behind stronger effect");
			helper.succeed();
		});
	}

	@GameTest(template = "empty")
	public static void equalTimedEffectUsesLongerDurationWithoutStacking(GameTestHelper helper) {
		var target = helper.spawn(EntityType.PIG, 1, 1, 1);
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_SWIFTNESS, 30, 1, false);
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_SWIFTNESS, 20, 1, false);
		assertEffect(helper, target, MobEffects.MOVEMENT_SPEED, 1, 30);
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_SWIFTNESS, 40, 2, false);
		assertEffect(helper, target, MobEffects.MOVEMENT_SPEED, 1, 40);
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_SWIFTNESS, 40, 2, false);
		assertEffect(helper, target, MobEffects.MOVEMENT_SPEED, 1, 40);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void mixedPotionAppliesEachEffect(GameTestHelper helper) {
		var target = helper.spawn(EntityType.PIG, 1, 1, 1);
		PotionEffects.apply(helper.getLevel(), target, Potions.TURTLE_MASTER, 25, 1, false);
		assertEffect(helper, target, MobEffects.MOVEMENT_SLOWDOWN, 3, 25);
		assertEffect(helper, target, MobEffects.DAMAGE_RESISTANCE, 2, 25);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void instantHealingUsesFractionalDoseAndHalvesWhenBurnt(GameTestHelper helper) {
		var target = helper.spawn(EntityType.PIG, 1, 1, 1);
		target.setHealth(4.0F);
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_HEALING, 30, 1, false);
		assertHealth(helper, target, 4.0F + 8.0F / 12, "ordinary Healing II");
		target.setHealth(4.0F);
		PotionEffects.apply(helper.getLevel(), target, Potions.STRONG_HEALING, 15, 1, true);
		assertHealth(helper, target, 4.0F + 8.0F / 24, "burnt Healing II");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void harmingDealsFractionalMagicDamageToLivingTarget(GameTestHelper helper) {
		var target = helper.spawn(EntityType.PIG, 1, 1, 1);
		target.setHealth(4.0F);
		PotionEffects.apply(helper.getLevel(), target, Potions.HARMING, 30, 1, false);
		assertHealth(helper, target, 3.5F, "ordinary Harming");
		assertMagicDamage(helper, target);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void separatedHarmingDosesRespectVanillaCooldown(GameTestHelper helper) {
		var target = helper.spawnWithNoFreeWill(EntityType.PIG, 2, 2, 2);
		target.setNoGravity(true);
		target.setHealth(4.0F);
		PotionEffects.apply(helper.getLevel(), target, Potions.HARMING, 20, 1, false);
		assertHealth(helper, target, 3.5F, "start damage");
		PotionEffects.apply(helper.getLevel(), target, Potions.HARMING, 20, 1, false);
		assertHealth(helper, target, 3.5F, "vanilla blocked equal damage in the same tick");
		target.setDeltaMovement(Vec3.ZERO);
		helper.runAfterDelay(PuffRules.LONG_PUFF_TICKS, () -> {
			assertHealth(helper, target, 3.5F, "before upgrade damage");
			PotionEffects.apply(helper.getLevel(), target, Potions.HARMING, 20, 1, false);
			assertHealth(helper, target, 3.0F, "upgrade damage");
			helper.succeed();
		});
	}

	@GameTest(template = "empty")
	public static void healingAndHarmingInvertOnUndead(GameTestHelper helper) {
		var target = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
		target.setHealth(4.0F);
		PotionEffects.apply(helper.getLevel(), target, Potions.HEALING, 15, 1, true);
		assertHealth(helper, target, 3.75F, "burnt Healing on undead");
		assertMagicDamage(helper, target);
		PotionEffects.apply(helper.getLevel(), target, Potions.HARMING, 30, 2, false);
		assertHealth(helper, target, 3.75F + 8.0F / 12, "ordinary Harming on undead");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void waterDoesNotApplyEffects(GameTestHelper helper) {
		var target = helper.spawn(EntityType.PIG, 1, 1, 1);
		target.setHealth(4.0F);
		PotionEffects.apply(helper.getLevel(), target, Potions.WATER, 40, 2, false);
		helper.assertTrue(target.getActiveEffects().isEmpty(), "Water applied an effect");
		assertHealth(helper, target, 4.0F, "water");
		helper.succeed();
	}

	private static void assertEffect(GameTestHelper helper, LivingEntity target, MobEffect effect, int amplifier, int duration) {
		var active = target.getEffect(effect);
		helper.assertTrue(active != null && active.getAmplifier() == amplifier && active.getDuration() == duration,
			"Expected " + effect.getDescriptionId() + " amplifier " + amplifier + " for " + duration + " ticks, got " + active);
	}

	private static void assertHealth(GameTestHelper helper, LivingEntity target, float expected, String context) {
		helper.assertTrue(Math.abs(target.getHealth() - expected) < 0.0001F,
			context + ": expected health " + expected + ", got " + target.getHealth());
	}

	private static void assertMagicDamage(GameTestHelper helper, LivingEntity target) {
		var source = target.getLastDamageSource();
		helper.assertTrue(source != null && source.is(DamageTypes.MAGIC), "Expected magic damage");
	}
}
