package bazarusmoke.gametest;

import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bazarusmoke")
@PrefixGameTestTemplate(false)
public final class LoadTests {
	@GameTest(template = "empty")
	public static void loads(GameTestHelper helper) {
		helper.assertTrue(ModList.get().isLoaded("bazarusmoke"), "mod not loaded");
		helper.succeed();
		LogUtils.getLogger().info("GameTest loads passed: bazarusmoke is loaded");
	}
}
