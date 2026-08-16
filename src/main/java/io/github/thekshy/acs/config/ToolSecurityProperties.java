package io.github.thekshy.acs.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 绑定 {@code application.yml} 的 {@code acs.tool-security} 段：工具权限矩阵。
 *
 * <p>YAML 形状：
 * <pre>
 * acs:
 *   tool-security:
 *     deny-unlisted: false                  # 矩阵外工具是否要求登录
 *     rules:
 *       query_order:
 *         required-roles: [customer, agent, admin]   # 允许调用该工具的角色
 *         inject-identity: true                      # 执行时用登录身份覆盖 args 里的 userId
 * </pre>
 *
 * <p><b>设计原则（安全核心）</b>：
 * <ul>
 *   <li><b>权限矩阵</b>：工具声明 required-roles，执行前校验当前用户角色，不在名单内即拒绝</li>
 *   <li><b>参数注入</b>：敏感工具的 userId 由后端从登录身份注入，<b>不信任模型传的参数</b>——
 *       即使 prompt 注入诱导模型调用 query_order，它也只能查到当前登录用户自己的订单</li>
 *   <li><b>fail-closed</b>：出现在矩阵里的工具，若请求未携带身份，一律拒绝（宁可拒绝不可越权）</li>
 * </ul>
 */
@ConfigurationProperties(prefix = "acs.tool-security")
public class ToolSecurityProperties {

    private Map<String, Rule> rules = new LinkedHashMap<>();

    public Map<String, Rule> getRules() {
        return rules;
    }

    public void setRules(Map<String, Rule> rules) {
        this.rules = rules;
    }

    /** 是否对该矩阵之外的工具放行（默认 true：知识检索类工具允许匿名） */
    private boolean denyUnlisted = false;

    public boolean isDenyUnlisted() {
        return denyUnlisted;
    }

    public void setDenyUnlisted(boolean denyUnlisted) {
        this.denyUnlisted = denyUnlisted;
    }

    /**
     * 单个工具的安全规则。
     */
    public static class Rule {

        /** 允许调用该工具的角色列表；空 = 不限角色（但仍需登录，若 injectIdentity=true） */
        private List<String> requiredRoles = List.of();

        /** 执行时把登录身份的 userId 强制写入工具参数（覆盖模型给的任何值） */
        private boolean injectIdentity = false;

        public List<String> getRequiredRoles() {
            return requiredRoles;
        }

        public void setRequiredRoles(List<String> requiredRoles) {
            this.requiredRoles = requiredRoles;
        }

        public boolean isInjectIdentity() {
            return injectIdentity;
        }

        public void setInjectIdentity(boolean injectIdentity) {
            this.injectIdentity = injectIdentity;
        }
    }
}
