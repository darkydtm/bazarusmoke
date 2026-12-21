package bazarusmoke.item;

import bazarusmoke.use.PotionEffects;
import bazarusmoke.use.PuffItem;
import bazarusmoke.use.PuffRules;
import bazarusmoke.use.PuffVisuals;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class CigaretteItem extends PuffItem {
	private static final int CAPACITY = 6;
	private static final int STEP = 2;
	private static final String TOBACCO = "Tobacco";
	private static final String LIT = "Lit";

	public CigaretteItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		int remaining = fuel(stack);
		tooltip.add(Component.translatable("tooltip.bazarusmoke.contents.tobacco", remaining, CAPACITY));
		if (remaining > 0 && Liquid.units(stack) == CapsuleItem.CAPACITY) {
			ItemDetails.appendComposition(stack, tooltip);
		}
	}

	public static int fuel(ItemStack stack) {
		if (stack.getCount() != 1 || !(stack.getItem() instanceof CigaretteItem)) {
			return 0;
		}
		var tag = stack.getTag();
		if (tag == null || !tag.contains(TOBACCO)) {
			return CAPACITY;
		}
		int remaining = tag.getInt(TOBACCO);
		return tag.contains(TOBACCO, Tag.TAG_INT) && remaining >= 0 && remaining <= CAPACITY ? remaining : 0;
	}

	public static int appearance(ItemStack stack) {
		int remaining = fuel(stack);
		if (remaining == 0) {
			return 4;
		}
		if (isLit(stack)) {
			return remaining <= CAPACITY / 2 ? 3 : 2;
		}
		return Liquid.units(stack) == CapsuleItem.CAPACITY ? 1 : 0;
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack cursor, Slot slot, ClickAction action,
		Player player, SlotAccess cursorAccess) {
		if (action != ClickAction.SECONDARY || cursor.isEmpty()
			|| slot.getItem() != stack || cursorAccess.get() != cursor || !slot.isActive() || !slot.allowModification(player)) {
			return false;
		}
		boolean lighter = cursor.is(Items.FLINT_AND_STEEL);
		boolean capsule = CapsuleItem.isFilled(cursor);
		if (!lighter && !capsule) {
			return false;
		}
		if (fuel(stack) != CAPACITY) {
			return true;
		}
		if (lighter) {
			if (isLit(stack)) {
				return true;
			}
			cursor.hurtAndBreak(1, player, ignored -> {});
			stack.getOrCreateTag().putBoolean(LIT, true);
		} else {
			if (cursor.getCount() != 1 || Liquid.units(cursor) != CapsuleItem.CAPACITY || Liquid.hasPayload(stack)) {
				return true;
			}
			Liquid.write(stack, Liquid.read(cursor).orElseThrow(), CapsuleItem.CAPACITY);
			cursor.shrink(1);
		}
		slot.setChanged();
		return true;
	}

	@Override
	protected boolean canPuff(ItemStack stack) {
		return isLit(stack) && fuel(stack) > 0;
	}

	@Override
	protected void onPuff(ItemStack stack, ServerLevel level, ServerPlayer player, int heldTicks) {
		int remaining = fuel(stack);
		PuffRules.plan(heldTicks, STEP, remaining, remaining, remaining, 0).ifPresent(puff -> {
			Optional<Liquid> liquid = Liquid.units(stack) == CapsuleItem.CAPACITY ? Liquid.read(stack) : Optional.empty();
			int after = remaining - puff.spentLiquid();
			stack.getOrCreateTag().putInt(TOBACCO, after);
			if (after == 0) {
				Liquid.clear(stack);
			}
			liquid.ifPresent(composition -> PotionEffects.apply(level, player, composition.resolvePotion(),
				puff.durationTicks(), puff.spentLiquid(), false));
			PuffVisuals.emit(level, player, PuffVisuals.Kind.SMOKE, STEP, puff.longPuff(),
				liquid.map(Liquid::nicotine).orElse(0), false);
		});
	}

	private static boolean isLit(ItemStack stack) {
		var tag = stack.getTag();
		return tag != null && tag.contains(LIT, Tag.TAG_BYTE) && tag.getBoolean(LIT);
	}
}
