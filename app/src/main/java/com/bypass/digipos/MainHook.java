package com.bypass.digipos;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class MainHook implements IXposedHookLoadPackage {
    private static final String TARGET_PKG = "com.telkomsel.digipos.dsirevamp.telco";

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.packageName.equals(TARGET_PKG)) return;
        
        XposedBridge.log("=== Digipos Bypass Active ===");
        
        try {
            XposedHelpers.findAndHookMethod(
                "androidx.fragment.app.DialogFragment", lpparam.classLoader, "onStart",
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String className = param.thisObject.getClass().getName();
                        XposedBridge.log("Dialog shown: " + className);
                        
                        if (className.contains("DialogSingleButton")) {
                            XposedBridge.log("BYPASS: Dismissing " + className);
                            try {
                                XposedHelpers.callMethod(param.thisObject, "dismissAllowingStateLoss");
                            } catch (Throwable t) {
                                XposedBridge.log("Dismiss failed: " + t.getMessage());
                            }
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedBridge.log("Hook failed: " + t.getMessage());
        }
    }
}
