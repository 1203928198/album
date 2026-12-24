package com.example.ht.base;

import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/***
 * 主要用于用户权限的获取
 *
 * @author xiesz
 * @date 2026-07-14
 */
@Slf4j
@Component
public class AuthService {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 获取当前请求对象
     * 这是核心修改：通过 RequestContextHolder 获取当前线程绑定的 Request
     */
    private HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        return attributes.getRequest();
    }


    /**
     * 从请求中获取用户ID
     */
    public Long getUserIdFromRequest() {
        try {
            HttpServletRequest request = getCurrentRequest();
            String authHeader = request.getHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return null;
            }

            String token = authHeader.substring(7);
            String userIdStr = jwtUtil.getUserIdFromToken(token);
            return Long.parseLong(userIdStr);

        } catch (Exception e) {
            log.warn("获取用户ID失败", e);
            return null;
        }
    }


    /***
     * 直接从request中获取 数据
     * @return
     */
    public User getUserFromToken(){
        Long userId = getUserIdFromRequest();
        // 获取用户信息
        User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        return  user;
    }

}
