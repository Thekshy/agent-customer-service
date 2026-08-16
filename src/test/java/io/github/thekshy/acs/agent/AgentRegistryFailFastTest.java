package io.github.thekshy.acs.agent;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import io.github.thekshy.acs.config.AgentDefinition;
import io.github.thekshy.acs.config.AgentDefinitionsProperties;
import io.github.thekshy.acs.config.PromptCatalogProperties;
import io.github.thekshy.acs.security.SecurityToolInterceptor;
import io.github.thekshy.acs.tool.ToolPool;
import io.github.thekshy.acs.security.ToolSecurityGuard;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 装配 fail-fast：YAML 引用错误必须在启动期炸出来，不能拖到运行期。
 * 部署期问题在部署期暴露——这是"配置驱动平台"的配套纪律。
 */
class AgentRegistryFailFastTest {

    /** 不触网的 ChatModel 桩：装配期只持有引用，不会真的调用 */
    static class NoopChatModel implements ChatModel {
        @Override
        public org.springframework.ai.chat.model.ChatResponse call(org.springframework.ai.chat.prompt.Prompt prompt) {
            throw new UnsupportedOperationException("测试桩不应被调用");
        }
    }

    private final SecurityToolInterceptor security = new SecurityToolInterceptor(null);

    private AgentDefinitionsProperties defs(AgentDefinition... agents) {
        AgentDefinitionsProperties p = new AgentDefinitionsProperties();
        p.setAgents(List.of(agents));
        return p;
    }

    private AgentDefinition agent(String name, String promptRef, List<String> tools) {
        AgentDefinition d = new AgentDefinition();
        d.setName(name);
        d.setDescription("test");
        d.setSystemPromptRef(promptRef);
        d.setTools(tools);
        return d;
    }

    @Test
    void 引用不存在的工具_启动即失败并给出可用清单() {
        AgentDefinition bad = agent("bad", "p1", List.of("no_such_tool"));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new AgentRegistry(new NoopChatModel(), new ToolPool(List.of()), defs(bad),
                        prompts(Map.of("p1", "x")), security));
        assertTrue(ex.getMessage().contains("no_such_tool"));
        assertTrue(ex.getMessage().contains("可用工具"), "报错应带可用工具清单，方便排查: " + ex.getMessage());
    }

    @Test
    void 引用不存在的提示词_启动即失败并给出可用ref() {
        AgentDefinition bad = agent("bad", "missing_ref", List.of());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new AgentRegistry(new NoopChatModel(), new ToolPool(List.of()), defs(bad),
                        prompts(Map.of("p1", "x")), security));
        assertTrue(ex.getMessage().contains("missing_ref"));
        assertTrue(ex.getMessage().contains("可用的 ref"));
    }

    @Test
    void 合法配置_装配成功且可检索() {
        AgentDefinition ok = agent("general", "p1", List.of());
        AgentRegistry registry = new AgentRegistry(new NoopChatModel(), new ToolPool(List.of()), defs(ok),
                prompts(Map.of("p1", "system prompt")), security);

        ReactAgent agent = registry.get("general");
        assertNotNull(agent);
        assertEquals(1, registry.summaries().size());
        assertEquals("general", registry.summaries().get(0).name());
    }

    private PromptCatalogProperties prompts(Map<String, String> map) {
        PromptCatalogProperties p = new PromptCatalogProperties();
        p.setPrompts(map);
        return p;
    }
}
