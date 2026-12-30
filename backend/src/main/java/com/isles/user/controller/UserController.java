package com.isles.user.controller;

import com.isles.common.security.CurrentUserProvider;
import com.isles.post.dto.UserPostPage;
import com.isles.post.service.PostService;
import com.isles.user.dto.UpdateProfileRequest;
import com.isles.user.dto.UserCardResponse;
import com.isles.user.dto.UserResponse;
import com.isles.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户资料接口（docs/05 §2.1）：公开资料/用户卡片可匿名访问，修改资料需登录。
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final PostService postService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/{id}")
    public UserResponse getPublicUser(@PathVariable String id) {
        return userService.getPublicUser(id);
    }

    @GetMapping("/{id}/card")
    public UserCardResponse getUserCard(@PathVariable String id,
                                        @RequestParam(required = false) String channelId) {
        return userService.getUserCard(id, channelId, currentUserProvider.currentUserIdOrNull());
    }

    @PatchMapping("/me")
    public UserResponse updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(currentUserProvider.requireUserId(), request);
    }

    /**
     * 我的帖子（docs/05 §2.1）：可用 {@code channelId} 过滤频道、{@code status}
     * 过滤状态（PUBLISHED/HIDDEN，缺省两者都返回，含作者自己被下架的帖子）、
     * {@code keyword} 搜标题/正文、{@code sort} 排序（latest/oldest/views/comments）。
     * 恒以当前登录用户为作者，无查他人帖子的入口。
     */
    @GetMapping("/me/posts")
    public UserPostPage myPosts(@RequestParam(required = false) String channelId,
                                @RequestParam(required = false) String status,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(required = false) String sort,
                                @RequestParam(required = false) Integer page,
                                @RequestParam(required = false) Integer size) {
        return postService.listMyPosts(currentUserProvider.requireUserId(), channelId, status, keyword,
                sort, page, size);
    }
}
