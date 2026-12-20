package bazarusmoke.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bazarusmoke", value = Dist.CLIENT)
public final class TorqueView {
	private static final TorqueMotion MOTION = new TorqueMotion();
	private static float yaw;
	private static float pitch;
	private static long lastFrameNanos;

	private TorqueView() {
	}

	public static boolean receivePulse(int strength, int ticks) {
		Minecraft client = Minecraft.getInstance();
		return client.isSameThread() && client.level != null && client.player != null && MOTION.pulse(strength, ticks);
	}

	@SubscribeEvent
	public static void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase == TickEvent.Phase.END && MOTION.active()) {
			if (Minecraft.getInstance().level == null) {
				reset();
				return;
			}
			MOTION.tick();
			if (!MOTION.active()) {
				reset();
			}
		}
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
		Minecraft client = Minecraft.getInstance();
		float amount = MOTION.amount((float) event.getPartialTick());
		if (!inFirstPerson(client) || event.getCamera().getEntity() != client.player) {
			lastFrameNanos = 0;
			return;
		}
		long now = System.nanoTime();
		if (lastFrameNanos != 0 && amount > 0) {
			double seconds = Math.min((now - lastFrameNanos) / 1_000_000_000.0, 0.1);
			yaw = TorqueMotion.dampAngle(yaw, event.getYaw(), seconds, amount);
			pitch = TorqueMotion.dampAngle(pitch, event.getPitch(), seconds, amount);
			event.setYaw(yaw);
			event.setPitch(pitch);
		} else {
			yaw = event.getYaw();
			pitch = event.getPitch();
		}
		lastFrameNanos = now;
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event) {
		if (event.getLevel() instanceof ClientLevel) {
			reset();
		}
	}

	@SubscribeEvent
	public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		reset();
	}

	private static boolean inFirstPerson(Minecraft client) {
		return client.player != null && client.getCameraEntity() == client.player
			&& !client.player.isSpectator() && client.options.getCameraType().isFirstPerson();
	}

	private static void reset() {
		MOTION.clear();
		lastFrameNanos = 0;
	}
}
