package io.github.thekshy.acs.exception;

/**
 * Agent 不存在（YAML 未声明或名字拼错）→ HTTP 404。
 */
public class AgentNotFoundException extends RuntimeException {

    private final String agentName;

    public AgentNotFoundException(String agentName) {
        super("Agent not found: '" + agentName + "'");
        this.agentName = agentName;
    }

    public String getAgentName() {
        return agentName;
    }
}
