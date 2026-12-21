package bazarusmoke.use;

import bazarusmoke.Bazarusmoke;
import com.mojang.brigadier.StringReader;
import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
	private static final DeferredRegister<ParticleType<?>> TYPES =
		DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Bazarusmoke.MOD_ID);

	public static final RegistryObject<ParticleType<Cloud>> VAPOR = TYPES.register("vapor", ModParticles::cloudType);
	public static final RegistryObject<ParticleType<Cloud>> SMOKE = TYPES.register("smoke", ModParticles::cloudType);
	public static final RegistryObject<ParticleType<Cloud>> BURNT = TYPES.register("burnt", ModParticles::cloudType);

	private ModParticles() {}

	public static void register(IEventBus modBus) {
		TYPES.register(modBus);
	}

	private static ParticleType<Cloud> cloudType() {
		return new ParticleType<>(false, Cloud.DESERIALIZER) {
			@Override
			public Codec<Cloud> codec() {
				return Codec.INT.xmap(lifetime -> new Cloud(this, lifetime), Cloud::lifetime);
			}
		};
	}

	public record Cloud(ParticleType<Cloud> getType, int lifetime) implements ParticleOptions {
		private static final Deserializer<Cloud> DESERIALIZER = new Deserializer<>() {
			@Override
			public Cloud fromCommand(ParticleType<Cloud> type, StringReader reader) {
				return new Cloud(type, 35);
			}

			@Override
			public Cloud fromNetwork(ParticleType<Cloud> type, FriendlyByteBuf buffer) {
				return new Cloud(type, buffer.readVarInt());
			}
		};

		public Cloud {
			lifetime = Math.max(1, Math.min(20 * 60, lifetime));
		}

		@Override
		public void writeToNetwork(FriendlyByteBuf buffer) {
			buffer.writeVarInt(lifetime);
		}

		@Override
		public String writeToString() {
			return BuiltInRegistries.PARTICLE_TYPE.getKey(getType).toString();
		}
	}
}
