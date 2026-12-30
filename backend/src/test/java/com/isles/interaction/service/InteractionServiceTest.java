package com.isles.interaction.service;

import com.isles.channel.audit.AuditLogService;
import com.isles.channel.service.ChannelAccessService;
import com.isles.comment.mapper.CommentLikeMapper;
import com.isles.comment.mapper.CommentMapper;
import com.isles.notification.service.NotificationService;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostLike;
import com.isles.post.mapper.PostLikeMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.user.entity.User;
import com.isles.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InteractionServiceTest {

    private PostMapper postMapper;
    private PostLikeMapper postLikeMapper;
    private UserMapper userMapper;
    private InteractionService service;

    @BeforeEach
    void setUp() {
        postMapper = mock(PostMapper.class);
        postLikeMapper = mock(PostLikeMapper.class);
        userMapper = mock(UserMapper.class);
        service = new InteractionService(
                postMapper,
                postLikeMapper,
                mock(CommentMapper.class),
                mock(CommentLikeMapper.class),
                mock(ChannelAccessService.class),
                mock(NotificationService.class),
                mock(AuditLogService.class),
                userMapper);
    }

    @Test
    void ai_like_adds_one_view() {
        when(postMapper.selectById("post-1")).thenReturn(post());
        when(postLikeMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.selectById("agent-1")).thenReturn(user("agent-1", true));

        service.likePost("post-1", "agent-1");

        verify(postLikeMapper).insert(any(PostLike.class));
        verify(postMapper).addLikeCount("post-1", 1);
        verify(postMapper).addViewCount("post-1");
    }

    @Test
    void human_like_does_not_add_view() {
        when(postMapper.selectById("post-1")).thenReturn(post());
        when(postLikeMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.selectById("user-2")).thenReturn(user("user-2", false));

        service.likePost("post-1", "user-2");

        verify(postLikeMapper).insert(any(PostLike.class));
        verify(postMapper).addLikeCount("post-1", 1);
        verify(postMapper, never()).addViewCount("post-1");
    }

    private Post post() {
        Post post = new Post();
        post.setId("post-1");
        post.setChannelId("ch-1");
        post.setAuthorId("author-1");
        post.setStatus(Post.Status.PUBLISHED.name());
        post.setLikeCount(0L);
        post.setViewCount(0L);
        return post;
    }

    private User user(String id, boolean agent) {
        User user = new User();
        user.setId(id);
        user.setUsername(id);
        user.setIsAgent(agent);
        return user;
    }
}
