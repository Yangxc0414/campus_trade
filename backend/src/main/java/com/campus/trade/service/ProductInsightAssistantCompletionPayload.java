package com.campus.trade.service;

import java.util.List;

record ProductInsightAssistantCompletionPayload(
    String summary,
    String marketPulse,
    List<String> hotSignals,
    List<String> slowSignals,
    List<String> categorySignals,
    List<String> actionSuggestions,
    List<String> riskFlags,
    Boolean needsHumanReview,
    String confidence
) {
}
