package com.kh.wineparty.configuration.filter;
import com.kh.wineparty.token.util.TokenUtil;
import io.jsonwebtoken.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {
    private final TokenUtil tokenUtil;
    private final UserDetailsService userDetailsService;
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return "OPTIONS".equals(request.getMethod()) || ("POST".equals(request.getMethod())
          && ("/api/auth/login".equals(path) || "/api/members".equals(path)));
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null) { chain.doFilter(request,response); return; }
        try {
            if (!header.startsWith("Bearer ") || header.length() <= 7) throw new JwtException("잘못된 형식");
            Claims claims = tokenUtil.parseJwt(header.substring(7));
            UserDetails user = userDetailsService.loadUserByUsername(claims.getSubject());
            var auth = new UsernamePasswordAuthenticationToken(user,null,user.getAuthorities());
            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(auth);
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            SecurityContextHolder.clearContext();
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"msg\":\"유효하지 않거나 만료된 로그인입니다.\"}");
            return;
        }
        chain.doFilter(request,response);
    }
}
