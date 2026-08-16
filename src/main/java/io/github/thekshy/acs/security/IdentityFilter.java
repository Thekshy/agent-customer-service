package io.github.thekshy.acs.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从 HTTP 头解析身份，放入 {@link IdentityContext}。
 *
 * <p>演示约定：{@code X-User-Id: 1001} + {@code X-User-Role: customer}。
 * 缺省为匿名（role=anonymous，userId=null）——匿名用户仍可对话，
 * 但权限矩阵里的敏感工具会被 fail-closed 拒绝。
 *
 * <p>生产替换点：这里换成 JWT 解码 + 签名校验即可，下游全部无感。
 */
@Component
@Order(1)
public class IdentityFilter extends OncePerRequestFilter {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            Long userId = parseUserId(request.getHeader(HEADER_USER_ID));
            String role = parseRole(request.getHeader(HEADER_USER_ROLE), userId);
            IdentityContext.set(new Identity(userId, role));
            filterChain.doFilter(request, response);
        } finally {
            IdentityContext.clear();
        }
    }

    private Long parseUserId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String parseRole(String raw, Long userId) {
        if (raw != null && !raw.isBlank()) {
            return raw.trim().toLowerCase();
        }
        // 有 userId 没给角色时给默认角色，避免演示时到处填头
        return userId != null ? Identity.ROLE_CUSTOMER : Identity.ROLE_ANONYMOUS;
    }
}
