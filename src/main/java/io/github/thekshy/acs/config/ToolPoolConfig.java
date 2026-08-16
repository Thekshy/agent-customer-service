package io.github.thekshy.acs.config;

import io.github.thekshy.acs.tool.PlatformTool;
import io.github.thekshy.acs.tool.ToolPool;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 工具池装配：收集所有 {@link PlatformTool} Bean，构建为 ToolCallback 池。
 *
 * <p>为什么不依赖自动发现：Spring AI 的 @Tool 方法不会自动注册为 Bean，
 * 需要显式构建（这里用官方 {@link ToolCallbacks} 工具类）。
 * 标记接口让"加新工具 = 新建一个类"仍然成立，配置零改动。
 */
@Configuration
public class ToolPoolConfig {

    @Bean
    public ToolPool toolPool(List<PlatformTool> toolObjects) {
        return new ToolPool(List.of(ToolCallbacks.from(toolObjects.toArray())));
    }
}
