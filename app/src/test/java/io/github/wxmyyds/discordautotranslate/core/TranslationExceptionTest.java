package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

/** A translation failure carries only its original message and optional cause. */
public class TranslationExceptionTest {

    @Test
    public void messageAndCauseArePreservedWithoutClassification() {
        Throwable cause = new IllegalStateException("cause");
        TranslationException simple = new TranslationException("原始错误");
        assertEquals("原始错误", simple.getMessage());
        assertNull(simple.getCause());

        TranslationException withNullMessage = new TranslationException((String) null);
        assertNull(withNullMessage.getMessage());

        TranslationException withCause = new TranslationException("原始错误", cause);
        assertEquals("原始错误", withCause.getMessage());
        assertSame(cause, withCause.getCause());
    }

    @Test
    public void originalMessageUsesThrowableMessageAndFallsBackToTypeName() {
        assertEquals("未知错误", TranslationException.originalMessage(null));
        assertEquals("原始错误", TranslationException.originalMessage(
                new TranslationException("原始错误")));
        assertEquals("boom", TranslationException.originalMessage(
                new IllegalStateException("boom", new RuntimeException("nested"))));
        assertEquals("IllegalStateException", TranslationException.originalMessage(
                new IllegalStateException()));
        assertEquals("IllegalStateException", TranslationException.originalMessage(
                new IllegalStateException("   ")));
        assertEquals("boom", TranslationException.originalMessage(
                new Throwable("boom")));
    }
}
