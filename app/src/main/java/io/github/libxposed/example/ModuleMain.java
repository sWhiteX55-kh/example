package io.github.libxposed.example;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.util.Log;
import android.view.SurfaceControl;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

public class ModuleMain extends XposedModule {
    static final String TAG = "SquareOneUI";
    static final String PREFS_GROUP = "square_oneui_prefs";

    // ПРИНУДИТЕЛЬНО 0 ДЛЯ ПРОВЕРКИ. Потом вернём пресеты.
    private static final boolean FORCE_SQUARE = true;

    private SharedPreferences remotePrefs;
    private volatile int cachedPreset = 0;

    private int getCurrentPreset() {
        if (FORCE_SQUARE) return 0;
        if (cachedPreset >= 0) return cachedPreset;
        try {
            if (remotePrefs == null) {
                remotePrefs = getRemotePreferences(PREFS_GROUP);
            }
            cachedPreset = remotePrefs != null ? remotePrefs.getInt("preset", 0) : 0;
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "getRemotePreferences failed", t);
            cachedPreset = 0;
        }
        return cachedPreset;
    }

    private float getTargetRadius(int preset) {
        if (FORCE_SQUARE) return 0f;
        return switch (preset) {
            case 0, 1 -> 0f;
            case 2 -> 24f;
            case 3 -> 16f;
            case 4 -> 6f;
            default -> 0f;
        };
    }

    @Override
    public void onPackageReady(@NonNull PackageReadyParam param) {
        if (!param.getPackageName().equals("com.sec.android.app.launcher")) return;
        ClassLoader cl = param.getClassLoader();

        // 1. SurfaceControl.Transaction.setCornerRadius
        try {
            Method txSetRadius = null;
            try {
                txSetRadius = SurfaceControl.Transaction.class
                        .getDeclaredMethod("setCornerRadius", SurfaceControl.class, float.class);
            } catch (NoSuchMethodException e) {
                for (Method m : SurfaceControl.Transaction.class.getDeclaredMethods()) {
                    if (m.getName().equals("setCornerRadius") && m.getParameterCount() == 2) {
                        txSetRadius = m;
                        break;
                    }
                }
            }
            if (txSetRadius != null) {
                hook(txSetRadius).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                    return chain.proceed(new Object[]{chain.getArg(0), 0f});
                });
            }
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceControl hook failed", t);
        }

        // 2. PlayerImpl.setCornerRadius(View, float)
        try {
            Class<?> playerImpl = Class.forName(
                    "com.honeyspace.transition.anim.floating.PlayerImpl", true, cl);
            Method m1 = playerImpl.getDeclaredMethod("setCornerRadius", View.class, float.class);
            hook(m1).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                View v = (View) chain.getArg(0);
                if (v != null) {
                    v.setClipToOutline(false);
                    v.setOutlineProvider(null);
                }
                return chain.proceed(new Object[]{v, 0f});
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "PlayerImpl hook failed", t);
        }

        // 3. SurfaceProperties.setCornerRadius(float)
        try {
            Class<?> surfaceProps = Class.forName(
                    "com.honeyspace.transition.utils.SurfaceTransaction$SurfaceProperties", true, cl);
            Method m2 = surfaceProps.getDeclaredMethod("setCornerRadius", float.class);
            hook(m2).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                return chain.proceed(new Object[]{0f});
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceProperties hook failed", t);
        }

        // 4. UpdateInfo.getCornerRadius() -> 0f (One UI 9)
        try {
            Class<?> updateInfo = Class.forName(
                    "com.honeyspace.transition.anim.floating.utils.UpdateInfo", true, cl);
            Method getRadius = updateInfo.getDeclaredMethod("getCornerRadius");
            hook(getRadius).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                return 0f;
            });
        } catch (Throwable t) {
            log(Log.WARN, TAG, "UpdateInfo.getCornerRadius hook failed", t);
        }

        // 5. Outline.setRoundRect(...) -> 0f (страховка, если режет через Outline)
        try {
            Method setRoundRect = Outline.class.getDeclaredMethod(
                    "setRoundRect", int.class, int.class, int.class, int.class, float.class);
            hook(setRoundRect).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                return chain.proceed(new Object[]{
                        chain.getArg(0), chain.getArg(1), chain.getArg(2), chain.getArg(3), 0f
                });
            });
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Outline.setRoundRect hook failed", t);
        }

        // 6. AppOpenAnimationData — оставляем, но ставим поля для 0-пресета
        try {
            Class<?> animData = Class.forName(
                    "com.honeyspace.sdk.transition.entity.AppOpenAnimationData", true, cl);
            Method loadMethod = animData.getDeclaredMethod("load", JSONObject.class);
            hook(loadMethod).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object res = chain.proceed();
                applySquarePreset(chain.getThisObject());
                return res;
            });
            var ctor = animData.getDeclaredConstructor();
            hook(ctor).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object res = chain.proceed();
                applySquarePreset(chain.getThisObject());
                return res;
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "AppOpenAnimationData hook failed", t);
        }
    }

    private void applySquarePreset(Object target) {
        if (target == null) return;
        safeSetInt(target, "windowPositionDuration", 360);
        safeSetInt(target, "windowAlphaDuration", 120);
        safeSetFloat(target, "windowPositionInterpolatorX1", 0.0f);
        safeSetFloat(target, "windowPositionInterpolatorY1", 1.0f);
        safeSetFloat(target, "windowPositionInterpolatorX2", 0.0f);
        safeSetFloat(target, "windowPositionInterpolatorY2", 1.0f);
        safeSetFloat(target, "wallpaperScale", 1.0f);
        safeSetFloat(target, "homeScale", 1.0f);
        safeSetInt(target, "homeTranslation", 0);
    }

    private void safeSetFloat(Object obj, String fieldName, float val) {
        try {
            Field f = obj.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.setFloat(obj, val);
        } catch (Throwable t) {
            // тихо, без logcat
        }
    }

    private void safeSetInt(Object obj, String fieldName, int val) {
        try {
            Field f = obj.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.setInt(obj, val);
        } catch (Throwable t) {
            // тихо
        }
    }
}
