package io.github.profetgit.hotairballoons.platform.neoforge;

//? if neoforge && >=26.4 {
/*import io.github.profetgit.hotairballoons.HotAirBalloons;
import io.github.profetgit.hotairballoons.client.BalloonHud;
import io.github.profetgit.hotairballoons.client.BalloonRenderer;
import io.github.profetgit.hotairballoons.client.WindLineParticle;
import io.github.profetgit.hotairballoons.entity.HotAirBalloon;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/^* 26.4 moved entity renderers and particle providers into client registries (NeoForge fills them through these registers) and renamed GUI layers to HUD layers. ^/
final class ClientRenderRegistration {
    private ClientRenderRegistration() {
    }

    static void register(IEventBus modBus) {
        DeferredHolder<EntityType<?>, EntityType<HotAirBalloon>> balloon = DeferredHolder.create(Registries.ENTITY_TYPE, HotAirBalloons.id("hot_air_balloon"));
        DeferredHolder<ParticleType<?>, SimpleParticleType> windLine = DeferredHolder.create(Registries.PARTICLE_TYPE, HotAirBalloons.id("wind_line"));
        var renderers = DependentDeferredRegister.createEntityRenderers(HotAirBalloons.ID);
        renderers.registerRenderer(balloon, BalloonRenderer::new);
        renderers.register(modBus);
        var particles = DependentDeferredRegister.createParticleProviders(HotAirBalloons.ID);
        particles.registerSpriteRegistration(windLine, WindLineParticle.Provider::new);
        particles.register(modBus);
        modBus.addListener(RegisterHudLayersEvent.class,
            event -> event.registerAbove(VanillaHudLayers.HOTBAR, HotAirBalloons.id("gauges"), g -> BalloonHud.draw(g, null)));
    }
}
*///?}
//? if neoforge && <26.4 {
/*import io.github.profetgit.hotairballoons.HotAirBalloons;
import io.github.profetgit.hotairballoons.ModContent;
import io.github.profetgit.hotairballoons.client.BalloonHud;
import io.github.profetgit.hotairballoons.client.BalloonRenderer;
import io.github.profetgit.hotairballoons.client.WindLineParticle;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

final class ClientRenderRegistration {
    private ClientRenderRegistration() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            event -> event.registerEntityRenderer(ModContent.BALLOON, BalloonRenderer::new));
        modBus.addListener(RegisterParticleProvidersEvent.class,
            event -> event.registerSpriteSet(ModContent.WIND_LINE, WindLineParticle.Provider::new));
        modBus.addListener(RegisterGuiLayersEvent.class,
            event -> event.registerAbove(VanillaGuiLayers.HOTBAR, HotAirBalloons.id("gauges"), BalloonHud::draw));
    }
}
*///?}
