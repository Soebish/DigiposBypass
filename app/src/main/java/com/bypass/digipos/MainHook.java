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
        XposedBridge.log("=== Digipos Bypass v7 (JSON) ===");

        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity act = (Activity) param.thisObject;
                    if (act.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("ClassLoader didapat");
                        hookJson(act.getClassLoader());
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Hook Activity gagal: " + t.getMessage());
        }
    }

    private void hookJson(ClassLoader cl) {
        // 1. Hook constructor JSONObject(String)
        try {
            XposedHelpers.findAndHookMethod("org.json.JSONObject", cl, "<init>", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    String json = (String) param.args[0];
                    if (json == null || json.length() < 20) return;
                    if (!json.contains("version") && !json.contains("update") && !json.contains("force") && !json.contains("valid")) return;

                    XposedBridge.log("JSONObject created: " + truncate(json, 3000));
                    String mod = modifyJson(json);
                    if (!mod.equals(json)) {
                        XposedBridge.log(">>> MODIFIED: " + truncate(mod, 3000));
                        param.args[0] = mod;
                    }
                }
            });
            XposedBridge.log("✓ Hooked JSONObject(String)");
        } catch (Throwable t) { XposedBridge.log("✗ JSONObject(String): " + t.getMessage()); }

        // 2. Hook Gson.fromJson (jika aplikasi memakai Gson)
        try {
            XposedHelpers.findAndHookMethod("com.google.gson.Gson", cl, "fromJson", String.class, Class.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    String json = (String) param.args[0];
                    if (json == null || json.length() < 20) return;
                    if (!json.contains("version") && !json.contains("update") && !json.contains("force") && !json.contains("valid")) return;

                    XposedBridge.log("Gson.fromJson: " + truncate(json, 3000));
                    String mod = modifyJson(json);
                    if (!mod.equals(json)) {
                        XposedBridge.log(">>> MODIFIED Gson: " + truncate(mod, 3000));
                        param.args[0] = mod;
                    }
                }
            });
            XposedBridge.log("✓ Hooked Gson.fromJson");
        } catch (Throwable t) { XposedBridge.log("✗ Gson (mungkin obfuscate): " + t.getMessage()); }

        // 3. Hook getter JSONObject (sebagai lapisan pengaman terakhir)
        String[] getters = {"getBoolean", "optBoolean"};
        for (String g : getters) {
            try {
                XposedHelpers.findAndHookMethod("org.json.JSONObject", cl, g, String.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        String name = (String) param.args[0];
                        Object res = param.getResult();
                        if (res instanceof Boolean && (Boolean) res) {
                            if (name.contains("update") || name.contains("force") || name.contains("valid")) {
                                XposedBridge.log("BYPASS GETTER: " + name + " -> false");
                                param.setResult(false);
                            }
                        }
                    }
                });
            } catch (Throwable ignored) {}
        }
        XposedBridge.log("Hook selesai");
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
            .replaceAll("\"minVersion\"\\s*:\\s*\"[^\"]*\"", "\"minVersion\":\"1.0.0\"")
            .replaceAll("\"required_version\"\\s*:\\s*\"[^\"]*\"", "\"required_version\":\"1.0.0\"");
    }
}
