package vn.sunicoffee;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;
import vn.sunicoffee.config.AccountPrincipal;
import vn.sunicoffee.domain.Role;
import vn.sunicoffee.repository.UserRepository;
import vn.sunicoffee.service.UserService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminExperienceIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserService userService;
    @Autowired UserRepository users;
    static final String ADMIN = "workspace-admin@example.test";
    static final String CUSTOMER = "workspace-customer@example.test";
    static final String PASSWORD = "Workspace!2026";

    @BeforeEach void accounts() {
        userService.create("Admin workspace", ADMIN, PASSWORD, Role.ADMIN);
        userService.create("Customer workspace", CUSTOMER, PASSWORD, Role.CUSTOMER);
    }

    @Test void adminLoginAlwaysLandsOnAnalyticsAndDiscardsSavedShoppingRequest() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(get("/cart").session(session)).andExpect(status().is3xxRedirection());
        assertThat(session.getAttribute("SPRING_SECURITY_SAVED_REQUEST")).isNotNull();
        mvc.perform(post("/login").session(session).with(csrf()).param("email", ADMIN).param("password", PASSWORD))
            .andExpect(redirectedUrl("/admin/revenue"));
        assertThat(session.getAttribute("SPRING_SECURITY_SAVED_REQUEST")).isNull();
        mvc.perform(get("/admin").session(session)).andExpect(redirectedUrl("/admin/revenue"));
        mvc.perform(get("/admin/revenue").session(session)).andExpect(status().isOk());
    }

    @Test void customersKeepSavedDestinationAndCannotAccessManagement() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(get("/cart").session(session)).andExpect(status().is3xxRedirection());
        mvc.perform(post("/login").session(session).with(csrf()).param("email", CUSTOMER).param("password", PASSWORD))
            .andExpect(redirectedUrlPattern("http://localhost/cart*"));
        mvc.perform(get("/cart").session(session)).andExpect(status().isOk());
        mvc.perform(get("/admin/revenue").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/").session(session)).andExpect(content().string(containsString("shop-header")))
            .andExpect(content().string(not(containsString("id=\"admin-sidebar\""))));
    }

    @Test void adminPagesHaveManagementChromeWithoutShoppingAssetsOrLinks() throws Exception {
        for (String path : new String[]{"/admin/revenue", "/admin/products", "/admin/categories", "/admin/orders",
                "/admin/inventory", "/admin/users", "/admin/support", "/account", "/account/password"}) {
            String html = mvc.perform(get(path).with(user(ADMIN).roles("ADMIN")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(html).contains("admin-workspace", "id=\"admin-sidebar\"", "/css/admin.css", "aria-current=\"page\"")
                .doesNotContain("shop-header", "/js/storefront.js", "/js/chat-widget.js", "href=\"/cart\"", "href=\"/orders\"", "href=\"/favorites\"");
        }
    }

    @Test void adminShoppingReadsRedirectButWritesAreForbidden() throws Exception {
        for (String path : new String[]{"/", "/products", "/products/1", "/cart", "/checkout", "/orders",
                "/orders/1", "/favorites", "/chat", "/support", "/login", "/register"}) {
            mvc.perform(get(path).with(user(ADMIN).roles("ADMIN"))).andExpect(redirectedUrl("/admin/revenue"));
        }
        for (String path : new String[]{"/cart/add", "/checkout", "/products/1/favorite", "/products/1/reviews", "/chat/messages"}) {
            mvc.perform(post(path).with(user(ADMIN).roles("ADMIN")).with(csrf()))
                .andExpect(status().isForbidden());
        }
    }

    @Test void disabledAdminIsLoggedOutBeforeWorkspaceRedirect() throws Exception {
        var admin = users.findByEmail(ADMIN).orElseThrow();
        var principal = new AccountPrincipal(admin);
        admin.setEnabled(false); users.saveAndFlush(admin);
        mvc.perform(get("/cart").with(user(principal))).andExpect(redirectedUrl("/login?expired"));
    }

    @Test void analyticsHandlesEmptyDataAndInvalidDatesWithoutInventedMetrics() throws Exception {
        mvc.perform(get("/admin/revenue").with(user(ADMIN).roles("ADMIN")).param("from", "1970-01-01").param("to", "1970-01-02"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("Chưa có đơn hoàn thành")))
            .andExpect(content().string(not(containsString("class=\"chart-day\""))));
        mvc.perform(get("/admin/revenue").with(user(ADMIN).roles("ADMIN")).param("from", "2026-12-10").param("to", "2026-12-01"))
            .andExpect(status().isOk()).andExpect(model().attributeExists("error"))
            .andExpect(content().string(containsString("admin-sidebar")));
    }
}
