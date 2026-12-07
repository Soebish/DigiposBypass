package com.bypass.digipos;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class MainHook implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.telkomsel.digipos.dsirevamp.telco";
    private static final String DIALOG_CLASS = "id.co.dansmultipro.digipos.features.dsirevamp.login.presentation.view.DialogSingleButtonFragment";

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        
        XposedBridge.log("=== Digipos Bypass Active ===");
        
        try {
            // Mencari kelas dialog yang tepat sesuai logcat
            Class<?> targetClass = XposedHelpers.findClass(DIALOG_CLASS, lpparam.classLoader);
            
            // Hook method onStart() untuk langsung menutup dialog saat muncul
            XposedBridge.hookAllMethods(targetClass, "onStart", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    XposedBridge.log("BYPASS: Menutup DialogSingleButtonFragment via onStart");
                    try {
                        XposedHelpers.callMethod(param.thisObject, "dismissAllowingStateLoss");
                    } catch (Throwable e) {
                        XposedBridge.log("Gagal dismiss: " + e.getMessage());
                    }
                }
            });
            
            // Hook method show() sebagai lapisan pertahanan kedua
            XposedBridge.hookAllMethods(targetClass, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    XposedBridge.log("BYPASS: Mencegat show() DialogSingleButtonFragment");
                    param.setResult(null); // Mencegah dialog tampil
                }
            });
            
            XposedBridge.log("=== Hook Berhasil Terpasang di DialogSingleButtonFragment ===");
            
        } catch (Throwable t) {
            XposedBridge.log("Hook Gagal: " + t.getMessage());
        }
    }
}
