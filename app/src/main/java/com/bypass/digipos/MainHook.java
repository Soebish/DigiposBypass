package com.bypass.digipos;

import android.content.pm.PackageInfo;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class MainHook implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.telkomsel.digipos.dsirevamp.telco";
    private static final String FAKE_VERSION_NAME = "1.17.0.0";
    private static final long FAKE_VERSION_CODE = 999999L;

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        
        XposedBridge.log("=== Digipos Version Spoof Active ===");

        // Hook PackageManager untuk memalsukan versi aplikasi
        try {
            XposedHelpers.findAndHookMethod(
                "android.app.ApplicationPackageManager", 
                lpparam.classLoader, 
                "getPackageInfo", 
                String.class, 
                int.class, 
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        String pkg = (String) param.args[0];
                        if (TARGET_PKG.equals(pkg)) {
                            PackageInfo info = (PackageInfo) param.getResult();
                            if (info != null) {
                                XposedBridge.log("BYPASS: Spoofing versi dari " + info.versionName + " ke " + FAKE_VERSION_NAME);
                                info.versionName = FAKE_VERSION_NAME;
                                info.versionCode = (int) FAKE_VERSION_CODE;
                                // Untuk Android 9+
                                XposedHelpers.setLongField(info, "longVersionCode", FAKE_VERSION_CODE);
                            }
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook getPackageInfo: " + t.getMessage());
        }

        // Hook alternatif untuk getPackageInfo dengan PackageInfoFlags (Android 13+)
        try {
            XposedHelpers.findAndHookMethod(
                "android.app.ApplicationPackageManager", 
                lpparam.classLoader, 
                "getPackageInfo", 
                String.class, 
                XposedHelpers.findClass("android.content.pm.PackageManager$PackageInfoFlags", lpparam.classLoader), 
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        String pkg = (String) param.args[0];
                        if (TARGET_PKG.equals(pkg)) {
                            PackageInfo info = (PackageInfo) param.getResult();
                            if (info != null) {
                                info.versionName = FAKE_VERSION_NAME;
                                info.versionCode = (int) FAKE_VERSION_CODE;
                                XposedHelpers.setLongField(info, "longVersionCode", FAKE_VERSION_CODE);
                            }
                        }
                    }
                }
            );
        } catch (Throwable ignored) {} // Abaikan jika method ini tidak ada di Android versi HP Anda

        XposedBridge.log("=== Hook Berhasil Terpasang ===");
    }
}
