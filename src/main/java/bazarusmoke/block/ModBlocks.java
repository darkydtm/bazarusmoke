package bazarusmoke.block;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.menu.WorkstationMenu.Kind;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Bazarusmoke.MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Bazarusmoke.MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(
		ForgeRegistries.BLOCK_ENTITY_TYPES, Bazarusmoke.MOD_ID);

	public static final RegistryObject<WorkstationBlock> ASSEMBLY = workstation("assembly", Kind.ASSEMBLY);
	public static final RegistryObject<WorkstationBlock> MIXER = workstation("mixer", Kind.MIXER);
	public static final RegistryObject<WorkstationBlock> CHARGER = workstation("charger", Kind.CHARGER);
	public static final RegistryObject<BlockEntityType<WorkstationBlockEntity>> WORKSTATION = ENTITIES.register("workstation",
		() -> BlockEntityType.Builder.of(WorkstationBlockEntity::new, ASSEMBLY.get(), MIXER.get(), CHARGER.get()).build(null));

	private ModBlocks() {}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ITEMS.register(bus);
		ENTITIES.register(bus);
	}

	private static RegistryObject<WorkstationBlock> workstation(String name, Kind kind) {
		RegistryObject<WorkstationBlock> block = BLOCKS.register(name,
			() -> new WorkstationBlock(kind, BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
		ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
		return block;
	}
}
