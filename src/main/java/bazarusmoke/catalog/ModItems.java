package bazarusmoke.catalog;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.item.PartItem;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Bazarusmoke.MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Bazarusmoke.MOD_ID);
	private static final Map<String, Catalog.Part> DEFINITIONS = Catalog.parts().stream()
		.collect(Collectors.toUnmodifiableMap(Catalog.Part::id, Function.identity()));
	private static final Map<String, RegistryObject<Item>> PART_ITEMS = new LinkedHashMap<>();

	static {
		for (Catalog.Part part : Catalog.parts()) {
			PART_ITEMS.put(part.id(), ITEMS.register(part.id(), () -> createItem(part)));
		}
		TABS.register("parts", () -> CreativeModeTab.builder()
			.title(Component.literal("Bazarusmoke"))
			.icon(() -> new ItemStack(byId("housing_xros")))
			.displayItems((parameters, output) -> PART_ITEMS.values().forEach(item -> output.accept(item.get())))
			.build());
	}

	private ModItems() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		TABS.register(bus);
	}

	public static Item part(Catalog.Part part) {
		return byId(part.id());
	}

	public static Item byId(String id) {
		RegistryObject<Item> item = PART_ITEMS.get(id);
		return item == null ? Items.AIR : item.get();
	}

	public static Optional<Catalog.Part> definition(ItemStack stack) {
		if (stack.isEmpty()) {
			return Optional.empty();
		}
		ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
		return id != null && id.getNamespace().equals(Bazarusmoke.MOD_ID)
			? Optional.ofNullable(DEFINITIONS.get(id.getPath())) : Optional.empty();
	}

	private static Item createItem(Catalog.Part part) {
		Item.Properties properties = new Item.Properties();
		return switch (part.kind()) {
			case POD, CARTRIDGE, BATTERY, COIL, TANK -> new PartItem(part, properties.stacksTo(1));
			default -> new PartItem(part, properties);
		};
	}
}
