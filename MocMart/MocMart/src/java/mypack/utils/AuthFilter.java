package mypack.utils;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;
import mypack.ebeans.User;

@WebFilter(urlPatterns = {"/admin/*", "/secure/*"})
public class AuthFilter implements Filter {

    private static final Set<String> STAFF_ALLOWED_PAGES = Set.of(
            "/admin/dashboard.xhtml",
            "/admin/order.xhtml",
            "/admin/orderDetail.xhtml",
            "/admin/review.xhtml",
            "/admin/myShift.xhtml",
            "/admin/mySalary.xhtml",
            "/admin/chat.xhtml",
            "/admin/export-excel"
    );

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        HttpSession session = request.getSession(false);

        String ctx = request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.substring(ctx.length());

        User loggedUser = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (loggedUser == null) {
            response.sendRedirect(ctx + "/login.xhtml");
            return;
        }

        if (Boolean.TRUE.equals(loggedUser.getMustChangePassword()) && !path.equals("/secure/changePassword.xhtml")) {
            response.sendRedirect(ctx + "/secure/changePassword.xhtml");
            return;
        }

        if ("/secure/myReviews.xhtml".equals(path) && !"Customer".equals(loggedUser.getRole())) {
            response.sendRedirect(ctx + "/index.xhtml");
            return;
        }

        if (path.startsWith("/admin/")) {
            String role = loggedUser.getRole();
            if (!"Admin".equals(role) && !"Staff".equals(role)) {
                response.sendRedirect(ctx + "/index.xhtml");
                return;
            }
            if ("Staff".equals(role) && !STAFF_ALLOWED_PAGES.contains(path)) {
                response.sendRedirect(ctx + "/admin/dashboard.xhtml?forbidden=1");
                return;
            }
        }

        chain.doFilter(req, res);
    }
}
