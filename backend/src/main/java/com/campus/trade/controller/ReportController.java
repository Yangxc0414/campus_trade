package com.campus.trade.controller;

import com.campus.trade.dto.ReportDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products/{productId}/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public ReportDtos.ReportView create(@PathVariable Long productId,
                                        @AuthenticationPrincipal UserInfo currentUser,
                                        @Valid @RequestBody ReportDtos.ReportCreateRequest request) {
        return reportService.createReport(productId, currentUser, request);
    }
}
