package bazarusmoke;

import bazarusmoke.block.ModBlocks;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.loot.VillageLootModifier;
import bazarusmoke.menu.ModMenus;
import bazarusmoke.net.ModNetwork;
import bazarusmoke.use.ModParticles;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Bazarusmoke.MOD_ID)
public final class Bazarusmoke {
	public static final String MOD_ID = "bazarusmoke";

	public Bazarusmoke(FMLJavaModLoadingContext context) {
		var bus = context.getModEventBus();
		ModBlocks.register(bus);
		ModItems.register(bus);
		ModMenus.register(bus);
		ModParticles.register(bus);
		ModNetwork.register();
		VillageLootModifier.register(bus, ModItems::villageLoot);
	}
}
