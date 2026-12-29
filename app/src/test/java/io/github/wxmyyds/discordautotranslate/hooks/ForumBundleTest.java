package io.github.wxmyyds.discordautotranslate.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import io.github.wxmyyds.discordautotranslate.core.HookConfiguration;
import io.github.wxmyyds.discordautotranslate.versions.DiscordVersions;

public class ForumBundleTest {
    private static final String BASE_352017 = "600274016f47c33dfe810789afd40a81318f4c34";
    private static final String OTA_352017 = "35c3e2d61efe0eba0547251a6e3be9851b983cf0";

    @Test
    public void parsesHermesSourceHashAndSelectsExactBundleMapping() throws Exception {
        HookConfiguration config = DiscordVersions.find(352017).configuration();
        String base = ForumBundle.sourceHash(header(0xc61fbc03c103191fL, BASE_352017));
        String ota = ForumBundle.sourceHash(header(0xc61fbc03c103191fL, OTA_352017));
        assertEquals(BASE_352017, base);
        assertEquals(OTA_352017, ota);
        assertEquals(13129, config.forumModules(base).getInt("post"));
        assertEquals(13160, config.forumModules(ota).getInt("post"));
        assertNull(config.forumModules("0000000000000000000000000000000000000000"));
        assertNotNull(DiscordVersions.find(340013).configuration()
                .forumModules("81093651d0f9165fb59db2f51585253a61cc1aec"));
        assertNotNull(DiscordVersions.find(340013).configuration()
                .forumModules("dc3ee5cf2fb9cce8a42b7f653406f4ca0c9951c7"));
    }

    @Test
    public void discord359024MatchesItsBundledSourceButNotThePreviousOta() throws Exception {
        HookConfiguration config = DiscordVersions.find(359024).configuration();
        String base = ForumBundle.sourceHash(header(0xc61fbc03c103191fL,
                "7d3e812b7f90c8e30b72ef913bb3bbd23b636d17"));
        assertEquals(12465, config.forumModules(base).getInt("post"));
        assertNull(config.forumModules(BASE_352017));
        assertNull(config.forumModules(OTA_352017));
        assertNull(DiscordVersions.find(352017).configuration().forumModules(base));
    }

    @Test
    public void rejectsNonHermesHeader() {
        assertThrows(IOException.class,
                () -> ForumBundle.sourceHash(header(0x0102030405060708L, BASE_352017)));
    }

    private static ByteArrayInputStream header(long magic, String hexHash) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream data = new DataOutputStream(out);
        data.writeLong(magic);
        data.writeInt(Integer.reverseBytes(98));
        for (int i = 0; i < hexHash.length(); i += 2) {
            data.writeByte(Integer.parseInt(hexHash.substring(i, i + 2), 16));
        }
        return new ByteArrayInputStream(out.toByteArray());
    }
}
