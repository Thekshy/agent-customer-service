package io.github.thekshy.acs;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 电商 AI Agent 智能客服平台启动类。
 *
 * <p>单体多 Agent 平台入口：所有 Agent 在 {@code application.yml} 的 {@code acs.agents}
 * 列表中声明，启动时由 {@code AgentRegistry} 一次性装配（fail-fast），运行期不再变更。
 *
 * <p>访问入口：
 * <ul>
 *   <li>POST /api/chat                 —— 意图路由 + agent 调用（推荐入口）</li>
 *   <li>POST /api/chat/stream          —— 意图路由 + SSE 流式</li>
 *   <li>POST /api/agents/{name}/invoke —— 同步直调指定 agent</li>
 *   <li>POST /api/agents/{name}/stream —— SSE 直调指定 agent</li>
 *   <li>GET  /api/agents · /api/tools  —— 平台检视</li>
 *   <li>POST /api/tools/{name}/invoke  —— 工具直调（仅 admin，调试用）</li>
 *   <li>GET  /api/audit                —— 工具调用审计（仅 admin）</li>
 * </ul>
 */
@SpringBootApplication
public class AcsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcsApplication.class, args);
    }
}
