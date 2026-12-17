package net.superkat.explosiveenhancement.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.superkat.explosiveenhancement.api.ExplosionParticleType;
import net.superkat.explosiveenhancement.api.ExplosiveApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static net.superkat.explosiveenhancement.ExplosiveEnhancement.LOGGER;
import static net.superkat.explosiveenhancement.ExplosiveEnhancementClient.CONFIG;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Shadow public abstract ClientLevel getLevel();

    @Inject(method = "handleExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;explosionParticle()Ljava/util/Optional;"))
    public void explosiveenhancement$spawnCustomExplosiveParticles(ClientboundExplodePacket packet, CallbackInfo ci) {
        if (!CONFIG.modEnabled) return;
        if (CONFIG.debugLogs) {
            LOGGER.info("[Explosive Enhancement]: handleExplosion has been called! {}",
                    packet.explosionParticle().isEmpty() ? "(Explosion particles are empty, skipping!)" : "");
        }
        if (packet.explosionParticle().isEmpty()) return;

        Level level = this.getLevel();
        Vec3 pos = packet.center();
        ParticleOptions particle = packet.explosionParticle().get();
        float power = packet.radius();

        ExplosionParticleType explosionParticleType = ExplosiveApi.determineParticleType(level, pos, particle);
        if (explosionParticleType == ExplosionParticleType.WIND || explosionParticleType == ExplosionParticleType.IGNORE) return;

        ExplosiveApi.spawnParticles(level, pos.x(), pos.y(), pos.z(), power, explosionParticleType);
    }


    @WrapOperation(method = "lambda$handleExplosion$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    public void explosiveenhancement$replaceVanillaExplosionParticles(ClientLevel level, ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd, Operation<Void> original) {
        boolean callOriginal = true;

        if (CONFIG.modEnabled) {
            Vec3 pos = new Vec3(x, y, z);
            ExplosionParticleType explosionParticleType = ExplosiveApi.determineParticleType(level, pos, particle);

            // TODO - A better, less repetitive system of checking all of this
            boolean showVanillaParticles =
                    (CONFIG.showDefaultExplosion && explosionParticleType == ExplosionParticleType.NORMAL)
                        || (CONFIG.showDefaultExplosionUnderwater && explosionParticleType == ExplosionParticleType.WATER)
                        || (explosionParticleType == ExplosionParticleType.WIND)
                        || (explosionParticleType == ExplosionParticleType.IGNORE);

            if (!showVanillaParticles) {
                callOriginal = false;
            }
        }

        if (callOriginal) {
            original.call(level, particle, x, y, z, xd, yd, zd);
        }
    }

    @WrapOperation(method = "handleExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;trackExplosionEffects(Lnet/minecraft/world/phys/Vec3;FILnet/minecraft/util/random/WeightedList;)V"))
    public void explosiveenhancement$replaceVanillaSmokeParticles(ClientLevel instance, Vec3 center, float radius, int blockCount, WeightedList<ExplosionParticleInfo> particles, Operation<Void> original, @Local(argsOnly = true) ClientboundExplodePacket packet) {
        boolean callOriginal = true;

        if(CONFIG.modEnabled) {
            if (packet.explosionParticle().isEmpty()) return;
            ExplosionParticleType explosionParticleType = ExplosiveApi.determineParticleType(instance, center, packet.explosionParticle().get());

            boolean showVanillaParticles =
                    (CONFIG.showDefaultSmoke && explosionParticleType == ExplosionParticleType.NORMAL)
                            || (CONFIG.showDefaultSmokeUnderwater && explosionParticleType == ExplosionParticleType.WATER);

            if(!showVanillaParticles) {
                callOriginal = false;
            }
        }

        if(callOriginal) {
            original.call(instance, center, radius, blockCount, particles);
        }
    }
}
