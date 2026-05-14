package com.quickbite.auth.security;

import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.service.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
@RequiredArgsConstructor
@Slf4j
public class OAuth2LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final AuthService authService;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        OAuth2User oauth2User = (OAuth2User) authentication.getPrincipal();
        log.debug("OAuth2 success handler triggered for attributes: {}", oauth2User.getAttributes());

        String targetUrl;
        try {
            String email = oauth2User.getAttribute("email");
            String name = oauth2User.getAttribute("name");

            if (email == null || email.isBlank()) {
                throw new IllegalStateException("Email was not returned by OAuth provider");
            }
            if (name == null || name.isBlank()) {
                name = email.split("@")[0];
            }

            String provider = "GOOGLE";
            if (authentication instanceof OAuth2AuthenticationToken oauthToken) {
                provider = oauthToken.getAuthorizedClientRegistrationId()
                        .toUpperCase(Locale.ROOT);
            }

            AuthResponse authResponse = authService.oauthLogin(email, name, provider);
            targetUrl = frontendUrl + "/oauth2/redirect?token="
                    + urlEncode(authResponse.getToken());
        } catch (Exception ex) {
            targetUrl = frontendUrl + "/oauth2/redirect?error="
                    + urlEncode(ex.getMessage());
        }
        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value == null ? "OAuth login failed" : value, StandardCharsets.UTF_8);
    }
}
