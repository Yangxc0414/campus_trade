package com.campus.trade.service;

import java.util.List;

record SellerReputationInsightCompletionPayload(
    String summaryText,
    List<String> strengths,
    List<String> watchouts,
    String confidence
) {
}
