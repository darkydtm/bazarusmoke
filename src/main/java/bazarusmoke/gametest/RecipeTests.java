package bazarusmoke.gametest;

import bazarusmoke.Bazarusmoke;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(Bazarusmoke.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeTests {
	private RecipeTests() {}

	@GameTest(template = "empty")
	public static void generatedGridsMatchOnlyTheirOwnRecipe(GameTestHelper helper) {
		var level = helper.getLevel();
		var recipes = level.getRecipeManager();
		var menu = new AbstractContainerMenu(null, 0) {
			@Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
			@Override public boolean stillValid(Player player) { return true; }
		};
		int count = 0;
		for (var recipe : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
			if (!(recipe instanceof ShapedRecipe shaped) || !recipe.getId().getNamespace().equals(Bazarusmoke.MOD_ID)) {
				continue;
			}
			count++;
			var grid = new TransientCraftingContainer(menu, 3, 3);
			for (int y = 0; y < shaped.getHeight(); y++) {
				for (int x = 0; x < shaped.getWidth(); x++) {
					var choices = shaped.getIngredients().get(y * shaped.getWidth() + x).getItems();
					if (choices.length > 0) {
						helper.assertTrue(choices.length == 1, "Expected one item ingredient: " + recipe.getId());
						grid.setItem(y * 3 + x, choices[0].copy());
					}
				}
			}
			var matches = recipes.getRecipesFor(RecipeType.CRAFTING, grid, level);
			helper.assertTrue(matches.size() == 1 && matches.get(0).getId().equals(recipe.getId()),
				"Unexpected matches for " + recipe.getId() + ": " + matches.stream().map(match -> match.getId()).toList());
			var output = recipe.assemble(grid, level.registryAccess());
			helper.assertTrue(recipe.getId().equals(ForgeRegistries.ITEMS.getKey(output.getItem())),
				"Unexpected output for " + recipe.getId());
		}
		helper.assertTrue(count == 240, "Expected 240 generated shaped recipes, found " + count);
		helper.succeed();
	}
}
