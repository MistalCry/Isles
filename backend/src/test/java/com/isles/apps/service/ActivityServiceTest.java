package com.isles.apps.service;

import com.isles.apps.dto.ActivityDtos;
import com.isles.apps.entity.ActivitySignup;
import com.isles.apps.entity.ChannelActivity;
import com.isles.apps.mapper.ActivitySignupMapper;
import com.isles.apps.mapper.ChannelActivityMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.notification.service.NotificationService;
import com.isles.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 频道活动单元测试（V10）：报名上限、未发布不可报名、提醒幂等、非管理员只看已发布。
 */
class ActivityServiceTest {

    private ChannelActivityMapper activityMapper;
    private ActivitySignupMapper signupMapper;
    private ChannelAccessService accessService;
    private NotificationService notificationService;
    private ActivityService service;

    @BeforeEach
    void setUp() {
        activityMapper = mock(ChannelActivityMapper.class);
        signupMapper = mock(ActivitySignupMapper.class);
        accessService = mock(ChannelAccessService.class);
        notificationService = mock(NotificationService.class);
        service = new ActivityService(activityMapper, signupMapper, accessService, notificationService,
                mock(UserMapper.class));
    }

    @Test
    void should_hide_non_public_activity_details_and_signup_result_from_regular_viewer() {
        when(activityMapper.selectById("a1")).thenReturn(activity("DRAFT", null));
        when(activityMapper.selectForUpdate("a1")).thenReturn(activity("DRAFT", null));
        when(accessService.permissionsOf("ch-1", "u1")).thenReturn(List.of());

        assertThatThrownBy(() -> service.detail("a1", "u1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ACTIVITY_NOT_FOUND));
        assertThatThrownBy(() -> service.cancelSignup("a1", "u1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ACTIVITY_NOT_FOUND));
        verifyNoInteractions(signupMapper);
    }

    @Test
    void should_reject_shrinking_capacity_below_existing_signups() {
        when(activityMapper.selectForUpdate("a1")).thenReturn(activity("PUBLISHED", 3));
        when(signupMapper.countGoing("a1")).thenReturn(2L);
        var change = new ActivityDtos.SaveActivityRequest("test", null, Instant.now(), null, null, 1);

        assertThatThrownBy(() -> service.update("a1", change, "owner"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
        verify(activityMapper, never()).updateById(any(ChannelActivity.class));
    }

    @Test
    void should_keep_reminder_when_only_title_changes() {
        ChannelActivity row = activity("PUBLISHED", null);
        LocalDateTime sent = row.getStartAt().minusMinutes(22);
        row.setReminderSentAt(sent);
        when(activityMapper.selectForUpdate("a1")).thenReturn(row);
        var change = new ActivityDtos.SaveActivityRequest("new", null,
                row.getStartAt().toInstant(ZoneOffset.UTC), null, null, null);

        service.update("a1", change, "owner");

        assertThat(row.getReminderSentAt()).isEqualTo(sent);
        service.update("a1", new ActivityDtos.SaveActivityRequest(
                "new", null, change.startAt().plusSeconds(3600), null, null, null), "owner");
        assertThat(row.getReminderSentAt()).isNull();
    }

    @Test
    void should_not_query_signups_once_per_activity() {
        ChannelActivity first = activity("PUBLISHED", 5);
        ChannelActivity second = activity("PUBLISHED", 10);
        second.setId("a2");
        when(activityMapper.selectByChannel("ch-1", "PUBLISHED", 20, 0)).thenReturn(List.of(first, second));
        when(signupMapper.summarize(List.of("a1", "a2"), "u1"))
                .thenReturn(List.of(new ActivitySignupMapper.SignupSummary("a2", 3L, true)));

        var result = service.list("ch-1", "u1", null, 1, 20);

        assertThat(result.items()).extracting(ActivityDtos.ActivityView::id).containsExactly("a1", "a2");
        assertThat(result.items()).extracting(ActivityDtos.ActivityView::goingCount).containsExactly(0L, 3L);
        assertThat(result.items()).extracting(ActivityDtos.ActivityView::signedUp).containsExactly(false, true);
        verify(signupMapper).summarize(List.of("a1", "a2"), "u1");
        verify(signupMapper, never()).countGoing(anyString());
        verify(signupMapper, never()).selectByActivityAndUser(anyString(), anyString());
    }

    @Test
    void should_reject_signup_when_full() {
        ChannelActivity activity = activity("PUBLISHED", 1);
        when(activityMapper.selectForUpdate("a1")).thenReturn(activity);
        when(signupMapper.selectByActivityAndUser("a1", "u1")).thenReturn(null);
        when(signupMapper.countGoing("a1")).thenReturn(1L);

        assertThatThrownBy(() -> service.signup("a1", "u1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.ACTIVITY_FULL));
        verify(signupMapper, never()).insert(any(ActivitySignup.class));
    }

    @Test
    void should_reject_signup_for_unpublished_activity() {
        when(activityMapper.selectForUpdate("a1")).thenReturn(activity("DRAFT", null));

        assertThatThrownBy(() -> service.signup("a1", "u1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.ACTIVITY_NOT_PUBLISHED));
    }

    @Test
    void should_remind_signups_only_once() {
        ChannelActivity activity = activity("PUBLISHED", 10);
        when(activityMapper.selectDueReminders(any(), any(), anyInt())).thenReturn(List.of(activity));
        when(activityMapper.claimReminder(eq("a1"), eq(activity.getStartAt()), any())).thenReturn(1, 0);
        when(signupMapper.selectGoing("a1")).thenReturn(List.of(signup("u1"), signup("u2")));

        int first = service.remindDue();
        // 第二次扫描：claimReminder 返回 0（已被抢占），不再发通知
        int second = service.remindDue();

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
        verify(notificationService, times(2)).notifySystem(anyString(), any(), any(), any(), any(),
                eq("活动即将开始"), anyString(), any());
    }

    @Test
    void should_only_show_published_activities_to_non_manager() {
        when(accessService.permissionsOf("ch-1", "u1")).thenReturn(List.of());
        when(activityMapper.countByChannel("ch-1", "PUBLISHED")).thenReturn(0L);
        when(activityMapper.selectByChannel(eq("ch-1"), eq("PUBLISHED"), anyInt(), anyLong())).thenReturn(List.of());

        ActivityDtos.ActivityPage page = service.list("ch-1", "u1", "DRAFT", 1, 20);

        assertThat(page.items()).isEmpty();
        verify(activityMapper).selectByChannel(eq("ch-1"), eq("PUBLISHED"), anyInt(), anyLong());
        verifyNoInteractions(signupMapper);
    }

    private ChannelActivity activity(String status, Integer capacity) {
        ChannelActivity activity = new ChannelActivity();
        activity.setId("a1");
        activity.setChannelId("ch-1");
        activity.setTitle("周末露营");
        activity.setStartAt(LocalDateTime.ofInstant(Instant.ofEpochMilli(System.currentTimeMillis()), ZoneOffset.UTC)
                .plusMinutes(20));
        activity.setStatus(status);
        activity.setCapacity(capacity);
        activity.setCreatedAt(LocalDateTime.now());
        return activity;
    }

    private ActivitySignup signup(String userId) {
        ActivitySignup signup = new ActivitySignup();
        signup.setId("s-" + userId);
        signup.setActivityId("a1");
        signup.setUserId(userId);
        signup.setStatus(ActivitySignup.Status.GOING.name());
        signup.setCreatedAt(LocalDateTime.now());
        return signup;
    }
}
