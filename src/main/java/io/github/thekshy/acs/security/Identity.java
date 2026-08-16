package io.github.thekshy.acs.security;

/**
 * 请求身份（贯穿一次 agent 调用全链路）。
 *
 * <p>来源：HTTP 头 {@code X-User-Id} / {@code X-User-Role}（演示用）。
 * 生产环境应替换为网关层的 JWT 解码——身份解析与使用方解耦，
 * 下游（权限矩阵/参数注入/审计）只认 {@link Identity}，不关心它怎么来的。
 *
 * @param userId 用户 ID（匿名时为 null）
 * @param role   角色：customer / agent / admin / anonymous
 */
public record Identity(Long userId, String role) {

    /** RunnableConfig metadata 中携带身份的 key（AgentService 写入，工具拦截链读取） */
    public static final String METADATA_KEY = "acs.identity";

    public static final String ROLE_ANONYMOUS = "anonymous";
    public static final String ROLE_CUSTOMER = "customer";
    public static final String ROLE_AGENT = "agent";
    public static final String ROLE_ADMIN = "admin";

    /** 匿名 = 角色为 anonymous（admin 等角色即使未携带 userId 也视为已认证） */
    public boolean isAnonymous() {
        return ROLE_ANONYMOUS.equals(role);
    }

    public static Identity anonymous() {
        return new Identity(null, ROLE_ANONYMOUS);
    }
}
