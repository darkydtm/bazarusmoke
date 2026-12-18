package bazarusmoke.client;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.use.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VaporParticle extends TextureSheetParticle {
	private final SpriteSet sprites;

	private VaporParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
		super(level, x, y, z);
		this.sprites = sprites;
		xd = dx;
		yd = dy + 0.035;
		zd = dz;
		hasPhysics = false;
		friction = 0.96F;
		lifetime = 18 + random.nextInt(9);
		quadSize = 0.12F + random.nextFloat() * 0.08F;
		setSpriteFromAge(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (isAlive()) {
			setSpriteFromAge(sprites);
			setAlpha(1.0F - (float) age / lifetime);
		}
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@SubscribeEvent
	public static void register(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(ModParticles.VAPOR.get(), VaporParticle::provider);
		event.registerSpriteSet(ModParticles.SMOKE.get(), VaporParticle::provider);
		event.registerSpriteSet(ModParticles.BURNT.get(), VaporParticle::provider);
	}

	private static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
		return (type, level, x, y, z, dx, dy, dz) -> new VaporParticle(level, x, y, z, dx, dy, dz, sprites);
	}
}
