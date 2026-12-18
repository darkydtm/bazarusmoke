package bazarusmoke.gametest;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.TobaccoCropBlock;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.item.CapsuleItem;
import bazarusmoke.item.CigaretteItem;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.use.PodItem;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(Bazarusmoke.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegistryTests {
	@GameTest(template = "empty")
	public static void registersPlayableItems(GameTestHelper helper) {
		for (var part : Catalog.parts()) {
			if (part.kind() == Catalog.Kind.POD) {
				helper.assertTrue(item(part.id()) instanceof PodItem, "Not a pod item: " + part.id());
			}
		}
		for (String id : List.of("leaf_fresh", "leaf_dried", "filter", "capsule_empty", "capsule_filled", "cigarette",
			"disposable_bc5000", "disposable_os5000", "liquid_bottle", "liquid_concentrate", "tobacco_seeds",
			"assembly", "mixer", "charger")) {
			Item item = item(id);
			helper.assertTrue(item != null && item != Items.AIR, "Missing item: " + id);
		}
		helper.assertTrue(item("capsule_empty") instanceof CapsuleItem && item("cigarette") instanceof CigaretteItem
			&& item("disposable_bc5000") instanceof DisposableItem && item("disposable_os5000") instanceof DisposableItem,
			"Missing tobacco item behavior");
		for (String id : List.of("capsule_filled", "cigarette", "disposable_bc5000", "disposable_os5000", "liquid_bottle")) {
			helper.assertTrue(item(id).getDefaultInstance().getMaxStackSize() == 1, "State-bearing item stacks: " + id);
		}
		var crop = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Bazarusmoke.MOD_ID, "tobacco_crop"));
		helper.assertTrue(crop instanceof TobaccoCropBlock && item("tobacco_seeds") instanceof BlockItem seeds
			&& seeds.getBlock() == crop, "Tobacco seeds do not plant the registered crop");
		helper.succeed();
	}

	private static Item item(String id) {
		return ForgeRegistries.ITEMS.getValue(new ResourceLocation(Bazarusmoke.MOD_ID, id));
	}
}
