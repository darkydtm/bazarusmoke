package bazarusmoke.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bazarusmoke", value = Dist.CLIENT)
public final class TorqueView {
	private static final TorqueMotion MOTION = new TorqueMotion();
	private static final ResourceLocation BLUR = new ResourceLocation("bazarusmoke", "shaders/post/torque_blur.json");
	private static PostChain blur;
	private static boolean blurUnavailable;
	private static int blurWidth;
	private static int blurHeight;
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

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public static void onRenderGui(RenderGuiEvent.Pre event) {
		Minecraft client = Minecraft.getInstance();
		if (blurUnavailable || !inFirstPerson(client) || MOTION.amount(event.getPartialTick()) < 0.18F) {
			return;
		}
		var target = client.getMainRenderTarget();
		try {
			if (blur == null) {
				blur = new PostChain(client.getTextureManager(), client.getResourceManager(), target, BLUR);
			}
			if (target.width != blurWidth || target.height != blurHeight) {
				blurWidth = target.width;
				blurHeight = target.height;
				blur.resize(blurWidth, blurHeight);
			}
			RenderSystem.disableBlend();
			RenderSystem.disableDepthTest();
			blur.process(event.getPartialTick());
		} catch (IOException exception) {
			blurUnavailable = true;
			LogUtils.getLogger().warn("Could not load torque blur", exception);
		} finally {
			target.bindWrite(true);
		}
	}

	static void reloadBlur() {
		if (blur != null) {
			blur.close();
			blur = null;
		}
		blurUnavailable = false;
		blurWidth = 0;
		blurHeight = 0;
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
