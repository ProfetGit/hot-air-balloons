package io.github.profetgit.hotairballoons.client;

import io.github.profetgit.hotairballoons.ModContent;
import io.github.profetgit.hotairballoons.entity.BasketShape;
import io.github.profetgit.hotairballoons.entity.HotAirBalloon;
import io.github.profetgit.hotairballoons.entity.Wind;
import io.github.profetgit.hotairballoons.net.BalloonInput;
import io.github.profetgit.hotairballoons.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Client entry: renderer, model layer, particles, sounds and the pilot's keys. */
public final class HotAirBalloonsClient {
    /** Test driver override for the pilot's keys; null = the real keyboard. */
    public static @Nullable Input testInput;
    private static @Nullable BalloonInput sent;
    private static int sinceSent;

    private HotAirBalloonsClient() {}

    /** Loader-neutral client setup; the platform's client entry registers the renderer, layers, particle, HUD and key tick. */
    public static void init() {
        HotAirBalloon.clientTick = b -> {
            BalloonSounds.tick(b);
            spawnWindLines(b);
        };
        HotAirBalloon.localInput = HotAirBalloonsClient::keys;
        HotAirBalloon.localPlayer = () -> Minecraft.getInstance().player;
    }

    /** Reached only when vanilla found nothing to use: a click that points at a balloon's envelope acts like a click on its basket. */
    public static net.minecraft.world.InteractionResult envelopeClick(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level level,
                                                                       net.minecraft.world.InteractionHand hand) {
        if (!level.isClientSide() || player != Minecraft.getInstance().player || player.isSpectator() || !Net.canSend.test(io.github.profetgit.hotairballoons.net.BalloonClick.TYPE)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(io.github.profetgit.hotairballoons.net.BalloonClick.REACH));
        net.minecraft.world.phys.HitResult hit = Minecraft.getInstance().hitResult;
        double wall = hit != null && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getLocation().distanceToSqr(eye) : Double.MAX_VALUE;
        HotAirBalloon best = null;
        double bestD = wall;
        for (HotAirBalloon b : level.getEntitiesOfClass(HotAirBalloon.class, player.getBoundingBox().inflate(12))) {
            if (player.getVehicle() == b || BasketShape.inside(player.position(), b.position(), b.getYRot())) continue;
            var at = b.envelopeBox().clip(eye, end);
            if (at.isPresent() && at.get().distanceToSqr(eye) < bestD) {
                best = b;
                bestD = at.get().distanceToSqr(eye);
            }
        }
        if (best == null) return net.minecraft.world.InteractionResult.PASS;
        Net.send.accept(new io.github.profetgit.hotairballoons.net.BalloonClick(best.getId(), hand == net.minecraft.world.InteractionHand.OFF_HAND));
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    private static final double MIN_WIND = 0.004;

    private static void spawnWindLines(HotAirBalloon b) {
        Minecraft mc = Minecraft.getInstance();
        ParticleStatus status = mc.options.particles().get();
        if (status == ParticleStatus.MINIMAL || b.onGround() || !(b.level() instanceof ClientLevel level)) return;
        if (level.getGameTime() % 20 == 0) WindLineParticle.purge(level);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, b.getBlockX(), b.getBlockZ());
        if (b.getY() - ground < 2.0) return;
        if (mc.player == null || (mc.player.getVehicle() != b && !BasketShape.inside(mc.player.position(), b.position(), b.getYRot()))) return;
        RandomSource rnd = b.getRandom();
        double share = status == ParticleStatus.DECREASED ? 0.4 : 1.0;
        boolean piloted = mc.player != null && mc.player.getVehicle() == b;

        Vec3 wind = b.wind();
        double speed = wind.horizontalDistance();
        if (speed >= MIN_WIND) {
            // Up to 2: a gust blows harder than the plain top wind, and the wisps grow and multiply with it.
            //? if <26.4 {
            float s = (float) Mth.clamp(speed / Wind.MAX_SPEED, 0.0, 2.0);
            //?} else {
            /*float s = (float) Math.clamp(speed / Wind.MAX_SPEED, 0.0, 2.0);
            *///?}
            for (int n = count(Mth.lerp(s, 0.08F, 0.3F) * share, rnd); n > 0; n--) {
                boolean basket = rnd.nextDouble() < (piloted ? 0.75 : 0.15);
                Vec3 at = basket ? basketStart(wind, speed, rnd) : envelopeStart(wind, speed, rnd);
                WindLineParticle.spawn(level, b, 0, at, Mth.lerp(s, 0.45F, 0.9F));
            }
        }
        for (int row = 1; row <= 2; row++) {
            Vec3 w = b.windAt(row);
            double sp = w.horizontalDistance();
            if (sp < MIN_WIND) continue;
            float s = windFraction(sp);
            for (int n = count(Mth.lerp(s, 0.04F, 0.15F) * share, rnd); n > 0; n--) {
                double theta = rnd.nextDouble() * Math.PI * 2;
                double r = 4.0 + rnd.nextDouble() * 10.0;
                double dy = HotAirBalloon.LADDER[row] + (rnd.nextDouble() * 4.0 - 2.0);
                double ox = r * Math.cos(theta);
                double oz = r * Math.sin(theta);
                if (row == 1 && b.getY() + dy - level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                    Mth.floor(b.getX() + ox), Mth.floor(b.getZ() + oz)) < 1.0) continue;
                WindLineParticle.spawn(level, b, HotAirBalloon.LADDER[row], new Vec3(ox, dy, oz), Mth.lerp(s, 0.9F, 1.4F));
            }
        }
    }

    private static float windFraction(double speed) {
        //? if <26.4 {
        return (float) Mth.clamp(speed / Wind.MAX_SPEED, 0.0, 1.0);
        //?} else {
        /*return (float) Math.clamp(speed / Wind.MAX_SPEED, 0.0, 1.0);
        *///?}
    }

    private static int count(double rate, RandomSource rnd) {
        int n = (int) rate;
        return rnd.nextDouble() < rate - n ? n + 1 : n;
    }

    /** Eye-level start upwind of the basket, off to one side so the line passes the camera without cutting the basket. */
    private static Vec3 basketStart(Vec3 wind, double speed, RandomSource rnd) {
        double dx = wind.x / speed, dz = wind.z / speed;
        double a = -2.0 - rnd.nextDouble() * 5.0;
        double side = (1.8 + rnd.nextDouble() * 5.2) * (rnd.nextBoolean() ? 1 : -1);
        return new Vec3(dx * a - dz * side, -1.0 + rnd.nextDouble() * 5.0, dz * a + dx * side);
    }

    /** Start around the envelope, on its upwind half. */
    private static Vec3 envelopeStart(Vec3 wind, double speed, RandomSource rnd) {
        double dx = wind.x / speed, dz = wind.z / speed;
        double theta = rnd.nextDouble() * Math.PI * 2;
        double r = 3.6 + rnd.nextDouble() * 3.4;
        double ox = r * Math.cos(theta), oz = r * Math.sin(theta);
        if (ox * dx + oz * dz > 0) {
            ox = -ox;
            oz = -oz;
        }
        return new Vec3(ox, 4.0 + rnd.nextDouble() * 8.0, oz);
    }

    private static Input keys() {
        if (testInput != null) return testInput;
        var p = Minecraft.getInstance().player;
        //? if >=1.21.2 {
        return p == null ? Input.EMPTY : p.input.keyPresses;
        //?} else {
        /*var in = p == null ? null : p.input;
        return in == null ? Input.EMPTY : new Input(in.up, in.down, in.left, in.right, in.jumping, in.shiftKeyDown,
            Minecraft.getInstance().options.keySprint.isDown());
        *///?}
    }

    /** End of every client tick. */
    public static void sendKeys(Minecraft mc) {
        if (mc.player == null || !(mc.player.getVehicle() instanceof HotAirBalloon b) || b.getControllingPassenger() != mc.player) {
            sent = null;
            return;
        }
        Input k = keys();
        BalloonInput now = new BalloonInput(k.jump(), k.sprint());
        if (now.equals(sent) && ++sinceSent < 20) return;
        if (!Net.canSend.test(BalloonInput.TYPE)) return;
        Net.send.accept(now);
        sent = now;
        sinceSent = 0;
    }
}
