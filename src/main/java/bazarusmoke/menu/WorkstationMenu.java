package bazarusmoke.menu;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.WorkstationBlockEntity;
import bazarusmoke.block.WorkstationBlockEntity.Action;
import bazarusmoke.catalog.Catalog;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public final class WorkstationMenu extends AbstractContainerMenu {
	public enum Kind { ASSEMBLY, MIXER, CHARGER }

	public static final int ASSEMBLE_BUTTON = 0;
	public static final int DISASSEMBLE_BUTTON = 1;
	public static final int MIX_BUTTON = 2;
	public static final int CONCENTRATE_BUTTON = 3;
	private static final int PLAYER_START = WorkstationBlockEntity.SLOT_COUNT;
	private static final int HOTBAR_START = PLAYER_START + 27;
	private static final int PLAYER_END = HOTBAR_START + 9;
	private static final int[][] ASSEMBLY_SLOTS = {
		{18, 39}, {37, 39}, {56, 39}, {75, 39}, {18, 61}, {37, 61}, {56, 61}, {75, 61}, {133, 39}
	};
	private static final int[][] MIXER_SLOTS = {
		{33, 39}, {52, 39}, {33, 61}, {52, 61}, {133, 61}, {-1, -1}, {-1, -1}, {-1, -1}, {133, 39}
	};
	private static final int[][] CHARGER_SLOTS = {
		{34, 39}, {34, 61}, {-1, -1}, {-1, -1}, {-1, -1}, {-1, -1}, {-1, -1}, {-1, -1}, {133, 39}
	};
	private static final ResourceLocation CONCENTRATE = new ResourceLocation(Bazarusmoke.MOD_ID, "liquid_concentrate");
	private static final ResourceLocation DRIED_LEAF = new ResourceLocation(Bazarusmoke.MOD_ID, "leaf_dried");
	private static final Map<ResourceLocation, Catalog.Kind> PART_KINDS = new HashMap<>();

	static {
		for (Catalog.Part part : Catalog.parts()) {
			PART_KINDS.put(new ResourceLocation(Bazarusmoke.MOD_ID, part.id()), part.kind());
		}
	}

	private final WorkstationBlockEntity workstation;
	private final Kind kind;
	private final ContainerData data;

	WorkstationMenu(int id, Inventory player, FriendlyByteBuf buffer) {
		this(id, player, buffer.readEnum(Kind.class), new SimpleContainer(WorkstationBlockEntity.SLOT_COUNT),
			new SimpleContainerData(1), null);
	}

	public WorkstationMenu(int id, Inventory player, WorkstationBlockEntity workstation, ContainerData data) {
		this(id, player, workstation.kind(), workstation.inventory(), data, workstation);
	}

	private WorkstationMenu(int id, Inventory player, Kind kind, Container inventory, ContainerData data,
			WorkstationBlockEntity workstation) {
		super(ModMenus.WORKSTATION.get(), id);
		this.kind = kind;
		this.workstation = workstation;
		this.data = data;
		addDataSlots(data);

		int[][] positions = switch (kind) {
			case ASSEMBLY -> ASSEMBLY_SLOTS;
			case MIXER -> MIXER_SLOTS;
			case CHARGER -> CHARGER_SLOTS;
		};
		for (int i = 0; i < positions.length; i++) {
			addSlot(new WorkstationSlot(inventory, i, positions[i][0], positions[i][1]));
		}
		for (int i = 0; i < 27; i++) {
			addSlot(new Slot(player, 9 + i, 8 + 18 * (i % 9), 85 + 18 * (i / 9)));
		}
		for (int i = 0; i < 9; i++) {
			addSlot(new Slot(player, i, 8 + 18 * i, 143));
		}
	}

	public Kind kind() {
		return kind;
	}

	public int progress() {
		return data.get(0);
	}

	@Override
	public boolean stillValid(Player player) {
		return workstation == null || workstation.canUse(player);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (!(player instanceof ServerPlayer) || player.containerMenu != this || workstation == null || !stillValid(player)) {
			return false;
		}
		Action action = switch (id) {
			case ASSEMBLE_BUTTON -> Action.ASSEMBLE;
			case DISASSEMBLE_BUTTON -> Action.DISASSEMBLE;
			case MIX_BUTTON -> Action.MIX;
			case CONCENTRATE_BUTTON -> Action.CONCENTRATE;
			default -> null;
		};
		return action != null && workstation.tryRun(action);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (index < 0 || index >= PLAYER_END || !stillValid(player)) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(index);
		if (!slot.hasItem() || !slot.mayPickup(player)) {
			return ItemStack.EMPTY;
		}
		ItemStack original = slot.getItem().copy();
		ItemStack remaining = original.copy();
		if (index < PLAYER_START) {
			moveItemStackTo(remaining, PLAYER_START, PLAYER_END, true);
		} else if (!moveItemStackTo(remaining, 0, inputEnd(), false)) {
			if (index < HOTBAR_START) {
				moveItemStackTo(remaining, HOTBAR_START, PLAYER_END, false);
			} else {
				moveItemStackTo(remaining, PLAYER_START, HOTBAR_START, false);
			}
		}
		if (original.getCount() == remaining.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.setByPlayer(remaining.isEmpty() ? ItemStack.EMPTY : remaining);
		slot.onTake(player, remaining);
		return original;
	}

	private int inputEnd() {
		return kind == Kind.CHARGER ? 2 : 4;
	}

	private boolean accepts(int index, ItemStack stack) {
		ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
		Catalog.Kind part = PART_KINDS.get(itemId);
		return switch (kind) {
			case ASSEMBLY -> switch (index) {
				case 0 -> part == Catalog.Kind.HOUSING || part == Catalog.Kind.TANK || part == Catalog.Kind.POD
					|| part == Catalog.Kind.CARTRIDGE;
				case 1 -> part == Catalog.Kind.BATTERY || part == Catalog.Kind.COIL;
				case 2 -> part == Catalog.Kind.BOARD || part == Catalog.Kind.MOUTHPIECE;
				case 3 -> part == Catalog.Kind.SCREEN;
				default -> false;
			};
			case MIXER -> index == 0 ? stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)
				|| stack.is(Items.LINGERING_POTION) || DRIED_LEAF.equals(itemId) : CONCENTRATE.equals(itemId);
			case CHARGER -> index == 0 ? part == Catalog.Kind.BATTERY || part == Catalog.Kind.POD : stack.is(Items.REDSTONE);
		};
	}

	private final class WorkstationSlot extends Slot {
		private final int index;

		private WorkstationSlot(Container container, int index, int x, int y) {
			super(container, index, x, y);
			this.index = index;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return index < inputEnd() && accepts(index, stack);
		}

		@Override
		public boolean mayPickup(Player player) {
			return isActive();
		}

		@Override
		public boolean isActive() {
			return x >= 0;
		}
	}
}
