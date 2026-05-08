package com.campus.trade.service;

import java.util.List;

record AuditAssistantCompletionPayload(
    String summary,
    String recommendedAction,
    String suggestedNote,
    List<String> decisionReasons,
    List<String> riskFlags,
    List<String> missingInformation,
    Boolean needsHumanReview,
    String confidence
) {
}
