package bazarusmoke.loot;

import java.util.function.BiFunction;

import bazarusmoke.Bazarusmoke;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

public final class VillageLootModifier extends LootModifier {
	private final ResourceLocation itemId;
	private final Serializer serializer;

	private VillageLootModifier(LootItemCondition[] conditions, ResourceLocation itemId, Serializer serializer) {
		super(conditions);
		this.itemId = itemId;
		this.serializer = serializer;
	}

	public static void register(IEventBus modBus, BiFunction<ResourceLocation, RandomSource, ItemStack> stackFactory) {
		var serializers = DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Bazarusmoke.MOD_ID);
		var serializer = new Serializer(stackFactory);
		serializers.register("village_disposable", () -> serializer.codec);
		serializers.register(modBus);
	}

	@Override
	protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
		generatedLoot.add(serializer.stackFactory.apply(itemId, context.getRandom()));
		return generatedLoot;
	}

	@Override
	public Codec<? extends IGlobalLootModifier> codec() {
		return serializer.codec;
	}

	private static final class Serializer {
		private final BiFunction<ResourceLocation, RandomSource, ItemStack> stackFactory;
		private final Codec<VillageLootModifier> codec = RecordCodecBuilder.create(instance -> codecStart(instance)
			.and(ResourceLocation.CODEC.fieldOf("item").forGetter(modifier -> modifier.itemId))
			.apply(instance, (conditions, itemId) -> new VillageLootModifier(conditions, itemId, this)));

		private Serializer(BiFunction<ResourceLocation, RandomSource, ItemStack> stackFactory) {
			this.stackFactory = stackFactory;
		}
	}
}
