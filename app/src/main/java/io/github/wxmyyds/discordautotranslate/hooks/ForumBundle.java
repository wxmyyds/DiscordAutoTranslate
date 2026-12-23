package io.github.wxmyyds.discordautotranslate.hooks;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Read only the fixed Hermes header, from the bundle actually being loaded. */
final class ForumBundle {
    private ForumBundle() {}

    static String sourceHash(InputStream stream) throws IOException {
        DataInputStream header = new DataInputStream(stream);
        if (header.readLong() != 0xc61fbc03c103191fL) throw new IOException("Not Hermes bytecode");
        header.readInt(); // bytecode version
        byte[] hash = new byte[20];
        header.readFully(hash);
        StringBuilder actual = new StringBuilder(40);
        for (byte value : hash) actual.append(Integer.toHexString(256 + (value & 255)).substring(1));
        return actual.toString();
    }
}
