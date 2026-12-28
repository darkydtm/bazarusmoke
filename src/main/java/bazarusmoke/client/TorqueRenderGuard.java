package bazarusmoke.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

final class TorqueRenderGuard {
	private TorqueRenderGuard() {
	}

	static String blockReason() {
		if (!writesRgb()) {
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

	private static boolean writesRgb() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			ByteBuffer mask = stack.malloc(4);
			GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
			return mask.get(0) != 0 && mask.get(1) != 0 && mask.get(2) != 0;
		}
	}
}
