package io.github.thekshy.acs.tool;

/**
 * 平台工具标记接口。
 *
 * <p>实现它 + `@Component` + `@Tool` 方法 = 自动进入共享工具池
 * （{@code ToolPoolConfig} 收集所有实现类构建 ToolCallback）。
 * agent 是否能用某个工具由 YAML 的 tools 列表决定——注册与订阅分离。
 */
public interface PlatformTool {
}
