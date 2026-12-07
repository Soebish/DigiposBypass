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
        XposedBridge.log("=== Digipos API Spoof Active (v2) ===");

        // Tunggu LoginActivity terbuka untuk mendapatkan ClassLoader yang benar
        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity activity = (Activity) param.thisObject;
                    if (activity.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("ClassLoader didapat dari LoginActivity");
                        
                        // Gunakan ClassLoader asli ini untuk mencari OkHttp
                        hookOkHttp(activity.getClassLoader());
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Activity: " + t.getMessage());
        }
    }

    private void hookOkHttp(ClassLoader cl) {
        try {
            // Cari ResponseBody menggunakan ClassLoader asli
            Class<?> rbody = XposedHelpers.findClass("okhttp3.ResponseBody", cl);
            
            XposedBridge.hookAllMethods(rbody, "string", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    String body = (String) param.getResult();
                    if (body == null) return;
                    
                    // Hanya log jika ada kata kunci terkait versi/update
                    if (!body.contains("version") && !body.contains("update") 
                        && !body.contains("force") && !body.contains("valid")) return;

                    XposedBridge.log("API Response: " + truncate(body, 1500));
                    
                    String mod = modifyVersionJson(body);
                    if (!mod.equals(body)) {
                        XposedBridge.log(">>> MODIFIED: " + truncate(mod, 1500));
                        param.setResult(mod);
                    }
                }
            });
            XposedBridge.log("Hook OkHttp BERHASIL dipasang!");
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook OkHttp (mungkin diobfuscate): " + t.getMessage());
        }
    }

    private String truncate(String s, int len) {
        return s.length() > len ? s.substring(0, len) + "..." : s;
    }

    private String modifyVersionJson(String s) {
        return s
            .replaceAll("\"force_update\"\\s*:\\s*true", "\"force_update\":false")
            .replaceAll("\"forceUpdate\"\\s*:\\s*true", "\"forceUpdate\":false")
            .replaceAll("\"update_required\"\\s*:\\s*true", "\"update_required\":false")
            .replaceAll("\"updateRequired\"\\s*:\\s*true", "\"updateRequired\":false")
            .replaceAll("\"must_update\"\\s*:\\s*true", "\"must_update\":false")
            .replaceAll("\"mustUpdate\"\\s*:\\s*true", "\"mustUpdate\":false")
            .replaceAll("\"is_update\"\\s*:\\s*true", "\"is_update\":false")
            .replaceAll("\"isUpdate\"\\s*:\\s*true", "\"isUpdate\":false")
            .replaceAll("\"version_valid\"\\s*:\\s*false", "\"version_valid\":true")
            .replaceAll("\"versionValid\"\\s*:\\s*false", "\"versionValid\":true")
            .replaceAll("\"min_version\"\\s*:\\s*\"[^\"]*\"", "\"min_version\":\"1.0.0\"")
            .replaceAll("\"minVersion\"\\s*:\\s*\"[^\"]*\"", "\"minVersion\":\"1.0.0\"");
    }
}
