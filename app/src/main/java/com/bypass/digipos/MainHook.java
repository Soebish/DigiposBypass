package com.bypass.digipos;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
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
        
        XposedBridge.log("=== Digipos Bypass Active (Final v2) ===");

        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Activity activity = (Activity) param.thisObject;
                    if (activity.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("Dapat ClassLoader asli dari LoginActivity");
                        hookDialog(activity.getClassLoader());
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Activity.onCreate: " + t.getMessage());
        }
    }

    private void hookDialog(ClassLoader cl) {
        try {
            Class<?> baseDialog = XposedHelpers.findClass("android.app.Dialog", cl);
            
            // Gunakan AFTER hooked method: biarkan dialog tampil dulu, baru klik OK-nya
            XposedBridge.hookAllMethods(baseDialog, "show", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Dialog dialog = (Dialog) param.thisObject;
                    String name = dialog.getClass().getName();
                    XposedBridge.log("Dialog muncul: " + name);
                    
                    if (name.equals("b.t") || name.contains("DialogSingle") || name.contains("Update")) {
                        XposedBridge.log("BYPASS: Auto-klik tombol OK pada " + name);
                        autoClickOK(dialog);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Gagal hook Dialog: " + t.getMessage());
        }
    }

    private void autoClickOK(final Dialog dialog) {
        // Coba beberapa cara, tergantung jenis dialog-nya
        try {
            // Cara 1: Jika AlertDialog, ambil tombol positifnya langsung
            if (dialog instanceof AlertDialog) {
                Button btn = ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_POSITIVE);
                if (btn != null) {
                    btn.performClick();
                    return;
                }
            }
        } catch (Throwable ignored) {}

        try {
            // Cara 2: Cari tombol berdasarkan text "OK" di seluruh view hierarchy
            View decor = dialog.getWindow() != null ? dialog.getWindow().getDecorView() : null;
            if (decor != null) {
                Button okBtn = findButtonByText(decor, "OK");
                if (okBtn == null) okBtn = findButtonByText(decor, "Ok");
                if (okBtn == null) okBtn = findButtonByText(decor, "ok");
                if (okBtn != null) {
                    okBtn.performClick();
                    return;
                }
            }
        } catch (Throwable ignored) {}

        try {
            // Cara 3: Fallback terakhir, dismiss saja
            dialog.dismiss();
        } catch (Throwable ignored) {}
    }

    private Button findButtonByText(View root, String text) {
        if (root instanceof Button) {
            Button b = (Button) root;
            CharSequence t = b.getText();
            if (t != null && t.toString().equalsIgnoreCase(text)) return b;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                Button found = findButtonByText(vg.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
