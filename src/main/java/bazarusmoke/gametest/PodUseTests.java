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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class PodUseTests {
	@GameTest(template = "empty")
	public static void consumesAndPersists(GameTestHelper helper) {
		PuffPlayer player = player(helper);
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
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_w2", 1, 3, 12)), "cartridge swap failed");
		helper.assertTrue(StackState.power(pod) == 4, "step did not cap to coil");
		puff(player, pod, 25);
		assertResources(helper, pod, 93, 11, 0, 3);
		for (int i = 0; i < 3; i++) {
			puff(player, pod, 10);
		}
		assertResources(helper, pod, 87, 8, 0, 0);
		puff(player, pod, 25);
		assertResources(helper, pod, 87, 8, 0, 0);
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_w2", 40, 3, 12)), "coil replacement failed");
		puff(player, pod, 10);
		assertResources(helper, pod, 85, 11, 38, 3);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void puffStartsAndUpgradesWhileHeld(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_m4", 96, 3, 12, "swiftness")),
			"could not install Swiftness cartridge");
		helper.assertTrue(StackState.setPower(pod, 4), "could not set test power");
		player.startPuff(pod);
		assertResources(helper, pod, 94, 11, 94, 3);
		var started = player.getEffect(MobEffects.MOVEMENT_SPEED);
		helper.assertTrue(started != null && started.getDuration() == 30, "potion did not apply on press");
		player.advanceUse(24);
		assertResources(helper, pod, 94, 11, 94, 3);
		player.advanceUse(1);
		assertResources(helper, pod, 92, 10, 92, 3);
		var upgraded = player.getEffect(MobEffects.MOVEMENT_SPEED);
		helper.assertTrue(upgraded != null && upgraded.getDuration() == 25, "potion did not extend at tick 25");
		player.advanceUse(30);
		assertResources(helper, pod, 92, 10, 92, 3);
		helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "holding refreshed the potion after the upgrade");
		player.releaseUsingItem();
		assertResources(helper, pod, 92, 10, 92, 3);
		helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "release reapplied the potion");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void lastBurntPuffCanStillUpgrade(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_m4", 0, 1, 12)), "could not install burnt coil");
		player.startPuff(pod);
		assertResources(helper, pod, 95, 11, 0, 0);
		player.advanceUse(25);
		assertResources(helper, pod, 94, 10, 0, 0);
		player.advanceUse(25);
		player.releaseUsingItem();
		assertResources(helper, pod, 94, 10, 0, 0);
		puff(player, pod, 25);
		assertResources(helper, pod, 94, 10, 0, 0);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void cancellationAndSwapsKeepOnlyTheStartCost(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		puff(player, pod, 0);
		assertResources(helper, pod, 95, 11, 95, 3);
		player.startPuff(pod);
		player.advanceUse(24);
		player.stopUsingItem();
		player.advanceUse(1);
		assertResources(helper, pod, 94, 10, 94, 3);
		player.startPuff(pod);
		player.advanceUse(24);
		ItemStack replacement = pod.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, replacement);
		player.advanceUse(1);
		player.releaseUsingItem();
		assertResources(helper, pod, 93, 9, 93, 3);
		assertResources(helper, replacement, 93, 9, 93, 3);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void deathKeepsOnlyTheStartCost(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		player.startPuff(pod);
		player.advanceUse(24);
		player.setHealth(0);
		player.advanceUse(1);
		player.releaseUsingItem();
		assertResources(helper, pod, 95, 11, 95, 3);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void mutationDoesNotOverwriteNewPower(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		player.startPuff(pod);
		player.advanceUse(24);
		helper.assertTrue(PodItem.changePower(pod, 1), "could not change power mid-puff");
		player.advanceUse(1);
		player.releaseUsingItem();
		assertResources(helper, pod, 95, 11, 95, 3);
		helper.assertTrue(StackState.power(pod) == 3, "upgrade replaced the changed power");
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

	private static PuffPlayer player(GameTestHelper helper) {
		return new PuffPlayer(helper);
	}

	private static void puff(PuffPlayer player, ItemStack pod, int ticks) {
		player.startPuff(pod);
		player.advanceUse(ticks);
		player.releaseUsingItem();
	}

	private static final class PuffPlayer extends FakePlayer {
		private PuffPlayer(GameTestHelper helper) {
			super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PodUseTest"));
			var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
			setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		}

		private void startPuff(ItemStack pod) {
			setItemInHand(InteractionHand.MAIN_HAND, pod);
			pod.getItem().use(level(), this, InteractionHand.MAIN_HAND);
		}

		private void advanceUse(int ticks) {
			for (int tick = 0; tick < ticks; tick++) {
				tickEffects();
				if (isUsingItem()) {
					updateUsingItem(getItemInHand(getUsedItemHand()));
				}
			}
		}
	}

	private static ItemStack pod() {
		ItemStack pod = StackState.assemble(ModItems.byId("pod_xros"), List.of(stack("housing_xros"),
			stack("battery_bx_96x"), stack("board_px_450")));
		ItemStack cartridge = cartridge("coil_cx_m4", 96, 3, 12);
		cartridge.setHoverName(Component.literal("Test cartridge"));
		cartridge.getOrCreateTag().putString("custom_marker", "preserve me");
		if (!StackState.setCartridge(pod, cartridge)) {
			throw new IllegalStateException("cannot assemble test pod");
		}
		return pod;
	}

	private static ItemStack cartridge(String coilId, int life, int burntPuffs, int units) {
		return cartridge(coilId, life, burntPuffs, units, "water");
	}

	private static ItemStack cartridge(String coilId, int life, int burntPuffs, int units, String potion) {
		ItemStack coil = stack(coilId);
		StackState.setCoilState(coil, life, burntPuffs);
		ItemStack tank = stack("tank_t12");
		Liquid.write(tank, new Liquid(new ResourceLocation("minecraft", potion), 0), units);
		return StackState.assemble(ModItems.byId("cartridge"), List.of(tank, coil, stack("mouthpiece")));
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
