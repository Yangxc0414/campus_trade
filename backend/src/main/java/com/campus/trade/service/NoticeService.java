package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.MeaningfulTextGuard;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.model.SystemNotice;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.SystemNoticeRepository;
import com.campus.trade.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeService {

    private final SystemNoticeRepository systemNoticeRepository;
    private final UserRepository userRepository;

    public List<NoticeDtos.NoticeView> activeNotices() {
        return systemNoticeRepository.findByNoticeStatusOrderByPinnedDescCreatedTimeDesc(StatusValues.NOTICE_ACTIVE)
            .stream()
            .map(this::toView)
            .toList();
    }

    public List<NoticeDtos.NoticeView> allNotices() {
        return systemNoticeRepository.findAllByOrderByPinnedDescCreatedTimeDesc()
            .stream()
            .map(this::toView)
            .toList();
    }

    @Transactional
    public NoticeDtos.NoticeView create(UserInfo currentUser, NoticeDtos.NoticeForm form) {
        SystemNotice saved = systemNoticeRepository.save(SystemNotice.builder()
            .title(normalizeNoticeTitle(form.getTitle()))
            .content(normalizeNoticeContent(form.getContent()))
            .noticeType(normalizeType(form.getNoticeType()))
            .noticeStatus(Boolean.TRUE.equals(form.getActive()) ? StatusValues.NOTICE_ACTIVE : StatusValues.NOTICE_INACTIVE)
            .pinned(Boolean.TRUE.equals(form.getPinned()) ? 1 : 0)
            .createdBy(userRepository.getReferenceById(currentUser.getUserId()))
            .build());
        return toView(saved);
    }

    @Transactional
    public NoticeDtos.NoticeView update(Long noticeId, NoticeDtos.NoticeForm form) {
        SystemNotice notice = requireNotice(noticeId);
        notice.setTitle(normalizeNoticeTitle(form.getTitle()));
        notice.setContent(normalizeNoticeContent(form.getContent()));
        notice.setNoticeType(normalizeType(form.getNoticeType()));
        notice.setNoticeStatus(Boolean.TRUE.equals(form.getActive()) ? StatusValues.NOTICE_ACTIVE : StatusValues.NOTICE_INACTIVE);
        notice.setPinned(Boolean.TRUE.equals(form.getPinned()) ? 1 : 0);
        return toView(systemNoticeRepository.save(notice));
    }

    @Transactional
    public void delete(Long noticeId) {
        systemNoticeRepository.delete(requireNotice(noticeId));
    }

    private SystemNotice requireNotice(Long noticeId) {
        return systemNoticeRepository.findById(noticeId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "公告不存在"));
    }

    private String normalizeType(String noticeType) {
        String normalized = noticeType == null ? "" : noticeType.trim().toUpperCase();
        if (StatusValues.NOTICE_GENERAL.equals(normalized) || StatusValues.NOTICE_MAINTENANCE.equals(normalized)) {
            return normalized;
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "公告类型只支持 NOTICE 或 MAINTENANCE");
    }

    private String normalizeNoticeTitle(String title) {
        return MeaningfulTextGuard.normalizeRequiredText(
            title,
            "公告标题不能为空",
            "公告标题疑似编码异常，请重新输入后再提交"
        );
    }

    private String normalizeNoticeContent(String content) {
        return MeaningfulTextGuard.normalizeRequiredText(
            content,
            "公告内容不能为空",
            "公告内容疑似编码异常，请重新输入后再提交"
        );
    }

    private NoticeDtos.NoticeView toView(SystemNotice notice) {
        return new NoticeDtos.NoticeView(
            notice.getNoticeId(),
            notice.getTitle(),
            notice.getContent(),
            notice.getNoticeType(),
            notice.getNoticeStatus(),
            notice.getPinned() != null && notice.getPinned() == 1,
            notice.getCreatedTime(),
            notice.getUpdatedTime(),
            notice.getCreatedBy().getUserId(),
            notice.getCreatedBy().getUsername()
        );
    }
}
