package io.github.libxposed.example;

import android.content.SharedPreferences;
import android.util.Log;
import android.view.SurfaceControl;
import android.view.View;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.lang.reflect.Field;

import io.github.libxposed.api.XposedModule;

public class ModuleMain extends XposedModule {
    static final String TAG = "SquareOneUI";
    private SharedPreferences prefs;

    private int getCurrentPreset() {
        try {
            if (prefs == null) {
                prefs = getRemotePreferences("square_oneui_prefs");
            }
            if (prefs != null) {
                return prefs.getInt("preset", 0);
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private float getTargetRadius(int preset) {
        return switch (preset) {
            case 0 -> 0f;   // 1. Строгий квадрат (90°)
            case 1 -> 0f;   // 2. Кибер-пружина (0px)
            case 2 -> 24f;  // 3. ColorOS Style
            case 3 -> 16f;  // 4. HyperOS 1.0 Style
            case 4 -> 6f;   // 5. Левитация
            default -> 0f;
        };
    }

    @Override
    public void onPackageReady(@NonNull PackageReadyParam param) {
        if (!param.getPackageName().equals("com.sec.android.app.launcher")) return;
        ClassLoader cl = param.getClassLoader();

        // 1. Железобетонный хук на низкоуровневый SurfaceControl.Transaction.setCornerRadius
        try {
            var txSetRadius = SurfaceControl.Transaction.class.getDeclaredMethod("setCornerRadius", SurfaceControl.class, float.class);
            hook(txSetRadius).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                int p = getCurrentPreset();
                if (p == 0 || p == 1) {
                    return chain.proceed(new Object[]{chain.getArg(0), 0f});
                }
                return chain.proceed();
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceControl.Transaction hook failed", t);
        }

        // 2. Радиус углов + отключение маски обрезки (ClipToOutline) у летящего View
        try {
            var playerImpl = Class.forName("com.honeyspace.transition.anim.floating.PlayerImpl", true, cl);
            var m1 = playerImpl.getDeclaredMethod("setCornerRadius", View.class, float.class);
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
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "PlayerImpl hook failed", t);
        }

        // 3. Радиус углов SurfaceProperties
        try {
            var surfaceProps = Class.forName("com.honeyspace.transition.utils.SurfaceTransaction$SurfaceProperties", true, cl);
            var m2 = surfaceProps.getDeclaredMethod("setCornerRadius", float.class);
            hook(m2).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                float r = getTargetRadius(getCurrentPreset());
                return chain.proceed(new Object[]{r});
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceProperties hook failed", t);
        }

        // 4. Физика движения и кривые Безье (AppOpenAnimationData)
        try {
            var animData = Class.forName("com.honeyspace.sdk.transition.entity.AppOpenAnimationData", true, cl);
            var loadMethod = animData.getDeclaredMethod("load", JSONObject.class);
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
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "AppOpenAnimationData hook failed", t);
        }
    }

    private static void applyPhysicsPreset(Object target, int preset) {
        if (target == null) return;
        try {
            switch (preset) {
                case 0 -> {
                    // 1. СТРОГИЙ КВАДРАТ: рубленая геометрия, 0px везде, без мыла и зума фона
                    setInt(target, "windowPositionDuration", 360);
                    setInt(target, "windowAlphaDuration", 120);
                    setFloat(target, "windowPositionInterpolatorX1", 0.0f);
                    setFloat(target, "windowPositionInterpolatorY1", 1.0f);
                    setFloat(target, "windowPositionInterpolatorX2", 0.0f);
                    setFloat(target, "windowPositionInterpolatorY2", 1.0f);
                    setFloat(target, "wallpaperScale", 1.0f);
                    setFloat(target, "homeScale", 1.0f);
                    setInt(target, "homeTranslation", 0);
                }
                case 1 -> {
                    // 2. Кибер-пружина: взрывной старт + легкий отскок + 0px
                    setInt(target, "windowPositionDuration", 420);
                    setInt(target, "windowAlphaDuration", 180);
                    setFloat(target, "windowPositionInterpolatorX1", 0.14f);
                    setFloat(target, "windowPositionInterpolatorY1", 1.15f);
                    setFloat(target, "windowPositionInterpolatorX2", 0.22f);
                    setFloat(target, "windowPositionInterpolatorY2", 1.0f);
                    setFloat(target, "wallpaperScale", 1.15f);
                    setFloat(target, "homeScale", 0.90f);
                }
                case 2 -> {
                    // 3. ColorOS Style: длинная шелковая доводка и мягкая инерция
                    setInt(target, "windowPositionDuration", 720);
                    setInt(target, "windowAlphaDuration", 280);
                    setFloat(target, "windowPositionInterpolatorX1", 0.25f);
                    setFloat(target, "windowPositionInterpolatorY1", 0.88f);
                    setFloat(target, "windowPositionInterpolatorX2", 0.05f);
                    setFloat(target, "windowPositionInterpolatorY2", 1.0f);
                    setFloat(target, "wallpaperScale", 1.25f);
                    setFloat(target, "homeScale", 0.88f);
                }
                case 3 -> {
                    // 4. HyperOS 1.0 Style: быстрый подхват, мощный зум обоев и упругость
                    setInt(target, "windowPositionDuration", 460);
                    setInt(target, "windowAlphaDuration", 200);
                    setFloat(target, "windowPositionInterpolatorX1", 0.16f);
                    setFloat(target, "windowPositionInterpolatorY1", 1.06f);
                    setFloat(target, "windowPositionInterpolatorX2", 0.12f);
                    setFloat(target, "windowPositionInterpolatorY2", 1.0f);
                    setFloat(target, "wallpaperScale", 1.38f);
                    setFloat(target, "homeScale", 0.83f);
                    setFloat(target, "iconAlphaLowerBound", 0.01f);
                    setFloat(target, "iconAlphaUpperBound", 0.12f);
                }
                case 4 -> {
                    // 5. Левитация: кинематографичное парение + микро-фаска 6px
                    setInt(target, "windowPositionDuration", 780);
                    setInt(target, "wallpaperDuration", 850);
                    setInt(target, "homeDuration", 850);
                    setFloat(target, "windowPositionInterpolatorX1", 0.30f);
                    setFloat(target, "windowPositionInterpolatorY1", 0.82f);
                    setFloat(target, "windowPositionInterpolatorX2", 0.10f);
                    setFloat(target, "windowPositionInterpolatorY2", 1.0f);
                    setFloat(target, "wallpaperScale", 1.32f);
                    setFloat(target, "homeScale", 0.86f);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void setFloat(Object obj, String fieldName, float val) throws Exception {
        Field f = obj.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.setFloat(obj, val);
    }

    private static void setInt(Object obj, String fieldName, int val) throws Exception {
        Field f = obj.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.setInt(obj, val);
    }
}
