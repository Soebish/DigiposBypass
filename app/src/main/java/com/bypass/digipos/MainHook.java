package com.bypass.digipos;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class MainHook implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.telkomsel.digipos.dsirevamp.telco";
    private boolean isHooked = false;

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        
        XposedBridge.log("=== Digipos Bypass Active ===");
        
        // Hook semua ClassLoader untuk menangkap kelas DialogSingleButtonFragment saat dimuat
        XposedBridge.hookAllMethods(ClassLoader.class, "loadClass", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (param.getThrowable() != null) return;
                if (param.args.length == 0 || !(param.args[0] instanceof String)) return;
                
                String className = (String) param.args[0];
                if (className != null && className.contains("DialogSingleButton") && !isHooked) {
                    Class<?> clazz = (Class<?>) param.getResult();
                    if (clazz != null) {
                        isHooked = true;
                        XposedBridge.log("Menemukan class target: " + className);
                        hookTargetClass(clazz);
                    }
                }
            }
        });
    }

    private void hookTargetClass(Class<?> clazz) {
        try {
            // Hook method show() untuk mencegah dialog tampil
            XposedBridge.hookAllMethods(clazz, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    XposedBridge.log("BYPASS: Mencegat show() di " + clazz.getName());
                    param.setResult(null);
                }
            });
        } catch (Throwable t) {}

        try {
            // Hook method onStart() untuk langsung menutup dialog jika sudah terlanjur tampil
            XposedBridge.hookAllMethods(clazz, "onStart", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    XposedBridge.log("BYPASS: Menutup onStart() di " + clazz.getName());
                    try {
                        XposedHelpers.callMethod(param.thisObject, "dismissAllowingStateLoss");
                    } catch (Throwable e) {
                        try {
                            XposedHelpers.callMethod(param.thisObject, "dismiss");
                        } catch (Throwable e2) {}
                    }
                }
            });
        } catch (Throwable t) {}
        
        XposedBridge.log("Hook berhasil dipasang untuk: " + clazz.getName());
    }
}
