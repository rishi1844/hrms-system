package com.hrms_backend.Security;
import com.hrms_backend.Service.CustomUserDetailsService;
import com.hrms_backend.Service.JwtService;
import io.jsonwebtoken.JwtException;
import org.springframework.http.HttpMethod;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Repository.UserRepository;
import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final RequestMatcher APPROVAL_INBOX_REQUEST = new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, "/notifications/me"),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, "/notifications/me/unread"),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, "/notifications/me/unread-count"),
            PathPatternRequestMatcher.pathPattern(HttpMethod.PATCH, "/notifications/me/{id}/read"),
            PathPatternRequestMatcher.pathPattern(HttpMethod.PATCH, "/notifications/me/read-all"));

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final UserRepository userRepo;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService, UserRepository userRepo) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.userRepo = userRepo;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();

        return ("POST".equalsIgnoreCase(request.getMethod())
                && ("/users/register".equals(path)
                || "/auth/login".equals(path)));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {
            String email = jwtService.extractEmail(token);

            if (SecurityContextHolder.getContext().getAuthentication() == null) {

                UserDetails userDetails =
                        userDetailsService.loadUserByUsername(email);

                User user = userRepo.findByEmail(email).orElseThrow(() ->
                        new org.springframework.security.core.userdetails.UsernameNotFoundException(email + " with is not find")
                );

                boolean approved = user.hasApplicationApproval();
                if (!approved && !APPROVAL_INBOX_REQUEST.matches(request)) {
                    SecurityContextHolder.clearContext();

                    response.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "Your account is awaiting HR approval"
                    );
                    return;
                }

                if (email.equals(userDetails.getUsername()) && userDetails.isEnabled()) {

                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    approved ? userDetails.getAuthorities() : List.of()
                            );

                    authentication.setDetails(
                            new WebAuthenticationDetailsSource()
                                    .buildDetails(request)
                    );

                    SecurityContextHolder.getContext()
                            .setAuthentication(authentication);
                }
            }
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid or expired JWT token"
            );
            return;
        } catch (org.springframework.security.core.userdetails.UsernameNotFoundException ex) {
            SecurityContextHolder.clearContext();
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "User not found"
            );
            return;
        }

        filterChain.doFilter(request, response);
    }
}
