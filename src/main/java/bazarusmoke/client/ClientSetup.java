package bazarusmoke.client;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.CigaretteItem;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import bazarusmoke.menu.ModMenus;
import bazarusmoke.net.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
	private static final String KEY_CATEGORY = "key.categories.bazarusmoke";
	private static final ResourceLocation APPEARANCE = id("appearance");
	private static final KeyMapping POWER_UP = new KeyMapping("key.bazarusmoke.power_up",
		KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, KEY_CATEGORY);
	private static final KeyMapping POWER_DOWN = new KeyMapping("key.bazarusmoke.power_down",
		KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, KEY_CATEGORY);

	private ClientSetup() {}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			MenuScreens.register(ModMenus.WORKSTATION.get(), WorkstationScreen::new);
			ItemProperties.register(item("cigarette"), APPEARANCE, (stack, level, entity, seed) -> CigaretteItem.appearance(stack) / 4.0F);
			for (String name : new String[]{"disposable_bc5000", "disposable_os5000"}) {
				ItemProperties.register(item(name), APPEARANCE, (stack, level, entity, seed) -> DisposableItem.appearance(stack));
			}
			for (Catalog.Part part : Catalog.parts()) {
				if (part.kind() != Catalog.Kind.POD) {
					continue;
				}
				Item pod = ModItems.part(part);
				ItemProperties.register(pod, id("has_screen"), (stack, level, entity, seed) ->
					StackState.children(stack).flatMap(StackState.Parts::screen).isPresent() ? 1.0F : 0.0F);
				ItemProperties.register(pod, id("cartridge_missing"), (stack, level, entity, seed) ->
					StackState.children(stack).map(parts -> parts.cartridge().isEmpty()).orElse(false) ? 1.0F : 0.0F);
			}
		});
	}

	@SubscribeEvent
	public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
		event.registerReloadListener((ResourceManagerReloadListener) manager -> TorqueView.reloadBlur());
	}

	@SubscribeEvent
	public static void registerKeys(RegisterKeyMappingsEvent event) {
		event.register(POWER_UP);
		event.register(POWER_DOWN);
	}

	@SubscribeEvent
	public static void registerOverlays(RegisterGuiOverlaysEvent event) {
		event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "pod_hud", PodHud::render);
	}

	@SubscribeEvent
	public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
		event.register((stack, layer) -> layer == 1
			? Liquid.read(stack).map(liquid -> PotionUtils.getColor(liquid.resolvePotion())).orElse(-1) : -1,
			item("liquid_bottle"));
	}

	private static Item item(String name) {
		return ForgeRegistries.ITEMS.getValue(id(name));
	}

	private static ResourceLocation id(String name) {
		return new ResourceLocation(Bazarusmoke.MOD_ID, name);
	}

	@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID, value = Dist.CLIENT)
	public static final class Input {
		private Input() {}

		@SubscribeEvent
		public static void tick(TickEvent.ClientTickEvent event) {
			if (event.phase != TickEvent.Phase.END) {
				return;
			}
			boolean up = consume(POWER_UP);
			boolean down = consume(POWER_DOWN);
			Minecraft minecraft = Minecraft.getInstance();
			if (up != down && minecraft.player != null && minecraft.screen == null && !minecraft.isPaused()
					&& !ModNetwork.selectedPod(minecraft.player).isEmpty()) {
				ModNetwork.sendPowerChange(up ? 1 : -1);
			}
		}

		private static boolean consume(KeyMapping key) {
			boolean pressed = false;
			while (key.consumeClick()) {
				pressed = true;
			}
			return pressed;
		}
	}
}
