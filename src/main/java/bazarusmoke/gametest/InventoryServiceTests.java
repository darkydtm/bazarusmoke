package bazarusmoke.gametest;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class InventoryServiceTests {

	@GameTest(template = "empty")
	public static void swapsAndRemovesCartridges(GameTestHelper helper) {
		ItemStack pod = pod();
		ItemStack first = cartridge("xros", "cx_m4xl");
		fill(first, water(2), 3);
		ItemStack original = first.copy();
		Click click = new Click(helper, pod, first);
		helper.assertTrue(click.secondary() && click.cursor.get().isEmpty(), "insertion must clear the cursor");
		first.getOrCreateTag().putInt("marker", 1);
		helper.assertTrue(ItemStack.matches(installed(pod), original) && StackState.setPower(pod, 7),
			"insertion must preserve the cartridge independently of the old cursor stack");
		ItemStack second = cartridge("xros", "cx_w2");
		click.cursor.set(second);
		helper.assertTrue(click.secondary() && ItemStack.matches(click.cursor.get(), original)
			&& StackState.power(pod) == 4 && ItemStack.matches(installed(pod), second), "swap must preserve the old cartridge and cap power");
		click.cursor.set(ItemStack.EMPTY);
		helper.assertTrue(click.secondary() && ItemStack.matches(click.cursor.get(), second)
			&& installed(pod).isEmpty(), "removal must return exactly the installed cartridge");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void refillsLooseAndInstalledCartridges(GameTestHelper helper) {
		ItemStack cartridge = cartridge("xros", "cx_w2");
		ItemStack source = bottle(water(2), 12);
		Click loose = new Click(helper, cartridge, source);
		helper.assertTrue(loose.secondary() && Liquid.units(tank(cartridge)) == 8
			&& Liquid.units(loose.cursor.get()) == 4 && Liquid.units(source) == 12,
			"partial refill must transfer exactly eight units without mutating the old cursor stack");
		loose.cursor.set(bottle(water(2), 1));
		loose.assertConsumedRefusal(helper, "full tank");

		ItemStack pod = pod();
		ItemStack installed = cartridge("xros", "cx_w2");
		fill(installed, water(2), 2);
		helper.assertTrue(StackState.setCartridge(pod, installed) && StackState.setPower(pod, 4), "invalid pod fixture");
		Click nested = new Click(helper, pod, bottle(water(3), 4));
		nested.assertConsumedRefusal(helper, "mismatched nicotine");
		nested.cursor.set(bottle(new Liquid(new ResourceLocation("minecraft", "swiftness"), 2), 4));
		nested.assertConsumedRefusal(helper, "mismatched potion");
		nested.cursor.set(bottle(water(2), 4));
		nested.acceptCursor = false;
		nested.assertConsumedRefusal(helper, "refused glass bottle replacement");
		nested.acceptCursor = true;
		helper.assertTrue(nested.secondary() && Liquid.units(tank(installed(pod))) == 6
			&& Liquid.read(tank(installed(pod))).orElseThrow().equals(water(2)) && StackState.power(pod) == 4,
			"matching refill must store all four units in the installed cartridge and keep pod power");
		helper.assertTrue(ItemStack.matches(nested.cursor.get(), new ItemStack(Items.GLASS_BOTTLE)),
			"spent liquid bottle must become one glass bottle");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void rejectsInvalidClicksWithoutChanges(GameTestHelper helper) {
		ItemStack pod = pod();
		ItemStack cartridge = cartridge("xros", "cx_w2");
		Click click = new Click(helper, pod, cartridge);
		helper.assertTrue(!click.attempt(ClickAction.PRIMARY), "primary click must not service the pod");
		click.mayPickup = false;
		click.assertUnchanged(helper, false, "restricted pickup");
		click.mayPickup = true;
		click.mayPlace = false;
		click.assertUnchanged(helper, false, "restricted placement");
		click.mayPlace = true;
		click.acceptCursor = false;
		click.assertConsumedRefusal(helper, "refused cursor replacement");
		click.acceptCursor = true;
		click.cursor.set(ItemStack.EMPTY);
		click.assertUnchanged(helper, false, "empty pod and cursor");
		click.cursor.set(cartridge("aegis", "cx_w2"));
		click.assertConsumedRefusal(helper, "wrong family");
		click.cursor.set(part("cartridge_xros"));
		click.assertConsumedRefusal(helper, "missing cartridge assembly");
		click.cursor.set(cartridge.copyWithCount(2));
		click.assertConsumedRefusal(helper, "stacked cartridges");

		Click refill = new Click(helper, cartridge, bottle(water(2), 3).copyWithCount(2));
		refill.assertConsumedRefusal(helper, "stacked bottles");
		refill.cursor.set(bottle(water(2), 13));
		refill.assertConsumedRefusal(helper, "overfull bottle");
		refill.cursor.set(bottle(water(2), 3));
		refill.cursor.get().getTag().putString("Liquid", "broken");
		refill.assertConsumedRefusal(helper, "malformed bottle");
		refill.cursor.set(bottle(water(2), 3));
		corruptTank(cartridge);
		refill.assertConsumedRefusal(helper, "malformed tank");
		click.cursor.set(cartridge);
		click.assertConsumedRefusal(helper, "cartridge with malformed tank");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void refusedPodGesturesDoNotSwap(GameTestHelper helper) {
		ItemStack pod = pod();
		ItemStack cartridge = cartridge("xros", "cx_w2");
		assertNoSwap(helper, pod, cartridge("aegis", "cx_w2"), "incompatible cartridge");
		assertNoSwap(helper, pod, bottle(water(2), 4), "refill without a cartridge");

		fill(cartridge, water(2), 8);
		assertNoSwap(helper, cartridge, bottle(water(2), 4), "full tank");
		ItemStack partial = cartridge("xros", "cx_w2");
		fill(partial, water(2), 2);
		helper.assertTrue(StackState.setCartridge(pod, partial), "invalid pod fixture");
		assertNoSwap(helper, pod, bottle(water(3), 4), "different composition");
		ItemStack malformed = bottle(water(2), 4);
		malformed.getTag().getCompound("Liquid").putString("Potion", "minecraft:missing");
		assertNoSwap(helper, pod, malformed, "malformed composition");
		corruptTank(partial);
		assertNoSwap(helper, partial, bottle(water(2), 4), "malformed tank");
		assertNoSwap(helper, pod, partial, "installing a malformed tank");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void refusedTobaccoGesturesDoNotSwap(GameTestHelper helper) {
		ItemStack capsule = part("capsule_empty");
		assertNoSwap(helper, capsule, bottle(water(0), 5), "not enough liquid for a capsule");
		ItemStack malformed = bottle(water(0), 6);
		malformed.getTag().getCompound("Liquid").putInt("Nicotine", 4);
		assertNoSwap(helper, capsule, malformed, "malformed capsule liquid");

		ItemStack cigarette = part("cigarette");
		ItemStack filled = part("capsule_filled");
		Liquid.write(filled, water(0), 6);
		MenuClick menu = new MenuClick(cigarette, true, true);
		menu.secondary(filled.copy(), helper.makeMockSurvivalPlayer());
		helper.assertTrue(menu.getCarried().isEmpty() && Liquid.units(cigarette) == 6, "capsule did not attach");
		assertNoSwap(helper, cigarette, filled, "capsule already attached");
		ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
		menu.secondary(lighter, helper.makeMockSurvivalPlayer());
		helper.assertTrue(cigarette.getTag().getBoolean("Lit"), "cigarette did not light");
		assertNoSwap(helper, cigarette, lighter, "cigarette already lit");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void vanillaClicksStillRespectSlotPermissions(GameTestHelper helper) {
		Player player = helper.makeMockSurvivalPlayer();
		ItemStack pod = pod();
		MenuClick emptyPod = new MenuClick(pod.copy(), true, true);
		emptyPod.secondary(ItemStack.EMPTY, player);
		helper.assertTrue(!emptyPod.target.hasItem() && ItemStack.matches(emptyPod.getCarried(), pod),
			"right-click must pick up a pod with no installed cartridge");
		ItemStack stone = new ItemStack(Items.STONE);
		MenuClick unrelated = new MenuClick(pod.copy(), true, true);
		unrelated.secondary(stone, player);
		helper.assertTrue(ItemStack.matches(unrelated.target.getItem(), stone) && ItemStack.matches(unrelated.getCarried(), pod),
			"unrelated right-click must swap normally");

		helper.assertTrue(StackState.setCartridge(pod, cartridge("xros", "cx_w2")), "invalid pod fixture");
		MenuClick result = new MenuClick(pod.copy(), true, false);
		result.secondary(ItemStack.EMPTY, player);
		helper.assertTrue(!result.target.hasItem() && ItemStack.matches(result.getCarried(), pod),
			"right-click must take an intact pod from a result slot");
		MenuClick locked = new MenuClick(pod.copy(), false, true);
		locked.secondary(ItemStack.EMPTY, player);
		helper.assertTrue(ItemStack.matches(locked.target.getItem(), pod) && locked.getCarried().isEmpty(),
			"right-click must not modify a slot that forbids pickup");
		MenuClick editable = new MenuClick(pod.copy(), true, true);
		editable.secondary(ItemStack.EMPTY, player);
		helper.assertTrue(installed(editable.target.getItem()).isEmpty() && ItemStack.matches(editable.getCarried(), installed(pod)),
			"right-click must remove just the cartridge from an editable slot");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void tankComponentsRequireValidLiquid(GameTestHelper helper) {
		ItemStack cartridge = cartridge("xros", "cx_w2");
		helper.assertTrue(Liquid.units(tank(cartridge)) == 0, "a fresh tank must be valid and empty");
		ItemStack tank = tank(cartridge);
		Liquid.write(tank, water(2), 8);
		helper.assertTrue(StackState.setTank(cartridge, tank), "a tank at capacity must be valid");
		ItemStack before = cartridge.copy();
		for (int units : new int[]{9, 0}) {
			tank.getTag().getCompound("Liquid").putInt("Units", units);
			helper.assertTrue(!StackState.setTank(cartridge, tank) && ItemStack.matches(cartridge, before),
				"invalid tank replacement must leave the cartridge unchanged: " + units);
			helper.assertTrue(StackState.assemble(ModItems.byId("cartridge_xros"), List.of(
				tank, part("coil_xros_cx_w2"), part("mouthpiece"))).isEmpty(), "assembled invalid tank: " + units);
		}
		corruptTank(cartridge);
		helper.assertTrue(StackState.children(cartridge).isEmpty(), "read a cartridge with a malformed tank tag");
		helper.succeed();
	}

	private static void corruptTank(ItemStack cartridge) {
		var tank = cartridge.getTag().getCompound(Bazarusmoke.MOD_ID + ":stack_state").getCompound("tank");
		var tag = tank.getCompound("tag");
		tag.putString("Liquid", "broken");
		tank.put("tag", tag);
	}

	private static void assertNoSwap(GameTestHelper helper, ItemStack target, ItemStack carried, String reason) {
		MenuClick menu = new MenuClick(target.copy(), true, true);
		menu.secondary(carried.copy(), helper.makeMockSurvivalPlayer());
		helper.assertTrue(ItemStack.matches(menu.target.getItem(), target) && ItemStack.matches(menu.getCarried(), carried),
			"refused gesture must leave both stacks unchanged: " + reason);
	}

	private static final class MenuClick extends AbstractContainerMenu {
		private final Slot target;

		private MenuClick(ItemStack stack, boolean pickup, boolean place) {
			super(null, 0);
			target = addSlot(new Slot(new SimpleContainer(stack), 0, 0, 0) {
				@Override public boolean mayPickup(Player player) { return pickup; }
				@Override public boolean mayPlace(ItemStack stack) { return place; }
			});
		}

		@Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
		@Override public boolean stillValid(Player player) { return true; }

		private void secondary(ItemStack carried, Player player) {
			setCarried(carried);
			clicked(0, 1, ClickType.PICKUP, player);
		}
	}

	private static ItemStack pod() {
		return StackState.assemble(ModItems.byId("pod_xros"), List.of(
			part("housing_xros"), part("battery_xros_bx_96x"), part("board_xros_px_450")));
	}

	private static ItemStack cartridge(String family, String coil) {
		return StackState.assemble(ModItems.byId("cartridge_" + family), List.of(
			part("tank_" + family + "_t08"), part("coil_" + family + "_" + coil), part("mouthpiece")));
	}

	private static ItemStack part(String id) {
		return new ItemStack(ModItems.byId(id));
	}

	private static ItemStack installed(ItemStack pod) {
		return StackState.children(pod).orElseThrow().cartridge().orElse(ItemStack.EMPTY);
	}

	private static ItemStack tank(ItemStack cartridge) {
		return StackState.children(cartridge).orElseThrow().tank();
	}

	private static void fill(ItemStack cartridge, Liquid liquid, int units) {
		ItemStack tank = tank(cartridge);
		Liquid.write(tank, liquid, units);
		if (!StackState.setTank(cartridge, tank)) {
			throw new IllegalStateException("Invalid tank fixture");
		}
	}

	private static Liquid water(int nicotine) {
		return new Liquid(new ResourceLocation("minecraft", "water"), nicotine);
	}

	private static ItemStack bottle(Liquid liquid, int units) {
		ItemStack bottle = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(Bazarusmoke.MOD_ID, "liquid_bottle")));
		Liquid.write(bottle, liquid, units);
		return bottle;
	}

	private static final class Click {
		private final Player player;
		private final Slot slot;
		private ItemStack carried;
		private boolean mayPickup = true;
		private boolean mayPlace = true;
		private boolean acceptCursor = true;
		private final SlotAccess cursor = new SlotAccess() {
			@Override
			public ItemStack get() {
				return carried;
			}

			@Override
			public boolean set(ItemStack stack) {
				if (!acceptCursor) {
					return false;
				}
				carried = stack;
				return true;
			}
		};

		private Click(GameTestHelper helper, ItemStack target, ItemStack carried) {
			player = helper.makeMockSurvivalPlayer();
			this.carried = carried;
			SimpleContainer container = new SimpleContainer(1);
			container.setItem(0, target);
			slot = new Slot(container, 0, 0, 0) {
				@Override
				public boolean mayPickup(Player player) {
					return mayPickup;
				}

				@Override
				public boolean mayPlace(ItemStack stack) {
					return mayPlace;
				}
			};
		}

		private boolean secondary() {
			return attempt(ClickAction.SECONDARY);
		}

		private boolean attempt(ClickAction action) {
			return InventoryService.tryClick(slot.getItem(), carried, slot, action, player, cursor);
		}

		private void assertConsumedRefusal(GameTestHelper helper, String reason) {
			assertUnchanged(helper, true, reason);
		}

		private void assertUnchanged(GameTestHelper helper, boolean consumed, String reason) {
			ItemStack targetBefore = slot.getItem().copy();
			ItemStack carriedBefore = carried.copy();
			helper.assertTrue(secondary() == consumed && ItemStack.matches(slot.getItem(), targetBefore)
				&& ItemStack.matches(carried, carriedBefore), "rejected click must leave both stacks unchanged: " + reason);
		}
	}
}
