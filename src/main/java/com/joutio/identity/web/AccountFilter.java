package com.joutio.identity.web;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import com.joutio.identity.service.AccountService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@RequiredArgsConstructor
public class AccountFilter extends OncePerRequestFilter {

    private static final RequestMatcher ADMINISTRATION = PathPatternRequestMatcher.pathPattern("/api/admin/**");

    private final AccountService accounts;
    private final JsonMapper json;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication caller = SecurityContextHolder.getContext().getAuthentication();
        if (!(caller instanceof JwtAuthenticationToken token)) {
            chain.doFilter(request, response);
            return;
        }
        AccountIdentifier account = new AccountIdentifier(UUID.fromString(token.getName()));
        if (accounts.find(account).isEmpty()) {
            refuse(response, detail(HttpStatus.UNAUTHORIZED, "urn:joutio:authentification:unknownUser", "This account no longer exists"));
            return;
        }
        var suspension = accounts.suspension(account);
        if (suspension.isPresent()) {
            ProblemDetail detail = detail(HttpStatus.FORBIDDEN, "urn:joutio:authorization:accountSuspended", "This account is suspended");
            detail.setProperty("suspendedUntil", suspension.get().getUntil());
            detail.setProperty("suspensionReason", suspension.get().getReason());
            refuse(response, detail);
            return;
        }
        // Seul juge de l'administration. Le rôle du jeton date de son émission : ici, un ajout ou un retrait vaut tout de suite.
        if (ADMINISTRATION.matches(request) && accounts.find(account).filter(Account::isStaff).isEmpty()) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return;
        }
        request.setAttribute("me", account.id());
        chain.doFilter(request, response);
    }

    private static ProblemDetail detail(HttpStatus status, String type, String text) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, text);
        detail.setType(URI.create(type));
        return detail;
    }

    private void refuse(HttpServletResponse response, ProblemDetail detail) throws IOException {
        response.setStatus(detail.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), detail);
    }
}
