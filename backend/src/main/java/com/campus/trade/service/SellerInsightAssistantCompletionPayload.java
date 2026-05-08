package com.campus.trade.service;

import java.util.List;

record SellerInsightAssistantCompletionPayload(
    String summary,
    String reputationPulse,
    List<String> strongSignals,
    List<String> riskSignals,
    List<String> sampleSignals,
    List<String> actionSuggestions,
    List<String> riskFlags,
    Boolean needsHumanReview,
    String confidence
) {
}
