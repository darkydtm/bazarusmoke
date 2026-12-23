package bazarusmoke.item;

import bazarusmoke.use.PuffItem;
import bazarusmoke.use.PuffRules;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;

public final class CigaretteItem extends PuffItem {
	private static final int CAPACITY = 6;
	private static final int STEP = 2;
	private static final int REFERENCE_VAPOR = new PuffRules.Draw(STEP, 0, true, false, 0, 0, 0).vaporRate();
	private static final String TOBACCO = "Tobacco";
	private static final String LIT = "Lit";
	private static final String CAPSULE = "Capsule";

	public CigaretteItem(Properties properties) {
		super(properties);
	}

	@Override
	public String getDescriptionId(ItemStack stack) {
		return hasCapsule(stack) ? "item.bazarusmoke.cigarette_capsule" : super.getDescriptionId(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		int remaining = fuel(stack);
		tooltip.add(Component.translatable("tooltip.bazarusmoke.contents.tobacco", remaining, CAPACITY));
		if (remaining > 0 && isSoaked(stack)) {
			ItemDetails.appendComposition(stack, tooltip);
		} else if (remaining > 0 && hasCapsuleTag(stack)) {
			tooltip.add(Component.translatable("tooltip.bazarusmoke.cigarette.soak_capsule"));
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
		return hasCapsule(stack) ? 1 : 0;
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack cursor, Slot slot, ClickAction action,
		Player player, SlotAccess cursorAccess) {
		if (action != ClickAction.SECONDARY || cursor.isEmpty()
			|| slot.getItem() != stack || cursorAccess.get() != cursor || !slot.isActive() || !slot.allowModification(player)) {
			return false;
		}
		boolean lighter = cursor.is(Items.FLINT_AND_STEEL);
		boolean emptyCapsule = cursor.getItem() instanceof CapsuleItem;
		boolean filledCapsule = CapsuleItem.isFilled(cursor);
		boolean installed = hasCapsule(stack);
		boolean bottle = installed && CapsuleItem.isLiquidBottle(cursor);
		if (!lighter && !emptyCapsule && !filledCapsule && !bottle) {
			return false;
		}
		if (fuel(stack) != CAPACITY) {
			return true;
		}
		if (lighter) {
			if (isLit(stack) || (installed && !isSoaked(stack))) {
				return true;
			}
			cursor.hurtAndBreak(1, player, ignored -> {});
			stack.getOrCreateTag().putBoolean(LIT, true);
		} else if (Liquid.hasPayload(stack)) {
			return true;
		} else if (bottle) {
			if (isLit(stack) || !CapsuleItem.soak(stack, cursor, cursorAccess)) {
				return true;
			}
		} else {
			if (installed || (emptyCapsule && isLit(stack))) {
				return true;
			}
			if (filledCapsule) {
				if (cursor.getCount() != 1 || !isSoaked(cursor)) {
					return true;
				}
				Liquid.write(stack, Liquid.read(cursor).orElseThrow(), CapsuleItem.CAPACITY);
			}
			stack.getOrCreateTag().putBoolean(CAPSULE, true);
			cursor.shrink(1);
		}
		slot.setChanged();
		return true;
	}

	@Override
	protected boolean canPuff(ItemStack stack) {
		return isLit(stack) && fuel(stack) > 0 && (!hasCapsuleTag(stack) || isSoaked(stack));
	}

	@Override
	protected Dose drawTick(ItemStack draft, ServerPlayer player, boolean probing) {
		int remaining = fuel(draft);
		Liquid liquid = isSoaked(draft) ? Liquid.read(draft).orElseThrow() : null;
		var draw = new PuffRules.Draw(STEP, liquid == null ? 0 : liquid.nicotine(), true, false, 0, 0, 0);
		int after = spend(draft, "TobaccoProgress", remaining, draw.resourceRate(PuffRules.BASE_RATE, REFERENCE_VAPOR));
		draft.getOrCreateTag().putInt(TOBACCO, after);
		if (after == 0) {
			if (liquid != null) {
				draft.getOrCreateTag().putBoolean(CAPSULE, true);
			}
			Liquid.clear(draft);
		}
		return new Dose(liquid == null ? Potions.WATER : liquid.resolvePotion(), draw,
			0, false, PuffRules.effectUnitsPerTick(STEP, false));
	}

	private static boolean hasCapsule(ItemStack stack) {
		return hasCapsuleTag(stack) || isSoaked(stack);
	}

	private static boolean hasCapsuleTag(ItemStack stack) {
		var tag = stack.getTag();
		return tag != null && tag.contains(CAPSULE, Tag.TAG_BYTE) && tag.getBoolean(CAPSULE);
	}

	private static boolean isSoaked(ItemStack stack) {
		return Liquid.units(stack) == CapsuleItem.CAPACITY;
	}

	private static boolean isLit(ItemStack stack) {
		var tag = stack.getTag();
		return tag != null && tag.contains(LIT, Tag.TAG_BYTE) && tag.getBoolean(LIT);
	}
}
