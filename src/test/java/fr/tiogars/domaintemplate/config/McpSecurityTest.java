package fr.tiogars.domaintemplate.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerJsonMapperAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerStatelessAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.McpServerAnnotationScannerAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.annotations.StatelessServerSpecificationFactoryAutoConfiguration;
import org.springframework.ai.mcp.server.webmvc.autoconfigure.McpServerStatelessWebMvcAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import fr.tiogars.domaintemplate.domains.auth.services.JwtAuthenticationFilter;
import fr.tiogars.domaintemplate.domains.auth.services.JwtTokenService;
import fr.tiogars.domaintemplate.domains.task.mcp.McpTaskTools;
import fr.tiogars.domaintemplate.domains.task.mcp.McpTaskWriteTools;
import fr.tiogars.domaintemplate.domains.task.models.Task;
import fr.tiogars.domaintemplate.domains.task.services.TaskFindAllService;
import fr.tiogars.domaintemplate.domains.task.services.TaskFindByIdService;
import fr.tiogars.domaintemplate.settings.mcp.McpAccessService;
import fr.tiogars.domaintemplate.settings.mcp.McpSettingsController;

@WebMvcTest(McpSettingsController.class)
@Import({SecurityConfiguration.class, McpSecurityConfiguration.class, JwtAuthenticationFilter.class, McpTaskTools.class,
    McpTaskWriteTools.class, McpSecurityTest.SecurityTestConfiguration.class})
@ImportAutoConfiguration({McpServerStatelessWebMvcAutoConfiguration.class, McpServerStatelessAutoConfiguration.class,
    McpServerJsonMapperAutoConfiguration.class, McpServerAnnotationScannerAutoConfiguration.class,
    StatelessServerSpecificationFactoryAutoConfiguration.class})
class McpSecurityTest {

    private static final String SETTINGS = "/api/v1/settings/mcp";
    private static final String MCP_BEARER = "Bearer mcp-test";

    @TestConfiguration
    @EnableWebSecurity
    static class SecurityTestConfiguration {
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private FilterChainProxy security;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private McpAccessService access;

    @MockitoBean
    private TaskFindAllService findAll;

    @MockitoBean
    private TaskFindByIdService findById;

    private MockMvc mvc;

    @BeforeEach
    void configureMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
    }

    @Test
    void settingsRequireAdminAndNeverReturnTheTokenOnRead() throws Exception {
        authenticateJwt("USER");
        mvc.perform(post(SETTINGS).header(HttpHeaders.AUTHORIZATION, "Bearer USER")).andExpect(status().isForbidden());
        mvc.perform(get(SETTINGS).header(HttpHeaders.AUTHORIZATION, MCP_BEARER)).andExpect(status().isForbidden());

        authenticateJwt("ADMIN");
        when(access.rotate()).thenReturn("mcp-issued");
        when(access.isActive()).thenReturn(true);
        mvc.perform(post(SETTINGS).header(HttpHeaders.AUTHORIZATION, "Bearer ADMIN"))
                .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.token").value("mcp-issued"));
        mvc.perform(get(SETTINGS).header(HttpHeaders.AUTHORIZATION, "Bearer ADMIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.endpoint").value("/mcp")).andExpect(jsonPath("$.token").doesNotHaveJsonPath());
        mvc.perform(delete(SETTINGS).header(HttpHeaders.AUTHORIZATION, "Bearer ADMIN")).andExpect(status().isNoContent());
    }

    @Test
    void protocolRejectsMissingOrInvalidTokensAndBrowserOrigins() throws Exception {
        authenticateJwt("ADMIN");
        mvc.perform(rpc("tools/list", "{}")).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        mvc.perform(rpc("tools/list", "{}").header(HttpHeaders.AUTHORIZATION, "Bearer ADMIN"))
                .andExpect(status().isUnauthorized());
        mvc.perform(rpc("tools/list", "{}").header(HttpHeaders.AUTHORIZATION, MCP_BEARER))
                .andExpect(status().isUnauthorized());

        when(access.accepts("mcp-test")).thenReturn(true);
        mvc.perform(rpc("tools/list", "{}").header(HttpHeaders.AUTHORIZATION, MCP_BEARER)
                .header(HttpHeaders.ORIGIN, "https://browser.example")).andExpect(status().isForbidden());
    }

    @Test
    void protocolListsAndCallsOnlyTheReadOnlyTaskTools() throws Exception {
        when(access.accepts("mcp-test")).thenReturn(true);
        Task task = new Task(42L, "EXAMPLE", "Example task", null, Instant.EPOCH, Instant.EPOCH, "admin", "admin");
        when(findAll.findAll()).thenReturn(List.of(task));
        when(findById.findById(42L)).thenReturn(Optional.of(task));

        mvc.perform(rpc("initialize", """
                {"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"test","version":"1"}}
                """).header(HttpHeaders.AUTHORIZATION, MCP_BEARER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.serverInfo.name").value("domaintemplate-api"));
        mvc.perform(rpc("tools/list", "{}").header(HttpHeaders.AUTHORIZATION, MCP_BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.tools[*].name", containsInAnyOrder("list_tasks", "get_task")))
                .andExpect(jsonPath("$.result.tools[*].annotations.readOnlyHint", containsInAnyOrder(true, true)))
                .andExpect(jsonPath("$.result.tools[*].annotations.destructiveHint", everyItem(is(false))));
        mvc.perform(rpc("tools/call", """
                {"name":"list_tasks","arguments":{}}
                """).header(HttpHeaders.AUTHORIZATION, MCP_BEARER))
                .andExpect(status().isOk()).andExpect(toolTextContainsId("$.tasks[0].id"));
        mvc.perform(rpc("tools/call", """
                {"name":"get_task","arguments":{"id":42}}
                """).header(HttpHeaders.AUTHORIZATION, MCP_BEARER))
                .andExpect(status().isOk()).andExpect(toolTextContainsId("$.task.id"));
        mvc.perform(rpc("tools/call", """
                {"name":"get_task","arguments":{"id":99}}
                """).header(HttpHeaders.AUTHORIZATION, MCP_BEARER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").value(true));
    }

    private static ResultMatcher toolTextContainsId(String taskIdPath) {
        return result -> {
            String text = JsonPath.read(result.getResponse().getContentAsString(), "$.result.content[0].text");
            assertThat(JsonPath.<Integer>read(text, taskIdPath)).isEqualTo(42);
        };
    }

    private void authenticateJwt(String role) {
        UserDetails user = User.withUsername(role).password("unused").roles(role).build();
        when(jwtTokenService.extractUsername(role)).thenReturn(Optional.of(role));
        when(userDetailsService.loadUserByUsername(role)).thenReturn(user);
        when(jwtTokenService.isValid(role, user)).thenReturn(true);
    }

    private static MockHttpServletRequestBuilder rpc(String method, String params) {
        return post("/mcp").contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content("""
                        {"jsonrpc":"2.0","id":1,"method":"%s","params":%s}
                        """.formatted(method, params));
    }
}
