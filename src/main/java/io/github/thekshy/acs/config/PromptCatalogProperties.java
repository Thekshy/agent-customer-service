package io.github.thekshy.acs.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 绑定 {@code application.yml} 的 {@code acs.prompts} map（提示词目录）。
 *
 * <p>使用 {@code LinkedHashMap} 保证 key 顺序与 YAML 声明一致。
 */
@ConfigurationProperties(prefix = "acs")
public class PromptCatalogProperties {

    private Map<String, String> prompts = new LinkedHashMap<>();

    public Map<String, String> getPrompts() {
        return prompts;
    }

    public void setPrompts(Map<String, String> prompts) {
        this.prompts = prompts;
    }
}
