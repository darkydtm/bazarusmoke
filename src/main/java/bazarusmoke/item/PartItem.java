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
		switch (part.kind()) {
			case BATTERY -> ItemDetails.appendBattery(stack, tooltip);
			case COIL -> ItemDetails.appendCoil(stack, tooltip);
			case CARTRIDGE -> ItemDetails.appendCartridge(stack, tooltip);
			case TANK -> ItemDetails.appendTank(stack, tooltip, part.capacity());
			default -> { }
		}
	}

	public static void appendPartTooltip(Catalog.Part part, List<Component> tooltip) {
		Object model = switch (part.kind()) {
			case SCREEN -> Component.translatable("item.bazarusmoke.screen");
			case MOUTHPIECE -> Component.translatable("item.bazarusmoke.mouthpiece");
			case CARTRIDGE -> Component.translatable("item.bazarusmoke.cartridge");
			default -> part.model();
		};
		tooltip.add(Component.translatable("tooltip.bazarusmoke.part.model", model));
		part.tier().ifPresent(tier -> tooltip.add(Component.translatable("tooltip.bazarusmoke.part.tier",
			Component.translatable(tier.translationKey()))));
		if (!part.steps().isEmpty()) {
			String steps = part.steps().stream().map(ItemDetails::formatPower).collect(Collectors.joining(", "));
			tooltip.add(Component.translatable("tooltip.bazarusmoke.part.power_steps", steps));
		} else if (part.maxStep() > 0) {
			tooltip.add(Component.translatable("tooltip.bazarusmoke.part.max_power", ItemDetails.formatPower(part.maxStep())));
		}
	}
}
