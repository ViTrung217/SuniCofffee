package vn.sunicoffee.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Keep admin sessions in the management workspace; never redirect a shopping write into a GET. */
public class AdminAreaFilter extends OncePerRequestFilter {
    private static final Set<String> CUSTOMER_AREAS = Set.of(
        "products", "cart", "checkout", "orders", "favorites", "chat", "support", "register", "login");

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String path = request.getServletPath();
        // Mock/forward dispatches may have no servletPath. Keep context-path deployments supported.
        if (path.isEmpty()) path = request.getRequestURI().substring(request.getContextPath().length());
        String area = path.startsWith("/") ? path.substring(1).split("/", 2)[0] : "";
        if (RoleAwareAuthenticationSuccessHandler.isAdmin(SecurityContextHolder.getContext().getAuthentication())
                && (path.equals("/") || CUSTOMER_AREAS.contains(area))) {
            if (request.getMethod().equals("GET") || request.getMethod().equals("HEAD")) {
                response.sendRedirect(request.getContextPath() + "/admin/revenue");
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        chain.doFilter(request, response);
    }
}
