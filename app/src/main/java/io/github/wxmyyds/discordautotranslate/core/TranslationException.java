package io.github.wxmyyds.discordautotranslate.core;

import androidx.annotation.Nullable;

/** 翻译流程中的失败异常；只保留原始错误消息与底层原因。 */
public class TranslationException extends Exception {

    public TranslationException(String message) {
        super(message);
    }

    public TranslationException(String message, Throwable cause) {
        super(message, cause);
    }

    /** 返回异常的原始消息；消息缺失时回退到异常类型名。 */
    public static String originalMessage(@Nullable Throwable failure) {
        if (failure == null) {
            return "未知错误";
        }
        String message = failure.getMessage();
        return message == null || message.trim().isEmpty()
                ? failure.getClass().getSimpleName() : message;
    }
}
