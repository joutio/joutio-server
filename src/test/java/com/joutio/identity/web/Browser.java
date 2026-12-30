package com.joutio.identity.web;

import jakarta.servlet.http.Cookie;
import org.jspecify.annotations.Nullable;
import org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Un navigateur : il garde le cookie de sa session et le renvoie à chaque requête. */
class Browser {

    private @Nullable Cookie session;

    MvcTestResult send(MockMvcRequestBuilder request) {
        MvcTestResult answer = (session == null ? request : request.cookie(session)).exchange();
        Cookie received = answer.getResponse().getCookie("SESSION");
        if (received != null) {
            session = received.getMaxAge() == 0 ? null : received;
        }
        return answer;
    }

    boolean hasSession() {
        return session != null;
    }
}
