package bazarusmoke.gametest;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.ModBlocks;
import bazarusmoke.block.WorkstationBlock;
import bazarusmoke.block.WorkstationBlockEntity;
import bazarusmoke.block.WorkstationBlockEntity.Action;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import bazarusmoke.menu.WorkstationMenu;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class WorkstationTests {
	private static final BlockPos POS = new BlockPos(1, 1, 1);

	private WorkstationTests() {}

	@GameTest(template = "empty")
	public static void workstationReloadsInputAndResult(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.ASSEMBLY.get());
		var original = entity(helper);
		var input = new ItemStack(Items.IRON_INGOT, 2);
		input.getOrCreateTag().putInt("Sample", 7);
		var result = new ItemStack(Items.COPPER_INGOT, 3);
		original.inventory().setItem(0, input);
		original.inventory().setItem(WorkstationBlockEntity.RESULT, result);

		var restored = (WorkstationBlockEntity) WorkstationBlockEntity.loadStatic(
			original.getBlockPos(), original.getBlockState(), original.saveWithFullMetadata());
		helper.assertTrue(restored != null, "workstation did not reload from its registered type");
		helper.assertTrue(ItemStack.matches(input, restored.inventory().getItem(0)), "input did not persist");
		helper.assertTrue(ItemStack.matches(result, restored.inventory().getItem(WorkstationBlockEntity.RESULT)),
			"result did not persist in its own slot");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void workstationDropsStoredItemsOnlyOnReplacement(GameTestHelper helper) {
		var block = ModBlocks.MIXER.get();
		helper.setBlock(POS, block);
		entity(helper).inventory().setItem(0, new ItemStack(Items.POTION));
		entity(helper).inventory().setItem(WorkstationBlockEntity.RESULT, new ItemStack(Items.GLASS_BOTTLE, 3));
		helper.setBlock(POS, block.defaultBlockState().setValue(WorkstationBlock.FACING,
			Direction.EAST));
		helper.assertItemEntityCountIs(Items.POTION, POS, 2, 0);
		helper.assertItemEntityCountIs(Items.GLASS_BOTTLE, POS, 2, 0);
		helper.setBlock(POS, Blocks.AIR);
		helper.assertItemEntityCountIs(Items.POTION, POS, 2, 1);
		helper.assertItemEntityCountIs(Items.GLASS_BOTTLE, POS, 2, 3);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void workstationBlocksIneligibleMenuSlots(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.CHARGER.get());
		var player = helper.makeMockPlayer();
		var menu = entity(helper).createMenu(1, player.getInventory(), player);
		menu.setCarried(new ItemStack(Items.REDSTONE, 2));
		for (int slot : new int[] {0, 2, WorkstationBlockEntity.RESULT}) {
			menu.clicked(slot, 0, ClickType.PICKUP, player);
			helper.assertTrue(menu.getSlot(slot).getItem().isEmpty(), "ineligible slot accepted redstone: " + slot);
		}
		helper.assertTrue(menu.getCarried().getCount() == 2, "blocked click changed the cursor");
		menu.clicked(1, 0, ClickType.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty() && menu.getSlot(1).getItem().getCount() == 2,
			"fuel slot did not accept redstone");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void workstationTracksEqualInputReplacement(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.CHARGER.get());
		var workstation = entity(helper);
		var inventory = workstation.inventory();
		inventory.setItem(1, new ItemStack(Items.REDSTONE));
		long revision = workstation.inputRevision();
		inventory.setItem(1, inventory.getItem(1).copy());
		helper.assertTrue(workstation.inputRevision() > revision, "equal replacement did not invalidate input revision");
		revision = workstation.inputRevision();
		inventory.setItem(1, inventory.removeItem(1, 1));
		helper.assertTrue(workstation.inputRevision() > revision, "removal and reinsertion did not invalidate input revision");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void workstationShiftMovesBySlotRole(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.CHARGER.get());
		var workstation = entity(helper);
		var player = helper.makeMockPlayer();
		var pos = workstation.getBlockPos();
		player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		WorkstationMenu menu = workstation.createMenu(1, player.getInventory(), player);
		player.getInventory().setItem(9, new ItemStack(Items.REDSTONE, 3));
		workstation.inventory().setItem(WorkstationBlockEntity.RESULT, new ItemStack(Items.COPPER_INGOT));

		helper.assertTrue(menu.stillValid(player), "menu is invalid near the workstation");
		menu.quickMoveStack(player, WorkstationBlockEntity.SLOT_COUNT);
		helper.assertTrue(workstation.inventory().getItem(1).getCount() == 3, "shift click did not route redstone to fuel");
		helper.assertTrue(player.getInventory().getItem(9).isEmpty(), "shift click left the source stack behind");
		menu.quickMoveStack(player, WorkstationBlockEntity.RESULT);
		helper.assertTrue(workstation.inventory().getItem(WorkstationBlockEntity.RESULT).isEmpty(), "result did not shift out");
		helper.assertTrue(player.getInventory().getItem(8).is(Items.COPPER_INGOT), "result did not reach player inventory");
		player.setPos(pos.getX() + 9, pos.getY(), pos.getZ());
		helper.assertTrue(!menu.stillValid(player), "menu stayed valid out of range");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void universalPartsFitEveryHousing(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.ASSEMBLY.get());
		var station = entity(helper);
		var inv = station.inventory();
		inv.setItem(0, part("tank_t08"));
		inv.setItem(1, part("coil_cx_w2"));
		inv.setItem(2, part("mouthpiece"));
		helper.assertTrue(station.tryRun(Action.ASSEMBLE), "universal cartridge did not assemble");
		var cartridge = inv.removeItemNoUpdate(WorkstationBlockEntity.RESULT);
		helper.assertTrue(cartridge.is(ModItems.byId("cartridge")), "wrong cartridge output");
		for (var housing : Catalog.parts()) {
			if (housing.kind() != Kind.HOUSING) {
				continue;
			}
			inv.setItem(0, part(housing.id()));
			inv.setItem(1, part("battery_bx_96x"));
			inv.setItem(2, part("board_px_450"));
			inv.setItem(3, part("screen"));
			helper.assertTrue(station.tryRun(Action.ASSEMBLE), "universal parts did not fit " + housing.id());
			var pod = inv.removeItemNoUpdate(WorkstationBlockEntity.RESULT);
			var output = ModItems.definition(pod).orElseThrow();
			helper.assertTrue(output.kind() == Kind.POD && output.family() == housing.family(), "wrong pod output");
			helper.assertTrue(StackState.setCartridge(pod, cartridge)
				&& ItemStack.matches(StackState.children(pod).orElseThrow().cartridge().orElseThrow(), cartridge),
				"universal cartridge did not fit " + housing.id());
		}
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void podRoundTripPreservesParts(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.ASSEMBLY.get());
		var station = entity(helper);
		var inv = station.inventory();
		var battery = part("battery_bx_96x");
		StackState.setCharge(battery, 7);
		var components = List.of(part("housing_xros"), battery, part("board_px_450"), part("screen"));
		for (int slot = 0; slot < components.size(); slot++) {
			inv.setItem(slot, components.get(slot));
		}
		inv.setItem(1, part("coil_cx_m4"));
		assertBlocked(helper, station, Action.ASSEMBLE);
		inv.setItem(1, battery);
		helper.assertTrue(station.tryRun(Action.ASSEMBLE), "compatible pod did not assemble");
		var pod = inv.removeItemNoUpdate(8);
		var cartridge = StackState.assemble(ModItems.byId("cartridge"),
			List.of(part("tank_t08"), part("coil_cx_w2"), part("mouthpiece")));
		helper.assertTrue(StackState.setCartridge(pod, cartridge), "could not equip the pod");
		inv.setItem(0, pod);
		inv.setItem(7, new ItemStack(Items.STONE));
		assertBlocked(helper, station, Action.DISASSEMBLE);
		inv.removeItemNoUpdate(7);
		helper.assertTrue(station.tryRun(Action.DISASSEMBLE), "pod did not disassemble");
		assertStack(helper, inv, 0, ItemStack.EMPTY);
		for (int slot = 0; slot < components.size(); slot++) {
			assertStack(helper, inv, 4 + slot, components.get(slot));
		}
		assertStack(helper, inv, 8, cartridge);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void mixerAccountsForConcentrateAndBottle(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.MIXER.get());
		var station = entity(helper);
		var inv = station.inventory();
		inv.setItem(0, new ItemStack(material("leaf_dried")));
		inv.setItem(8, new ItemStack(Items.STONE));
		assertBlocked(helper, station, Action.CONCENTRATE);
		inv.removeItemNoUpdate(8);
		helper.assertTrue(station.tryRun(Action.CONCENTRATE), "dried leaf did not yield concentrate");
		assertStack(helper, inv, 0, ItemStack.EMPTY);
		assertStack(helper, inv, 8, new ItemStack(material("liquid_concentrate")));
		inv.removeItemNoUpdate(8);
		var water = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
		inv.setItem(0, water);
		inv.setItem(1, new ItemStack(material("liquid_concentrate"), 2));
		inv.setItem(2, new ItemStack(material("liquid_concentrate"), 2));
		assertBlocked(helper, station, Action.MIX);
		inv.setItem(2, new ItemStack(material("liquid_concentrate")));
		inv.setItem(4, new ItemStack(Items.GLASS_BOTTLE, 64));
		assertBlocked(helper, station, Action.MIX);
		inv.removeItemNoUpdate(4);
		helper.assertTrue(station.tryRun(Action.MIX), "water mix failed");
		assertLiquid(helper, inv, Potions.WATER, 3);
		for (int slot = 0; slot < 4; slot++) {
			assertStack(helper, inv, slot, ItemStack.EMPTY);
		}
		assertStack(helper, inv, 4, new ItemStack(Items.GLASS_BOTTLE));
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void mixerKeepsVanillaPotionAcrossBottleTypes(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.MIXER.get());
		var station = entity(helper);
		var inv = station.inventory();
		for (Item bottle : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)) {
			inv.setItem(0, PotionUtils.setPotion(new ItemStack(bottle), Potions.STRONG_SWIFTNESS));
			helper.assertTrue(station.tryRun(Action.MIX), "potion mix failed: " + bottle);
			assertLiquid(helper, inv, Potions.STRONG_SWIFTNESS, 0);
			inv.removeItemNoUpdate(8);
		}
		assertStack(helper, inv, 4, new ItemStack(Items.GLASS_BOTTLE, 3));
		helper.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 340)
	public static void chargerRestartsOnEqualFuelReplacement(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.CHARGER.get());
		var station = entity(helper);
		var inv = station.inventory();
		var player = helper.makeMockPlayer();
		var menu = station.createMenu(1, player.getInventory(), player);
		var battery = part("battery_bx_96x");
		StackState.setCharge(battery, 7);
		inv.setItem(0, battery);
		inv.setItem(1, new ItemStack(Items.REDSTONE));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(menu.progress() == 159, "charger has not reached tick 159"))
			.thenExecute(() -> {
				helper.assertTrue(StackState.charge(inv.getItem(0)) == 7, "charger completed early");
				assertStack(helper, inv, 1, new ItemStack(Items.REDSTONE));
				inv.setItem(1, inv.removeItemNoUpdate(1));
				helper.assertTrue(menu.progress() == 0, "equal fuel replacement did not reset the timer");
			})
			.thenWaitUntil(() -> helper.assertTrue(menu.progress() == 159, "replacement has not reached tick 159"))
			.thenExecute(() -> {
				helper.assertTrue(StackState.charge(inv.getItem(0)) == 7, "replacement completed early");
				assertStack(helper, inv, 1, new ItemStack(Items.REDSTONE));
			})
			.thenExecuteAfter(1, () -> {
				helper.assertTrue(StackState.charge(inv.getItem(0)) == 103, "wrong charge after 160 ticks");
				assertStack(helper, inv, 1, ItemStack.EMPTY);
				assertStack(helper, inv, 8, ItemStack.EMPTY);
			})
			.thenSucceed();
	}

	@GameTest(template = "empty", timeoutTicks = 340)
	public static void chargerCapsPodChargeAndKeepsOtherParts(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.CHARGER.get());
		var station = entity(helper);
		var inv = station.inventory();
		var player = helper.makeMockPlayer();
		var menu = station.createMenu(1, player.getInventory(), player);
		var battery = part("battery_bx_24");
		StackState.setCharge(battery, 20);
		var pod = StackState.assemble(ModItems.byId("pod_xros"),
			List.of(part("housing_xros"), battery, part("board_px_250")));
		var expected = pod.copy();
		StackState.setCharge(battery, 96);
		helper.assertTrue(StackState.setBattery(expected, battery), "could not build expected pod");
		inv.setItem(0, pod);
		inv.setItem(1, new ItemStack(Items.REDSTONE, 2));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(menu.progress() == 159, "pod has not reached tick 159"))
			.thenExecute(() -> {
				inv.setItem(0, inv.getItem(0).copy());
				helper.assertTrue(menu.progress() == 0, "equal target replacement did not reset timer");
			})
			.thenWaitUntil(() -> helper.assertTrue(menu.progress() == 159, "replacement pod has not reached tick 159"))
			.thenExecute(() -> {
				assertStack(helper, inv, 0, pod);
				assertStack(helper, inv, 1, new ItemStack(Items.REDSTONE, 2));
			})
			.thenExecuteAfter(1, () -> {
				assertStack(helper, inv, 0, expected);
				assertStack(helper, inv, 1, new ItemStack(Items.REDSTONE));
			})
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(menu.progress() == 0, "full pod started charging again");
				assertStack(helper, inv, 1, new ItemStack(Items.REDSTONE));
			})
			.thenSucceed();
	}

	@GameTest(template = "empty")
	public static void cartridgeRoundTripPreservesUsedParts(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.ASSEMBLY.get());
		var station = entity(helper);
		var inv = station.inventory();
		var tank = part("tank_t08");
		Liquid.write(tank, new Liquid(new ResourceLocation("minecraft", "water"), 2), 4);
		var coil = part("coil_cx_w2");
		StackState.setCoilState(coil, 12, 2);
		var components = List.of(tank, coil, part("mouthpiece"));
		for (int slot = 0; slot < components.size(); slot++) {
			inv.setItem(slot, components.get(slot));
		}
		inv.setItem(8, new ItemStack(Items.STONE));
		assertBlocked(helper, station, Action.ASSEMBLE);
		inv.removeItemNoUpdate(8);
		helper.assertTrue(station.tryRun(Action.ASSEMBLE), "cartridge did not assemble");
		inv.setItem(0, inv.removeItemNoUpdate(8));
		helper.assertTrue(station.tryRun(Action.DISASSEMBLE), "cartridge did not disassemble");
		for (int slot = 0; slot < components.size(); slot++) {
			assertStack(helper, inv, 4 + slot, components.get(slot));
		}
		helper.succeed();
	}

	private static void assertLiquid(GameTestHelper helper, Container inv,
			Potion potion, int nicotine) {
		var result = inv.getItem(8);
		var liquid = Liquid.read(result).orElseThrow();
		helper.assertTrue(result.is(material("liquid_bottle")) && result.getCount() == 1 && Liquid.units(result) == 96,
			"wrong liquid output");
		helper.assertTrue(liquid.resolvePotion() == potion && liquid.nicotine() == nicotine, "wrong composition");
	}

	private static void assertBlocked(GameTestHelper helper, WorkstationBlockEntity station, Action action) {
		var inv = station.inventory();
		var before = IntStream.range(0, inv.getContainerSize())
			.mapToObj(slot -> inv.getItem(slot).copy()).toList();
		helper.assertTrue(!station.tryRun(action), "operation should have been blocked: " + action);
		for (int slot = 0; slot < before.size(); slot++) {
			assertStack(helper, inv, slot, before.get(slot));
		}
	}

	private static void assertStack(GameTestHelper helper, Container inv, int slot, ItemStack expected) {
		helper.assertTrue(ItemStack.matches(expected, inv.getItem(slot)), "unexpected stack in slot " + slot);
	}

	private static Item material(String id) {
		var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(Bazarusmoke.MOD_ID, id));
		if (item == null || item == Items.AIR) {
			throw new IllegalStateException("Missing registered material: " + id);
		}
		return item;
	}

	private static ItemStack part(String id) {
		return new ItemStack(ModItems.byId(id));
	}

	private static WorkstationBlockEntity entity(GameTestHelper helper) {
		return (WorkstationBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(POS));
	}
}
