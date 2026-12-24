package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.service.PhoneFriendSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user/follow")
public class PhoneFriendSearchController {
    private final PhoneFriendSearchService searchService;

    @GetMapping("/search-by-phone")
    public Result<List<FollowUserDTO>> search(@RequestParam String phone) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        return Result.success(searchService.search(userId, phone));
    }
}
