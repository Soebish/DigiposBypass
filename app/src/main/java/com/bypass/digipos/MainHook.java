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
        
        XposedBridge.log("=== Digipos Bypass Active (v3) ===");

        // Hook onCreate di Activity untuk mendapatkan ClassLoader asli
        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Activity activity = (Activity) param.thisObject;
                    String actName = activity.getClass().getName();
                    
                    // Kita tunggu sampai LoginActivity terbuka
                    if (actName.contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        ClassLoader realCL = activity.getClassLoader();
                        XposedBridge.log("Dapat ClassLoader asli dari LoginActivity");
                        
                        // Pasang hook untuk dialog
                        hookDialog(realCL, lpparam);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Activity.onCreate: " + t.getMessage());
        }
    }

    private void hookDialog(ClassLoader cl, LoadPackageParam lpparam) {
        // 1. Coba hook kelas DialogSingleButtonFragment secara spesifik
        try {
            Class<?> dialogClass = XposedHelpers.findClass("id.co.dansmultipro.digipos.features.dsirevamp.login.presentation.view.DialogSingleButtonFragment", cl);
            XposedBridge.log("BERHASIL menemukan kelas DialogSingleButtonFragment!");
            
            XposedBridge.hookAllMethods(dialogClass, "onStart", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    XposedBridge.log("BYPASS: DialogSingleButtonFragment.onStart terpicu!");
                    try {
                        XposedHelpers.callMethod(param.thisObject, "dismissAllowingStateLoss");
                    } catch (Throwable e) {
                        try { XposedHelpers.callMethod(param.thisObject, "dismiss"); } catch (Throwable e2) {}
                    }
                }
            });
            
            XposedBridge.hookAllMethods(dialogClass, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    XposedBridge.log("BYPASS: DialogSingleButtonFragment.show terpicu!");
                    param.setResult(null);
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook kelas spesifik: " + t.getMessage());
        }

        // 2. Sebagai cadangan, hook SEMUA Dialog standar Android
        try {
            Class<?> baseDialog = XposedHelpers.findClass("android.app.Dialog", cl);
            XposedBridge.hookAllMethods(baseDialog, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    String name = param.thisObject.getClass().getName();
                    XposedBridge.log("Dialog muncul: " + name);
                    if (name.contains("DialogSingle") || name.contains("Update")) {
                        XposedBridge.log("BYPASS: Mencegah Dialog muncul!");
                        param.setResult(null);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Dialog cadangan: " + t.getMessage());
        }
    }
}
