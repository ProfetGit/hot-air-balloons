package io.github.profetgit.hotairballoons.client;

import io.github.profetgit.hotairballoons.entity.HotAirBalloon;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Burner whoosh and roar plus wind, played locally on every client from the balloon's synced state. */
public final class BalloonSounds {
    private static final Map<HotAirBalloon, State> STATES = new WeakHashMap<>();

    private BalloonSounds() {}

    private static final class State {
        boolean burning;
        @Nullable Roar roar;
        @Nullable Gale gale;
        double wind;
        int gustQuiet;
    }

    public static void tick(HotAirBalloon b) {
        Minecraft mc = Minecraft.getInstance();
        State s = STATES.computeIfAbsent(b, k -> {
            State n = new State();
            n.burning = k.burnerLit();
            n.wind = k.wind().horizontalDistance();
            return n;
        });

        boolean burning = b.burnerLit();
        if (burning && !s.burning) {
            b.level().playLocalSound(b.getX(), b.getY() + 2.5, b.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 1.2F, 0.55F, false);
        }
        s.burning = burning;
        if (burning && (s.roar == null || s.roar.isStopped())) {
            s.roar = new Roar(b);
            mc.getSoundManager().play(s.roar);
        }

        double wind = b.onGround() ? 0 : b.wind().horizontalDistance();
        if (s.gustQuiet > 0) s.gustQuiet--;
        if (wind > 0.04 && wind - s.wind > 0.02 && s.gustQuiet == 0) {
            b.level().playLocalSound(b.getX(), b.getY() + 4, b.getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.NEUTRAL, 1.2F, 0.6F, false);
            s.gustQuiet = 200;
        }
        s.wind += (wind - s.wind) * 0.05;
        if (wind > Gale.FROM && (s.gale == null || s.gale.isStopped())) {
            s.gale = new Gale(b);
            mc.getSoundManager().play(s.gale);
        }
    }

    /** Looping burner roar bound to the balloon, fading over about four ticks. */
    private static final class Roar extends AbstractTickableSoundInstance {
        private static final float MAX = 0.8F;
        private final HotAirBalloon balloon;

        Roar(HotAirBalloon balloon) {
            super(SoundEvents.FIRE_AMBIENT, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.balloon = balloon;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = 0.55F;
            place();
        }

        private void place() {
            this.x = balloon.getX();
            this.y = balloon.getY() + 2.6;
            this.z = balloon.getZ();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (balloon.isRemoved()) {
                stop();
                return;
            }
            place();
            float step = MAX / 4.0F;
            //? if <26.4 {
            volume = Mth.clamp(volume + (balloon.burnerLit() ? step : -step), 0.0F, MAX);
            //?} else {
            /*volume = Math.clamp(volume + (balloon.burnerLit() ? step : -step), 0.0F, MAX);
            *///?}
            if (volume <= 0.0F && !balloon.burnerLit()) stop();
        }
    }

    /** Rushing air in strong wind (gusts up high), louder with the wind; fades out when it drops. */
    private static final class Gale extends AbstractTickableSoundInstance {
        static final double FROM = 0.03, FULL = 0.22;
        private static final float MAX = 0.7F;
        private final HotAirBalloon balloon;

        Gale(HotAirBalloon balloon) {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.balloon = balloon;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = 0.6F;
            place();
        }

        private void place() {
            this.x = balloon.getX();
            this.y = balloon.getY() + 4;
            this.z = balloon.getZ();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (balloon.isRemoved()) {
                stop();
                return;
            }
            place();
            double w = balloon.onGround() ? 0 : balloon.wind().horizontalDistance();
            //? if <26.4 {
            float want = MAX * (float) Mth.clamp((w - FROM) / (FULL - FROM), 0.0, 1.0);
            //?} else {
            /*float want = MAX * (float) Math.clamp((w - FROM) / (FULL - FROM), 0.0, 1.0);
            *///?}
            volume += (want - volume) * 0.05F;
            pitch = 0.5F + 0.3F * volume / MAX;
            if (volume < 0.005F && want == 0) stop();
        }
    }
}
