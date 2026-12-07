package com.bypass.digipos;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class MainHook implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.telkomsel.digipos.dsirevamp.telco";
    private static boolean isHooked = false;
    private static boolean isGsonHooked = false;

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        XposedBridge.log("=== Digipos Bypass v10 (Dynamic Gson) ===");

        // 1. Blokir browser
        try {
            XposedHelpers.findAndHookMethod("android.content.ContextWrapper", lpparam.classLoader, "startActivity", Intent.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Intent intent = (Intent) param.args[0];
                    if (Intent.ACTION_VIEW.equals(intent.getAction())) {
                        Uri data = intent.getData();
                        if (data != null && (data.toString().startsWith("http") || data.toString().startsWith("market"))) {
                            XposedBridge.log("BYPASS: Blokir browser");
                            param.setResult(null);
                        }
                    }
                }
            });
        } catch (Throwable ignored) {}

        // 2. Dynamic Gson Scanner: Memindai setiap kelas yang dimuat
        try {
            XposedBridge.hookAllMethods(ClassLoader.class, "loadClass", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.getThrowable() != null || isGsonHooked) return;
                    Class<?> clazz = (Class<?>) param.getResult();
                    if (clazz == null || clazz.isInterface()) return;

                    // Ciri khas Gson: memiliki method fromJson(String, Class)
                    try {
                        clazz.getDeclaredMethod("fromJson", String.class, Class.class);
                        isGsonHooked = true;
                        XposedBridge.log("✓ Menemukan Gson yang di-obfuscate: " + clazz.getName());
                        
                        XposedBridge.hookAllMethods(clazz, "fromJson", new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                for (int i = 0; i < param.args.length; i++) {
                                    if (param.args[i] instanceof String) {
                                        String json = (String) param.args[i];
                                        if (json != null && json.length() > 20 && json.startsWith("{")) {
                                            if (json.contains("version") || json.contains("update") || json.contains("force") || json.contains("valid")) {
                                                XposedBridge.log("GSON Intercept: " + truncate(json, 1500));
                                                String mod = modifyJson(json);
                                                if (!mod.equals(json)) {
                                                    XposedBridge.log(">>> MODIFIED GSON: " + truncate(mod, 1500));
                                                    param.args[i] = mod;
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        });
                    } catch (NoSuchMethodException ignored) {
                        // Bukan Gson, abaikan
                    }
                }
            });
        } catch (Throwable t) { XposedBridge.log("Gagal hook ClassLoader: " + t.getMessage()); }

        // 3. Dapatkan ClassLoader dari LoginActivity untuk Dialog
        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity act = (Activity) param.thisObject;
                    if (act.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        hookDialog(act.getClassLoader());
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private void hookDialog(ClassLoader cl) {
        try {
            Class<?> baseDialog = XposedHelpers.findClass("android.app.Dialog", cl);
            XposedBridge.hookAllMethods(baseDialog, "show", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    final Dialog dialog = (Dialog) param.thisObject;
                    String text = collectText(dialog.getWindow().getDecorView()).toLowerCase();
                    if (text.contains("versi") || text.contains("update")) {
                        XposedBridge.log("Dialog Update terdeteksi! Menunggu render...");
                        new Thread(new Runnable() {
                            public void run() {
                                try { Thread.sleep(500); } catch (Exception ignored) {}
                                View okBtn = findOkButton(dialog.getWindow().getDecorView());
                                if (okBtn != null) {
                                    XposedBridge.log(">>> Auto-klik OK");
                                    okBtn.performClick();
                                } else {
                                    dialog.dismiss();
                                }
                            }
                        }).start();
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private String collectText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null) sb.append(t).append(" ");
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) sb.append(collectText(vg.getChildAt(i)));
        }
        return sb.toString();
    }

    private View findOkButton(View root) {
        if (root instanceof TextView) {
            CharSequence t = ((TextView) root).getText();
            if (t != null && t.toString().trim().equalsIgnoreCase("OK")) return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View found = findOkButton(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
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
