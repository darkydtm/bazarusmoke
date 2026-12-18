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
import net.minecraft.world.inventory.ClickAction;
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
		loose.assertRejected(helper, "full tank");

		ItemStack pod = pod();
		ItemStack installed = cartridge("xros", "cx_w2");
		fill(installed, water(2), 2);
		helper.assertTrue(StackState.setCartridge(pod, installed) && StackState.setPower(pod, 4), "invalid pod fixture");
		Click nested = new Click(helper, pod, bottle(water(3), 4));
		nested.assertRejected(helper, "mismatched nicotine");
		nested.cursor.set(bottle(new Liquid(new ResourceLocation("minecraft", "swiftness"), 2), 4));
		nested.assertRejected(helper, "mismatched potion");
		nested.cursor.set(bottle(water(2), 4));
		nested.acceptCursor = false;
		nested.assertRejected(helper, "refused glass bottle replacement");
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
		click.assertRejected(helper, "restricted pickup");
		click.mayPickup = true;
		click.mayPlace = false;
		click.assertRejected(helper, "restricted placement");
		click.mayPlace = true;
		click.acceptCursor = false;
		click.assertRejected(helper, "refused cursor replacement");
		click.acceptCursor = true;
		click.cursor.set(ItemStack.EMPTY);
		click.assertRejected(helper, "empty pod and cursor");
		click.cursor.set(cartridge("aegis", "cx_w2"));
		click.assertRejected(helper, "wrong family");
		click.cursor.set(part("cartridge_xros"));
		click.assertRejected(helper, "missing cartridge assembly");
		click.cursor.set(cartridge.copyWithCount(2));
		click.assertRejected(helper, "stacked cartridges");

		Click refill = new Click(helper, cartridge, bottle(water(2), 3).copyWithCount(2));
		refill.assertRejected(helper, "stacked bottles");
		refill.cursor.set(bottle(water(2), 13));
		refill.assertRejected(helper, "overfull bottle");
		refill.cursor.set(bottle(water(2), 3));
		refill.cursor.get().getTag().putString("Liquid", "broken");
		refill.assertRejected(helper, "malformed bottle");
		refill.cursor.set(bottle(water(2), 3));
		ItemStack tank = tank(cartridge);
		tank.getOrCreateTag().putString("Liquid", "broken");
		helper.assertTrue(StackState.setTank(cartridge, tank), "invalid tank fixture");
		refill.assertRejected(helper, "malformed tank");
		click.cursor.set(cartridge);
		click.assertRejected(helper, "cartridge with malformed tank");
		helper.succeed();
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

		private void assertRejected(GameTestHelper helper, String reason) {
			ItemStack targetBefore = slot.getItem().copy();
			ItemStack carriedBefore = carried.copy();
			helper.assertTrue(!secondary() && ItemStack.matches(slot.getItem(), targetBefore)
				&& ItemStack.matches(carried, carriedBefore), "rejected click must leave both stacks unchanged: " + reason);
		}
	}
}
