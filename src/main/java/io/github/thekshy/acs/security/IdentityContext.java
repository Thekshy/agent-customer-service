package io.github.thekshy.acs.security;

/**
 * 请求线程上的身份持有器（ThreadLocal）。
 *
 * <p>使用边界要清楚：<b>只在 HTTP 请求线程上读写</b>——
 * {@link IdentityFilter} 写入，controller / AgentService（构建 RunnableConfig 时）读取。
 * Agent Loop 内部的工具执行可能发生在框架的异步线程上，
 * 那里不能依赖 ThreadLocal，而要走 {@code RunnableConfig.metadata} 通道
 * （见 {@code SecurityToolInterceptor}）。这正是"身份传递链路"的两段设计。
 */
public final class IdentityContext {

    private static final InheritableThreadLocal<Identity> HOLDER = new InheritableThreadLocal<>();

    private IdentityContext() {
    }

    public static void set(Identity identity) {
        HOLDER.set(identity);
    }

    /** 当前请求身份；过滤器未覆盖的路径返回 anonymous 而非 null（fail-closed 语义在守卫层统一判定） */
    public static Identity current() {
        Identity identity = HOLDER.get();
        return identity != null ? identity : Identity.anonymous();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
