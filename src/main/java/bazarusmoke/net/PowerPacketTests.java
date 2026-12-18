package bazarusmoke.net;

import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.StackState;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class PowerPacketTests {
	@GameTest(template = "empty")
	public static void changesOnlyTheSelectedPodOncePerTick(GameTestHelper helper) {
		var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PowerPacketTest"));
		ModNetwork.changePower(player, 1);
		helper.assertTrue(ModNetwork.selectedPod(player).isEmpty(), "expected no selected pod");
		ItemStack limited = pod("battery_xros_bx_96x", "coil_xros_cx_w2");
		ItemStack full = pod("battery_xros_bx_96x", "coil_xros_cx_m4");
		player.setItemInHand(InteractionHand.MAIN_HAND, limited);
		player.setItemInHand(InteractionHand.OFF_HAND, full);
		helper.assertTrue(ModNetwork.selectedPod(player) == limited, "main hand must win when idle");
		helper.assertTrue(StackState.setPower(limited, 4) && StackState.setPower(full, 4), "could not set initial power");
		ModNetwork.changePower(player, 1);
		helper.assertTrue(StackState.power(limited) == 4 && StackState.power(full) == 4, "must not bypass the coil limit");
		ItemStack batteryLimited = pod("battery_xros_bx_24", "coil_xros_cx_m4");
		helper.assertTrue(StackState.setPower(batteryLimited, 4), "could not set battery-limited power");
		player.setItemInHand(InteractionHand.MAIN_HAND, batteryLimited);
		ModNetwork.changePower(player, 1);
		helper.assertTrue(StackState.power(batteryLimited) == 4, "must not bypass the battery limit");
		player.startUsingItem(InteractionHand.OFF_HAND);
		helper.assertTrue(ModNetwork.selectedPod(player) == full, "active offhand must win");
		ModNetwork.changePower(player, 0);
		ModNetwork.changePower(player, 127);
		helper.assertTrue(StackState.power(full) == 4, "invalid directions must not change power");
		ModNetwork.changePower(player, 1);
		ModNetwork.changePower(player, -1);
		helper.assertTrue(StackState.power(full) == 5, "only one successful change is allowed per server tick");
		helper.runAfterDelay(1, () -> {
			ModNetwork.changePower(player, -1);
			helper.assertTrue(StackState.power(full) == 4, "the next server tick must allow a change");
			helper.succeed();
		});
	}

	private static ItemStack pod(String battery, String coil) {
		ItemStack pod = StackState.assemble(ModItems.byId("pod_xros"), List.of(stack("housing_xros"),
			stack(battery), stack("board_xros_px_450")));
		ItemStack cartridge = StackState.assemble(ModItems.byId("cartridge_xros"), List.of(stack("tank_xros_t12"),
			stack(coil), stack("mouthpiece")));
		if (!StackState.setCartridge(pod, cartridge)) {
			throw new IllegalStateException("cannot assemble test pod");
		}
		return pod;
	}

	private static ItemStack stack(String id) {
		return new ItemStack(ModItems.byId(id));
	}
}
