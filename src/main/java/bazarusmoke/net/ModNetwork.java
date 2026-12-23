package bazarusmoke.net;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.client.DrawSounds;
import bazarusmoke.client.TorqueView;
import bazarusmoke.item.StackState;
import bazarusmoke.use.PodItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
	private static final String VERSION = "5";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
		new ResourceLocation(Bazarusmoke.MOD_ID, "play"), () -> VERSION, VERSION::equals, VERSION::equals);
	private static final Map<ServerGamePacketListenerImpl, Integer> LAST_CHANGE = new WeakHashMap<>();
	private static final int MAX_STRENGTH = 100;
	private static final int MAX_TICKS = 100;

	private ModNetwork() {
	}

	public static void register() {
		CHANNEL.messageBuilder(PowerChange.class, 0, NetworkDirection.PLAY_TO_SERVER)
			.encoder((message, buffer) -> buffer.writeByte(message.direction()))
			.decoder(buffer -> new PowerChange(buffer.readableBytes() == 1 ? buffer.readByte() : (byte) 0))
			.consumerMainThread((message, context) -> changePower(context.get().getSender(), message.direction()))
			.add();
		CHANNEL.messageBuilder(TorquePulse.class, 1, NetworkDirection.PLAY_TO_CLIENT)
			.encoder((message, buffer) -> {
				buffer.writeInt(message.strength());
				buffer.writeInt(message.ticks());
				buffer.writeBoolean(message.passive());
			})
			.decoder(buffer -> buffer.readableBytes() == 2 * Integer.BYTES + 1
				? new TorquePulse(buffer.readInt(), buffer.readInt(), buffer.readBoolean()) : new TorquePulse(0, 0, false))
			.consumerMainThread((message, context) -> receiveTorque(message))
			.add();
		CHANNEL.messageBuilder(DrawSound.class, 2, NetworkDirection.PLAY_TO_CLIENT)
			.encoder((message, buffer) -> {
				buffer.writeInt(message.entityId());
				buffer.writeByte(message.cue().ordinal());
			})
			.decoder(buffer -> buffer.readableBytes() == Integer.BYTES + 1
				? decodeDrawSound(buffer.readInt(), buffer.readUnsignedByte()) : new DrawSound(-1, DrawCue.STOP))
			.consumerMainThread((message, context) -> receiveDrawSound(message))
			.add();
	}

	public static void sendPowerChange(int direction) {
		if (direction == -1 || direction == 1) {
			CHANNEL.sendToServer(new PowerChange((byte) direction));
		}
	}

	public static void sendTorque(ServerPlayer player, int strength, int ticks, boolean passive) {
		if (!(player instanceof FakePlayer)) {
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new TorquePulse(strength, ticks, passive));
		}
	}

	public static void sendDrawSound(ServerPlayer player, DrawCue cue) {
		if (!(player instanceof FakePlayer)) {
			CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new DrawSound(player.getId(), cue));
		}
	}

	public static void syncDrawSound(ServerPlayer listener, ServerPlayer player, DrawCue cue) {
		if (!(listener instanceof FakePlayer)) {
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> listener), new DrawSound(player.getId(), cue));
		}
	}

	public static ItemStack selectedPod(Player player) {
		if (player.isUsingItem()) {
			ItemStack active = player.getItemInHand(player.getUsedItemHand());
			if (validPod(active)) {
				return active;
			}
		}
		ItemStack main = player.getMainHandItem();
		if (validPod(main)) {
			return main;
		}
		ItemStack offhand = player.getOffhandItem();
		return validPod(offhand) ? offhand : ItemStack.EMPTY;
	}

	private static boolean validPod(ItemStack stack) {
		return stack.getItem() instanceof PodItem && StackState.power(stack) > 0;
	}

	static void changePower(ServerPlayer player, int direction) {
		if ((direction != -1 && direction != 1) || player == null || !player.isAlive() || player.isSpectator()) {
			return;
		}
		int tick = player.serverLevel().getServer().getTickCount();
		if (!Integer.valueOf(tick).equals(LAST_CHANGE.get(player.connection))
			&& PodItem.changePower(selectedPod(player), direction)) {
			LAST_CHANGE.put(player.connection, tick);
			player.getInventory().setChanged();
		}
	}

	private static void receiveTorque(TorquePulse pulse) {
		if (pulse.strength() > 0 && pulse.strength() <= MAX_STRENGTH && pulse.ticks() > 0 && pulse.ticks() <= MAX_TICKS) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientAccess.receive(pulse));
		}
	}

	private static void receiveDrawSound(DrawSound sound) {
		if (sound.entityId() >= 0) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientAccess.receive(sound));
		}
	}

	private static final class ClientAccess {
		private static void receive(TorquePulse pulse) {
			TorqueView.receivePulse(pulse.strength(), pulse.ticks(), pulse.passive());
		}

		private static void receive(DrawSound sound) {
			DrawSounds.receive(sound.entityId(), sound.cue());
		}
	}

	private record PowerChange(byte direction) {
	}

	private record TorquePulse(int strength, int ticks, boolean passive) {
	}

	public enum DrawCue {
		START, STOP, BURN, COUGH, CIGARETTE_START
	}

	private static DrawSound decodeDrawSound(int entityId, int cue) {
		var cues = DrawCue.values();
		return cue < cues.length ? new DrawSound(entityId, cues[cue]) : new DrawSound(-1, DrawCue.STOP);
	}

	private record DrawSound(int entityId, DrawCue cue) {
	}
}
