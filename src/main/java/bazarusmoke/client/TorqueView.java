package bazarusmoke.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(modid = "bazarusmoke", value = Dist.CLIENT)
public final class TorqueView {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final ResourceLocation BLUR_CHAIN = new ResourceLocation("bazarusmoke", "shaders/post/torque_blur.json");
	private static final TorqueMotion MOTION = new TorqueMotion();
	private static Blur blur;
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
	public static void beforeHud(RenderGuiEvent.Pre event) {
		Minecraft client = Minecraft.getInstance();
		int radius = TorqueMotion.blurRadius(MOTION.amount(event.getPartialTick()));
		if (radius == 0 || !inFirstPerson(client)) {
			return;
		}
		RenderTarget main = client.getMainRenderTarget();
		int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		if (drawFramebuffer != main.frameBufferId || main.width != main.viewWidth || main.height != main.viewHeight) {
			reset();
			GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
			return;
		}
		boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
		boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		try {
			if (blur == null || blur.main != main) {
				closeBlur();
				blur = new Blur(client, main);
			}
			blur.process(event.getPartialTick(), radius);
		} catch (IOException | RuntimeException exception) {
			LOGGER.warn("Could not apply torque blur", exception);
			reset();
		} finally {
			main.bindWrite(true);
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
			RenderSystem.depthFunc(depthFunc);
			if (depth) {
				RenderSystem.enableDepthTest();
			} else {
				RenderSystem.disableDepthTest();
			}
			if (blend) {
				RenderSystem.enableBlend();
			} else {
				RenderSystem.disableBlend();
			}
		}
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
		closeBlur();
	}

	private static void closeBlur() {
		if (blur != null) {
			blur.chain.close();
			blur = null;
		}
	}

	@Mod.EventBusSubscriber(modid = "bazarusmoke", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Reload {
		@SubscribeEvent
		public static void register(RegisterClientReloadListenersEvent event) {
			event.registerReloadListener((ResourceManagerReloadListener) resources -> reset());
		}
	}

	private static final class Blur {
		private final RenderTarget main;
		private final PostChain chain;
		private final RenderTarget output;
		private final Uniform horizontalRadius;
		private final Uniform verticalRadius;

		private Blur(Minecraft client, RenderTarget main) throws IOException {
			this.main = main;
			chain = new PostChain(client.getTextureManager(), client.getResourceManager(), main, BLUR_CHAIN);
			try {
				RenderTarget swap = chain.getTempTarget("swap");
				output = chain.getTempTarget("output");
				horizontalRadius = addPass(main, swap, 1, 0);
				verticalRadius = addPass(swap, output, 0, 1);
				chain.resize(main.width, main.height);
			} catch (IOException | RuntimeException exception) {
				chain.close();
				throw exception;
			}
		}

		private Uniform addPass(RenderTarget input, RenderTarget output, float x, float y) throws IOException {
			PostPass pass = chain.addPass("bazarusmoke:torque_blur", input, output);
			Uniform direction = pass.getEffect().getUniform("BlurDir");
			Uniform radius = pass.getEffect().getUniform("Radius");
			if (direction == null || radius == null) {
				throw new IOException("Missing blur uniforms");
			}
			direction.set(x, y);
			return radius;
		}

		private void process(float partialTick, float radius) {
			if (output.width != main.width || output.height != main.height) {
				chain.resize(main.width, main.height);
			}
			horizontalRadius.set(radius);
			verticalRadius.set(radius);
			RenderSystem.disableBlend();
			RenderSystem.disableDepthTest();
			chain.process(partialTick);
			// copy only color after both passes succeed; keep the main depth buffer intact
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, output.frameBufferId);
			GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
			GlStateManager._glBlitFrameBuffer(0, 0, output.width, output.height, 0, 0, main.width, main.height,
				GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
		}
	}
}
