package bazarusmoke.catalog;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.ModBlocks;
import bazarusmoke.block.TobaccoCropBlock;
import bazarusmoke.item.CapsuleItem;
import bazarusmoke.item.CigaretteItem;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.LiquidContainerItem;
import bazarusmoke.item.PartItem;
import bazarusmoke.use.PodItem;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Bazarusmoke.MOD_ID);
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Bazarusmoke.MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Bazarusmoke.MOD_ID);
	private static final Map<String, Catalog.Part> DEFINITIONS = Catalog.parts().stream()
		.collect(Collectors.toUnmodifiableMap(Catalog.Part::id, Function.identity()));
	private static final List<String> VILLAGE_POTIONS = List.of("water", "swiftness", "strength", "fire_resistance", "night_vision");

	static {
		for (Catalog.Part part : Catalog.parts()) {
			ITEMS.register(part.id(), () -> createItem(part));
		}
	}

	private static final RegistryObject<DisposableItem> BC5000 = ITEMS.register("disposable_bc5000",
		() -> new DisposableItem(new Item.Properties().stacksTo(1)));
	private static final RegistryObject<DisposableItem> OS5000 = ITEMS.register("disposable_os5000",
		() -> new DisposableItem(new Item.Properties().stacksTo(1)));
	private static final RegistryObject<Item> TOBACCO_SEEDS = ITEMS.register("tobacco_seeds",
		() -> new ItemNameBlockItem(ModItems.TOBACCO_CROP.get(), new Item.Properties()));
	private static final RegistryObject<TobaccoCropBlock> TOBACCO_CROP = BLOCKS.register("tobacco_crop",
		() -> new TobaccoCropBlock(TOBACCO_SEEDS, BlockBehaviour.Properties.copy(Blocks.WHEAT)));

	static {
		ITEMS.register("leaf_fresh", () -> new Item(new Item.Properties()));
		ITEMS.register("leaf_dried", () -> new Item(new Item.Properties()));
		ITEMS.register("filter", () -> new Item(new Item.Properties()));
		ITEMS.register("capsule_empty", () -> new CapsuleItem(new Item.Properties()));
		ITEMS.register("capsule_filled", () -> new LiquidContainerItem(new Item.Properties().stacksTo(1), CapsuleItem.CAPACITY, true));
		ITEMS.register("cigarette", () -> new CigaretteItem(new Item.Properties().stacksTo(1)));
		ITEMS.register("liquid_bottle", () -> new LiquidContainerItem(new Item.Properties().stacksTo(1), InventoryService.BOTTLE_CAPACITY, false));
		ITEMS.register("liquid_concentrate", () -> new Item(new Item.Properties()));
		TABS.register("parts", () -> CreativeModeTab.builder()
			.title(Component.literal("Bazarusmoke"))
			.icon(() -> new ItemStack(byId("housing_xros")))
			.displayItems((parameters, output) -> {
				ITEMS.getEntries().forEach(item -> output.accept(item.get()));
				output.accept(ModBlocks.ASSEMBLY.get());
				output.accept(ModBlocks.MIXER.get());
				output.accept(ModBlocks.CHARGER.get());
			})
			.build());
	}

	private ModItems() {}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ITEMS.register(bus);
		TABS.register(bus);
		MinecraftForge.EVENT_BUS.addListener(ModItems::remapLegacyParts);
	}

	private static void remapLegacyParts(MissingMappingsEvent event) {
		for (var mapping : event.getMappings(Registries.ITEM, Bazarusmoke.MOD_ID)) {
			String canonical = Catalog.legacyIds().get(mapping.getKey().getPath());
			if (canonical != null) {
				mapping.remap(byId(canonical));
			}
		}
	}

	public static Item part(Catalog.Part part) {
		return byId(part.id());
	}

	public static Item byId(String id) {
		ResourceLocation key = ResourceLocation.tryParse(Bazarusmoke.MOD_ID + ":" + id);
		return key == null ? Items.AIR : Objects.requireNonNullElse(ForgeRegistries.ITEMS.getValue(key), Items.AIR);
	}

	public static Optional<Catalog.Part> definition(ItemStack stack) {
		if (stack.isEmpty()) {
			return Optional.empty();
		}
		ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
		return id != null && id.getNamespace().equals(Bazarusmoke.MOD_ID)
			? Optional.ofNullable(DEFINITIONS.get(id.getPath())) : Optional.empty();
	}

	public static ItemStack villageLoot(ResourceLocation id, RandomSource random) {
		if (TOBACCO_SEEDS.getId().equals(id)) {
			return new ItemStack(TOBACCO_SEEDS.get());
		}
		if (!BC5000.getId().equals(id) && !OS5000.getId().equals(id)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = new ItemStack(random.nextBoolean() ? BC5000.get() : OS5000.get());
		String potion = VILLAGE_POTIONS.get(random.nextInt(VILLAGE_POTIONS.size()));
		DisposableItem.initialize(stack, new Liquid(new ResourceLocation("minecraft", potion), random.nextInt(4)));
		return stack;
	}

	private static Item createItem(Catalog.Part part) {
		Item.Properties properties = new Item.Properties();
		return switch (part.kind()) {
			case POD -> new PodItem(properties.stacksTo(1));
			case CARTRIDGE, BATTERY, COIL, TANK -> new PartItem(part, properties.stacksTo(1));
			default -> new PartItem(part, properties);
		};
	}
}
