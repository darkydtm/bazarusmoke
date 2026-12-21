package bazarusmoke.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class LiquidContainerItem extends Item {
	private final int capacity;
	private final boolean requiresFull;

	public LiquidContainerItem(Properties properties, int capacity, boolean requiresFull) {
		super(properties);
		this.capacity = capacity;
		this.requiresFull = requiresFull;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		int units = stack.getCount() == 1 ? Liquid.units(stack) : 0;
		ItemDetails.appendLiquid(stack, tooltip, !requiresFull || units == capacity ? units : 0, capacity);
	}
}
