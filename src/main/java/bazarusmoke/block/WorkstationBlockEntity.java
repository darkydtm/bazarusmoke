package bazarusmoke.block;

import bazarusmoke.menu.WorkstationMenu;
import bazarusmoke.menu.WorkstationMenu.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class WorkstationBlockEntity extends BlockEntity implements MenuProvider {
	public enum Action { ASSEMBLE, DISASSEMBLE, MIX, CONCENTRATE }

	public static final int SLOT_COUNT = 9;
	public static final int RESULT = 8;
	public static final int CHARGE_DURATION = 160;
	public static final int CHARGE_PER_REDSTONE = 96;

	private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
	private final Container inventory = new WorkstationInventory();
	private ItemStack chargeTarget = ItemStack.EMPTY;
	private ItemStack chargeFuel = ItemStack.EMPTY;
	private int chargeTicks;
	private long inputRevision;
	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return chargeTicks;
		}

		@Override
		public void set(int index, int value) {}

		@Override
		public int getCount() {
			return 1;
		}
	};

	public WorkstationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.WORKSTATION.get(), pos, state);
	}

	static void serverTick(Level level, BlockPos pos, BlockState state, WorkstationBlockEntity workstation) {
		workstation.tickCharge();
	}

	private void tickCharge() {
		checkChargeInputs();
		if (!WorkstationOperations.canCharge(this)) {
			if (chargeTicks != 0) {
				chargeTicks = 0;
				setChanged();
			}
			return;
		}
		if (++chargeTicks == CHARGE_DURATION) {
			chargeTicks = 0;
			WorkstationOperations.charge(this);
		}
		setChanged();
	}

	public boolean tryRun(Action action) {
		if (!(level instanceof ServerLevel) || isRemoved() || level.getBlockEntity(worldPosition) != this) {
			return false;
		}
		return switch (action) {
			case ASSEMBLE, DISASSEMBLE -> kind() == Kind.ASSEMBLY && WorkstationOperations.tryRun(this, action);
			case MIX, CONCENTRATE -> kind() == Kind.MIXER && WorkstationOperations.tryRun(this, action);
		};
	}

	public Container inventory() {
		return inventory;
	}

	public long inputRevision() {
		return inputRevision;
	}

	public Kind kind() {
		return ((WorkstationBlock) getBlockState().getBlock()).kind();
	}

	public boolean canUse(Player player) {
		return level != null && player.level() == level && !isRemoved() && level.getBlockEntity(worldPosition) == this
			&& player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	public WorkstationMenu createMenu(int id, Inventory playerInventory, Player player) {
		return new WorkstationMenu(id, playerInventory, this, data);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		ContainerHelper.saveAllItems(tag, items);
		tag.putInt("ChargeTicks", chargeTicks);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		items.clear();
		ContainerHelper.loadAllItems(tag, items);
		rememberChargeInputs();
		chargeTicks = Math.max(0, Math.min(CHARGE_DURATION - 1, tag.getInt("ChargeTicks")));
	}

	private void rememberChargeInputs() {
		chargeTarget = items.get(0).copy();
		chargeFuel = items.get(1).copy();
	}

	private void checkChargeInputs() {
		if (kind() == Kind.CHARGER && (!ItemStack.matches(chargeTarget, items.get(0))
				|| !ItemStack.matches(chargeFuel, items.get(1)))) {
			inputChanged();
		}
	}

	private void inputChanged() {
		inputRevision++;
		if (kind() == Kind.CHARGER) {
			chargeTicks = 0;
			rememberChargeInputs();
		}
	}

	private final class WorkstationInventory implements Container {
		@Override
		public int getContainerSize() {
			return SLOT_COUNT;
		}

		@Override
		public boolean isEmpty() {
			return items.stream().allMatch(ItemStack::isEmpty);
		}

		@Override
		public ItemStack getItem(int slot) {
			return items.get(slot);
		}

		@Override
		public ItemStack removeItem(int slot, int amount) {
			ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
			if (!removed.isEmpty()) {
				changedSlot(slot);
			}
			return removed;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			ItemStack removed = ContainerHelper.takeItem(items, slot);
			if (!removed.isEmpty()) {
				changedSlot(slot);
			}
			return removed;
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			items.set(slot, stack);
			changedSlot(slot);
		}

		@Override
		public void setChanged() {
			checkChargeInputs();
			WorkstationBlockEntity.this.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return canUse(player);
		}

		@Override
		public void clearContent() {
			for (int slot = 0; slot < items.size(); slot++) {
				items.set(slot, ItemStack.EMPTY);
			}
			inputChanged();
			setChanged();
		}

		private void changedSlot(int slot) {
			if (slot < 4 && (kind() != Kind.CHARGER || slot < 2)) {
				inputChanged();
			}
			setChanged();
		}
	}
}
