package bazarusmoke.item;

import bazarusmoke.catalog.Catalog;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class PartItem extends Item {
	private final Catalog.Part part;

	public PartItem(Catalog.Part part, Properties properties) {
		super(properties);
		this.part = part;
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack target, ItemStack cursorStack, Slot slot, ClickAction action,
		Player player, SlotAccess cursor) {
		return part.kind() == Catalog.Kind.CARTRIDGE && InventoryService.tryClick(target, cursorStack, slot, action, player, cursor);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		appendPartTooltip(part, tooltip);
	}

	public static void appendPartTooltip(Catalog.Part part, List<Component> tooltip) {
		tooltip.add(Component.literal("Model: " + part.model()));
		if (part.capacity() > 0) {
			String label = part.kind() == Catalog.Kind.COIL ? "Coil life: " : "Capacity: ";
			tooltip.add(Component.literal(label + part.capacity()));
		}
		if (!part.steps().isEmpty()) {
			tooltip.add(Component.literal("Power steps: " + part.steps().stream().map(PartItem::formatStep)
				.collect(Collectors.joining(", "))));
		} else if (part.maxStep() > 0) {
			tooltip.add(Component.literal("Maximum power: " + formatStep(part.maxStep())));
		}
	}

	private static String formatStep(int halves) {
		return halves / 2 + (halves % 2 == 0 ? "" : ".5");
	}
}
