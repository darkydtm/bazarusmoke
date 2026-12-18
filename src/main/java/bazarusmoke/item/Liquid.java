package bazarusmoke.item;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;

public record Liquid(ResourceLocation potionId, int nicotine) {
	private static final String LIQUID = "Liquid";
	private static final String POTION = "Potion";
	private static final String NICOTINE = "Nicotine";
	private static final String UNITS = "Units";

	public Liquid {
		if (!validPotion(potionId) || !validNicotine(nicotine)) {
			throw new IllegalArgumentException("Invalid liquid composition");
		}
	}

	public static Optional<Liquid> read(ItemStack stack) {
		CompoundTag root = stack.getTag();
		if (stack.isEmpty() || root == null || !root.contains(LIQUID, Tag.TAG_COMPOUND)) {
			return Optional.empty();
		}
		CompoundTag tag = root.getCompound(LIQUID);
		if (!tag.contains(UNITS, Tag.TAG_INT) || tag.getInt(UNITS) <= 0 || !tag.contains(NICOTINE, Tag.TAG_INT)) {
			return Optional.empty();
		}
		return readComposition(tag, tag.getInt(NICOTINE));
	}

	public static int units(ItemStack stack) {
		return read(stack).isPresent() ? stack.getTag().getCompound(LIQUID).getInt(UNITS) : 0;
	}

	static boolean hasPayload(ItemStack stack) {
		return stack.hasTag() && stack.getTag().contains(LIQUID);
	}

	static boolean fits(ItemStack stack, int capacity) {
		int units = units(stack);
		return units <= capacity && (units > 0 || !hasPayload(stack));
	}

	public static void write(ItemStack stack, Liquid liquid, int units) {
		if (stack.isEmpty() || units <= 0) {
			throw new IllegalArgumentException("Liquid requires a nonempty holder and positive units");
		}
		CompoundTag tag = new CompoundTag();
		tag.putString(POTION, liquid.potionId().toString());
		tag.putInt(NICOTINE, liquid.nicotine());
		tag.putInt(UNITS, units);
		stack.getOrCreateTag().put(LIQUID, tag);
	}

	public static void clear(ItemStack stack) {
		if (!stack.isEmpty()) {
			stack.removeTagKey(LIQUID);
		}
	}

	public static Optional<Liquid> fromPotion(ItemStack stack, int nicotine) {
		if (stack.isEmpty() || !(stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION))) {
			return Optional.empty();
		}
		return readComposition(stack.getTag(), nicotine);
	}

	public Potion resolvePotion() {
		return BuiltInRegistries.POTION.get(potionId);
	}

	private static Optional<Liquid> readComposition(CompoundTag tag, int nicotine) {
		if (tag == null || !tag.contains(POTION, Tag.TAG_STRING) || !validNicotine(nicotine)) {
			return Optional.empty();
		}
		ResourceLocation id = ResourceLocation.tryParse(tag.getString(POTION));
		return validPotion(id) ? Optional.of(new Liquid(id, nicotine)) : Optional.empty();
	}

	private static boolean validPotion(ResourceLocation id) {
		return id != null && ResourceLocation.DEFAULT_NAMESPACE.equals(id.getNamespace())
			&& BuiltInRegistries.POTION.getOptional(id)
				.filter(potion -> potion != Potions.EMPTY && id.equals(BuiltInRegistries.POTION.getKey(potion)))
				.isPresent();
	}

	private static boolean validNicotine(int nicotine) {
		return nicotine >= 0 && nicotine <= 3;
	}
}
