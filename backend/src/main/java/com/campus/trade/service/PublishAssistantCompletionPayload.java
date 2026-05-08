package com.campus.trade.service;

import java.util.List;

record PublishAssistantCompletionPayload(
    String suggestedTitle,
    String suggestedDescription,
    List<String> missingFields,
    List<String> riskFlags,
    List<String> improvementTips,
    Boolean needsHumanReview,
    String confidence
) {
}
