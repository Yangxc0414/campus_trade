package com.campus.trade.controller;

import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.service.NoticeService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public List<NoticeDtos.NoticeView> list() {
        return noticeService.activeNotices();
    }
}
