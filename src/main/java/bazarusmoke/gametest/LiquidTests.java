package bazarusmoke.gametest;

import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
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

	@GameTest(template = "empty")
	public static void liquidContainerTooltipsShowRealContents(GameTestHelper helper) {
		ItemStack bottle = stack("liquid_bottle");
		ItemStack capsule = stack("capsule_filled");
		ItemStack emptyCapsule = stack("capsule_empty");
		ItemStack disposable = stack("disposable_bc5000");
		ItemStack cigarette = stack("cigarette");
		for (ItemStack empty : List.of(bottle, capsule, emptyCapsule, disposable, cigarette)) {
			helper.assertTrue(tooltip(helper, empty, "contents.composition") == null,
				"empty or uninitialized item should not advertise a composition");
		}
		Liquid liquid = new Liquid(new ResourceLocation("minecraft", "strong_swiftness"), 2);
		Liquid.write(bottle, liquid, 7);
		Liquid.write(capsule, liquid, 6);
		DisposableItem.initialize(disposable, liquid);
		Liquid.write(cigarette, liquid, 6);
		for (ItemStack filled : List.of(bottle, capsule, disposable, cigarette)) {
			assertTooltip(helper, filled, "contents.composition", Component.translatable("tooltip.bazarusmoke.contents.strong",
				Component.translatable("item.minecraft.potion.effect.swiftness")), 2);
		}
		assertTooltip(helper, bottle, "contents.liquid", 7, 96);
		assertTooltip(helper, capsule, "contents.liquid", 6, 6);
		assertTooltip(helper, emptyCapsule, "contents.liquid", 0, 6);
		assertTooltip(helper, disposable, "contents.liquid", 48, 48);
		assertTooltip(helper, cigarette, "contents.tobacco", 6, 6);
		Liquid.write(capsule, liquid, 5);
		helper.assertTrue(tooltip(helper, capsule, "contents.composition") == null, "invalid capsule fill should not be shown");
		Liquid.clear(disposable);
		assertTooltip(helper, disposable, "contents.liquid", 0, 48);
		helper.assertTrue(tooltip(helper, disposable, "contents.composition") == null, "spent disposable should not advertise a composition");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void assembledDeviceTooltipsShowInstalledState(GameTestHelper helper) {
		ItemStack shell = stack("pod_xros");
		assertTooltip(helper, shell, "device.unassembled");
		helper.assertTrue(tooltip(helper, shell, "device.power") == null, "unassembled pod should not advertise power");
		ItemStack battery = stack("battery_bx_48p");
		StackState.setCharge(battery, 7);
		assertTooltip(helper, battery, "device.charge", 7, 192);
		ItemStack pod = StackState.assemble(shell.getItem(), List.of(stack("housing_xros"), battery, stack("board_px_350")));
		assertTooltip(helper, pod, "device.no_cartridge");
		helper.assertTrue(tooltip(helper, pod, "contents.liquid") == null, "missing cartridge should not appear as an empty tank");
		ItemStack tank = stack("tank_t08");
		ItemStack coil = stack("coil_cx_m3");
		StackState.setCoilState(coil, 9, 3);
		assertTooltip(helper, coil, "device.coil_life", 9, 256);
		assertTooltip(helper, tank, "contents.liquid", 0, 64);
		Liquid.write(tank, new Liquid(new ResourceLocation("minecraft", "water"), 0), 3);
		ItemStack cartridge = StackState.assemble(stack("cartridge").getItem(), List.of(tank, coil, stack("mouthpiece")));
		helper.assertTrue(StackState.setCartridge(pod, cartridge) && StackState.setPower(pod, 3), "fixture must accept cartridge and power");
		assertTooltip(helper, cartridge, "contents.liquid", 3, 64);
		assertTooltip(helper, pod, "device.power", "1.5");
		assertTooltip(helper, pod, "device.charge", 7, 192);
		assertTooltip(helper, pod, "device.coil_life", 9, 256);
		assertTooltip(helper, pod, "contents.liquid", 3, 64);
		assertTooltip(helper, pod, "contents.composition", Component.translatable("item.minecraft.potion.effect.water"), 0);
		helper.succeed();
	}

	private static ItemStack stack(String id) {
		return new ItemStack(ModItems.byId(id));
	}

	private static TranslatableContents tooltip(GameTestHelper helper, ItemStack stack, String key) {
		CompoundTag tag = stack.getTag();
		CompoundTag before = tag == null ? null : tag.copy();
		List<Component> lines = new ArrayList<>();
		stack.getItem().appendHoverText(stack, null, lines, TooltipFlag.Default.NORMAL);
		helper.assertTrue(Objects.equals(before, stack.getTag()), "hover must not mutate " + stack);
		return lines.stream().map(Component::getContents).filter(TranslatableContents.class::isInstance)
			.map(TranslatableContents.class::cast).filter(line -> line.getKey().equals("tooltip.bazarusmoke." + key))
			.findFirst().orElse(null);
	}

	private static void assertTooltip(GameTestHelper helper, ItemStack stack, String key, Object... arguments) {
		var line = tooltip(helper, stack, key);
		helper.assertTrue(line != null && Arrays.equals(line.getArgs(), arguments),
			"missing tooltip line or wrong arguments for " + key + " in " + stack);
	}

	private static void assertEmptyLiquid(GameTestHelper helper, ItemStack holder, String message) {
		ItemStack original = holder.copy();
		helper.assertTrue(Liquid.read(holder).isEmpty() && Liquid.units(holder) == 0, message);
		helper.assertTrue(ItemStack.matches(holder, original), "invalid data must not be changed by reads");
	}
}
