package com.campus.trade.service;

import java.util.List;

public record OracleInsightAssistantCompletionPayload(
    String summary,
    String answer,
    List<String> keyFindings,
    List<String> actionSuggestions,
    List<String> riskFlags,
    String confidence
) {
}
