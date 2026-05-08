package com.campus.trade.service;

import java.util.List;

record SupportAssistantCompletionPayload(
    String issueSummary,
    String replyDraft,
    List<String> missingInformation,
    List<String> riskFlags,
    Boolean needsHumanReview,
    String confidence
) {
}
