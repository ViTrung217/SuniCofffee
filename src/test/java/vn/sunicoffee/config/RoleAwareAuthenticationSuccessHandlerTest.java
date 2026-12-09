package vn.sunicoffee.config;

import java.time.Instant;
import java.util.Map;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import vn.sunicoffee.domain.AppUser;
import vn.sunicoffee.domain.Role;
import static org.assertj.core.api.Assertions.assertThat;

class RoleAwareAuthenticationSuccessHandlerTest {
    @Test void googleAdminUsesDatabaseRoleAndRespectsContextPath() throws Exception {
        var account = new AppUser();
        account.setEmail("admin@example.test"); account.setPasswordHash("unused"); account.setRole(Role.ADMIN);
        var token = new OidcIdToken("fake-test-token", Instant.now(), Instant.now().plusSeconds(60), Map.of("sub", "google-id"));
        var identity = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
        var principal = new GooglePrincipal(account, identity);
        var auth = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
        var request = new MockHttpServletRequest("GET", "/suni/login/oauth2/code/google");
        request.setContextPath("/suni");
        var response = new MockHttpServletResponse();
        new RoleAwareAuthenticationSuccessHandler().onAuthenticationSuccess(request, response, auth);
        assertThat(response.getRedirectedUrl()).isEqualTo("/suni/admin/revenue");
    }

    @Test void adminLookingEmailWithoutAdminRoleKeepsCustomerDestination() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var auth = new UsernamePasswordAuthenticationToken("admin@example.test", "unused",
            List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
        new RoleAwareAuthenticationSuccessHandler().onAuthenticationSuccess(request, response, auth);
        assertThat(response.getRedirectedUrl()).isEqualTo("/");
    }
}
