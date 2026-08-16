package io.github.thekshy.acs.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.thekshy.acs.agent.AgentRegistry;
import io.github.thekshy.acs.agent.AgentService;
import io.github.thekshy.acs.config.ToolSecurityProperties;
import io.github.thekshy.acs.exception.GlobalExceptionHandler;
import io.github.thekshy.acs.model.AgentSummary;
import io.github.thekshy.acs.security.Identity;
import io.github.thekshy.acs.security.IdentityContext;
import io.github.thekshy.acs.security.ToolSecurityGuard;
import io.github.thekshy.acs.store.AuditLogStore;
import io.github.thekshy.acs.tool.ToolPool;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP 层行为：检视端点、404、admin 端点的权限闸（403）。
 * 不触网、不加载 Spring 上下文、不需要 LLM key。
 */
class PlatformApiTest {

    private final AgentRegistry registry = mock(AgentRegistry.class);
    private final AgentService service = mock(AgentService.class);
    private final AuditLogStore auditLog = new AuditLogStore();

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new AgentController(service, registry, new ObjectMapper(),
                    new ToolPool(List.of()), guard(), auditLog))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private static ToolSecurityGuard guard() {
        return new ToolSecurityGuard(new ToolSecurityProperties(), new AuditLogStore(),
                new ObjectMapper());
    }

    @AfterEach
    void cleanup() {
        IdentityContext.clear();
    }

    @Test
    void 列出所有agent() throws Exception {
        when(registry.summaries()).thenReturn(List.of(
                new AgentSummary("after-sales", "售后处理", List.of("query_order"))));
        mvc.perform(get("/api/agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("after-sales"))
                .andExpect(jsonPath("$[0].toolNames[0]").value("query_order"));
    }

    @Test
    void 查询不存在的agent返回404() throws Exception {
        when(registry.summaries()).thenReturn(List.of());
        mvc.perform(get("/api/agents/ghost"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Agent not found"));
    }

    @Test
    void 工具直调_非admin被拒403() throws Exception {
        IdentityContext.set(new Identity(1001L, "customer"));
        mvc.perform(post("/api/tools/query_order/invoke")
                        .contentType("application/json")
                        .content("{\"arguments\":{}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Permission denied"));
    }

    @Test
    void 工具直调_admin但工具不存在返回404() throws Exception {
        IdentityContext.set(new Identity(1L, "admin"));
        mvc.perform(post("/api/tools/ghost_tool/invoke")
                        .contentType("application/json")
                        .content("{\"arguments\":{}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Tool not found"));
    }

    @Test
    void 审计端点_admin可见且返回数组() throws Exception {
        IdentityContext.set(new Identity(1L, "admin"));
        auditLog.record(1001L, "customer", "query_order", true, "identity-injected", "{}");
        mvc.perform(get("/api/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].toolName").value("query_order"))
                .andExpect(jsonPath("$[0].allowed").value(true));
    }

    @Test
    void 审计端点_非admin被拒() throws Exception {
        IdentityContext.set(Identity.anonymous());
        mvc.perform(get("/api/audit"))
                .andExpect(status().isForbidden());
    }
}
