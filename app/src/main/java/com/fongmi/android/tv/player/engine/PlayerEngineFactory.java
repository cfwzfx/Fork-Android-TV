package com.fongmi.android.tv.player.engine;

import androidx.media3.common.Player;
import androidx.media3.exoplayer.hls.CmgConfiguration;

import com.fongmi.android.tv.player.exo.ExoPlayerEngine;
import com.fongmi.android.tv.player.media.PlaySpec;

public final class PlayerEngineFactory {

    public static PlayerEngine create(Player.Listener listener) {
        return new ExoPlayerEngine(listener);
    }

    public static boolean canPreload(PlayerEngine engine, PlaySpec spec) {
        return CmgConfiguration.fromMediaUri(spec.getUri()) == null && engine.canReuseForPreload();
    }
}
