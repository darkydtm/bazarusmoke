package bazarusmoke.use;

import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.ItemDetails;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.PartItem;
import bazarusmoke.item.StackState;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class PodItem extends PuffItem {
	public PodItem(Properties properties) {
		super(properties);
	}

	public static boolean changePower(ItemStack pod, int direction) {
		if (direction != -1 && direction != 1) {
			return false;
		}
		int current = StackState.power(pod);
		List<Integer> steps = StackState.powerSteps(pod);
		int index = steps.indexOf(current);
		if (index < 0) {
			return false;
		}
		int next = index + direction;
		if (next < 0 || next >= steps.size()) {
			return false;
		}
		return StackState.setPower(pod, steps.get(next));
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack target, ItemStack cursorStack, Slot slot, ClickAction action,
		Player player, SlotAccess cursor) {
		return InventoryService.tryClick(target, cursorStack, slot, action, player, cursor);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		ModItems.definition(stack).ifPresent(part -> PartItem.appendPartTooltip(part, tooltip));
		ItemDetails.appendPod(stack, tooltip);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		var result = super.use(level, player, hand);
		if (!level.isClientSide && result.getResult() == InteractionResult.FAIL && !player.isUsingItem()) {
			String key = StackState.children(result.getObject()).isPresent()
				? "message.bazarusmoke.pod.install_cartridge" : "message.bazarusmoke.pod.invalid";
			player.displayClientMessage(Component.translatable(key), true);
		}
		return result;
	}

	@Override
	protected boolean canPuff(ItemStack stack) {
		return StackState.children(stack).flatMap(StackState.Parts::cartridge).isPresent();
	}

	@Override
	protected void onPuff(ItemStack stack, ServerLevel level, ServerPlayer player, int heldTicks) {
		var parts = StackState.children(stack).orElse(null);
		if (parts == null) {
			return;
		}
		ItemStack cartridge = parts.cartridge().orElse(ItemStack.EMPTY);
		var cartridgeParts = StackState.children(cartridge).orElse(null);
		if (cartridgeParts == null) {
			return;
		}
		ItemStack battery = parts.battery();
		ItemStack coil = cartridgeParts.coil();
		ItemStack tank = cartridgeParts.tank();
		Liquid liquid = Liquid.read(tank).orElse(null);
		int power = StackState.power(stack);
		int charge = StackState.charge(battery);
		int life = StackState.coilLife(coil);
		int burntPuffs = StackState.burntPuffs(coil);
		int units = Liquid.units(tank);
		if (liquid == null) {
			player.displayClientMessage(Component.translatable("message.bazarusmoke.pod.empty_tank"), true);
			return;
		}
		var puff = PuffRules.plan(heldTicks, power, units, charge, life, burntPuffs).orElse(null);
		if (puff == null) {
			String key = life == 0 && burntPuffs == 0 ? "message.bazarusmoke.pod.replace_coil"
				: charge < (power + 1) / 2 ? "message.bazarusmoke.pod.low_charge" : "message.bazarusmoke.pod.low_liquid";
			player.displayClientMessage(Component.translatable(key), true);
			return;
		}
		StackState.setCharge(battery, charge - puff.spentCharge());
		if (!StackState.setCoilState(coil, life - puff.spentLife(), puff.burnt() ? burntPuffs - 1 : burntPuffs)) {
			return;
		}
		int remainingUnits = units - puff.spentLiquid();
		if (remainingUnits == 0) {
			Liquid.clear(tank);
		} else {
			Liquid.write(tank, liquid, remainingUnits);
		}
		ItemStack candidate = stack.copy();
		if (!StackState.setTank(cartridge, tank) || !StackState.setCoil(cartridge, coil)
			|| !StackState.setCartridge(candidate, cartridge) || !StackState.setBattery(candidate, battery)) {
			return;
		}
		stack.setTag(candidate.getTag());
		player.getInventory().setChanged();
		applyPuff(level, player, liquid.resolvePotion(), puff.durationTicks(), puff.spentLiquid(), puff.burnt());
		PuffVisuals.emit(level, player, PuffVisuals.Kind.VAPOR, power, puff.longPuff(), liquid.nicotine(), puff.burnt());
	}
}
