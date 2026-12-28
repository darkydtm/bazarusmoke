package bazarusmoke.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

public final class TorqueRenderGuardCheck {
	public static void main(String[] args) {
		check(GLFW.glfwInit(), "GLFW init failed");
		long window = 0;
		try {
			GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
			GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
			GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
			GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
			window = GLFW.glfwCreateWindow(32, 32, "TorqueRenderGuardCheck", 0, 0);
			check(window != 0, "GLFW context creation failed");
			GLFW.glfwMakeContextCurrent(window);
			GL.createCapabilities();
			RenderSystem.initRenderThread();
			RenderSystem.initGameThread(false);
			blockReasons();
			samplerBinding();
			samples();
			check(GL11.glGetError() == GL11.GL_NO_ERROR, "unexpected OpenGL error");
			System.out.println("TorqueRenderGuardCheck: 3 checks passed on " + GL11.glGetString(GL11.GL_RENDERER));
		} finally {
			if (window != 0) {
				GLFW.glfwDestroyWindow(window);
			}
			GLFW.glfwTerminate();
		}
	}

	private static void blockReasons() {
		check(TorqueRenderGuard.blockReason() == null, "normal state must allow blur");
		GL11.glColorMask(true, true, true, false);
		check(TorqueRenderGuard.blockReason() == null, "alpha-only mask must allow blur");
		for (int i = 0; i < 3; i++) {
			GL11.glColorMask(i != 0, i != 1, i != 2, true);
			check("RGB writes are masked".equals(TorqueRenderGuard.blockReason()), "a missing RGB channel must block blur");
			check("RGB writes are masked".equals(TorqueRenderGuard.blockReason()), "guard must not change the mask");
		}
		GL11.glColorMask(true, true, true, true);
		GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
		check("rasterizer discard is enabled".equals(TorqueRenderGuard.blockReason()), "discard must block blur");
		check(GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD), "guard must not disable discard");
		GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
		GL13.glActiveTexture(GL13.GL_TEXTURE1);
		check("active texture unit differs from the renderer cache".equals(TorqueRenderGuard.blockReason()), "stale active texture must block blur");
		check(GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) == GL13.GL_TEXTURE1, "guard must not switch texture units");
		GL13.glActiveTexture(GL13.GL_TEXTURE0);
		RenderSystem.activeTexture(GL13.GL_TEXTURE1);
		check(TorqueRenderGuard.blockReason() == null, "synchronized nonzero texture unit must allow blur");
		RenderSystem.activeTexture(GL13.GL_TEXTURE0);
	}

	private static void samplerBinding() {
		int texture = GL11.glGenTextures();
		RenderSystem.bindTexture(texture);
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
		TorqueRenderGuard.prepareSampler();
		RenderSystem.bindTexture(texture);
		check(GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) == texture, "must repair stale cached nonzero binding");
		RenderSystem.bindTexture(0);
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
		RenderSystem.activeTexture(GL13.GL_TEXTURE1);
		RenderSystem.bindTexture(texture);
		TorqueRenderGuard.prepareSampler();
		check(GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) == GL13.GL_TEXTURE0, "must prepare sampler unit zero");
		check(GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) == 0, "must repair stale cached zero binding");
		RenderSystem.activeTexture(GL13.GL_TEXTURE1);
		check(GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) == texture, "must preserve other texture units");
		RenderSystem.bindTexture(0);
		RenderSystem.activeTexture(GL13.GL_TEXTURE0);
		GL11.glDeleteTextures(texture);
	}

	private static void samples() {
		int framebuffer = GL30.glGenFramebuffers();
		int texture = GL11.glGenTextures();
		RenderSystem.bindTexture(texture);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 32, 32, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
		GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
		GL11.glClearColor(0.25F, 0.5F, 0.75F, 1);
		GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
		check(TorqueRenderGuard.nonBlackSamples(framebuffer, 32, 32) == 9, "nonblack samples must be counted");
		GL11.glClearColor(0, 0, 0, 1);
		GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
		check(TorqueRenderGuard.nonBlackSamples(framebuffer, 32, 32) == 0, "black RGB must ignore alpha");
		check(GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) == 0, "sampling must restore the read framebuffer");
		check(GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == framebuffer, "sampling must preserve the draw framebuffer");
		GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 1);
		check(TorqueRenderGuard.nonBlackSamples(framebuffer, 32, 32) == -1, "unsupported pixel packing must not be sampled");
		GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
		RenderSystem.bindTexture(0);
		GL11.glDeleteTextures(texture);
		GL30.glDeleteFramebuffers(framebuffer);
	}

	private static void check(boolean condition, String reason) {
		if (!condition) {
			throw new AssertionError(reason);
		}
	}
}
