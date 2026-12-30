package io.github.libxposed.example;

import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;

import io.github.libxposed.api.XposedModule;

public class ModuleMain extends XposedModule {
    static final String TAG = "SquareOneUI";

    @Override
    public void onPackageReady(@NonNull PackageReadyParam param) {
        if (!param.getPackageName().equals("com.sec.android.app.launcher")) return;

        ClassLoader cl = param.getClassLoader();

        // 1. Обнуляем скругление летящего View окна (PlayerImpl)
        try {
            var playerImpl = Class.forName("com.honeyspace.transition.anim.floating.PlayerImpl", true, cl);
            var m1 = playerImpl.getDeclaredMethod("setCornerRadius", View.class, float.class);
            
            hook(m1).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object[] args = chain.getArgs();
                args[1] = 0f; // Радиус угла -> 0f (строгий квадрат)
                return chain.proceed(args);
            });
            log(Log.INFO, TAG, "Hooked PlayerImpl.setCornerRadius successfully");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "PlayerImpl hook failed", t);
        }

        // 2. Обнуляем скругление системного SurfaceControl (SurfaceTransaction$SurfaceProperties)
        try {
            var surfaceProps = Class.forName("com.honeyspace.transition.utils.SurfaceTransaction$SurfaceProperties", true, cl);
            var m2 = surfaceProps.getDeclaredMethod("setCornerRadius", float.class);
            
            hook(m2).setPriority(PRIORITY_LOWEST).intercept(chain -> {
                Object[] args = chain.getArgs();
                args[0] = 0f; // Радиус поверхности -> 0f
                return chain.proceed(args);
            });
            log(Log.INFO, TAG, "Hooked SurfaceProperties.setCornerRadius successfully");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "SurfaceProperties hook failed", t);
        }
    }
}
