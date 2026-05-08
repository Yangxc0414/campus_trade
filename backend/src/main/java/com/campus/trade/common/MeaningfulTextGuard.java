package com.campus.trade.common;

import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;

public final class MeaningfulTextGuard {

    private MeaningfulTextGuard() {
    }

    public static String normalizeRequiredText(String value, String blankMessage, String corruptedMessage) {
        String normalized = value == null ? "" : value.trim();
        if (!StringUtils.hasText(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, blankMessage);
        }
        if (looksLikeCorruptedQuestionText(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, corruptedMessage);
        }
        return normalized;
    }

    public static boolean looksLikeCorruptedQuestionText(String text) {
        String condensed = text == null ? "" : text.replaceAll("\\s+", "");
        if (condensed.isEmpty()) {
            return true;
        }

        String withoutQuestionMarks = condensed
            .replace("?", "")
            .replace("？", "");
        if (withoutQuestionMarks.isEmpty()) {
            return true;
        }

        String withoutPunctuation = withoutQuestionMarks.replaceAll("[,，.。!！:：;；、~`'\"“”‘’()（）\\[\\]{}<>《》…—_\\-+/\\\\|]+", "");
        if (withoutPunctuation.isEmpty()) {
            return true;
        }

        String withoutDigits = withoutPunctuation.replaceAll("[0-9]+", "");
        return withoutDigits.isEmpty();
    }
}
