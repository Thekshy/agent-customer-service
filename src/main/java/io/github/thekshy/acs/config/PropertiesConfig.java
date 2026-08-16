package io.github.thekshy.acs.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 集中启用所有自定义 {@code @ConfigurationProperties}：
 * agents 列表、提示词目录、工具权限矩阵、意图路由规则。
 */
@Configuration
@EnableConfigurationProperties({
        AgentDefinitionsProperties.class,
        PromptCatalogProperties.class,
        ToolSecurityProperties.class,
        RoutingProperties.class
})
public class PropertiesConfig {
}
