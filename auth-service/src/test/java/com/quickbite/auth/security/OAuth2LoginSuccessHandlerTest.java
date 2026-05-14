package com.quickbite.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.service.AuthService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerTest {

    @Mock
    private AuthService authService;

    @Test
    void redirectsWithTokenAfterSuccessfulOauthLogin() throws Exception {
        OAuth2LoginSuccessHandler handler = new OAuth2LoginSuccessHandler(authService);
        ReflectionTestUtils.setField(handler, "frontendUrl", "http://frontend");
        OAuth2User user = oauthUser(Map.of(
                "email", "oauth@example.com",
                "name", "OAuth User"));
        var authentication = new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
        when(authService.oauthLogin("oauth@example.com", "OAuth User", "GOOGLE"))
                .thenReturn(AuthResponse.builder().token("jwt token").build());
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals("http://frontend/oauth2/redirect?token=jwt+token", response.getRedirectedUrl());
    }

    @Test
    void redirectsWithErrorWhenProviderDoesNotReturnEmail() throws Exception {
        OAuth2LoginSuccessHandler handler = new OAuth2LoginSuccessHandler(authService);
        ReflectionTestUtils.setField(handler, "frontendUrl", "http://frontend");
        OAuth2User user = oauthUser(Map.of("name", "No Email"));
        var authentication = new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        org.assertj.core.api.Assertions.assertThat(response.getRedirectedUrl())
                .startsWith("http://frontend/oauth2/redirect?error=")
                .contains("Email+was+not+returned");
    }

    @Test
    void blankNameFallsBackToEmailPrefix() throws Exception {
        OAuth2LoginSuccessHandler handler = new OAuth2LoginSuccessHandler(authService);
        ReflectionTestUtils.setField(handler, "frontendUrl", "http://frontend");
        OAuth2User user = oauthUser(Map.of(
                "email", "prefix@example.com",
                "name", ""));
        var authentication = new OAuth2AuthenticationToken(user, user.getAuthorities(), "github");
        when(authService.oauthLogin("prefix@example.com", "prefix", "GITHUB"))
                .thenReturn(AuthResponse.builder().token("jwt").build());

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals("http://frontend/oauth2/redirect?token=jwt", response.getRedirectedUrl());
    }

    private OAuth2User oauthUser(Map<String, Object> attributes) {
        return new DefaultOAuth2User(
                java.util.List.of(() -> "ROLE_USER"),
                attributes,
                attributes.containsKey("email") ? "email" : "name");
    }
}
