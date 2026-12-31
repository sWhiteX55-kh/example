package io.github.libxposed.example;

import android.content.SharedPreferences;
import android.util.Log;
import android.view.SurfaceControl;
import android.view.View;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

public class ModuleMain extends XposedModule {
    static final String TAG = "SquareOneUI";
    static final String PREFS_GROUP = "square_oneui_prefs";

    private SharedPreferences remotePrefs;
    private volatile int cachedPreset = -1;

    private int getCurrentPreset() {
        if (cachedPreset >= 0) return cachedPreset;
        try {
            if (remotePrefs == null) {
                remotePrefs = getRemotePreferences(PREFS_GROUP);
                if (remotePrefs != null) {
                    remotePrefs.registerOnSharedPreferenceChangeListener((sp, key) -> {
                        if ("preset".equals(key)) {
                            cachedPreset = sp.getInt("preset", 0);
                            log(Log.INFO, TAG, "preset changed -> " + cachedPreset);
                        }
                    });
                }
            }
            cachedPreset = remotePrefs != null ? remotePrefs.getInt("preset", 0) : 0;
            log(Log.INFO, TAG, "getCurrentPreset() initial = " + cachedPreset);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "getRemotePreferences failed", t);
            cachedPreset = 0;
        }
        return cachedPreset;
    }

    private float getTargetRadius(int preset) {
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

        // 预先初始化 prefs，避免首次 hook 时同步阻塞
        getCurrentPreset();

        // 1. SurfaceControl.Transaction.setCornerRadius — 带 fallback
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
                    int p = getCurrentPreset();
                    if (p == 0 || p == 1) {
                        return chain.proceed(new Object[]{chain.getArg(0), 0f});
                    }
                    return chain.proceed();
                });
            } else {
                log(Log.ERROR, TAG, "SurfaceControl.Transaction.setCornerRadius not found");
            }
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceControl.Transaction hook failed", t);
        }

        // 2. PlayerImpl
        try {
            Class<?> playerImpl = Class.forName(
                    "com.honeyspace.transition.anim.floating.PlayerImpl", true, cl);
            Method m1 = playerImpl.getDeclaredMethod("setCornerRadius", View.class, float.class);
            hook(m1).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                int p = getCurrentPreset();
                float r = getTargetRadius(p);
                View v = (View) chain.getArg(0);
                if (v != null && (p == 0 || p == 1)) {
                    v.setClipToOutline(false);
                    v.setOutlineProvider(null);
                }
                return chain.proceed(new Object[]{v, r});
            });
        } catch (ClassNotFoundException t) {
            log(Log.ERROR, TAG, "PlayerImpl class not found on One UI 9", t);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "PlayerImpl hook failed", t);
        }

        // 3. SurfaceProperties
        try {
            Class<?> surfaceProps = Class.forName(
                    "com.honeyspace.transition.utils.SurfaceTransaction$SurfaceProperties", true, cl);
            Method m2 = surfaceProps.getDeclaredMethod("setCornerRadius", float.class);
            hook(m2).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                float r = getTargetRadius(getCurrentPreset());
                return chain.proceed(new Object[]{r});
            });
        } catch (ClassNotFoundException t) {
            log(Log.ERROR, TAG, "SurfaceProperties class not found on One UI 9", t);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceProperties hook failed", t);
        }

        // 4. AppOpenAnimationData
        try {
            Class<?> animData = Class.forName(
                    "com.honeyspace.sdk.transition.entity.AppOpenAnimationData", true, cl);
            Method loadMethod = animData.getDeclaredMethod("load", JSONObject.class);
            hook(loadMethod).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object res = chain.proceed();
                applyPhysicsPreset(chain.getThisObject(), getCurrentPreset());
                return res;
            });
            var ctor = animData.getDeclaredConstructor();
            hook(ctor).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object res = chain.proceed();
                applyPhysicsPreset(chain.getThisObject(), getCurrentPreset());
                return res;
            });
        } catch (ClassNotFoundException t) {
            log(Log.ERROR, TAG, "AppOpenAnimationData class not found on One UI 9", t);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "AppOpenAnimationData hook failed", t);
        }
    }

    private static void applyPhysicsPreset(Object target, int preset) {
        if (target == null) return;
        switch (preset) {
            case 0 -> {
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
            case 1 -> {
                safeSetInt(target, "windowPositionDuration", 420);
                safeSetInt(target, "windowAlphaDuration", 180);
                safeSetFloat(target, "windowPositionInterpolatorX1", 0.14f);
                safeSetFloat(target, "windowPositionInterpolatorY1", 1.15f);
                safeSetFloat(target, "windowPositionInterpolatorX2", 0.22f);
                safeSetFloat(target, "windowPositionInterpolatorY2", 1.0f);
                safeSetFloat(target, "wallpaperScale", 1.15f);
                safeSetFloat(target, "homeScale", 0.90f);
            }
            case 2 -> {
                safeSetInt(target, "windowPositionDuration", 720);
                safeSetInt(target, "windowAlphaDuration", 280);
                safeSetFloat(target, "windowPositionInterpolatorX1", 0.25f);
                safeSetFloat(target, "windowPositionInterpolatorY1", 0.88f);
                safeSetFloat(target, "windowPositionInterpolatorX2", 0.05f);
                safeSetFloat(target, "windowPositionInterpolatorY2", 1.0f);
                safeSetFloat(target, "wallpaperScale", 1.25f);
                safeSetFloat(target, "homeScale", 0.88f);
            }
            case 3 -> {
                safeSetInt(target, "windowPositionDuration", 460);
                safeSetInt(target, "windowAlphaDuration", 200);
                safeSetFloat(target, "windowPositionInterpolatorX1", 0.16f);
                safeSetFloat(target, "windowPositionInterpolatorY1", 1.06f);
                safeSetFloat(target, "windowPositionInterpolatorX2", 0.12f);
                safeSetFloat(target, "windowPositionInterpolatorY2", 1.0f);
                safeSetFloat(target, "wallpaperScale", 1.38f);
                safeSetFloat(target, "homeScale", 0.83f);
                safeSetFloat(target, "iconAlphaLowerBound", 0.01f);
                safeSetFloat(target, "iconAlphaUpperBound", 0.12f);
            }
            case 4 -> {
                safeSetInt(target, "windowPositionDuration", 780);
                safeSetInt(target, "wallpaperDuration", 850);
                safeSetInt(target, "homeDuration", 850);
                safeSetFloat(target, "windowPositionInterpolatorX1", 0.30f);
                safeSetFloat(target, "windowPositionInterpolatorY1", 0.82f);
                safeSetFloat(target, "windowPositionInterpolatorX2", 0.10f);
                safeSetFloat(target, "windowPositionInterpolatorY2", 1.0f);
                safeSetFloat(target, "wallpaperScale", 1.32f);
                safeSetFloat(target, "homeScale", 0.86f);
            }
        }
    }

    private static void safeSetFloat(Object obj, String fieldName, float val) {
        try {
            Field f = obj.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.setFloat(obj, val);
        } catch (NoSuchFieldException e) {
            log(Log.WARN, TAG, "field not found: " + fieldName + " in " + obj.getClass().getName());
        } catch (Throwable t) {
            log(Log.WARN, TAG, "setFloat failed: " + fieldName, t);
        }
    }

    private static void safeSetInt(Object obj, String fieldName, int val) {
        try {
            Field f = obj.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.setInt(obj, val);
        } catch (NoSuchFieldException e) {
            log(Log.WARN, TAG, "field not found: " + fieldName + " in " + obj.getClass().getName());
        } catch (Throwable t) {
            log(Log.WARN, TAG, "setInt failed: " + fieldName, t);
        }
    }
}
