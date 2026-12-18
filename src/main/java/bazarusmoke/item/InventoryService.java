package bazarusmoke.item;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public final class InventoryService {
	private static final ResourceLocation LIQUID_BOTTLE = new ResourceLocation(Bazarusmoke.MOD_ID, "liquid_bottle");
	private static final int BOTTLE_CAPACITY = 12;

	private InventoryService() {}

	public static boolean tryClick(ItemStack target, ItemStack cursorStack, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
		if (action != ClickAction.SECONDARY || target.getCount() != 1 || target == cursorStack
			|| (!cursorStack.isEmpty() && cursorStack.getCount() != 1)
			|| slot.getItem() != target || cursor.get() != cursorStack || !slot.isActive() || !slot.allowModification(player)) {
			return false;
		}
		var definition = ModItems.definition(target).orElse(null);
		if (definition == null || (definition.kind() != Kind.POD && definition.kind() != Kind.CARTRIDGE)) {
			return false;
		}
		ItemStack updated = target.copy();
		var parts = StackState.children(updated).orElse(null);
		if (parts == null) {
			return false;
		}
		boolean pod = definition.kind() == Kind.POD;
		ItemStack cartridge = pod ? parts.cartridge().orElse(ItemStack.EMPTY) : updated;
		ItemStack remainder;
		if (!cursorStack.isEmpty() && LIQUID_BOTTLE.equals(ForgeRegistries.ITEMS.getKey(cursorStack.getItem()))) {
			remainder = refill(updated, pod, cartridge, cursorStack);
		} else if (pod) {
			remainder = swap(updated, cartridge, cursorStack);
		} else {
			return false;
		}
		if (remainder == null || !slot.mayPlace(updated) || !cursor.set(remainder)) {
			return false;
		}
		// commit only after the cursor accepts the replacement
		target.setTag(updated.getTag());
		slot.setChanged();
		return true;
	}

	private static ItemStack swap(ItemStack pod, ItemStack installed, ItemStack carried) {
		if ((installed.isEmpty() && carried.isEmpty()) || (!installed.isEmpty() && !validTank(installed))
			|| (!carried.isEmpty() && !validTank(carried))) {
			return null;
		}
		return StackState.setCartridge(pod, carried.isEmpty() ? ItemStack.EMPTY : carried.copy()) ? installed : null;
	}

	private static boolean validTank(ItemStack cartridge) {
		ItemStack tank = StackState.children(cartridge).map(StackState.Parts::tank).orElse(ItemStack.EMPTY);
		return volume(tank, capacity(tank)) >= 0;
	}

	private static ItemStack refill(ItemStack target, boolean pod, ItemStack cartridge, ItemStack bottle) {
		var parts = StackState.children(cartridge).orElse(null);
		var liquid = Liquid.read(bottle).orElse(null);
		int available = Liquid.units(bottle);
		if (parts == null || liquid == null || available > BOTTLE_CAPACITY) {
			return null;
		}
		ItemStack tank = parts.tank();
		int capacity = capacity(tank);
		int filled = volume(tank, capacity);
		if (filled < 0 || filled == capacity || (filled > 0 && !Liquid.read(tank).orElseThrow().equals(liquid))) {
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

	private static int capacity(ItemStack tank) {
		return ModItems.definition(tank).filter(part -> part.kind() == Kind.TANK).map(part -> part.capacity()).orElse(0);
	}

	private static int volume(ItemStack tank, int capacity) {
		int units = Liquid.units(tank);
		return capacity <= 0 || units > capacity || (units == 0 && tank.hasTag() && tank.getTag().contains("Liquid")) ? -1 : units;
	}
}
