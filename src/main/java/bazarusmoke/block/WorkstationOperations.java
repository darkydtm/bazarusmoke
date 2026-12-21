package bazarusmoke.block;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkstationOperations {
	private static final int RESULT = WorkstationBlockEntity.RESULT;

	private WorkstationOperations() {}

	static boolean tryRun(WorkstationBlockEntity workstation, WorkstationBlockEntity.Action action) {
		Container inventory = workstation.inventory();
		ItemStack[] stacks = new ItemStack[inventory.getContainerSize()];
		for (int slot = 0; slot < stacks.length; slot++) {
			stacks[slot] = inventory.getItem(slot).copy();
		}
		boolean success = switch (action) {
			case ASSEMBLE -> assemble(stacks);
			case DISASSEMBLE -> disassemble(stacks);
			case MIX -> mix(stacks);
			case CONCENTRATE -> concentrate(stacks);
		};
		if (success) {
			for (int slot = 0; slot < stacks.length; slot++) {
				if (!ItemStack.matches(stacks[slot], inventory.getItem(slot))) {
					inventory.setItem(slot, stacks[slot]);
				}
			}
		}
		return success;
	}

	private static boolean assemble(ItemStack[] stacks) {
		var base = ModItems.definition(stacks[0]).orElse(null);
		if (base == null || (base.kind() != Kind.HOUSING && base.kind() != Kind.TANK)) {
			return false;
		}
		Kind outputKind = base.kind() == Kind.HOUSING ? Kind.POD : Kind.CARTRIDGE;
		Family outputFamily = outputKind == Kind.POD ? base.family() : Family.UNIVERSAL;
		Item output = Catalog.parts().stream()
			.filter(part -> part.family() == outputFamily && part.kind() == outputKind)
			.findFirst().map(ModItems::part).orElse(Items.AIR);
		List<ItemStack> components = new ArrayList<>();
		for (int slot = 0; slot < 4; slot++) {
			if (!stacks[slot].isEmpty()) {
				if (stacks[slot].getCount() > stacks[slot].getMaxStackSize()) {
					return false;
				}
				ItemStack component = stacks[slot].copy();
				component.setCount(1);
				components.add(component);
				stacks[slot].shrink(1);
			}
		}
		ItemStack assembled = StackState.assemble(output, components);
		return !assembled.isEmpty() && insert(stacks, RESULT, assembled);
	}

	private static boolean disassemble(ItemStack[] stacks) {
		var parts = StackState.children(stacks[0]).orElse(null);
		if (parts == null) {
			return false;
		}
		var outputs = !parts.housing().isEmpty()
			? List.of(parts.housing(), parts.battery(), parts.board(), parts.screen().orElse(ItemStack.EMPTY),
				parts.cartridge().orElse(ItemStack.EMPTY))
			: List.of(parts.tank(), parts.coil(), parts.mouthpiece());
		for (int i = 0; i < outputs.size(); i++) {
			if (!insert(stacks, 4 + i, outputs.get(i))) {
				return false;
			}
		}
		stacks[0] = ItemStack.EMPTY;
		return true;
	}

	private static boolean mix(ItemStack[] stacks) {
		Item concentrate = material("liquid_concentrate");
		int nicotine = 0;
		for (int slot = 1; slot < 4; slot++) {
			if (!stacks[slot].isEmpty()) {
				if (!stacks[slot].is(concentrate) || stacks[slot].getCount() > 3 - nicotine) {
					return false;
				}
				nicotine += stacks[slot].getCount();
			}
		}
		var liquid = Liquid.fromPotion(stacks[0], nicotine).orElse(null);
		ItemStack bottle = new ItemStack(material("liquid_bottle"));
		if (liquid == null || bottle.isEmpty()) {
			return false;
		}
		Liquid.write(bottle, liquid, InventoryService.BOTTLE_CAPACITY);
		if (!insert(stacks, RESULT, bottle) || !insert(stacks, 4, new ItemStack(Items.GLASS_BOTTLE))) {
			return false;
		}
		stacks[0].shrink(1);
		for (int slot = 1; slot < 4; slot++) {
			stacks[slot] = ItemStack.EMPTY;
		}
		return true;
	}

	private static boolean concentrate(ItemStack[] stacks) {
		ItemStack output = new ItemStack(material("liquid_concentrate"));
		if (stacks[0].isEmpty() || !stacks[0].is(material("leaf_dried")) || output.isEmpty()
				|| !insert(stacks, RESULT, output)) {
			return false;
		}
		stacks[0].shrink(1);
		return true;
	}

	private static Item material(String id) {
		Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(Bazarusmoke.MOD_ID, id));
		return item == null ? Items.AIR : item;
	}

	private static boolean insert(ItemStack[] stacks, int slot, ItemStack output) {
		if (output.isEmpty()) {
			return true;
		}
		ItemStack current = stacks[slot];
		if (current.isEmpty()) {
			stacks[slot] = output.copy();
			return true;
		}
		if (!ItemStack.isSameItemSameTags(current, output) || output.getCount() > current.getMaxStackSize() - current.getCount()) {
			return false;
		}
		current.grow(output.getCount());
		return true;
	}

	static boolean canCharge(WorkstationBlockEntity workstation) {
		return !chargeableBattery(workstation.inventory()).isEmpty();
	}

	static void charge(WorkstationBlockEntity workstation) {
		Container inventory = workstation.inventory();
		ItemStack battery = chargeableBattery(inventory);
		if (battery.isEmpty()) {
			return;
		}
		ItemStack input = inventory.getItem(0);
		ItemStack updatedBattery = battery.copy();
		StackState.setCharge(updatedBattery, Math.min(capacity(battery), StackState.charge(battery) + WorkstationBlockEntity.CHARGE_PER_REDSTONE));
		ItemStack target = updatedBattery;
		if (input != battery) {
			target = input.copy();
			if (!StackState.setBattery(target, updatedBattery)) {
				return;
			}
		}
		inventory.setItem(0, target);
		inventory.removeItem(1, 1);
	}

	private static ItemStack chargeableBattery(Container inventory) {
		if (!inventory.getItem(1).is(Items.REDSTONE)) {
			return ItemStack.EMPTY;
		}
		ItemStack input = inventory.getItem(0);
		ItemStack battery = StackState.children(input).map(StackState.Parts::battery).orElse(input);
		int charge = StackState.charge(battery);
		return charge >= 0 && charge < capacity(battery) ? battery : ItemStack.EMPTY;
	}

	private static int capacity(ItemStack battery) {
		return ModItems.definition(battery).orElseThrow().capacity();
	}
}
