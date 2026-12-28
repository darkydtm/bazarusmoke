package bazarusmoke.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

final class TorqueRenderGuard {
	private TorqueRenderGuard() {
	}

	static String blockReason() {
		if ((colorMask() & 7) != 7) {
			return "RGB writes are masked";
		}
		if (GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD)) {
			return "rasterizer discard is enabled";
		}
		if (GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) != GlStateManager._getActiveTexture()) {
			return "active texture unit differs from the renderer cache";
		}
		return null;
	}

	static void prepareSampler() {
		RenderSystem.activeTexture(GL13.GL_TEXTURE0);
		RenderSystem.bindTexture(0);
		// clear the real binding even when the renderer cache already contains zero
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
	}

	static int nonBlackSamples(int framebuffer, int width, int height) {
		if (width < 1 || height < 1 || GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING) != 0
			|| GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS) != 0 || GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS) != 0) {
			return -1;
		}
		int previous = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			if (GL11.glGetInteger(GL11.GL_READ_BUFFER) != GL30.GL_COLOR_ATTACHMENT0
				|| GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
				return -1;
			}
			ByteBuffer pixel = stack.malloc(4);
			int nonBlack = 0;
			for (int x = 1; x <= 3; x++) {
				for (int y = 1; y <= 3; y++) {
					// detect a failed pixel read without consuming unrelated GL errors
					pixel.putInt(0, 0x7F1357FF);
					GL11.glReadPixels(width / 4 * x, height / 4 * y, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixel);
					if (pixel.getInt(0) == 0x7F1357FF) {
						return -1;
					}
					if (pixel.get(0) != 0 || pixel.get(1) != 0 || pixel.get(2) != 0) {
						nonBlack++;
					}
				}
			}
			return nonBlack;
		} finally {
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous);
		}
	}

	static String state() {
		return "drawFbo=" + GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
			+ ", readFbo=" + GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING)
			+ ", rgbaMask=" + Integer.toBinaryString(colorMask())
			+ ", discard=" + GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD)
			+ ", activeTexture=" + GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
			+ ", cachedActiveTexture=" + GlStateManager._getActiveTexture()
			+ ", texture2D=" + GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
			+ ", program=" + GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
			+ ", scissor=" + GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
			+ ", blend=" + GL11.glIsEnabled(GL11.GL_BLEND)
			+ ", depth=" + GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
			+ ", cull=" + GL11.glIsEnabled(GL11.GL_CULL_FACE);
	}

	private static int colorMask() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			ByteBuffer mask = stack.malloc(4);
			GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
			return mask.get(0) | mask.get(1) << 1 | mask.get(2) << 2 | mask.get(3) << 3;
		}
	}
}
