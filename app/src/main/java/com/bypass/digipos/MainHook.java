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
        XposedBridge.log("=== Digipos API Spoof v6 (Okio) ===");

        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity act = (Activity) param.thisObject;
                    if (act.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("ClassLoader asli didapat");
                        hookNetwork(act.getClassLoader());
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Hook Activity gagal: " + t.getMessage());
        }
    }

    private void hookNetwork(ClassLoader cl) {
        // 1. Coba okio.Buffer.readUtf8 - library inti OkHttp, biasanya tidak diobfuscate
        try {
            Class<?> buf = XposedHelpers.findClass("okio.Buffer", cl);
            XposedBridge.hookAllMethods(buf, "readUtf8", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    String r = (String) param.getResult();
                    if (r == null || r.length() < 20) return;
                    if (!r.startsWith("{") && !r.startsWith("[")) return;
                    XposedBridge.log("okio.Buffer.readUtf8: " + truncate(r, 2000));
                    String mod = modifyJson(r);
                    if (!mod.equals(r)) {
                        XposedBridge.log(">>> MODIFIED: " + truncate(mod, 2000));
                        param.setResult(mod);
                    }
                }
            });
            XposedBridge.log("✓ Hooked okio.Buffer.readUtf8");
        } catch (Throwable t) { XposedBridge.log("✗ okio.Buffer: " + t.getMessage()); }

        // 2. Coba okio.RealBufferedSource.readString
        try {
            Class<?> rbs = XposedHelpers.findClass("okio.RealBufferedSource", cl);
            XposedBridge.hookAllMethods(rbs, "readString", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    String r = (String) param.getResult();
                    if (r == null || r.length() < 20) return;
                    if (!r.startsWith("{") && !r.startsWith("[")) return;
                    XposedBridge.log("okio.RealBufferedSource.readString: " + truncate(r, 2000));
                    String mod = modifyJson(r);
                    if (!mod.equals(r)) {
                        XposedBridge.log(">>> MODIFIED: " + truncate(mod, 2000));
                        param.setResult(mod);
                    }
                }
            });
            XposedBridge.log("✓ Hooked okio.RealBufferedSource.readString");
        } catch (Throwable t) { XposedBridge.log("✗ okio.RealBufferedSource: " + t.getMessage()); }

        // 3. Coba okio.BufferedSource (interface)
        try {
            Class<?> bs = XposedHelpers.findClass("okio.BufferedSource", cl);
            XposedBridge.hookAllMethods(bs, "readUtf8", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    String r = (String) param.getResult();
                    if (r == null || r.length() < 20) return;
                    if (!r.startsWith("{") && !r.startsWith("[")) return;
                    XposedBridge.log("okio.BufferedSource.readUtf8: " + truncate(r, 2000));
                    String mod = modifyJson(r);
                    if (!mod.equals(r)) {
                        XposedBridge.log(">>> MODIFIED: " + truncate(mod, 2000));
                        param.setResult(mod);
                    }
                }
            });
            XposedBridge.log("✓ Hooked okio.BufferedSource.readUtf8");
        } catch (Throwable t) { XposedBridge.log("✗ okio.BufferedSource: " + t.getMessage()); }
    }

    private String truncate(String s, int len) {
        return s.length() > len ? s.substring(0, len) + "..." : s;
    }

    private String modifyJson(String s) {
        return s
            .replaceAll("\"force_update\"\\s*:\\s*true", "\"force_update\":false")
            .replaceAll("\"forceUpdate\"\\s*:\\s*true", "\"forceUpdate\":false")
            .replaceAll("\"update_required\"\\s*:\\s*true", "\"update_required\":false")
            .replaceAll("\"updateRequired\"\\s*:\\s*true", "\"updateRequired\":false")
            .replaceAll("\"must_update\"\\s*:\\s*true", "\"must_update\":false")
            .replaceAll("\"mustUpdate\"\\s*:\\s*true", "\"mustUpdate\":false")
            .replaceAll("\"is_update\"\\s*:\\s*true", "\"is_update\":false")
            .replaceAll("\"isUpdate\"\\s*:\\s*true", "\"isUpdate\":false")
            .replaceAll("\"is_force_update\"\\s*:\\s*true", "\"is_force_update\":false")
            .replaceAll("\"isForceUpdate\"\\s*:\\s*true", "\"isForceUpdate\":false")
            .replaceAll("\"version_valid\"\\s*:\\s*false", "\"version_valid\":true")
            .replaceAll("\"versionValid\"\\s*:\\s*false", "\"versionValid\":true")
            .replaceAll("\"is_version_valid\"\\s*:\\s*false", "\"is_version_valid\":true")
            .replaceAll("\"valid\"\\s*:\\s*false", "\"valid\":true")
            .replaceAll("\"min_version\"\\s*:\\s*\"[^\"]*\"", "\"min_version\":\"1.0.0\"")
            .replaceAll("\"minVersion\"\\s*:\\s*\"[^\"]*\"", "\"minVersion\":\"1.0.0\"");
    }
}
