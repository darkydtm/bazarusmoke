package bazarusmoke.gametest;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import bazarusmoke.use.ModParticles;
import bazarusmoke.use.PodItem;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class PodUseTests {
	@GameTest(template = "empty")
	public static void consumptionTracksUseTicksAcrossTapsAndSave(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		for (int i = 0; i < 100; i++) {
			puff(player, pod, 0);
		}
		assertResources(helper, pod, 96, 12, 96, 3);
		for (int i = 0; i < 24; i++) {
			puff(player, pod, 1);
		}
		assertResources(helper, pod, 96, 12, 96, 3);
		pod = ItemStack.of(pod.save(new CompoundTag()));
		puff(player, pod, 1);
		assertResources(helper, pod, 96, 12, 95, 3);
		puff(player, pod, 13);
		assertResources(helper, pod, 96, 11, 95, 3);
		puff(player, pod, 12);
		assertResources(helper, pod, 95, 11, 94, 3);
		ItemStack cartridge = StackState.children(pod).orElseThrow().cartridge().orElseThrow();
		helper.assertTrue(cartridge.hasCustomHoverName() && cartridge.getTag().getString("custom_marker").equals("preserve me"),
			"puff lost cartridge data");
		puff(player, pod, 100);
		assertResources(helper, pod, 94, 9, 91, 3);
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void longPuffStopsAndCoughsOnce(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		var level = helper.getLevel();
		var clouds = new ArrayList<ClientboundLevelParticlesPacket>();
		var sounds = new ArrayList<ResourceLocation>();
		var draw = new ResourceLocation(Bazarusmoke.MOD_ID, "puff_draw");
		var cough = new ResourceLocation(Bazarusmoke.MOD_ID, "puff_cough");
		player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
			@Override
			public void send(Packet<?> packet) {
				if (packet instanceof ClientboundLevelParticlesPacket cloud) {
					clouds.add(cloud);
				} else if (packet instanceof ClientboundSoundPacket sound) {
					sounds.add(sound.getSound().value().getLocation());
				}
			}
		};
		// use the backing list for sound broadcasts; getPlayers() is read-only
		List<ServerPlayer> connectedPlayers = ObfuscationReflectionHelper.getPrivateValue(
			PlayerList.class, level.getServer().getPlayerList(), "f_11196_");
		try {
			level.players().add(player);
			connectedPlayers.add(player);
			ItemStack pod = pod();
			player.startPuff(pod);
			helper.assertTrue(sounds.equals(List.of(draw)), "draw did not play its sound on start");
			player.advanceUse(79);
			helper.assertTrue(player.isUsingItem() && clouds.isEmpty(), "draw stopped before four seconds");
			helper.assertTrue(sounds.equals(List.of(draw)), "draw replayed its sound or coughed early");
			player.advanceUse(1);
			helper.assertTrue(!player.isUsingItem() && !player.hasEffect(MobEffects.POISON) && player.damage == 0,
				"long draw must stop without poisoning or hurting the player");
			helper.assertTrue(player.getCooldowns().isOnCooldown(pod.getItem()) && sounds.equals(List.of(draw, cough)),
				"long draw did not play its cough or set a cooldown");
			var cloud = clouds.size() == 1 ? clouds.get(0) : null;
			helper.assertTrue(cloud != null && cloud.getParticle() instanceof ModParticles.Cloud vapor
				&& vapor.getType() == ModParticles.VAPOR.get() && vapor.lifetime() > 26 && cloud.getCount() > 128,
				"cough must exhale one regular cloud with the larger particle count and lifetime");
			ItemStack stopped = pod.copy();
			player.releaseUsingItem();
			player.startPuff(pod);
			player.advanceUse(20);
			helper.assertTrue(!player.isUsingItem() && ItemStack.matches(pod, stopped) && clouds.size() == 1,
				"stopped draw spent resources or exhaled again");
			helper.assertTrue(sounds.equals(List.of(draw, cough)), "draw played a sound during cooldown");
			for (int tick = 0; tick < 20; tick++) {
				player.getCooldowns().tick();
			}
			player.startPuff(pod);
			helper.assertTrue(player.isUsingItem(), "new draw did not start after cooldown");
			player.advanceUse(25);
			player.stopUsingItem();
			player.releaseUsingItem();
			helper.assertTrue(clouds.size() == 1 && sounds.equals(List.of(draw, cough, draw)),
				"second draw did not play its sound once or cancellation produced a cough or cloud");
		} finally {
			connectedPlayers.remove(player);
			level.players().remove(player);
		}
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void mutationAndSwapDoNotChargeAnotherStack(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		player.startPuff(pod);
		player.advanceUse(24);
		helper.assertTrue(PodItem.changePower(pod, 1), "could not change power mid-draw");
		ItemStack changed = pod.copy();
		player.advanceUse(1);
		helper.assertTrue(ItemStack.matches(pod, changed) && !player.isUsingItem(), "draw overwrote the new power");
		player.startPuff(pod);
		ItemStack replacement = pod.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, replacement);
		player.advanceUse(1);
		player.releaseUsingItem();
		helper.assertTrue(ItemStack.matches(pod, changed) && ItemStack.matches(replacement, changed), "swap charged a stack");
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

	@GameTest(template = "empty")
	public static void potionScalesWhileHeld(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_m4", 96, 3, 12, "swiftness")), "invalid cartridge");
		player.startPuff(pod);
		helper.assertTrue(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "press without a tick gave a potion");
		player.advanceUse(1);
		helper.assertTrue(player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration() == 4, "wrong duration on the first tick");
		player.advanceUse(1);
		player.releaseUsingItem();
		helper.assertTrue(player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration() == 9, "release ignored the tick after the first pulse");
		player.startPuff(pod);
		player.advanceUse(25);
		helper.assertTrue(player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration() == 109, "wrong long duration");
		player.releaseUsingItem();
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void instantPotionUsesOnlyPaidTicks(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_m4", 96, 3, 12, "strong_healing")), "invalid cartridge");
		player.setHealth(10.0F);
		puff(player, pod, 0);
		helper.assertTrue(player.getHealth() == 10.0F, "zero-tick draw healed");
		puff(player, pod, 25);
		helper.assertTrue(Math.abs(player.getHealth() - 12.0F) < 0.0001F, "paid dose was lost or replayed");
		helper.succeed();
	}

	@GameTest(template = "empty")
	public static void dryLimitPersistsAndWetUseResetsIt(GameTestHelper helper) {
		PuffPlayer player = player(helper);
		ItemStack pod = pod();
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_m4", 96, 3, 0)), "invalid dry cartridge");
		player.startPuff(pod);
		player.advanceUse(1);
		helper.assertTrue(player.hasEffect(MobEffects.POISON) && player.damage == 0, "dry draw must poison instead of instant damage");
		player.advanceUse(74);
		player.releaseUsingItem();
		assertResources(helper, pod, 95, 0, 93, 3);
		pod = ItemStack.of(pod.save(new CompoundTag()));
		player.startPuff(pod);
		helper.assertTrue(!player.isUsingItem(), "dry allowance did not persist");
		helper.assertTrue(StackState.setCartridge(pod, cartridge("coil_cx_m4", 96, 3, 1)), "invalid wet cartridge");
		puff(player, pod, 25);
		puff(player, pod, 13);
		assertResources(helper, pod, 94, 0, 95, 3);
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
		private float damage;

		private PuffPlayer(GameTestHelper helper) {
			super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PodUseTest"));
			var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
			setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		}

		@Override
		public boolean hurt(DamageSource source, float amount) {
			damage += amount;
			return super.hurt(source, amount);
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
		ItemStack battery = stack("battery_bx_96x");
		StackState.setCharge(battery, 96);
		ItemStack pod = StackState.assemble(ModItems.byId("pod_xros"), List.of(stack("housing_xros"),
			battery, stack("board_px_450")));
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
		if (units > 0) {
			Liquid.write(tank, new Liquid(new ResourceLocation("minecraft", potion), 0), units);
		}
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
