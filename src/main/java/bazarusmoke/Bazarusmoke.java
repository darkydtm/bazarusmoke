package bazarusmoke;

import bazarusmoke.catalog.ModItems;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Bazarusmoke.MOD_ID)
public final class Bazarusmoke {
	public static final String MOD_ID = "bazarusmoke";

	public Bazarusmoke(FMLJavaModLoadingContext context) {
		ModItems.register(context.getModEventBus());
	}
}
