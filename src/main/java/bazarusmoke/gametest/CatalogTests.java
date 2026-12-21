package bazarusmoke.gametest;

import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class CatalogTests {
	private static final String STATE = "bazarusmoke:stack_state";

	@GameTest(template = "empty")
	public static void registersEveryCatalogPart(GameTestHelper helper) {
		helper.assertTrue(Family.values().length == 9, "expected eight families and universal");
		for (Family family : Family.values()) {
			var parts = Catalog.parts().stream().filter(part -> part.family() == family).toList();
			if (family == Family.UNIVERSAL) {
				helper.assertTrue(parts.size() == 31 && parts.stream().anyMatch(part -> part.kind() == Kind.SCREEN)
					&& parts.stream().anyMatch(part -> part.kind() == Kind.MOUTHPIECE), "wrong universal parts");
			} else {
				helper.assertTrue(parts.size() == 2, "expected two shells for " + family);
				for (Kind kind : List.of(Kind.HOUSING, Kind.POD)) {
					helper.assertTrue(parts.stream().filter(part -> part.kind() == kind).count() == 1, "missing or duplicate " + kind);
				}
			}
		}
		for (var part : Catalog.parts()) {
			var item = ModItems.part(part);
			helper.assertTrue(item == ModItems.byId(part.id()) && item == ForgeRegistries.ITEMS.getValue(
				new ResourceLocation("bazarusmoke", part.id())), "wrong registered item for " + part.id());
			helper.assertTrue(ModItems.definition(new ItemStack(item)).orElseThrow().equals(part), "wrong definition for " + part.id());
			switch (part.kind()) {
				case POD, CARTRIDGE, BATTERY, COIL, TANK -> helper.assertTrue(new ItemStack(item).getMaxStackSize() == 1,
					"state-bearing part stacks: " + part.id());
				default -> { }
			}
		}
		helper.assertTrue(ModItems.definition(new ItemStack(Items.STICK)).isEmpty(), "vanilla item accepted as a part");
		helper.assertTrue(ModItems.byId("unknown") == Items.AIR, "unknown item ID did not return air");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void assemblesOnlyCompatibleSingleParts(GameTestHelper helper) {
		ItemStack battery = stack("battery_bx_24");
		helper.assertTrue(StackState.charge(battery) == 96 && StackState.charge(stack("battery_bx_96x")) == 384,
			"fresh battery charge differs from catalog");
		StackState.setCharge(battery, 7);
		battery.getOrCreateTag().putString("custom_marker", "preserve me");
		ItemStack housing = stack("housing_xros");
		ItemStack board = stack("board_px_200");
		for (List<ItemStack> invalid : List.of(List.of(housing, battery), List.of(housing, battery, battery),
			List.of(stack("housing_aegis"), battery, board), List.of(housing, battery, stack("mouthpiece")),
			List.of(housing, battery, board, stack("screen"), stack("screen")))) {
			helper.assertTrue(StackState.assemble(ModItems.byId("pod_xros"), invalid).isEmpty(), "invalid assembly accepted");
		}
		ItemStack stackedBoard = board.copy();
		stackedBoard.setCount(2);
		helper.assertTrue(StackState.assemble(ModItems.byId("pod_xros"), List.of(housing, battery, stackedBoard)).isEmpty(),
			"stacked child accepted");
		ItemStack pod = StackState.assemble(ModItems.byId("pod_xros"), List.of(board, stack("screen"), housing, battery));
		var parts = StackState.children(reload(pod)).orElseThrow();
		helper.assertTrue(ItemStack.matches(parts.battery(), battery) && ItemStack.matches(parts.housing(), housing)
			&& ItemStack.matches(parts.board(), board) && parts.screen().isPresent(), "pod did not preserve its typed children");
		StackState.setCharge(parts.battery(), 1);
		helper.assertTrue(StackState.charge(parts.battery()) == 7 && StackState.charge(battery) == 7,
			"returned battery was not a defensive copy");
		StackState.setCharge(battery, 2);
		helper.assertTrue(StackState.charge(StackState.children(pod).orElseThrow().battery()) == 7, "pod aliases its input");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void rejectsExplicitCorruption(GameTestHelper helper) {
		ItemStack pod = pod();
		List<ItemStack> invalid = new ArrayList<>();
		for (String id : List.of("bazarusmoke:not_a_battery", "minecraft:stick", "bazarusmoke:board_px_450",
			"bazarusmoke:battery_unknown_bx_96x", "bazarusmoke:battery_xros_bx_96x/")) {
			ItemStack bad = pod.copy();
			state(bad).getCompound("battery").putString("id", id);
			invalid.add(bad);
		}
		ItemStack wrongCount = pod.copy();
		state(wrongCount).getCompound("battery").putByte("Count", (byte) 2);
		invalid.add(wrongCount);
		ItemStack narrowedCount = pod.copy();
		state(narrowedCount).getCompound("battery").putInt("Count", 257);
		invalid.add(narrowedCount);
		ItemStack wrongTag = pod.copy();
		state(wrongTag).getCompound("battery").putString("tag", "not a compound");
		invalid.add(wrongTag);
		ItemStack missing = pod.copy();
		state(missing).remove("board");
		invalid.add(missing);
		ItemStack extra = pod.copy();
		state(extra).put("mouthpiece", stack("mouthpiece").save(new CompoundTag()));
		invalid.add(extra);
		ItemStack wrongOptional = pod.copy();
		state(wrongOptional).putString("screen", "not a stack");
		invalid.add(wrongOptional);
		ItemStack badPower = pod.copy();
		state(badPower).putInt("power", 9);
		invalid.add(badPower);
		ItemStack missingPower = pod.copy();
		state(missingPower).remove("power");
		invalid.add(missingPower);
		ItemStack badCharge = pod.copy();
		CompoundTag batteryTag = new CompoundTag();
		CompoundTag batteryState = new CompoundTag();
		batteryState.putInt("charge", -1);
		batteryTag.put(STATE, batteryState);
		state(badCharge).getCompound("battery").put("tag", batteryTag);
		invalid.add(badCharge);
		for (ItemStack bad : invalid) {
			helper.assertTrue(StackState.children(bad).isEmpty() && StackState.power(bad) == -1
				&& StackState.powerSteps(bad).isEmpty(), "decoded malformed pod: " + bad);
		}
		ItemStack battery = stack("battery_bx_24");
		battery.getOrCreateTag().putString(STATE, "not a compound");
		StackState.setCharge(battery, 7);
		helper.assertTrue(StackState.charge(battery) == -1 && battery.getTag().getString(STATE).equals("not a compound"),
			"malformed battery was repaired or read as fresh");
		battery.getTag().put(STATE, new CompoundTag());
		state(battery).putDouble("charge", 7.0);
		helper.assertTrue(StackState.charge(battery) == -1, "incorrect charge type accepted");
		state(battery).remove("charge");
		helper.assertTrue(StackState.charge(battery) == -1, "explicit empty state treated as fresh");
		ItemStack coil = stack("coil_cx_w2");
		coil.getOrCreateTag().put(STATE, new CompoundTag());
		state(coil).putInt("coil_life", 0);
		helper.assertTrue(StackState.coilLife(coil) == -1 && StackState.burntPuffs(coil) == -1
			&& !StackState.setCoilState(coil, 0, 3) && cartridge(coil).isEmpty(), "incomplete coil state accepted");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void readsLegacyNestedPartsWithoutChangingStoredTags(GameTestHelper helper) {
		ItemStack pod = pod();
		ItemStack coil = stack("coil_cx_m4xl");
		helper.assertTrue(StackState.setCoilState(coil, 13, 1), "could not prepare used coil");
		ItemStack cartridge = cartridge(coil);
		ItemStack tank = StackState.children(cartridge).orElseThrow().tank();
		Liquid liquid = new Liquid(new ResourceLocation("minecraft", "water"), 2);
		Liquid.write(tank, liquid, 5);
		helper.assertTrue(StackState.setTank(cartridge, tank) && StackState.setCartridge(pod, cartridge)
			&& StackState.setPower(pod, 7), "could not prepare loaded pod");

		CompoundTag podTag = state(pod);
		podTag.getCompound("battery").putString("id", "bazarusmoke:battery_xros_bx_96x");
		podTag.getCompound("board").putString("id", "bazarusmoke:board_xros_px_450");
		CompoundTag cartridgeStack = podTag.getCompound("cartridge");
		cartridgeStack.putString("id", "bazarusmoke:cartridge_xros");
		CompoundTag cartridgeTag = cartridgeStack.getCompound("tag").getCompound(STATE);
		cartridgeTag.getCompound("coil").putString("id", "bazarusmoke:coil_xros_cx_m4xl");
		cartridgeTag.getCompound("tank").putString("id", "bazarusmoke:tank_xros_t06");
		CompoundTag before = podTag.copy();

		var parts = StackState.children(pod).orElseThrow();
		ItemStack restored = parts.cartridge().orElseThrow();
		var stored = StackState.children(restored).orElseThrow();
		helper.assertTrue(parts.battery().is(ModItems.byId("battery_bx_96x")) && StackState.charge(parts.battery()) == 7
			&& parts.board().is(ModItems.byId("board_px_450")) && StackState.power(pod) == 7, "legacy pod state was lost");
		helper.assertTrue(restored.is(ModItems.byId("cartridge")) && ItemStack.matches(stored.tank(), tank)
			&& ItemStack.matches(stored.coil(), coil), "legacy cartridge state was lost");
		helper.assertTrue(before.equals(podTag), "legacy read changed the incoming tag");

		cartridgeTag.getCompound("coil").putInt("Count", 257);
		helper.assertTrue(StackState.children(pod).isEmpty(), "legacy child bypassed count validation");
		cartridgeTag.getCompound("coil").putByte("Count", (byte) 1);
		cartridgeTag.getCompound("coil").putString("id", "bazarusmoke:tank_xros_t06");
		helper.assertTrue(StackState.children(pod).isEmpty(), "legacy child bypassed slot validation");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void swapsWithoutRefillingNestedParts(GameTestHelper helper) {
		ItemStack pod = pod();
		ItemStack coil = stack("coil_cx_m4xl");
		helper.assertTrue(StackState.coilLife(coil) == 640 && StackState.burntPuffs(coil) == 3, "wrong fresh coil defaults");
		helper.assertTrue(StackState.setCoilState(coil, 0, 1) && !StackState.setCoilState(coil, 641, 1)
			&& !StackState.setCoilState(coil, 0, 4), "coil bounds not enforced");
		coil.getOrCreateTag().putString("custom_marker", "used coil");
		ItemStack first = cartridge(coil);
		ItemStack second = cartridge(stack("coil_cx_w2"));
		helper.assertTrue(StackState.power(pod) == 2 && StackState.setCartridge(pod, first)
			&& StackState.setPower(pod, 7), "could not install cartridge or select a half step");
		StackState.setCoilState(coil, 0, 0);
		pod = reload(pod);
		ItemStack before = pod.copy();
		helper.assertTrue(!StackState.setCartridge(pod, stack("battery_bx_96x")) && !StackState.setPower(pod, 9)
			&& ItemStack.matches(pod, before), "failed swap or power change mutated the pod");
		ItemStack removed = StackState.children(pod).orElseThrow().cartridge().orElseThrow();
		helper.assertTrue(StackState.setCartridge(pod, second) && StackState.power(pod) == 4
			&& StackState.powerSteps(pod).equals(List.of(2, 3, 4)), "lower coil did not cap power");
		ItemStack usedCoil = StackState.children(removed).orElseThrow().coil();
		helper.assertTrue(StackState.coilLife(usedCoil) == 0 && StackState.burntPuffs(usedCoil) == 1
			&& usedCoil.getTag().getString("custom_marker").equals("used coil") && ItemStack.matches(first, removed),
			"round trip lost nested coil state");
		StackState.setCoilState(usedCoil, 0, 0);
		helper.assertTrue(StackState.setCartridge(pod, removed) && StackState.power(pod) == 4,
			"reinstall raised power");
		var parts = StackState.children(pod).orElseThrow();
		helper.assertTrue(StackState.burntPuffs(StackState.children(parts.cartridge().orElseThrow()).orElseThrow().coil()) == 1,
			"returned coil aliases the stored coil");
		ItemStack battery = parts.battery();
		StackState.setCharge(battery, -1);
		StackState.setCharge(battery, 385);
		helper.assertTrue(StackState.charge(battery) == 7, "charge changed on swap or invalid write");
		helper.assertTrue(StackState.setCartridge(pod, ItemStack.EMPTY)
			&& StackState.children(pod).orElseThrow().cartridge().isEmpty(), "cartridge did not detach");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void updatesNestedPartsWithoutReassembling(GameTestHelper helper) {
		ItemStack pod = pod();
		ItemStack coil = stack("coil_cx_m4xl");
		ItemStack cartridge = cartridge(coil);
		helper.assertTrue(StackState.setCartridge(pod, cartridge) && StackState.setPower(pod, 7), "could not prepare pod");
		var parts = StackState.children(cartridge).orElseThrow();
		ItemStack tank = parts.tank();
		ItemStack usedCoil = parts.coil();
		tank.getOrCreateTag().putInt("stored_liquid", 5);
		helper.assertTrue(StackState.setCoilState(usedCoil, 0, 0) && StackState.setCoil(cartridge, usedCoil)
			&& StackState.setTank(cartridge, tank), "could not update cartridge components");
		helper.assertTrue(StackState.setCartridge(pod, cartridge), "could not commit updated cartridge");
		ItemStack battery = StackState.children(pod).orElseThrow().battery();
		StackState.setCharge(battery, 31);
		helper.assertTrue(StackState.setBattery(pod, battery), "could not update battery");
		tank.getTag().putInt("stored_liquid", 1);
		StackState.setCharge(battery, 1);
		ItemStack before = pod.copy();
		ItemStack beforeCartridge = cartridge.copy();
		helper.assertTrue(!StackState.setBattery(pod, stack("battery_bx_24"))
			&& !StackState.setTank(cartridge, stack("tank_t08")) && !StackState.setCoil(cartridge, stack("coil_cx_w2"))
			&& ItemStack.matches(before, pod) && ItemStack.matches(beforeCartridge, cartridge), "different model replaced a nested part");
		pod = reload(pod);
		var persisted = StackState.children(pod).orElseThrow();
		var persistedCartridge = StackState.children(persisted.cartridge().orElseThrow()).orElseThrow();
		helper.assertTrue(StackState.power(pod) == 7 && StackState.charge(persisted.battery()) == 31
			&& StackState.coilLife(persistedCartridge.coil()) == 0 && StackState.burntPuffs(persistedCartridge.coil()) == 0
			&& persistedCartridge.tank().getTag().getInt("stored_liquid") == 5, "nested update lost state or saved by reference");
		helper.succeed();
	}

	private static ItemStack pod() {
		ItemStack battery = stack("battery_bx_96x");
		StackState.setCharge(battery, 7);
		return StackState.assemble(ModItems.byId("pod_xros"), List.of(stack("housing_xros"), battery, stack("board_px_450")));
	}

	private static ItemStack cartridge(ItemStack coil) {
		ItemStack tank = stack("tank_t06");
		tank.getOrCreateTag().putString("custom_marker", "tank tag");
		return StackState.assemble(ModItems.byId("cartridge"), List.of(tank, coil, stack("mouthpiece")));
	}

	private static ItemStack stack(String id) {
		return new ItemStack(ModItems.byId(id));
	}

	private static ItemStack reload(ItemStack stack) {
		return ItemStack.of(stack.save(new CompoundTag()));
	}

	private static CompoundTag state(ItemStack stack) {
		return stack.getTag().getCompound(STATE);
	}
}
