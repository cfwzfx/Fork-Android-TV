package com.fongmi.android.tv.player.subtitle;

import androidx.annotation.Nullable;
import androidx.media3.exoplayer.libass.LibassFontConfig;

import com.github.catvod.utils.Path;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class AndroidFontConfig {

    @Nullable
    public static synchronized File prepare() {
        return write(Path.files("player-fonts.conf"));
    }

    @Nullable
    private static File write(File output) {
        File temporary = new File(output.getParentFile(), UUID.randomUUID().toString());
        try {
            LibassFontConfig.write(temporary, Path.exoCache(), ExternalFont.getDirectories(null));
            Path.move(temporary, output);
            return output;
        } catch (IOException | SecurityException e) {
            return null;
        } finally {
            Path.clear(temporary);
        }
    }
}
