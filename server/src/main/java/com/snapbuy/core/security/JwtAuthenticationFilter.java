package com.snapbuy.core.security;

import com.snapbuy.modules.auth.service.AccountAccessService;
import com.snapbuy.modules.auth.service.SessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final SessionService sessions;
    private final AccountAccessService users;
    private final com.snapbuy.modules.system.service.PermissionService permissions;
    private final AdminAccess adminAccess;
    private final RequestAttributeSecurityContextRepository requestContext = new RequestAttributeSecurityContextRepository();

    public JwtAuthenticationFilter(SessionService sessions, AccountAccessService users, AdminAccess adminAccess, com.snapbuy.modules.system.service.PermissionService permissions) {
        this.permissions = permissions;
        this.sessions = sessions;
        this.users = users;
        this.adminAccess = adminAccess;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            if (!"POST".equals(request.getMethod())) {
                response.setHeader("Allow", "POST");
                response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                return;
            }
            if (request.getQueryString() != null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
        }
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String userId = sessions.parseUserId(header.substring(7));
            if (userId != null) {
                users.activeRole(userId).ifPresent(role -> {
                    var access = permissions.resolve(userId);
                    if ((!access.userAccess() && !access.adminAccess()) ||
                            !adminAccess.allows(access.backend() ? "ADMIN" : role, request.getHeader("X-Real-IP"))) return;
                    request.setAttribute("snapbuy.actor", userId);
                    var auth = new UsernamePasswordAuthenticationToken(new com.snapbuy.core.secure.SnapBuyUser(userId, role, access), null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    // 仅供同一次 HTTP 请求的异步响应分派使用，不创建登录会话。
                    if (request.isAsyncSupported())
                        requestContext.saveContext(SecurityContextHolder.getContext(), request, response);
                });
            }
        }
        chain.doFilter(request, response);
    }
}
