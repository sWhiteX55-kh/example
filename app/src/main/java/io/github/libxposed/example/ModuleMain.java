package io.github.libxposed.example;

import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

public class ModuleMain extends XposedModule {
    static final String TAG = "SquareOneUI";

    @Override
    public void onPackageReady(@NonNull PackageReadyParam param) {
        if (!param.getPackageName().equals("com.sec.android.app.launcher")) return;
        ClassLoader cl = param.getClassLoader();

        // 1. UpdateInfo.getCornerRadius() -> 0f (главный источник радиуса по декомпилу MT)
        try {
            Class<?> updateInfo = Class.forName(
                    "com.honeyspace.transition.anim.floating.utils.UpdateInfo", true, cl);
            Method getRadius = updateInfo.getDeclaredMethod("getCornerRadius");
            hook(getRadius).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object orig = chain.proceed();
                return 0f;
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "UpdateInfo.getCornerRadius hook failed", t);
        }

        // 2. SurfaceProperties.setCornerRadius(float) -> 0f
        try {
            Class<?> surfaceProps = Class.forName(
                    "com.honeyspace.transition.utils.SurfaceTransaction$SurfaceProperties", true, cl);
            Method m = surfaceProps.getDeclaredMethod("setCornerRadius", float.class);
            hook(m).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                return chain.proceed(new Object[]{0f});
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceProperties hook failed", t);
        }

        // 3. PlayerImpl.setCornerRadius(View, float) -> 0f (без null-провайдера)
        try {
            Class<?> playerImpl = Class.forName(
                    "com.honeyspace.transition.anim.floating.PlayerImpl", true, cl);
            Method m = playerImpl.getDeclaredMethod("setCornerRadius", View.class, float.class);
            hook(m).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                return chain.proceed(new Object[]{chain.getArg(0), 0f});
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "PlayerImpl hook failed", t);
        }

        // 4. AppOpenAnimationData: жёсткий квадрат без зума и плавности
        try {
            Class<?> animData = Class.forName(
                    "com.honeyspace.sdk.transition.entity.AppOpenAnimationData", true, cl);
            Method loadMethod = animData.getDeclaredMethod("load", JSONObject.class);
            hook(loadMethod).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object res = chain.proceed();
                applySquare(chain.getThisObject());
                return res;
            });
            var ctor = animData.getDeclaredConstructor();
            hook(ctor).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object res = chain.proceed();
                applySquare(chain.getThisObject());
                return res;
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "AppOpenAnimationData hook failed", t);
        }
    }

    private void applySquare(Object target) {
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
        } catch (Throwable ignored) {}
    }

    private void safeSetInt(Object obj, String fieldName, int val) {
        try {
            Field f = obj.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.setInt(obj, val);
        } catch (Throwable ignored) {}
    }
}
