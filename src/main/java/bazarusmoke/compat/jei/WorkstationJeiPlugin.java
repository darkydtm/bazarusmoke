package bazarusmoke.compat.jei;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.ModBlocks;
import bazarusmoke.block.WorkstationBlockEntity;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.block.Block;

@JeiPlugin
public final class WorkstationJeiPlugin implements IModPlugin {
	private static final ResourceLocation ID = new ResourceLocation(Bazarusmoke.MOD_ID, "workstations");

	@Override
	public ResourceLocation getPluginUid() {
		return ID;
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
		for (Station station : Station.values()) {
			registration.addRecipeCategories(new Category(station, gui));
		}
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		for (Station station : Station.values()) {
			registration.addRecipes(station.type, station.displays.get());
		}
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		for (Station station : Station.values()) {
			registration.addRecipeCatalyst(new ItemStack(station.block.get()), station.type);
		}
	}

	private static List<Display> assemblies() {
		List<Display> displays = new ArrayList<>();
		List<ItemStack> screens = parts(Family.UNIVERSAL, Kind.SCREEN);
		List<ItemStack> mouthpieces = parts(Family.UNIVERSAL, Kind.MOUTHPIECE);
		List<ItemStack> batteries = parts(Family.UNIVERSAL, Kind.BATTERY);
		List<ItemStack> boards = parts(Family.UNIVERSAL, Kind.BOARD);
		List<ItemStack> tanks = parts(Family.UNIVERSAL, Kind.TANK);
		List<ItemStack> coils = parts(Family.UNIVERSAL, Kind.COIL);
		ItemStack cartridge = assemble(Family.UNIVERSAL, Kind.CARTRIDGE, tanks.get(0), coils.get(0), mouthpieces.get(0));
		List<Slot> cartridgeParts = List.of(new Slot(tanks), new Slot(coils), new Slot(mouthpieces));
		displays.add(new Display(action("assemble"), cartridgeParts, List.of(new Slot(cartridge, note("assembly_example")))));
		displays.add(new Display(action("disassemble"), List.of(new Slot(cartridge, note("returned_parts"))), cartridgeParts));
		for (Family family : Family.values()) {
			if (family == Family.UNIVERSAL) {
				continue;
			}
			ItemStack housing = parts(family, Kind.HOUSING).get(0);
			ItemStack pod = assemble(family, Kind.POD, housing, batteries.get(0), boards.get(0), screens.get(0));
			List<Slot> podParts = List.of(new Slot(housing), new Slot(batteries), new Slot(boards));

			displays.add(new Display(action("assemble"),
				List.of(podParts.get(0), podParts.get(1), podParts.get(2), new Slot(screens, note("optional_screen"))),
				List.of(new Slot(pod, note("assembly_example")))));

			ItemStack loadedPod = pod.copy();
			StackState.setCartridge(loadedPod, cartridge);
			displays.add(new Display(action("disassemble"), List.of(new Slot(loadedPod, note("returned_parts"))),
				List.of(podParts.get(0), podParts.get(1), podParts.get(2), new Slot(screens, note("if_installed")),
					new Slot(cartridge, note("if_installed")))));
		}
		return displays;
	}

	private static List<Display> mixes() {
		List<Display> displays = new ArrayList<>();
		var concentrate = ModItems.byId("liquid_concentrate");
		displays.add(new Display(action("concentrate"), List.of(new Slot(new ItemStack(ModItems.byId("leaf_dried")))),
			List.of(new Slot(new ItemStack(concentrate)))));
		for (var potion : BuiltInRegistries.POTION) {
			List<ItemStack> forms = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION).stream()
				.map(item -> PotionUtils.setPotion(new ItemStack(item), potion)).toList();
			for (int doses = 0; doses <= 3; doses++) {
				Liquid liquid = Liquid.fromPotion(forms.get(0), doses).orElse(null);
				if (liquid == null) {
					break;
				}
				ItemStack bottle = new ItemStack(ModItems.byId("liquid_bottle"));
				Liquid.write(bottle, liquid, InventoryService.BOTTLE_CAPACITY);
				Component potionName = Component.translatable(potion.getName("item.minecraft.potion.effect."));
				List<Slot> input = doses == 0 ? List.of(new Slot(forms))
					: List.of(new Slot(forms), new Slot(new ItemStack(concentrate, doses)));
				displays.add(new Display(action("mix"), input,
					List.of(new Slot(bottle, note("liquid", potionName, doses, Liquid.units(bottle))),
						new Slot(new ItemStack(Items.GLASS_BOTTLE)))));
			}
		}
		return displays;
	}

	private static List<Display> charges() {
		List<Display> displays = new ArrayList<>();
		for (var part : Catalog.parts()) {
			if (part.kind() == Kind.BATTERY) {
				ItemStack depleted = new ItemStack(ModItems.part(part));
				StackState.setCharge(depleted, 0);
				ItemStack charged = depleted.copy();
				StackState.setCharge(charged, Math.min(part.capacity(), WorkstationBlockEntity.CHARGE_PER_REDSTONE));
				displays.add(charge(depleted, charged, charged));
			} else if (part.kind() == Kind.POD) {
				Family family = part.family();
				List<ItemStack> batteries = parts(Family.UNIVERSAL, Kind.BATTERY);
				ItemStack battery = batteries.get(batteries.size() - 1);
				StackState.setCharge(battery, 0);
				ItemStack depleted = assemble(family, Kind.POD, parts(family, Kind.HOUSING).get(0), battery,
					parts(Family.UNIVERSAL, Kind.BOARD).get(0));
				ItemStack charged = depleted.copy();
				StackState.setCharge(battery, WorkstationBlockEntity.CHARGE_PER_REDSTONE);
				StackState.setBattery(charged, battery);
				displays.add(charge(depleted, charged, battery));
			}
		}
		return displays;
	}

	private static Display charge(ItemStack depleted, ItemStack charged, ItemStack chargedBattery) {
		return new Display(Component.translatable("gui.bazarusmoke.jei.charge"),
			List.of(new Slot(depleted, note("needs_charge")), new Slot(new ItemStack(Items.REDSTONE),
				note("charge", WorkstationBlockEntity.CHARGE_PER_REDSTONE, WorkstationBlockEntity.CHARGE_DURATION / 20))),
			List.of(new Slot(charged, note("charge_example", StackState.charge(chargedBattery),
				ModItems.definition(chargedBattery).orElseThrow().capacity()))));
	}

	private static List<ItemStack> parts(Family family, Kind kind) {
		return Catalog.parts().stream().filter(part -> part.family() == family && part.kind() == kind)
			.map(part -> new ItemStack(ModItems.part(part))).toList();
	}

	private static ItemStack assemble(Family family, Kind kind, ItemStack... components) {
		return StackState.assemble(parts(family, kind).get(0).getItem(), List.of(components));
	}

	private static Component action(String action) {
		return Component.translatable("gui.bazarusmoke." + action);
	}

	private static Component note(String name, Object... arguments) {
		return Component.translatable("tooltip.bazarusmoke.jei." + name, arguments);
	}

	private enum Station {
		ASSEMBLY("assembly", ModBlocks.ASSEMBLY, WorkstationJeiPlugin::assemblies),
		MIXER("mixer", ModBlocks.MIXER, WorkstationJeiPlugin::mixes),
		CHARGER("charger", ModBlocks.CHARGER, WorkstationJeiPlugin::charges);

		private final RecipeType<Display> type;
		private final Supplier<? extends Block> block;
		private final Supplier<List<Display>> displays;

		Station(String name, Supplier<? extends Block> block, Supplier<List<Display>> displays) {
			this.type = RecipeType.create(Bazarusmoke.MOD_ID, name, Display.class);
			this.block = block;
			this.displays = displays;
		}
	}

	private record Display(Component action, List<Slot> inputs, List<Slot> outputs) {}

	private record Slot(List<ItemStack> items, List<Component> notes) {
		Slot(List<ItemStack> items, Component... notes) { this(items, List.of(notes)); }

		Slot(ItemStack item, Component... notes) { this(List.of(item), List.of(notes)); }
	}

	private static final class Category implements IRecipeCategory<Display> {
		private static final int WIDTH = 162;
		private static final int HEIGHT = 58;
		private final Station station;
		private final IDrawable icon;
		private final IDrawable arrow;
		private final IDrawable slotBackground;

		Category(Station station, IGuiHelper gui) {
			this.station = station;
			icon = gui.createDrawableItemStack(new ItemStack(station.block.get()));
			arrow = gui.getRecipeArrow();
			slotBackground = gui.getSlotDrawable();
		}

		@Override
		public RecipeType<Display> getRecipeType() { return station.type; }

		@Override
		public Component getTitle() { return station.block.get().getName(); }

		@Override
		public IDrawable getIcon() { return icon; }

		@Override
		public int getWidth() { return WIDTH; }

		@Override
		public int getHeight() { return HEIGHT; }

		@Override
		public void setRecipe(IRecipeLayoutBuilder builder, Display display, IFocusGroup focuses) {
			addSlots(builder, RecipeIngredientRole.INPUT, 4, display.inputs());
			addSlots(builder, RecipeIngredientRole.OUTPUT, 102, display.outputs());
		}

		@Override
		public void draw(Display display, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
			var font = Minecraft.getInstance().font;
			graphics.drawString(font, display.action(), (WIDTH - font.width(display.action())) / 2, 4, 0xff606060, false);
			arrow.draw(graphics, (WIDTH - arrow.getWidth()) / 2, 29);
		}

		private void addSlots(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, List<Slot> slots) {
			for (int i = 0; i < slots.size(); i++) {
				Slot slot = slots.get(i);
				var layout = builder.addSlot(role, x + i % 3 * 20, 20 + i / 3 * 20)
					.setBackground(slotBackground, -1, -1)
					.addItemStacks(slot.items());
				if (!slot.notes().isEmpty()) {
					layout.addRichTooltipCallback((view, tooltip) -> tooltip.addAll(slot.notes()));
				}
			}
		}
	}
}
