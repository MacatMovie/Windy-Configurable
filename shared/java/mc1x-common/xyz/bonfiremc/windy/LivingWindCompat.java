package xyz.bonfiremc.windy;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import xyz.bonfiremc.windy.particle.WindParticle;

import java.lang.reflect.Method;

/** Optional, reflection-only bridge so Windy keeps no hard dependency on Living Wind. */
public final class LivingWindCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean attempted;
    private static boolean available;
    private static Method hasWindState;
    private static Method localStrength;
    private static Method directionDegrees;

    private static boolean clientApiResolveFailureLogged;
    private static boolean particleApiFailureLogged;
    private static boolean hasWindStateFailureLogged;
    private static boolean strengthFailureLogged;
    private static boolean directionFailureLogged;

    private LivingWindCompat() {}

    private static void resolve() {
        if (attempted) return;
        attempted = true;

        // Living Wind is optional. A missing class means the mod is simply not installed and
        // should stay completely silent. If the class exists but the expected API cannot be
        // bound, log that once because otherwise the integration would fail invisibly.
        try {
            Class<?> api = Class.forName("com.macatmovie.livingwind.api.ClientWindApi");
            hasWindState = api.getMethod("hasWindState");
            localStrength = api.getMethod("localStrength");
            directionDegrees = api.getMethod("directionDegrees");
            available = true;
        } catch (ClassNotFoundException ignored) {
            available = false;
            return;
        } catch (Throwable error) {
            available = false;
            if (!clientApiResolveFailureLogged) {
                clientApiResolveFailureLogged = true;
                LOGGER.warn("Living Wind was detected, but Windy could not bind its client wind API. Living Wind integration will remain disabled.", error);
            }
            return;
        }

        // ParticleWindApi is helpful but not required for the visual bridge. Keep the main
        // integration active if this optional registration changes in another Living Wind build.
        try {
            Class<?> particleApi = Class.forName("com.macatmovie.livingwind.api.ParticleWindApi");
            particleApi.getMethod("registerImmuneParticleClass", Class.class).invoke(null, WindParticle.class);
        } catch (Throwable error) {
            if (!particleApiFailureLogged) {
                particleApiFailureLogged = true;
                LOGGER.warn("Windy connected to Living Wind, but could not register its particle class as Living Wind-managed. Wind direction integration will continue.", error);
            }
        }
    }

    /** True when a compatible Living Wind client API is installed, regardless of Windy's toggle. */
    public static boolean isInstalled() {
        resolve();
        return available;
    }

    /** True when Living Wind currently has a synchronized direction we can use for rendering. */
    public static boolean hasWindState() {
        resolve();
        if (!available) return false;
        try {
            return Boolean.TRUE.equals(hasWindState.invoke(null));
        } catch (Throwable error) {
            if (!hasWindStateFailureLogged) {
                hasWindStateFailureLogged = true;
                LOGGER.warn("Windy could not read Living Wind's synchronized wind state. Falling back to standalone Windy behavior.", error);
            }
            return false;
        }
    }

    public static boolean isActive() {
        // Resolve even when the visual integration toggle is off so Windy can register its
        // custom particle class as self-managed and avoid Living Wind's generic particle push.
        return WindyConfig.get().livingWind.enabled && hasWindState();
    }

    public static float strength() {
        if (!isActive()) return 0.0f;
        try {
            return ((Number) localStrength.invoke(null)).floatValue();
        } catch (Throwable error) {
            if (!strengthFailureLogged) {
                strengthFailureLogged = true;
                LOGGER.warn("Windy could not read Living Wind's local wind strength. Using zero strength for this integration.", error);
            }
            return 0.0f;
        }
    }

    public static float directionDegrees() {
        if (!isActive()) return 0.0f;
        try {
            return ((Number) directionDegrees.invoke(null)).floatValue();
        } catch (Throwable error) {
            if (!directionFailureLogged) {
                directionFailureLogged = true;
                LOGGER.warn("Windy could not read Living Wind's wind direction. Using the fallback direction for this integration.", error);
            }
            return 0.0f;
        }
    }

    public static double spawnRateMultiplier(float strength) {
        WindyConfig.LivingWindIntegration cfg = WindyConfig.get().livingWind;
        if (strength < cfg.minimumStrength) return 0.0D;
        // Around strength 0.5 the density matches classic Windy. Stronger air naturally produces more streaks.
        return Math.max(0.0D, Math.min(4.0D, (strength / 0.5D) * cfg.densityMultiplier));
    }

    public static boolean useStrongParticle(float strength) {
        return strength >= WindyConfig.get().livingWind.strongParticleThreshold;
    }

    /** Fixed visual travel speed: Living Wind chooses direction/density, not Windy's streak speed. */
    public static double velocityX(boolean strong) {
        double radians = Math.toRadians(directionDegrees());
        double speed = strong ? 0.10D : 0.055D;
        return -Math.sin(radians) * speed;
    }

    public static double velocityZ(boolean strong) {
        double radians = Math.toRadians(directionDegrees());
        double speed = strong ? 0.10D : 0.055D;
        return Math.cos(radians) * speed;
    }
}
