package com.bypass.digipos;

import android.app.Activity;
import android.os.Bundle;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class MainHook implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.telkomsel.digipos.dsirevamp.telco";
    private static boolean isHooked = false;

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        
        XposedBridge.log("=== Digipos Bypass Active (Final) ===");

        // Hook onCreate di Activity untuk mendapatkan ClassLoader asli
        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Activity activity = (Activity) param.thisObject;
                    String actName = activity.getClass().getName();
                    
                    if (actName.contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("Dapat ClassLoader asli dari LoginActivity");
                        hookDialog(activity.getClassLoader(), lpparam);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Activity.onCreate: " + t.getMessage());
        }
    }

    private void hookDialog(ClassLoader cl, LoadPackageParam lpparam) {
        // Fallback: Hook SEMUA Dialog standar Android
        try {
            Class<?> baseDialog = XposedHelpers.findClass("android.app.Dialog", cl);
            XposedBridge.hookAllMethods(baseDialog, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    String name = param.thisObject.getClass().getName();
                    XposedBridge.log("Dialog muncul: " + name);
                    
                    // Cek jika namanya obfuscated (b.t) atau mengandung kata kunci update
                    if (name.equals("b.t") || name.contains("DialogSingle") || name.contains("Update")) {
                        XposedBridge.log("BYPASS: Mencegat dialog " + name);
                        param.setResult(null); // Jangan tampilkan dialog
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Dialog: " + t.getMessage());
        }
    }
}
