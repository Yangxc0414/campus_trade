package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.model.SystemNotice;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.SystemNoticeRepository;
import com.campus.trade.repository.UserRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class NoticeServiceTest {

    @Mock
    private SystemNoticeRepository systemNoticeRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NoticeService noticeService;

    @Test
    void createRejectsCorruptedQuestionMarkTitle() {
        UserInfo currentUser = user(1L, "admin", StatusValues.ROLE_ADMIN);
        NoticeDtos.NoticeForm form = new NoticeDtos.NoticeForm();
        form.setTitle("????????0323");
        form.setContent("今晚 22:00 进行例行维护");
        form.setNoticeType(StatusValues.NOTICE_GENERAL);
        form.setActive(true);
        form.setPinned(false);

        assertThatThrownBy(() -> noticeService.create(currentUser, form))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(apiException.getMessage()).contains("编码异常");
            });
    }

    @Test
    void createTrimsAndPersistsNoticeFields() {
        UserInfo currentUser = user(1L, "admin", StatusValues.ROLE_ADMIN);
        NoticeDtos.NoticeForm form = new NoticeDtos.NoticeForm();
        form.setTitle("  周三晚间维护通知  ");
        form.setContent("  今晚 22:00 至 23:00 将进行系统维护。  ");
        form.setNoticeType(StatusValues.NOTICE_MAINTENANCE);
        form.setActive(true);
        form.setPinned(true);

        when(userRepository.getReferenceById(currentUser.getUserId())).thenReturn(currentUser);
        when(systemNoticeRepository.save(any(SystemNotice.class))).thenAnswer(invocation -> {
            SystemNotice notice = invocation.getArgument(0);
            notice.setNoticeId(12L);
            notice.setCreatedBy(currentUser);
            notice.setCreatedTime(LocalDateTime.of(2026, 4, 14, 21, 10));
            notice.setUpdatedTime(LocalDateTime.of(2026, 4, 14, 21, 10));
            return notice;
        });

        NoticeDtos.NoticeView view = noticeService.create(currentUser, form);

        assertThat(view.noticeId()).isEqualTo(12L);
        assertThat(view.title()).isEqualTo("周三晚间维护通知");
        assertThat(view.content()).isEqualTo("今晚 22:00 至 23:00 将进行系统维护。");
        assertThat(view.noticeType()).isEqualTo(StatusValues.NOTICE_MAINTENANCE);
        assertThat(view.noticeStatus()).isEqualTo(StatusValues.NOTICE_ACTIVE);
        assertThat(view.pinned()).isTrue();
    }

    private UserInfo user(Long userId, String username, String role) {
        return UserInfo.builder()
            .userId(userId)
            .username(username)
            .role(role)
            .build();
    }
}
