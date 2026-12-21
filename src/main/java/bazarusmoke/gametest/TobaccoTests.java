package bazarusmoke.gametest;

import bazarusmoke.item.CigaretteItem;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.item.Liquid;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class TobaccoTests {
	@GameTest(template = "empty")
	public static void fillsOneCapsuleFromStack(GameTestHelper helper) {
		TobaccoPlayer player = new TobaccoPlayer(helper);
		ItemStack empty = stack("capsule_empty");
		empty.setCount(4);
		Slot slot = slot(empty);
		ItemStack bottle = bottle("swiftness", 5);
		ItemStack emptyBefore = empty.copy();
		ItemStack bottleBefore = bottle.copy();
		helper.assertTrue(click(slot, bottle, player) && ItemStack.matches(slot.getItem(), emptyBefore)
			&& ItemStack.matches(bottle, bottleBefore) && player.getInventory().isEmpty(), "failed fill changed inputs or created a capsule");
		Liquid.write(bottle, liquid("swiftness"), 12);
		helper.assertTrue(click(slot, bottle, player), "full bottle did not fill a capsule");
		ItemStack filled = player.getInventory().getItem(0);
		helper.assertTrue(filled.is(stack("capsule_filled").getItem()) && filled.getCount() == 1
			&& Liquid.units(filled) == 6 && Liquid.read(filled).orElseThrow().equals(liquid("swiftness"))
			&& Liquid.units(bottle) == 6 && empty.getCount() == 3, "fill did not transfer exactly six units");
		helper.assertTrue(!click(slot(filled), bottle, player) && Liquid.units(bottle) == 6, "filled capsule was refilled");
		Slot single = slot(stack("capsule_empty"));
		SimpleContainer cursor = new SimpleContainer(bottle);
		helper.assertTrue(click(single, cursor, player) && cursor.getItem(0).is(Items.GLASS_BOTTLE)
			&& Liquid.units(single.getItem()) == 6, "last six units did not leave an empty bottle");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void installsOneEmptyCapsuleOnFreshCigarette(GameTestHelper helper) {
		TobaccoPlayer player = new TobaccoPlayer(helper);
		ItemStack cigarette = stack("cigarette");
		Slot slot = slot(cigarette);
		ItemStack capsules = stack("capsule_empty");
		capsules.setCount(2);
		ItemStack bottle = bottle("swiftness", 6);
		helper.assertTrue(!click(slot, bottle, player) && Liquid.units(bottle) == 6, "plain cigarette accepted liquid");
		helper.assertTrue(click(slot, capsules, player) && capsules.getCount() == 1 && Liquid.units(cigarette) == 0
			&& CigaretteItem.appearance(cigarette) == 1, "empty capsule did not make a dry capsule cigarette");
		helper.assertTrue(cigarette.getHoverName().equals(Component.translatable("item.bazarusmoke.cigarette_capsule")),
			"capsule cigarette did not get a distinct name");
		var tooltip = new ArrayList<Component>();
		cigarette.getItem().appendHoverText(cigarette, helper.getLevel(), tooltip, TooltipFlag.Default.NORMAL);
		helper.assertTrue(tooltip.contains(Component.translatable("tooltip.bazarusmoke.cigarette.soak_capsule")),
			"dry capsule did not show how to soak it");
		click(slot, capsules, player);
		helper.assertTrue(capsules.getCount() == 1, "cigarette accepted more than one capsule");
		ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
		click(slot, lighter, player);
		helper.assertTrue(lighter.getDamageValue() == 0 && CigaretteItem.appearance(cigarette) == 1,
			"dry capsule cigarette lit before soaking");
		int before = CigaretteItem.fuel(cigarette);
		player.puff(cigarette, 0);
		helper.assertTrue(CigaretteItem.fuel(cigarette) == before, "dry capsule cigarette could be smoked");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void soakedInstalledCapsuleAppliesLiquid(GameTestHelper helper) {
		TobaccoPlayer player = new TobaccoPlayer(helper);
		Slot fresh = slot(stack("cigarette"));
		helper.assertTrue(click(fresh, stack("capsule_empty"), player), "capsule did not install");
		ItemStack cigarette = ItemStack.of(fresh.getItem().save(new CompoundTag()));
		Slot slot = slot(cigarette);
		ItemStack shortBottle = bottle("swiftness", 5);
		helper.assertTrue(click(slot, shortBottle, player) && Liquid.units(shortBottle) == 5 && Liquid.units(cigarette) == 0,
			"partial fill changed the bottle or capsule");
		SimpleContainer cursor = new SimpleContainer(bottle("fire_resistance", 6));
		helper.assertTrue(click(slot, cursor, player) && cursor.getItem(0).is(Items.GLASS_BOTTLE)
			&& Liquid.units(cigarette) == 6 && Liquid.read(cigarette).orElseThrow().equals(liquid("fire_resistance")),
			"soaking the installed capsule did not transfer exactly six units");
		ItemStack otherLiquid = bottle("swiftness", 6);
		click(slot, otherLiquid, player);
		helper.assertTrue(Liquid.units(otherLiquid) == 6 && Liquid.read(cigarette).orElseThrow().equals(liquid("fire_resistance")),
			"soaked capsule was replaced or refilled");
		helper.assertTrue(click(slot, new ItemStack(Items.FLINT_AND_STEEL), player), "soaked cigarette did not light");
		player.puff(cigarette, 25);
		helper.assertTrue(player.hasEffect(MobEffects.FIRE_RESISTANCE) && !player.hasEffect(MobEffects.MOVEMENT_SPEED),
			"soaked cigarette did not apply the transferred potion");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void plainCigaretteStillLightsAndPuffs(GameTestHelper helper) {
		TobaccoPlayer player = new TobaccoPlayer(helper);
		ItemStack cigarette = stack("cigarette");
		int before = CigaretteItem.fuel(cigarette);
		helper.assertTrue(click(slot(cigarette), new ItemStack(Items.FLINT_AND_STEEL), player) && CigaretteItem.appearance(cigarette) == 2,
			"plain cigarette did not light");
		player.puff(cigarette, 25);
		helper.assertTrue(CigaretteItem.fuel(cigarette) == before - 1 && player.getActiveEffects().isEmpty(),
			"plain cigarette did not puff or gained a capsule effect");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void cigaretteFinalPuffAppliesCapsule(GameTestHelper helper) {
		TobaccoPlayer player = new TobaccoPlayer(helper);
		ItemStack cigarette = stack("cigarette");
		Slot slot = slot(cigarette);
		Slot capsuleSlot = slot(stack("capsule_empty"));
		helper.assertTrue(click(capsuleSlot, bottle("swiftness", 12), player), "capsule did not fill");
		ItemStack capsule = capsuleSlot.getItem();
		helper.assertTrue(CigaretteItem.fuel(cigarette) == 6 && CigaretteItem.appearance(cigarette) == 0,
			"incorrect fresh cigarette state");
		helper.assertTrue(click(slot, capsule, player) && capsule.isEmpty() && CigaretteItem.appearance(cigarette) == 1,
			"capsule did not attach");
		ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
		helper.assertTrue(click(slot, lighter, player) && CigaretteItem.appearance(cigarette) == 2, "cigarette did not light");
		ItemStack cigaretteBefore = cigarette.copy();
		ItemStack lighterBefore = lighter.copy();
		helper.assertTrue(lighter.getDamageValue() == 1 && click(slot, lighter, player)
			&& ItemStack.matches(slot.getItem(), cigaretteBefore) && ItemStack.matches(lighter, lighterBefore),
			"relighting changed the cigarette or lighter");
		player.puff(cigarette, 50);
		player.puff(cigarette, 50);
		helper.assertTrue(CigaretteItem.fuel(cigarette) == 2 && CigaretteItem.appearance(cigarette) == 3,
			"two long puffs did not leave a half-smoked cigarette");
		player.puff(cigarette, 25);
		player.removeEffect(MobEffects.MOVEMENT_SPEED);
		cigarette = ItemStack.of(cigarette.save(new CompoundTag()));
		player.puff(cigarette, 25);
		var effect = player.getEffect(MobEffects.MOVEMENT_SPEED);
		helper.assertTrue(CigaretteItem.fuel(cigarette) == 0 && CigaretteItem.appearance(cigarette) == 4
			&& effect != null && effect.getDuration() == 79, "last unit did not apply a short capsule puff");
		player.removeEffect(MobEffects.MOVEMENT_SPEED);
		player.puff(cigarette, 25);
		helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "spent cigarette still applies effects");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void disposableStaysEmpty(GameTestHelper helper) {
		TobaccoPlayer player = new TobaccoPlayer(helper);
		for (String id : new String[]{"disposable_bc5000", "disposable_os5000"}) {
			ItemStack disposable = stack(id);
			helper.assertTrue(DisposableItem.fuel(disposable) == 0 && DisposableItem.appearance(disposable) == 1,
				"uninitialized disposable has fuel");
			DisposableItem.initialize(disposable, liquid("swiftness"));
			helper.assertTrue(DisposableItem.fuel(disposable) == 48 && DisposableItem.appearance(disposable) == 0,
				"initialized disposable has wrong fuel");
			player.puff(disposable, 0);
			helper.assertTrue(DisposableItem.fuel(disposable) == 48, "zero-tick click spent fuel");
			for (int fuel = 47; fuel >= 1; fuel--) {
				player.removeEffect(MobEffects.MOVEMENT_SPEED);
				player.puff(disposable, 37 + (fuel & 1));
				var effect = player.getEffect(MobEffects.MOVEMENT_SPEED);
				helper.assertTrue(DisposableItem.fuel(disposable) == fuel && effect != null && effect.getDuration() == 79,
					"draw did not spend one unit or apply its effect");
			}
			player.removeEffect(MobEffects.MOVEMENT_SPEED);
			player.removeEffect(MobEffects.POISON);
			player.puff(disposable, 1);
			helper.assertTrue(player.hasEffect(MobEffects.POISON) && DisposableItem.fuel(disposable) == 1,
				"last unit did not give a burnt hit");
			player.puff(disposable, 36);
			helper.assertTrue(DisposableItem.fuel(disposable) == 0, "last unit did not run out");
			disposable = ItemStack.of(disposable.save(new CompoundTag()));
			DisposableItem.initialize(disposable, liquid("water"));
			ItemStack bottle = bottle("swiftness", 12);
			Slot slot = slot(disposable);
			helper.assertTrue(!click(slot, bottle, player) && Liquid.units(bottle) == 12
				&& !click(slot, new ItemStack(Items.REDSTONE), player)
				&& DisposableItem.fuel(disposable) == 0 && DisposableItem.appearance(disposable) == 1,
				"spent disposable could be refilled or charged");
		}
		helper.succeed();
	}

	private static final class TobaccoPlayer extends FakePlayer {
		private TobaccoPlayer(GameTestHelper helper) {
			super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "TobaccoTest"));
			BlockPos pos = helper.absolutePos(BlockPos.ZERO);
			setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		}

		private void puff(ItemStack stack, int ticks) {
			setItemInHand(InteractionHand.MAIN_HAND, stack);
			stack.getItem().use(level(), this, InteractionHand.MAIN_HAND);
			for (int tick = 0; tick < ticks; tick++) {
				tickEffects();
				if (isUsingItem()) {
					updateUsingItem(stack);
				}
			}
			releaseUsingItem();
		}
	}

	private static ItemStack bottle(String potion, int units) {
		ItemStack bottle = stack("liquid_bottle");
		Liquid.write(bottle, liquid(potion), units);
		return bottle;
	}

	private static Liquid liquid(String potion) {
		return new Liquid(new ResourceLocation("minecraft", potion), 0);
	}

	private static ItemStack stack(String id) {
		return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("bazarusmoke", id)), id));
	}

	private static Slot slot(ItemStack stack) {
		return new Slot(new SimpleContainer(stack), 0, 0, 0);
	}

	private static boolean click(Slot slot, ItemStack cursor, FakePlayer player) {
		return click(slot, new SimpleContainer(cursor), player);
	}

	private static boolean click(Slot slot, SimpleContainer cursor, FakePlayer player) {
		ItemStack target = slot.getItem();
		return target.getItem().overrideOtherStackedOnMe(target, cursor.getItem(0), slot, ClickAction.SECONDARY, player,
			new SlotAccess() {
				@Override
				public ItemStack get() {
					return cursor.getItem(0);
				}

				@Override
				public boolean set(ItemStack stack) {
					cursor.setItem(0, stack);
					return true;
				}
			});
	}
}
