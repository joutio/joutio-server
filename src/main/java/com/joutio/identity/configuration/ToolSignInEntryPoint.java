package com.joutio.identity.configuration;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

/** Une demande d'autorisation sans session : un outil d'exploitation a sa page de connexion, un joueur celle de l'app. */
class ToolSignInEntryPoint implements AuthenticationEntryPoint {

    /** Les outils n'ont pas le parcours du joueur, ni date de naissance ni conditions : ils ne donnent de jeton qu'au staff. */
    static final Set<String> TOOLS = Set.of("grafana", "argocd");

    private final AuthenticationEntryPoint tools = new LoginUrlAuthenticationEntryPoint("/sign-in");
    private final AuthenticationEntryPoint players;

    ToolSignInEntryPoint(String webUrl) {
        this.players = new LoginUrlAuthenticationEntryPoint(webUrl + "/login");
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException refused)
            throws IOException, ServletException {
        String client = request.getParameter("client_id");
        AuthenticationEntryPoint login = client != null && TOOLS.contains(client) ? tools : players;
        login.commence(request, response, refused);
    }
}
