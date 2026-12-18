package bazarusmoke.item;

import bazarusmoke.Bazarusmoke;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public final class CapsuleItem extends Item {
	static final int CAPACITY = 6;
	private static final int BOTTLE_CAPACITY = 12;
	private static final ResourceLocation FILLED = new ResourceLocation(Bazarusmoke.MOD_ID, "capsule_filled");
	private static final ResourceLocation BOTTLE = new ResourceLocation(Bazarusmoke.MOD_ID, "liquid_bottle");

	public CapsuleItem(Properties properties) {
		super(properties);
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack cursor, Slot slot, ClickAction action,
		Player player, SlotAccess cursorAccess) {
		if (action != ClickAction.SECONDARY || stack.isEmpty() || cursor.isEmpty()
			|| !BOTTLE.equals(ForgeRegistries.ITEMS.getKey(cursor.getItem())) || slot.getItem() != stack
			|| cursorAccess.get() != cursor || !slot.isActive() || !slot.allowModification(player)) {
			return false;
		}
		int units = Liquid.units(cursor);
		if (cursor.getCount() != 1 || units < CAPACITY || units > BOTTLE_CAPACITY) {
			return true;
		}
		Item filledItem = ForgeRegistries.ITEMS.getValue(FILLED);
		if (filledItem == null) {
			return true;
		}
		ItemStack filled = new ItemStack(filledItem);
		if (filled.isEmpty() || !slot.mayPlace(filled)) {
			return false;
		}
		int destination = stack.getCount() == 1 ? -1 : player.getInventory().getFreeSlot();
		if (stack.getCount() > 1 && destination < 0) {
			return true;
		}
		Liquid liquid = Liquid.read(cursor).orElseThrow();
		Liquid.write(filled, liquid, CAPACITY);
		if (units == CAPACITY) {
			if (!cursorAccess.set(new ItemStack(Items.GLASS_BOTTLE))) {
				return true;
			}
		} else {
			Liquid.write(cursor, liquid, units - CAPACITY);
		}
		if (destination < 0) {
			slot.set(filled);
		} else {
			stack.shrink(1);
			player.getInventory().setItem(destination, filled);
			slot.setChanged();
		}
		return true;
	}

	static boolean isFilled(ItemStack stack) {
		return FILLED.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
	}
}
