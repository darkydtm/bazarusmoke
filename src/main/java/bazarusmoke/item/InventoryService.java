package bazarusmoke.item;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.use.PuffRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public final class InventoryService {
	public static final int BOTTLE_CAPACITY = 12 * PuffRules.LIQUID_CAPACITY_MULTIPLIER;
	private static final ResourceLocation LIQUID_BOTTLE = new ResourceLocation(Bazarusmoke.MOD_ID, "liquid_bottle");

	private InventoryService() {}

	public static boolean tryClick(ItemStack target, ItemStack cursorStack, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
		if (action != ClickAction.SECONDARY || target == cursorStack || slot.getItem() != target
			|| cursor.get() != cursorStack || !slot.isActive() || !slot.allowModification(player)) {
			return false;
		}
		Kind kind = kind(target);
		boolean pod = kind == Kind.POD;
		if (!pod && kind != Kind.CARTRIDGE) {
			return false;
		}
		boolean refilling = !cursorStack.isEmpty() && LIQUID_BOTTLE.equals(ForgeRegistries.ITEMS.getKey(cursorStack.getItem()));
		boolean swapping = pod && (cursorStack.isEmpty() || kind(cursorStack) == Kind.CARTRIDGE);
		if (!refilling && !swapping) {
			return false;
		}
		ItemStack updated = target.copy();
		ItemStack cartridge = pod ? StackState.children(updated).flatMap(StackState.Parts::cartridge).orElse(ItemStack.EMPTY) : updated;
		if (cursorStack.isEmpty() && cartridge.isEmpty()) {
			return false;
		}
		if (!cursorStack.isEmpty() && cursorStack.getCount() != 1) {
			return true;
		}
		ItemStack remainder = null;
		if (refilling) {
			remainder = refill(updated, pod, cartridge, cursorStack);
		} else if (StackState.setCartridge(updated, cursorStack.isEmpty() ? ItemStack.EMPTY : cursorStack)) {
			remainder = cartridge;
		}
		if (!slot.mayPlace(updated)) {
			return false;
		}
		// commit only after the cursor accepts the replacement
		if (remainder != null && cursor.set(remainder)) {
			target.setTag(updated.getTag());
			slot.setChanged();
		}
		return true;
	}

	private static Kind kind(ItemStack stack) {
		return ModItems.definition(stack).map(part -> part.kind()).orElse(null);
	}

	private static ItemStack refill(ItemStack target, boolean pod, ItemStack cartridge, ItemStack bottle) {
		var parts = StackState.children(cartridge).orElse(null);
		var liquid = Liquid.read(bottle).orElse(null);
		int available = Liquid.units(bottle);
		if (parts == null || liquid == null || available > BOTTLE_CAPACITY) {
			return null;
		}
		ItemStack tank = parts.tank();
		int capacity = ModItems.definition(tank).orElseThrow().capacity();
		int filled = Liquid.units(tank);
		if (filled == capacity || (filled > 0 && !Liquid.read(tank).orElseThrow().equals(liquid))) {
			return null;
		}
		int moved = Math.min(available, capacity - filled);
		Liquid.write(tank, liquid, filled + moved);
		if (!StackState.setTank(cartridge, tank) || (pod && !StackState.setCartridge(target, cartridge))) {
			return null;
		}
		if (moved == available) {
			return new ItemStack(Items.GLASS_BOTTLE);
		}
		ItemStack remainder = bottle.copy();
		Liquid.write(remainder, liquid, available - moved);
		return remainder;
	}
}
