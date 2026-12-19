package bazarusmoke.gametest;

import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import bazarusmoke.use.PodItem;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class PodUseTests {
	@GameTest(template = "empty")
	public static void consumesAndPersists(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ItemStack pod = pod();
		helper.assertTrue(StackState.power(pod) == 2, "wrong initial step");
		puff(player, pod, 10);
		pod = ItemStack.of(pod.save(new CompoundTag()));
		assertResources(helper, pod, 95, 11, 95, 3);
		ItemStack cartridge = StackState.children(pod).orElseThrow().cartridge().orElseThrow();
		helper.assertTrue(cartridge.hasCustomHoverName() && cartridge.getHoverName().getString().equals("Test cartridge"),
			"puff lost the cartridge name");
		helper.assertTrue(cartridge.getTag().getString("custom_marker").equals("preserve me"), "puff lost cartridge data");
		for (int i = 0; i < 6; i++) {
			helper.assertTrue(PodItem.changePower(pod, 1), "power did not increase");
		}
		helper.assertTrue(StackState.power(pod) == 8, "wrong maximum step");
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_xros_cx_w2", 1, 3, 12)), "cartridge swap failed");
		helper.assertTrue(StackState.power(pod) == 4, "step did not cap to coil");
		puff(player, pod, 25);
		assertResources(helper, pod, 93, 11, 0, 3);
		for (int i = 0; i < 3; i++) {
			puff(player, pod, 10);
		}
		assertResources(helper, pod, 87, 8, 0, 0);
		puff(player, pod, 25);
		assertResources(helper, pod, 87, 8, 0, 0);
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_xros_cx_w2", 40, 3, 12)), "coil replacement failed");
		puff(player, pod, 10);
		assertResources(helper, pod, 85, 11, 38, 3);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void rejectsCancelledAndSwapped(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ItemStack pod = pod();
		puff(player, pod, 9);
		assertResources(helper, pod, 96, 12, 96, 3);
		PodItem item = (PodItem) pod.getItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, pod);
		item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		player.stopUsingItem();
		item.releaseUsing(pod, helper.getLevel(), player, item.getUseDuration(pod) - 25);
		assertResources(helper, pod, 96, 12, 96, 3);
		item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		ItemStack replacement = pod.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, replacement);
		helper.assertTrue(!item.canContinueUsing(pod, replacement), "replacement continued the use");
		item.releaseUsing(pod, helper.getLevel(), player, item.getUseDuration(pod) - 25);
		assertResources(helper, pod, 96, 12, 96, 3);
		assertResources(helper, replacement, 96, 12, 96, 3);
		player.stopUsingItem();
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void missingCartridgeExplainsFailedStart(GameTestHelper helper) {
		var messages = new ArrayList<Component>();
		FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PodStartTest")) {
			@Override
			public void displayClientMessage(Component message, boolean actionBar) {
				if (actionBar) {
					messages.add(message);
				}
			}
		};
		ItemStack pod = pod();
		helper.assertTrue(StackState.setCartridge(pod, ItemStack.EMPTY), "invalid pod fixture");
		ItemStack before = pod.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, pod);
		var result = pod.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(result.getResult() == InteractionResult.FAIL && !player.isUsingItem()
			&& ItemStack.matches(pod, before), "missing cartridge must refuse use without changing the pod");
		helper.assertTrue(messages.equals(List.of(Component.translatable("message.bazarusmoke.pod.install_cartridge"))),
			"failed start did not explain the missing cartridge");
		helper.succeed();
	}

	private static FakePlayer player(GameTestHelper helper) {
		FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PodUseTest"));
		var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
		player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		return player;
	}

	private static void puff(FakePlayer player, ItemStack pod, int ticks) {
		PodItem item = (PodItem) pod.getItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, pod);
		item.use(player.level(), player, InteractionHand.MAIN_HAND);
		item.releaseUsing(pod, player.level(), player, item.getUseDuration(pod) - ticks);
		player.stopUsingItem();
	}

	private static ItemStack pod() {
		ItemStack pod = StackState.assemble(ModItems.byId("pod_xros"), List.of(stack("housing_xros"),
			stack("battery_xros_bx_96x"), stack("board_xros_px_450")));
		ItemStack cartridge = cartridge("coil_xros_cx_m4", 96, 3, 12);
		cartridge.setHoverName(Component.literal("Test cartridge"));
		cartridge.getOrCreateTag().putString("custom_marker", "preserve me");
		if (!StackState.setCartridge(pod, cartridge)) {
			throw new IllegalStateException("cannot assemble test pod");
		}
		return pod;
	}

	private static ItemStack cartridge(String coilId, int life, int burntPuffs, int units) {
		ItemStack coil = stack(coilId);
		StackState.setCoilState(coil, life, burntPuffs);
		ItemStack tank = stack("tank_xros_t12");
		Liquid.write(tank, new Liquid(new ResourceLocation("minecraft", "water"), 0), units);
		return StackState.assemble(ModItems.byId("cartridge_xros"), List.of(tank, coil, stack("mouthpiece")));
	}

	private static ItemStack stack(String id) {
		return new ItemStack(ModItems.byId(id));
	}

	private static void assertResources(GameTestHelper helper, ItemStack pod, int charge, int units, int life, int burntPuffs) {
		var parts = StackState.children(pod).orElseThrow();
		var cartridge = StackState.children(parts.cartridge().orElseThrow()).orElseThrow();
		helper.assertTrue(StackState.charge(parts.battery()) == charge, "wrong charge");
		helper.assertTrue(Liquid.units(cartridge.tank()) == units, "wrong liquid amount");
		helper.assertTrue(StackState.coilLife(cartridge.coil()) == life, "wrong coil life");
		helper.assertTrue(StackState.burntPuffs(cartridge.coil()) == burntPuffs, "wrong burnt puff count");
	}
}
