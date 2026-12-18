package bazarusmoke.block;

import java.util.function.Supplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

public final class TobaccoCropBlock extends CropBlock {
	private final Supplier<? extends Item> seedItem;

	public TobaccoCropBlock(Supplier<? extends Item> seedItem, Properties properties) {
		super(properties);
		this.seedItem = seedItem;
	}

	@Override
	protected ItemLike getBaseSeedId() {
		return seedItem.get();
	}
}
