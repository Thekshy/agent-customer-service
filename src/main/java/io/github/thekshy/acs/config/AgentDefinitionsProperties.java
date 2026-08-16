package io.github.thekshy.acs.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 绑定 {@code application.yml} 的 {@code acs.agents} 列表。
 *
 * <p>YAML 形状：
 * <pre>
 * acs:
 *   agents:
 *     - name: after-sales
 *       description: 售后 Agent
 *       systemPromptRef: after-sales
 *       maxModelCalls: 10
 *       tools: [query_order, create_return_ticket, ...]
 * </pre>
 */
@ConfigurationProperties(prefix = "acs")
public class AgentDefinitionsProperties {

    private List<AgentDefinition> agents = List.of();

    public List<AgentDefinition> getAgents() {
        return agents;
    }

    public void setAgents(List<AgentDefinition> agents) {
        this.agents = agents;
    }
}
