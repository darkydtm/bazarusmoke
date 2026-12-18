package bazarusmoke.use;

import bazarusmoke.Bazarusmoke;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
	private static final DeferredRegister<ParticleType<?>> TYPES =
		DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Bazarusmoke.MOD_ID);

	public static final RegistryObject<SimpleParticleType> VAPOR = TYPES.register("vapor", () -> new SimpleParticleType(false));
	public static final RegistryObject<SimpleParticleType> SMOKE = TYPES.register("smoke", () -> new SimpleParticleType(false));
	public static final RegistryObject<SimpleParticleType> BURNT = TYPES.register("burnt", () -> new SimpleParticleType(false));

	private ModParticles() {
	}

	public static void register(IEventBus modBus) {
		TYPES.register(modBus);
	}
}
