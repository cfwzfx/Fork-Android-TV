package com.fongmi.android.tv.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PatternMatcher;

import androidx.core.content.ContextCompat;

import com.github.catvod.utils.RuntimeModule;

public class RuntimeReceiver extends BroadcastReceiver {

    public static void register(Context context) {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        for (RuntimeModule module : RuntimeModule.values()) {
            if (module.isExternal()) filter.addDataSchemeSpecificPart(module.getPackageName(), PatternMatcher.PATTERN_LITERAL);
        }
        ContextCompat.registerReceiver(context, new RuntimeReceiver(), filter, ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        RuntimeModule.refresh();
    }
}
