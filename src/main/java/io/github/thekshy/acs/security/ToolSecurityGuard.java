package io.github.thekshy.acs.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.thekshy.acs.config.ToolSecurityProperties;
import io.github.thekshy.acs.store.AuditLogStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 工具安全守卫：权限矩阵校验 + 身份参数注入 + 审计，三合一的统一裁决点。
 *
 * <p>两个调用方共用同一套规则：
 * <ul>
 *   <li>{@code SecurityToolInterceptor} —— Agent Loop 内的工具执行（框架拦截链回调）</li>
 *   <li>{@code AgentController} 的工具直调端点 —— HTTP 层调试入口</li>
 * </ul>
 *
 * <p>核心原则：<b>模型可以请求调用任何工具，但能不能执行、以谁的身份执行，后端说了算。</b>
 */
@Component
public class ToolSecurityGuard {

    private static final Logger log = LoggerFactory.getLogger(ToolSecurityGuard.class);

    private final ToolSecurityProperties properties;
    private final AuditLogStore auditLog;
    private final ObjectMapper objectMapper;

    public ToolSecurityGuard(ToolSecurityProperties properties,
                             AuditLogStore auditLog,
                             ObjectMapper objectMapper) {
        this.properties = properties;
        this.auditLog = auditLog;
        this.objectMapper = objectMapper;
    }

    /**
     * 裁决一次工具调用。
     *
     * @param toolName 工具名
     * @param argsJson 模型（或调试端点）给的参数 JSON
     * @param identity 调用者身份
     * @return 裁决结果：allowed=true 时携带注入后的参数；allowed=false 时携带喂回模型的拒绝话术
     */
    public GuardDecision check(String toolName, String argsJson, Identity identity) {
        ToolSecurityProperties.Rule rule = properties.getRules().get(toolName);

        // ① 矩阵外工具：默认放行（知识检索类）；开启 deny-unlisted 则要求登录
        if (rule == null) {
            if (properties.isDenyUnlisted() && identity.isAnonymous()) {
                return deny(toolName, identity, argsJson, "no-identity",
                        "该工具需要登录后使用，请先登录。");
            }
            return allow(toolName, identity, argsJson, argsJson, "not-listed");
        }

        // ② fail-closed：矩阵内工具必须携带身份
        if (identity == null || identity.isAnonymous()) {
            return deny(toolName, identity, argsJson, "no-identity",
                    "该工具需要登录身份，当前请求未携带身份，已拒绝执行。");
        }

        // ③ 权限矩阵：角色不在名单内 → 拒绝
        if (!rule.getRequiredRoles().isEmpty() && !rule.getRequiredRoles().contains(identity.role())) {
            return deny(toolName, identity, argsJson, "role-denied",
                    "当前角色（" + identity.role() + "）无权使用工具 " + toolName + "。");
        }

        // ④ 参数注入：不信任模型传的 userId，用登录身份覆盖
        if (rule.isInjectIdentity() && identity.userId() != null) {
            String sanitized = injectUserId(argsJson, identity.userId());
            return allow(toolName, identity, argsJson, sanitized, "identity-injected");
        }

        return allow(toolName, identity, argsJson, argsJson, "role-allowed");
    }

    /**
     * 把 userId 强制写入参数 JSON——模型给的任何 userId 都会被覆盖。
     * 这意味着即使 prompt 注入诱导模型调用 query_order，它也只能查到当前登录用户自己的订单。
     */
    private String injectUserId(String argsJson, Long userId) {
        Map<String, Object> args = parseArgs(argsJson);
        args.put("userId", userId);
        return writeArgs(args);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArgs(String argsJson) {
        if (argsJson == null || argsJson.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(argsJson, Map.class);
            return parsed instanceof LinkedHashMap<?, ?> linked
                    ? (LinkedHashMap<String, Object>) linked
                    : new LinkedHashMap<>(parsed);
        } catch (JsonProcessingException e) {
            // 参数不是合法 JSON：丢弃原始值，从干净状态开始注入
            return new LinkedHashMap<>();
        }
    }

    private String writeArgs(Map<String, Object> args) {
        try {
            return objectMapper.writeValueAsString(args);
        } catch (JsonProcessingException e) {
            // LinkedHashMap 可序列化，此处实际不可达
            return "{}";
        }
    }

    private GuardDecision allow(String toolName, Identity identity, String originalArgs,
                                String sanitizedArgs, String reason) {
        audit(toolName, identity, true, reason, sanitizedArgs);
        return new GuardDecision(true, sanitizedArgs, null);
    }

    private GuardDecision deny(String toolName, Identity identity, String originalArgs,
                               String reason, String denialMessage) {
        audit(toolName, identity, false, reason, originalArgs);
        log.warn("[security] 工具调用被拒绝: tool={} reason={} identity={}", toolName, reason, identity);
        return new GuardDecision(false, null, denialMessage);
    }

    private void audit(String toolName, Identity identity, boolean allowed, String reason, String args) {
        auditLog.record(
                identity == null ? null : identity.userId(),
                identity == null ? Identity.ROLE_ANONYMOUS : identity.role(),
                toolName, allowed, reason, args);
    }

    /**
     * 裁决结果。
     *
     * @param allowed       是否放行
     * @param sanitizedArgs 注入身份后的参数 JSON（放行时有效）
     * @param denial        拒绝话术（拒绝时有效，作为工具结果喂回模型，让对话优雅降级）
     */
    public record GuardDecision(boolean allowed, String sanitizedArgs, String denial) {
    }
}
