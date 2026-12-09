package com.fongmi.quickjs;

import com.github.catvod.utils.RuntimeModule;

public final class QuickJSLoader {

    private QuickJSLoader() {
    }

    public static void init() {
        if (RuntimeModule.QUICKJS.isExternal()) RuntimeModule.QUICKJS.load(System::load);
        else System.loadLibrary("quickjs-wrapper");
    }
}
