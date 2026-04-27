package com.tour.nexus;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class NexusAuthFilter extends OncePerRequestFilter {
    public static final String PRINCIPAL_ATTRIBUTE = "nexusPrincipal";

    private static final Set<String> PUBLIC_PATHS = new HashSet<String>(Arrays.asList(
        "/api/nexus/v1/auth/token",
        "/api/nexus/v1/health"
    ));

    @Autowired
    private NexusJwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
        String path = req.getRequestURI();
        if (path == null || !path.startsWith("/api/nexus/")) {
            chain.doFilter(req, res);
            return;
        }
        if ("OPTIONS".equalsIgnoreCase(req.getMethod()) || PUBLIC_PATHS.contains(path)) {
            chain.doFilter(req, res);
            return;
        }
        String auth = req.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            writeUnauthorized(res, "Missing bearer token");
            return;
        }
        try {
            NexusPrincipal principal = this.jwtUtil.validateToken(auth.substring(7).trim());
            req.setAttribute(PRINCIPAL_ATTRIBUTE, principal);
            chain.doFilter(req, res);
        }
        catch (Exception e) {
            writeUnauthorized(res, "Invalid or expired token");
        }
    }

    private void writeUnauthorized(HttpServletResponse res, String message) throws IOException {
        res.setStatus(401);
        res.setContentType("application/json");
        res.getWriter().write("{\"resultCode\":401,\"msg\":\"" + message.replace("\"", "\\\"") + "\"}");
    }
}
