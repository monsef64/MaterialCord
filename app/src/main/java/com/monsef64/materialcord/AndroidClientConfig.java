package com.monsef64.materialcord;

import android.content.res.Resources;
import android.util.DisplayMetrics;

import com.monsef64.materialcord.core.ClientConfig;

public class AndroidClientConfig extends ClientConfig {
    private static final int DATA_SAVER_ICON_SIZE = 16;
    private static final int HD_ICON_SIZE = 64;
    private static final int SD_ICON_SIZE = 32;

    /** Short side of a 720p display (1280x720). */
    private static final int HD_SCREEN_SHORT_SIDE = 720;

    private static int getIconDownloadSize() {
        if (Settings.dataSaverMode) return DATA_SAVER_ICON_SIZE;

        DisplayMetrics metrics = Resources.getSystem().getDisplayMetrics();
        int shortSide = Math.min(metrics.widthPixels, metrics.heightPixels);
        return shortSide >= HD_SCREEN_SHORT_SIDE ? HD_ICON_SIZE : SD_ICON_SIZE;
    }

    public int getAvatarDownloadSize() {
        return getIconDownloadSize();
    }

    public int getEmojiDownloadSize() {
        return getIconDownloadSize();
    }

    public int getGuildIconDownloadSize() {
        return getIconDownloadSize();
    }

    public int getDmIconDownloadSize() {
        return getIconDownloadSize();
    }
}
