package io.github.thekshy.acs.security;

import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.thekshy.acs.config.ToolSecurityProperties;
import io.github.thekshy.acs.store.AuditLogStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 安全拦截链：权限矩阵 + 身份参数注入 + 审计，三个安全性质的直接验证。
 */
class SecurityToolInterceptorTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final AuditLogStore auditLog = new AuditLogStore();

    /** 与 application.yml 中 acs.tool-security 等价的测试矩阵 */
    private ToolSecurityProperties securityProps() {
        ToolSecurityProperties props = new ToolSecurityProperties();
        ToolSecurityProperties.Rule orderRule = new ToolSecurityProperties.Rule();
        orderRule.setRequiredRoles(List.of("customer", "agent", "admin"));
        orderRule.setInjectIdentity(true);
        ToolSecurityProperties.Rule opsRule = new ToolSecurityProperties.Rule();
        opsRule.setRequiredRoles(List.of("agent", "admin"));
        props.setRules(Map.of(
                "query_order", orderRule,
                "list_all_orders", opsRule
        ));
        return props;
    }

    private SecurityToolInterceptor interceptor() {
        return new SecurityToolInterceptor(
                new ToolSecurityGuard(securityProps(), auditLog, mapper));
    }

    private ToolCallRequest request(String toolName, String args, Identity identity) {
        return ToolCallRequest.builder()
                .toolName(toolName)
                .arguments(args)
                .toolCallId("tc-1")
                .context(identity == null ? Map.of() : Map.of(Identity.METADATA_KEY, identity))
                .build();
    }

    /** 捕获透传给真实工具执行的（已注入后的）请求 */
    private final AtomicReference<ToolCallRequest> captured = new AtomicReference<>();
    private final ToolCallHandler captureHandler = req -> {
        captured.set(req);
        return ToolCallResponse.of(req.getToolCallId(), req.getToolName(), "ok");
    };

    @Test
    void 身份参数注入_模型传的userId被登录身份覆盖() throws Exception {
        // 模型（或 prompt 注入）传了别人的 userId=999；登录身份是 1001
        ToolCallResponse response = interceptor().interceptToolCall(
                request("query_order",
                        "{\"orderId\":\"202608120001\",\"userId\":999}",
                        new Identity(1001L, "customer")),
                captureHandler);

        assertTrue(response.getResult().equals("ok"));
        JsonNode args = mapper.readTree(captured.get().getArguments());
        assertEquals(1001L, args.get("userId").asLong(),
                "userId 必须被登录身份覆盖——这是防 prompt 注入越权的关键性质");
        assertEquals("202608120001", args.get("orderId").asText(), "其他参数原样透传");
    }

    @Test
    void 权限矩阵_customer调用坐席工具被软拒绝() {
        ToolCallResponse response = interceptor().interceptToolCall(
                request("list_all_orders", "{}", new Identity(1001L, "customer")),
                captureHandler);

        assertNotNull(response);
        assertFalse(response.getResult() == null || response.getResult().isEmpty());
        assertTrue(response.getResult().contains("无权") || response.getResult().contains("角色"),
                "拒绝话术应说明权限原因: " + response.getResult());
        assertEquals(null, captured.get(), "被拒的工具不应执行");
    }

    @Test
    void 权限矩阵_坐席角色可以调用运营工具() {
        ToolCallResponse response = interceptor().interceptToolCall(
                request("list_all_orders", "{}", new Identity(9001L, "agent")),
                captureHandler);

        assertEquals("ok", response.getResult());
        assertNotNull(captured.get());
    }

    @Test
    void failClosed_无身份调用敏感工具被拒绝() {
        ToolCallResponse response = interceptor().interceptToolCall(
                request("query_order", "{\"orderId\":\"202608120001\"}", Identity.anonymous()),
                captureHandler);

        assertTrue(response.getResult().contains("身份"), "应拒绝并说明需要身份: " + response.getResult());
        assertEquals(null, captured.get());
    }

    @Test
    void 矩阵外工具_匿名也可用() {
        ToolCallResponse response = interceptor().interceptToolCall(
                request("search_knowledge", "{\"query\":\"退货政策\"}", Identity.anonymous()),
                captureHandler);

        assertEquals("ok", response.getResult());
    }

    @Test
    void 审计_放行与拒绝都落审计日志() {
        interceptor().interceptToolCall(
                request("query_order", "{}", new Identity(1001L, "customer")), captureHandler);
        interceptor().interceptToolCall(
                request("query_order", "{}", Identity.anonymous()), captureHandler);

        List<AuditLogStore.AuditEntry> recent = auditLog.recent(10);
        assertEquals(2, recent.size());
        assertTrue(recent.get(0).reason().contains("no-identity"), "最新一条应是拒绝(no-identity)");
        assertTrue(recent.get(1).reason().contains("identity-injected"), "放行应记录注入动作");
        assertFalse(recent.get(0).allowed());
        assertTrue(recent.get(1).allowed());
    }
}
