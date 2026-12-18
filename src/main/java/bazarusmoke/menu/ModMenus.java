package bazarusmoke.menu;

import bazarusmoke.Bazarusmoke;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Bazarusmoke.MOD_ID);

	public static final RegistryObject<MenuType<WorkstationMenu>> WORKSTATION = MENUS.register("workstation",
		() -> IForgeMenuType.create(WorkstationMenu::new));

	private ModMenus() {}

	public static void register(IEventBus bus) {
		MENUS.register(bus);
	}
}
