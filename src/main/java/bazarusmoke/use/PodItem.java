package bazarusmoke.use;

import bazarusmoke.catalog.Catalog.MaterialTier;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.ItemDetails;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.PartItem;
import bazarusmoke.item.StackState;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potions;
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
	protected void explainFailedStart(ItemStack stack, ServerPlayer player) {
		String key = StackState.children(stack).isPresent()
			? "message.bazarusmoke.pod.install_cartridge" : "message.bazarusmoke.pod.invalid";
		player.displayClientMessage(Component.translatable(key), true);
	}

	@Override
	protected boolean canPuff(ItemStack stack) {
		return StackState.children(stack).flatMap(StackState.Parts::cartridge).isPresent();
	}

	@Override
	protected Dose preparePuff(ItemStack draft, ServerPlayer player, int heldTicks) {
		var parts = StackState.children(draft).orElseThrow();
		ItemStack cartridge = parts.cartridge().orElseThrow();
		var cartridgeParts = StackState.children(cartridge).orElseThrow();
		ItemStack battery = parts.battery();
		ItemStack coil = cartridgeParts.coil();
		ItemStack tank = cartridgeParts.tank();
		Liquid liquid = Liquid.read(tank).orElse(null);
		int power = StackState.power(draft);
		int charge = StackState.charge(battery);
		int life = StackState.coilLife(coil);
		int burntPuffs = StackState.burntPuffs(coil);
		int units = Liquid.units(tank);
		boolean dry = liquid == null;
		if (dry && heldTicks != 0) {
			return null;
		}
		int dryPuffs = StackState.dryPuffs(draft);
		var coilPart = ModItems.definition(coil).orElseThrow();
		var hardware = new PuffRules.Hardware(tier(battery), tier(parts.board()), coilPart.tier().orElseThrow(), tier(tank));
		var puff = (dry ? PuffRules.planDry(power, charge, life, burntPuffs, dryPuffs, hardware)
			: PuffRules.planPod(heldTicks, power, units, charge, life, burntPuffs, hardware)).orElse(null);
		if (puff == null) {
			String key = life == 0 && burntPuffs == 0 ? "message.bazarusmoke.pod.replace_coil"
				: charge < hardware.chargeCost(power) ? "message.bazarusmoke.pod.low_charge"
				: dry ? "message.bazarusmoke.pod.empty_tank" : "message.bazarusmoke.pod.low_liquid";
			player.displayClientMessage(Component.translatable(key), true);
			return null;
		}
		if (heldTicks >= PuffRules.LONG_PUFF_TICKS && !puff.longPuff()) {
			return null;
		}
		StackState.setCharge(battery, charge - puff.spentCharge());
		if (!StackState.setCoilState(coil, life - puff.spentLife(), life == 0 ? burntPuffs - 1 : burntPuffs)) {
			return null;
		}
		if (!dry) {
			int remainingUnits = units - puff.spentLiquid();
			if (remainingUnits == 0) {
				Liquid.clear(tank);
			} else {
				Liquid.write(tank, liquid, remainingUnits);
			}
			if (!StackState.setTank(cartridge, tank)) {
				return null;
			}
		}
		if (!StackState.setCoil(cartridge, coil) || !StackState.setCartridge(draft, cartridge)
			|| !StackState.setBattery(draft, battery) || !StackState.setDryPuffs(draft, dry ? dryPuffs + 1 : 0)) {
			return null;
		}
		return new Dose(puff, dry ? Potions.EMPTY : liquid.resolvePotion(),
			new PuffRules.Draw(power, dry ? 0 : liquid.nicotine(), false, puff.burnt(), hardware.coil().ordinal(), coilPart.capacity(), life));
	}

	private static MaterialTier tier(ItemStack part) {
		return ModItems.definition(part).orElseThrow().tier().orElseThrow();
	}
}
