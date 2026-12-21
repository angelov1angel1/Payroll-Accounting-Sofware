package ch.angelov.payroll.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
public class TokenInterceptor implements HandlerInterceptor, WebMvcConfigurer {
    private final TokenService tokens;

    public TokenInterceptor(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/users/**");
    }

    @Override
    public boolean preHandle(
        HttpServletRequest request, HttpServletResponse response, Object handler) {
        String header = request.getHeader("Authorization");
        Integer userId = header != null && header.startsWith("Bearer ")
            ? tokens.userIdOf(header.substring("Bearer ".length()))
            : null;
        if (userId == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        // "/users/5/payslips" -> ["", "users", "5", "payslips"]
        String[] path = request.getRequestURI().split("/");
        if (path.length < 3 || !path[2].equals(userId.toString())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }
}
