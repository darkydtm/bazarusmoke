package bazarusmoke.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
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
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

@Mod.EventBusSubscriber(modid = "bazarusmoke", value = Dist.CLIENT)
public final class TorqueView {
	private static final TorqueMotion MOTION = new TorqueMotion();
	private static final BlendMode HUD_BLEND = new BlendMode(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL14.GL_FUNC_ADD);
	private static final ResourceLocation BLUR = new ResourceLocation("bazarusmoke", "shaders/post/torque_blur.json");
	private static final boolean DEBUG = Boolean.getBoolean("bazarusmoke.torqueDebug");
	private static final Set<String> LOGGED_BLOCKS = new HashSet<>();
	private static PostChain blur;
	private static RenderTarget blurSource;
	private static boolean blurUnavailable;
	private static boolean loggedBlackSamples;
	private static int blurWidth;
	private static int blurHeight;
	private static float yaw;
	private static float pitch;
	private static long lastFrameNanos;

	private TorqueView() {
	}

	public static boolean receivePulse(int strength, int ticks, boolean passive) {
		Minecraft client = Minecraft.getInstance();
		return client.isSameThread() && client.level != null && client.player != null && MOTION.pulse(strength, ticks, passive);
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
		RenderTarget main = client.getMainRenderTarget();
		int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		if (drawFramebuffer != main.frameBufferId || main.width != main.viewWidth || main.height != main.viewHeight) {
			return;
		}
		String blockReason = TorqueRenderGuard.blockReason();
		if (blockReason != null) {
			if (LOGGED_BLOCKS.add(blockReason)) {
				LogUtils.getLogger().warn("Skipping torque blur: {}", blockReason);
			}
			return;
		}
		boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
		boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		try {
			String before = DEBUG ? TorqueRenderGuard.state() : null;
			int sourceSamples = DEBUG ? TorqueRenderGuard.nonBlackSamples(main.frameBufferId, main.width, main.height) : -1;
			if (blurSource != main) {
				reloadBlur();
				blur = new PostChain(client.getTextureManager(), client.getResourceManager(), main, BLUR);
				blurSource = main;
			}
			if (main.width != blurWidth || main.height != blurHeight) {
				blurWidth = main.width;
				blurHeight = main.height;
				blur.resize(blurWidth, blurHeight);
			}
			RenderSystem.disableBlend();
			RenderSystem.disableDepthTest();
			RenderSystem.disableCull();
			TorqueRenderGuard.prepareSampler();
			try {
				blur.process(event.getPartialTick());
			} finally {
				// prime the shader blend cache before the vignette sets its own factors
				HUD_BLEND.apply();
			}
			RenderTarget output = blur.getTempTarget("output");
			if (sourceSamples > 0 && TorqueRenderGuard.nonBlackSamples(output.frameBufferId, output.width, output.height) == 0) {
				if (!loggedBlackSamples) {
					loggedBlackSamples = true;
					LogUtils.getLogger().warn("Skipping torque blur: {} of 9 source RGB samples nonblack, all 9 output samples black; before: {}; after: {}",
						sourceSamples, before, TorqueRenderGuard.state());
				}
				return;
			}
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, output.frameBufferId);
			GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
			GlStateManager._glBlitFrameBuffer(0, 0, output.width, output.height, 0, 0, main.width, main.height,
				GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
		} catch (IOException | RuntimeException exception) {
			blurUnavailable = true;
			LogUtils.getLogger().warn("Could not load torque blur", exception);
		} finally {
			main.bindWrite(true);
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
			RenderSystem.depthFunc(depthFunc);
			if (cull) {
				RenderSystem.enableCull();
			}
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

	static void reloadBlur() {
		if (blur != null) {
			blur.close();
			blur = null;
		}
		blurSource = null;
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
