package com.bypass.digipos;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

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
        XposedBridge.log("=== Digipos Bypass v4 ===");

        // Blokir browser
        try {
            XposedHelpers.findAndHookMethod("android.content.ContextWrapper", lpparam.classLoader, "startActivity", Intent.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Intent intent = (Intent) param.args[0];
                    if (Intent.ACTION_VIEW.equals(intent.getAction())) {
                        Uri data = intent.getData();
                        if (data != null && (data.toString().startsWith("http") || data.toString().startsWith("market"))) {
                            XposedBridge.log("BYPASS: Blokir browser: " + data);
                            param.setResult(null);
                        }
                    }
                }
            });
            XposedBridge.log("Hook browser OK");
        } catch (Throwable t) { XposedBridge.log("Gagal hook browser: " + t.getMessage()); }

        // Hook onCreate untuk dapat ClassLoader asli
        try {
            XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Activity activity = (Activity) param.thisObject;
                    if (activity.getClass().getName().contains("LoginActivity") && !isHooked) {
                        isHooked = true;
                        XposedBridge.log("ClassLoader didapat dari LoginActivity");
                        hookDialog(activity.getClassLoader());
                    }
                }
            });
        } catch (Throwable t) { XposedBridge.log("Gagal hook Activity: " + t.getMessage()); }
    }

    private void hookDialog(ClassLoader cl) {
        try {
            Class<?> baseDialog = XposedHelpers.findClass("android.app.Dialog", cl);
            XposedBridge.hookAllMethods(baseDialog, "show", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Dialog dialog = (Dialog) param.thisObject;
                    String name = dialog.getClass().getName();
                    XposedBridge.log("Dialog muncul: " + name);
                    if (name.equals("b.t") || name.contains("DialogSingle") || name.contains("Update")) {
                        XposedBridge.log("BYPASS: Memproses dialog " + name);
                        // Cetak struktur dialog untuk diagnosis
                        inspectDialog(dialog);
                        // Coba klik OK dengan berbagai cara
                        tryClickOK(dialog);
                    }
                }
            });
        } catch (Throwable t) { XposedBridge.log("Gagal hook Dialog: " + t.getMessage()); }
    }

    // Cetak semua field dan method dialog agar kita tahu isinya
    private void inspectDialog(Dialog dialog) {
        try {
            View decor = dialog.getWindow() != null ? dialog.getWindow().getDecorView() : null;
            if (decor != null) dumpViewTree(decor, 0);
        } catch (Throwable t) { XposedBridge.log("inspect error: " + t.getMessage()); }

        Class<?> c = dialog.getClass();
        XposedBridge.log("--- Fields of " + c.getName() + " ---");
        for (Field f : c.getDeclaredFields()) {
            try { f.setAccessible(true);
                Object val = f.get(dialog);
                XposedBridge.log("  " + f.getName() + " : " + f.getType().getSimpleName() + " = " + (val != null ? val.getClass().getName() : "null"));
            } catch (Throwable ignored) {}
        }
        XposedBridge.log("--- End fields ---");
    }

    private void dumpViewTree(View v, int depth) {
        if (depth > 6) return;
        String indent = "";
        for (int i = 0; i < depth; i++) indent += "  ";
        String extra = "";
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            extra = " text=\"" + (t != null ? t.toString() : "") + "\"";
        }
        XposedBridge.log(indent + v.getClass().getName() + extra + " clickable=" + v.isClickable());

        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) dumpViewTree(vg.getChildAt(i), depth + 1);
        }
    }

    private void tryClickOK(final Dialog dialog) {
        try {
            View decor = dialog.getWindow() != null ? dialog.getWindow().getDecorView() : null;
            if (decor == null) return;

            // Cara 1: cari View yang clickable dan teksnya "OK" atau mengandung "ok"
            View target = findClickableOK(decor);
            if (target != null) {
                XposedBridge.log("Klik OK: " + target.getClass().getName());
                target.performClick();
                return;
            }

            // Cara 2: cari Button dengan teks OK
            Button btn = findButtonByText(decor, "OK");
            if (btn != null) {
                XposedBridge.log("Klik Button OK");
                btn.performClick();
                return;
            }

            XposedBridge.log("Tidak menemukan tombol OK, fallback dismiss");
            dialog.dismiss();
        } catch (Throwable t) {
            XposedBridge.log("tryClickOK error: " + t.getMessage());
        }
    }

    // Cari View yang clickable dan bertext OK
    private View findClickableOK(View root) {
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            CharSequence t = tv.getText();
            if (t != null) {
                String s = t.toString().trim();
                if (s.equalsIgnoreCase("OK") || s.equalsIgnoreCase("Ok")) {
                    if (tv.isClickable() || tv.hasOnClickListeners()) return tv;
                }
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View found = findClickableOK(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private Button findButtonByText(View root, String text) {
        if (root instanceof Button) {
            CharSequence t = ((Button) root).getText();
            if (t != null && t.toString().equalsIgnoreCase(text)) return (Button) root;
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
