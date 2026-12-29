package io.github.wxmyyds.discordautotranslate.versions;

import androidx.annotation.Nullable;

public final class DiscordVersions {
    private static final DiscordVersion[] VERSIONS = {
            new Discord340013(), new Discord352017(), new Discord359024()
    };

    private DiscordVersions() {}

    public static DiscordVersion[] all() { return VERSIONS.clone(); }

    @Nullable
    public static DiscordVersion find(int versionCode) {
        for (DiscordVersion version : VERSIONS) {
            if (version.versionCode() == versionCode) return version;
        }
        return null;
    }
}
