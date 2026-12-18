package bazarusmoke.gametest;

import bazarusmoke.item.CigaretteItem;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.item.Liquid;
import bazarusmoke.use.PuffItem;
import com.mojang.authlib.GameProfile;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class TobaccoTests {
	@GameTest(template = "empty")
	public static void fillsOneCapsuleFromStack(GameTestHelper helper) {
		FakePlayer player = player(helper);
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
	public static void cigaretteFinalPuffAppliesCapsule(GameTestHelper helper) {
		FakePlayer player = player(helper);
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
		puff(player, cigarette, 25);
		puff(player, cigarette, 25);
		helper.assertTrue(CigaretteItem.fuel(cigarette) == 2 && CigaretteItem.appearance(cigarette) == 3,
			"two long puffs did not leave a half-smoked cigarette");
		puff(player, cigarette, 10);
		player.removeEffect(MobEffects.MOVEMENT_SPEED);
		cigarette = ItemStack.of(cigarette.save(new CompoundTag()));
		puff(player, cigarette, 25);
		var effect = player.getEffect(MobEffects.MOVEMENT_SPEED);
		helper.assertTrue(CigaretteItem.fuel(cigarette) == 0 && CigaretteItem.appearance(cigarette) == 4
			&& effect != null && effect.getDuration() == 20, "last unit did not apply a short capsule puff");
		player.removeEffect(MobEffects.MOVEMENT_SPEED);
		puff(player, cigarette, 25);
		helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "spent cigarette still applies effects");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void disposableStaysEmpty(GameTestHelper helper) {
		FakePlayer player = player(helper);
		for (String id : new String[]{"disposable_bc5000", "disposable_os5000"}) {
			ItemStack disposable = stack(id);
			helper.assertTrue(DisposableItem.fuel(disposable) == 0 && DisposableItem.appearance(disposable) == 1,
				"uninitialized disposable has fuel");
			DisposableItem.initialize(disposable, liquid("swiftness"));
			helper.assertTrue(DisposableItem.fuel(disposable) == 6 && DisposableItem.appearance(disposable) == 0,
				"initialized disposable has wrong fuel");
			puff(player, disposable, 9);
			helper.assertTrue(DisposableItem.fuel(disposable) == 6, "brief use spent fuel");
			for (int fuel : new int[]{4, 2, 0}) {
				player.removeEffect(MobEffects.MOVEMENT_SPEED);
				puff(player, disposable, 25);
				var effect = player.getEffect(MobEffects.MOVEMENT_SPEED);
				helper.assertTrue(DisposableItem.fuel(disposable) == fuel && effect != null && effect.getDuration() == 40,
					"long puff did not spend two units and apply its effect");
			}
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

	private static FakePlayer player(GameTestHelper helper) {
		FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "TobaccoTest"));
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		return player;
	}

	private static void puff(FakePlayer player, ItemStack stack, int ticks) {
		PuffItem item = (PuffItem) stack.getItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		item.use(player.level(), player, InteractionHand.MAIN_HAND);
		item.releaseUsing(stack, player.level(), player, item.getUseDuration(stack) - ticks);
		player.stopUsingItem();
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
