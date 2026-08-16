package io.github.thekshy.acs.config;

import java.util.List;

/**
 * 单个 Agent 的 YAML 配置形状。
 *
 * <p>对应 {@code application.yml} 中 {@code acs.agents} 列表的每一项。
 * 加新 agent = 在 YAML 下复制一段，无需改 Java（平台核心约定）。
 */
public class AgentDefinition {

    /** Agent 唯一标识（如 {@code "after-sales"}），用于 {@code /api/agents/{name}/invoke} 路径 */
    private String name;

    /** 给人看的描述（出现在 {@code GET /api/agents} 返回里） */
    private String description;

    /** 引用 {@code acs.prompts} map 的 key（长提示词集中管理，便于复用） */
    private String systemPromptRef;

    /** 该 Agent 启用的 tool 名字列表（必须与 {@code @Tool} 暴露的名字一致） */
    private List<String> tools;

    /** Agent 循环最大步数（防死循环），可不填（默认 10） */
    private Integer maxModelCalls;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getSystemPromptRef() { return systemPromptRef; }
    public void setSystemPromptRef(String systemPromptRef) { this.systemPromptRef = systemPromptRef; }

    public List<String> getTools() { return tools; }
    public void setTools(List<String> tools) { this.tools = tools; }

    public Integer getMaxModelCalls() { return maxModelCalls; }
    public void setMaxModelCalls(Integer maxModelCalls) { this.maxModelCalls = maxModelCalls; }
}
