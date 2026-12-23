package bazarusmoke.gametest;

import bazarusmoke.block.ModBlocks;
import bazarusmoke.block.WorkstationBlockEntity;
import bazarusmoke.block.WorkstationBlockEntity.Action;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import bazarusmoke.use.PodItem;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class SurvivalLoopTests {
	private static final BlockPos ASSEMBLY = new BlockPos(0, 1, 0);
	private static final BlockPos MIXER = new BlockPos(1, 1, 0);
	private static final BlockPos CHARGER = new BlockPos(0, 1, 1);

	private SurvivalLoopTests() {}

	@GameTest(template = "empty")
	public static void xrosUpgradeAndService(GameTestHelper helper) {
		var player = new PuffPlayer(helper);
		var assembly = station(helper, ASSEMBLY, ModBlocks.ASSEMBLY.get());
		var mixer = station(helper, MIXER, ModBlocks.MIXER.get());
		var base = assemble(helper, assembly, part("housing_xros"), part("battery_bx_24"), part("board_px_200"));
		var top = assemble(helper, assembly, part("housing_xros"), part("battery_bx_96x"), part("board_px_450"), part("screen"));
		player.clickPod(base, assemble(helper, assembly, part("tank_t08"), part("coil_cx_w2"), part("mouthpiece")));
		player.clickPod(top, assemble(helper, assembly, part("tank_t24"), part("coil_cx_m4xl"), part("mouthpiece")));
		player.clickPod(base, mix(helper, mixer));
		player.clickPod(top, mix(helper, mixer));

		var baseBefore = resources(base);
		var topBefore = resources(top);
		helper.assertTrue(StackState.power(base) == 2 && StackState.power(top) == 2, "fresh pods must start at the same power");
		helper.assertTrue(baseBefore.charge() == 96 && topBefore.charge() == 384, "fresh batteries must be charged");
		assertPuff(helper, player, base, 25, 79);
		assertPuff(helper, player, top, 25, 109);
		var baseLow = resources(base);
		var topLow = resources(top);
		helper.assertTrue(baseBefore.charge() == baseLow.charge() && topBefore.charge() == topLow.charge(),
			"short low-power puffs must not spend a whole charge");
		helper.assertTrue(baseBefore.liquid() == baseLow.liquid() && topBefore.liquid() == topLow.liquid(),
			"short low-power puffs must not spend a whole liquid unit");

		for (int step = 2; step < 8; step++) {
			helper.assertTrue(PodItem.changePower(top, 1), "top pod did not advance to its next power step");
		}
		helper.assertTrue(StackState.power(top) == 8, "top pod did not reach power 4");
		assertPuff(helper, player, top, 40, 199);
		var topHigh = resources(top);
		helper.assertTrue(topLow.charge() - topHigh.charge() == 1 && topLow.liquid() - topHigh.liquid() == 2
			&& topLow.life() - topHigh.life() == 2, "top pod at higher power did not spend more resources");

		var usedBaseCartridge = cartridge(base);
		var usedTopCartridge = cartridge(top);
		var swappedOut = player.clickPod(top, player.clickPod(base, ItemStack.EMPTY));
		player.clickPod(base, swappedOut);
		helper.assertTrue(ItemStack.matches(cartridge(top), usedBaseCartridge)
			&& ItemStack.matches(cartridge(base), usedTopCartridge), "swap changed the used cartridges");
		helper.assertTrue(resources(top).charge() == topHigh.charge() && resources(base).charge() == baseLow.charge(),
			"swap changed a battery's charge");

		var inv = assembly.inventory();
		var usedBaseParts = StackState.children(usedBaseCartridge).orElseThrow();
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		inv.setItem(0, top);
		helper.assertTrue(assembly.tryRun(Action.DISASSEMBLE), "station did not disassemble the used pod");
		helper.assertTrue(StackState.charge(inv.getItem(5)) == topHigh.charge(), "disassembly reset the battery");
		helper.assertTrue(ItemStack.matches(inv.getItem(WorkstationBlockEntity.RESULT), usedBaseCartridge),
			"disassembly changed the installed cartridge");
		var removed = inv.removeItemNoUpdate(WorkstationBlockEntity.RESULT);
		inv.clearContent();
		inv.setItem(0, removed);
		helper.assertTrue(assembly.tryRun(Action.DISASSEMBLE), "station did not disassemble the used cartridge");
		helper.assertTrue(ItemStack.matches(inv.getItem(4), usedBaseParts.tank())
			&& ItemStack.matches(inv.getItem(5), usedBaseParts.coil()), "disassembly reset the used tank or coil");
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 220)
	public static void xrosRechargeAndExhaust(GameTestHelper helper) {
		var player = new PuffPlayer(helper);
		var assembly = station(helper, ASSEMBLY, ModBlocks.ASSEMBLY.get());
		var mixer = station(helper, MIXER, ModBlocks.MIXER.get());
		var charger = station(helper, CHARGER, ModBlocks.CHARGER.get());
		var battery = part("battery_bx_24");
		StackState.setCharge(battery, 1);
		var coil = part("coil_cx_w2");
		helper.assertTrue(StackState.setCoilState(coil, 2, 3), "could not set up a worn coil");
		var bottle = mix(helper, mixer);
		var tank = part("tank_t08");
		Liquid.write(tank, Liquid.read(bottle).orElseThrow(), 4);
		var pod = assemble(helper, assembly, part("housing_xros"), battery, part("board_px_200"));
		player.clickPod(pod, assemble(helper, assembly, tank, coil, part("mouthpiece")));
		helper.assertTrue(StackState.setPower(pod, 4), "could not set pod to power 2");
		assertPuff(helper, player, pod, 65, 97);
		var empty = resources(pod);
		helper.assertTrue(empty.equals(new Resources(0, 3, 0, 3)), "last normal puff must empty the battery and wear out the coil");
		assertBlockedPuff(helper, player, pod);

		var inv = charger.inventory();
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		inv.setItem(0, pod);
		inv.setItem(1, new ItemStack(Items.REDSTONE));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(inv.getItem(1).isEmpty(), "charger has not spent its fuel"))
			.thenExecute(() -> {
				var chargedPod = inv.removeItemNoUpdate(0);
				helper.assertTrue(resources(chargedPod).equals(new Resources(96, 3, 0, 3)), "charging changed more than the battery");
				var afterBurntPuffs = new Resources[] {
					new Resources(96, 3, 0, 2), new Resources(96, 2, 0, 1), new Resources(95, 2, 0, 0)
				};
				for (var expected : afterBurntPuffs) {
					assertPuff(helper, player, chargedPod, 35, 49);
					helper.assertTrue(resources(chargedPod).equals(expected), "wrong resources after burnt puff; expected " + expected);
				}
				player.clickPod(chargedPod, bottle);
				helper.assertTrue(resources(chargedPod).liquid() == 64, "spent coil test requires a refilled tank");
				assertBlockedPuff(helper, player, chargedPod);
			})
			.thenSucceed();
	}

	private static void assertPuff(GameTestHelper helper, PuffPlayer player, ItemStack pod, int ticks, int duration) {
		helper.assertTrue(player.puff(helper, pod, ticks), "player did not start using the registered pod");
		var effect = player.getEffect(MobEffects.MOVEMENT_SPEED);
		helper.assertTrue(effect != null && effect.getAmplifier() == 1 && effect.getDuration() == duration,
			"expected Swiftness II for " + duration + " ticks");
	}

	private static void assertBlockedPuff(GameTestHelper helper, PuffPlayer player, ItemStack pod) {
		var before = pod.copy();
		helper.assertTrue(!player.puff(helper, pod, 25) && !player.hasEffect(MobEffects.MOVEMENT_SPEED)
			&& ItemStack.matches(pod, before), "blocked puff started, changed the pod, or applied an effect");
	}

	private static WorkstationBlockEntity station(GameTestHelper helper, BlockPos pos, Block block) {
		helper.setBlock(pos, block);
		return (WorkstationBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
	}

	private static ItemStack assemble(GameTestHelper helper, WorkstationBlockEntity station, ItemStack... components) {
		var inv = station.inventory();
		for (int slot = 0; slot < components.length; slot++) {
			inv.setItem(slot, components[slot]);
		}
		helper.assertTrue(station.tryRun(Action.ASSEMBLE), "station did not assemble XROS parts");
		return inv.removeItemNoUpdate(WorkstationBlockEntity.RESULT);
	}

	private static ItemStack mix(GameTestHelper helper, WorkstationBlockEntity station) {
		var inv = station.inventory();
		inv.setItem(0, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRONG_SWIFTNESS));
		helper.assertTrue(station.tryRun(Action.MIX), "station did not mix Swiftness II liquid");
		return inv.removeItemNoUpdate(WorkstationBlockEntity.RESULT);
	}

	private static ItemStack part(String id) {
		return new ItemStack(ModItems.byId(id));
	}

	private static ItemStack cartridge(ItemStack pod) {
		return StackState.children(pod).orElseThrow().cartridge().orElseThrow();
	}

	private static Resources resources(ItemStack pod) {
		var parts = StackState.children(pod).orElseThrow();
		var cartridge = StackState.children(parts.cartridge().orElseThrow()).orElseThrow();
		return new Resources(StackState.charge(parts.battery()), Liquid.units(cartridge.tank()),
			StackState.coilLife(cartridge.coil()), StackState.burntPuffs(cartridge.coil()));
	}

	private record Resources(int charge, int liquid, int life, int burnt) {}

	private static final class PuffPlayer extends FakePlayer {
		private PuffPlayer(GameTestHelper helper) {
			super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "SurvivalLoopTest"));
			var pos = helper.absolutePos(BlockPos.ZERO);
			setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
			getInventory().selected = 0;
		}

		private ItemStack clickPod(ItemStack pod, ItemStack cursor) {
			setItemInHand(InteractionHand.MAIN_HAND, pod);
			inventoryMenu.setCarried(cursor);
			inventoryMenu.clicked(InventoryMenu.USE_ROW_SLOT_START, 1, ClickType.PICKUP, this);
			var result = inventoryMenu.getCarried();
			inventoryMenu.setCarried(ItemStack.EMPTY);
			return result;
		}

		private boolean puff(GameTestHelper helper, ItemStack pod, int ticks) {
			removeEffect(MobEffects.MOVEMENT_SPEED);
			setItemInHand(InteractionHand.MAIN_HAND, pod);
			helper.assertTrue(getMainHandItem() == pod, "pod is not in the selected hotbar slot");
			pod.getItem().use(level(), this, InteractionHand.MAIN_HAND);
			boolean started = isUsingItem() && getUseItem() == pod;
			for (int tick = 0; tick < ticks && isUsingItem(); tick++) {
				tickEffects();
				updateUsingItem(pod);
			}
			releaseUsingItem();
			helper.assertTrue(!isUsingItem(), "player did not release the pod");
			return started;
		}
	}
}
