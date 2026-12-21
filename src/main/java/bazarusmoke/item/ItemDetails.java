package bazarusmoke.item;

import bazarusmoke.catalog.ModItems;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class ItemDetails {
	private ItemDetails() {}

	public static void appendPod(ItemStack stack, List<Component> tooltip) {
		var parts = StackState.children(stack).orElse(null);
		if (parts == null) {
			tooltip.add(Component.translatable("tooltip.bazarusmoke.device.unassembled"));
			return;
		}
		tooltip.add(Component.translatable("tooltip.bazarusmoke.device.power", formatPower(StackState.power(stack))));
		appendBattery(parts.battery(), tooltip);
		parts.cartridge().ifPresentOrElse(cartridge -> appendCartridge(cartridge, tooltip),
			() -> tooltip.add(Component.translatable("tooltip.bazarusmoke.device.no_cartridge")));
	}

	static void appendCartridge(ItemStack stack, List<Component> tooltip) {
		var parts = StackState.children(stack).orElse(null);
		if (parts == null) {
			tooltip.add(Component.translatable("tooltip.bazarusmoke.device.unassembled"));
			return;
		}
		appendCoil(parts.coil(), tooltip);
		ItemStack tank = parts.tank();
		appendTank(tank, tooltip, ModItems.definition(tank).orElseThrow().capacity());
	}

	static void appendBattery(ItemStack stack, List<Component> tooltip) {
		int charge = StackState.charge(stack);
		int capacity = ModItems.definition(stack).orElseThrow().capacity();
		tooltip.add(charge >= 0 ? Component.translatable("tooltip.bazarusmoke.device.charge", charge, capacity)
			: Component.translatable("tooltip.bazarusmoke.part.capacity", capacity));
	}

	static void appendCoil(ItemStack stack, List<Component> tooltip) {
		int life = StackState.coilLife(stack);
		int capacity = ModItems.definition(stack).orElseThrow().capacity();
		tooltip.add(life >= 0 ? Component.translatable("tooltip.bazarusmoke.device.coil_life", life, capacity)
			: Component.translatable("tooltip.bazarusmoke.part.coil_life", capacity));
	}

	static void appendTank(ItemStack stack, List<Component> tooltip, int capacity) {
		appendLiquid(stack, tooltip, stack.getCount() == 1 ? Liquid.units(stack) : 0, capacity);
	}

	static void appendLiquid(ItemStack stack, List<Component> tooltip, int units, int capacity) {
		int volume = units <= capacity ? units : 0;
		tooltip.add(Component.translatable("tooltip.bazarusmoke.contents.liquid", volume, capacity));
		if (volume > 0) {
			appendComposition(stack, tooltip);
		}
	}

	static void appendComposition(ItemStack stack, List<Component> tooltip) {
		Liquid.read(stack).ifPresent(liquid -> {
			Component name = Component.translatable(liquid.resolvePotion().getName("item.minecraft.potion.effect."));
			String base = liquid.potionId().getPath();
			if (base.startsWith("strong_")) {
				name = Component.translatable("tooltip.bazarusmoke.contents.strong", name);
			} else if (base.startsWith("long_")) {
				name = Component.translatable("tooltip.bazarusmoke.contents.extended", name);
			}
			tooltip.add(Component.translatable("tooltip.bazarusmoke.contents.composition", name, liquid.nicotine()));
		});
	}

	static String formatPower(int halves) {
		return halves / 2 + (halves % 2 == 0 ? "" : ".5");
	}
}
