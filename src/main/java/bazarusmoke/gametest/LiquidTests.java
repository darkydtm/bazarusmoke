package bazarusmoke.gametest;

import bazarusmoke.item.Liquid;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class LiquidTests {
	@GameTest(template = "empty")
	public static void liquidSurvivesStackSerialization(GameTestHelper helper) {
		ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
		Liquid water = new Liquid(new ResourceLocation("minecraft", "water"), 3);
		helper.assertTrue(Liquid.read(bottle).isEmpty() && Liquid.units(bottle) == 0 && !bottle.hasTag(),
			"missing liquid must read as empty without writing a tag");
		bottle.getOrCreateTag().putInt("OtherState", 42);
		Liquid.write(bottle, water, 12);
		ItemStack loaded = ItemStack.of(bottle.save(new CompoundTag()));
		helper.assertTrue(Liquid.read(loaded).orElseThrow().equals(water) && Liquid.units(loaded) == 12,
			"composition and units must survive stack serialization");
		helper.assertTrue(water.resolvePotion().getEffects().isEmpty(), "water must have no effects");
		Liquid.write(loaded, water, 4);
		helper.assertTrue(Liquid.units(loaded) == 4, "write must replace the previous volume");
		Liquid.clear(loaded);
		helper.assertTrue(Liquid.read(loaded).isEmpty() && Liquid.units(loaded) == 0 && !loaded.getTag().contains("Liquid"),
			"clear must remove the liquid tag");
		helper.assertTrue(loaded.getTag().getInt("OtherState") == 42, "liquid changes must preserve unrelated state");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void invalidLiquidReadsAsEmpty(GameTestHelper helper) {
		ItemStack holder = new ItemStack(Items.GLASS_BOTTLE);
		Liquid water = new Liquid(new ResourceLocation("minecraft", "water"), 0);
		for (String id : new String[]{"minecraft:not_registered", "bazarusmoke:water", "minecraft:empty", "bad id"}) {
			Liquid.write(holder, water, 12);
			holder.getTag().getCompound("Liquid").putString("Potion", id);
			assertEmptyLiquid(helper, holder, "invalid potion ID must not leave usable liquid: " + id);
		}
		for (int nicotine : new int[]{-1, 4}) {
			Liquid.write(holder, water, 12);
			holder.getTag().getCompound("Liquid").putInt("Nicotine", nicotine);
			assertEmptyLiquid(helper, holder, "out-of-range nicotine must not leave usable liquid");
		}
		Liquid.write(holder, water, 12);
		holder.getTag().getCompound("Liquid").remove("Nicotine");
		assertEmptyLiquid(helper, holder, "missing nicotine must not default to zero");
		for (int units : new int[]{-1, 0}) {
			Liquid.write(holder, water, 12);
			holder.getTag().getCompound("Liquid").putInt("Units", units);
			assertEmptyLiquid(helper, holder, "nonpositive units must not leave usable liquid");
		}
		Liquid.write(holder, water, 12);
		holder.getTag().getCompound("Liquid").putDouble("Units", 3.5);
		assertEmptyLiquid(helper, holder, "noninteger units must not be coerced");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void writeRejectsInvalidVolume(GameTestHelper helper) {
		ItemStack holder = new ItemStack(Items.GLASS_BOTTLE);
		Liquid water = new Liquid(new ResourceLocation("minecraft", "water"), 0);
		Liquid.write(holder, water, 8);
		ItemStack original = holder.copy();
		try {
			Liquid.write(holder, water, 0);
			helper.fail("zero units must use the explicit clear operation");
		} catch (IllegalArgumentException expected) {
			helper.assertTrue(ItemStack.matches(holder, original), "rejected writes must preserve the stack");
		}
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void vanillaPotionFormsShareComposition(GameTestHelper helper) {
		Liquid expected = new Liquid(new ResourceLocation("minecraft", "strong_swiftness"), 2);
		for (Item item : new Item[]{Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION}) {
			ItemStack potion = PotionUtils.setPotion(new ItemStack(item), Potions.STRONG_SWIFTNESS);
			Liquid liquid = Liquid.fromPotion(potion, 2).orElseThrow();
			helper.assertTrue(liquid.equals(expected), "potion form must not change the composition");
			helper.assertTrue(liquid.resolvePotion().getEffects().get(0).getAmplifier() == 1,
				"Swiftness II must retain amplifier 1");
		}
		ItemStack water = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
		ListTag effects = new ListTag();
		effects.add(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200).save(new CompoundTag()));
		water.getTag().put("CustomPotionEffects", effects);
		helper.assertTrue(!PotionUtils.getMobEffects(water).isEmpty(), "custom effect fixture must contain an effect");
		helper.assertTrue(Liquid.fromPotion(water, 0).orElseThrow().resolvePotion().getEffects().isEmpty(),
			"water must not inherit custom effects");
		helper.assertTrue(Liquid.fromPotion(water, 4).isEmpty(), "mixer must reject out-of-range nicotine");
		ItemStack forged = new ItemStack(Items.POTION);
		forged.getOrCreateTag().putString("Potion", "minecraft:not_registered");
		helper.assertTrue(Liquid.fromPotion(forged, 0).isEmpty(), "mixer must reject unregistered potion IDs");
		helper.assertTrue(Liquid.fromPotion(new ItemStack(Items.POTION), 0).isEmpty(), "mixer must reject missing potion IDs");
		ItemStack arrow = PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW), Potions.WATER);
		helper.assertTrue(Liquid.fromPotion(arrow, 0).isEmpty(), "mixer must reject other items with potion data");
		helper.succeed();
	}

	private static void assertEmptyLiquid(GameTestHelper helper, ItemStack holder, String message) {
		ItemStack original = holder.copy();
		helper.assertTrue(Liquid.read(holder).isEmpty() && Liquid.units(holder) == 0, message);
		helper.assertTrue(ItemStack.matches(holder, original), "invalid data must not be changed by reads");
	}
}
