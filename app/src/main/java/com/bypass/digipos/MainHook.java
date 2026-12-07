package com.bypass.digipos;

import android.app.Activity;
import android.app.Dialog;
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

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        XposedBridge.log("=== Digipos Bypass v5 (Smart Dialog Detection) ===");

        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity activity = (Activity) param.thisObject;
                    if (activity.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("ClassLoader didapat dari LoginActivity");
                        hookDialogs(activity.getClassLoader());
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Activity: " + t.getMessage());
        }
    }

    private void hookDialogs(ClassLoader cl) {
        try {
            Class<?> baseDialog = XposedHelpers.findClass("android.app.Dialog", cl);
            XposedBridge.hookAllMethods(baseDialog, "show", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Dialog dialog = (Dialog) param.thisObject;
                    String clsName = dialog.getClass().getName();
                    
                    // Ambil semua teks dalam dialog
                    String allText = "";
                    try {
                        View decor = dialog.getWindow() != null ? dialog.getWindow().getDecorView() : null;
                        if (decor != null) allText = collectText(decor).toLowerCase();
                    } catch (Throwable ignored) {}
                    
                    XposedBridge.log("Dialog: " + clsName + " | Text: " + truncate(allText, 300));
                    
                    // HANYA klik jika dialog berisi teks tentang update/versi
                    boolean isUpdateDialog = allText.contains("versi") 
                        || allText.contains("update") 
                        || allText.contains("perbarui")
                        || allText.contains("terbaru")
                        || allText.contains("version");
                    
                    if (isUpdateDialog) {
                        XposedBridge.log(">>> INI DIALOG UPDATE! Auto-klik OK...");
                        // Delay sedikit agar dialog selesai dirender
                        final Dialog d = dialog;
                        new Thread(new Runnable() {
                            public void run() {
                                try { Thread.sleep(300); } catch (Exception e) {}
                                try {
                                    View decor = d.getWindow().getDecorView();
                                    View ok = findClickableOk(decor);
                                    if (ok != null) {
                                        XposedBridge.log(">>> Klik OK pada " + ok.getClass().getName());
                                        d.dismiss(); // Tutup tanpa trigger side effect
                                    }
                                } catch (Throwable t) {
                                    XposedBridge.log("Error dismiss: " + t.getMessage());
                                }
                            }
                        }).start();
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Dialog: " + t.getMessage());
        }
    }

    private String collectText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null) sb.append(t).append(" ");
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                sb.append(collectText(vg.getChildAt(i)));
            }
        }
        return sb.toString();
    }

    private View findClickableOk(View root) {
        if (root instanceof TextView) {
            CharSequence t = ((TextView) root).getText();
            if (t != null && t.toString().trim().equalsIgnoreCase("OK")) return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View found = findClickableOk(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private String truncate(String s, int len) {
        return s.length() > len ? s.substring(0, len) + "..." : s;
    }
}
