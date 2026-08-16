package io.github.thekshy.acs.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 绑定 {@code application.yml} 的 {@code acs.routing} 段：意图路由规则。
 *
 * <p>YAML 形状：
 * <pre>
 * acs:
 *   routing:
 *     fallback-agent: general      # 兜底 agent（低置信度/零命中）
 *     threshold: 0.5               # 路由置信度阈值
 *     rules:
 *       - agent: pre-sales         # 目标 agent（须在 acs.agents 中声明）
 *         keywords: [推荐, 尺码, 材质, 库存]
 *       - agent: after-sales
 *         keywords: [退, 换, 物流, 订单, 修]
 * </pre>
 *
 * <p>诚实边界：关键词规则版意图识别（可控、零成本、50ms 内）。
 * 生产两级方案是"进 loop 前小模型粗分类 + loop 内漂移探测"，
 * 本项目实现了其简化形态，接口 {@code IntentRouter} 可无缝替换为 LLM 分类实现。
 */
@ConfigurationProperties(prefix = "acs.routing")
public class RoutingProperties {

    private String fallbackAgent = "general";

    private double threshold = 0.5;

    private List<Rule> rules = List.of();

    public String getFallbackAgent() {
        return fallbackAgent;
    }

    public void setFallbackAgent(String fallbackAgent) {
        this.fallbackAgent = fallbackAgent;
    }

    public double getThreshold() {
        return threshold;
    }

    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }

    public List<Rule> getRules() {
        return rules;
    }

    public void setRules(List<Rule> rules) {
        this.rules = rules;
    }

    /** 单条路由规则：命中 keywords 越多，置信度越高 */
    public static class Rule {

        private String agent;

        private List<String> keywords = List.of();

        public String getAgent() {
            return agent;
        }

        public void setAgent(String agent) {
            this.agent = agent;
        }

        public List<String> getKeywords() {
            return keywords;
        }

        public void setKeywords(List<String> keywords) {
            this.keywords = keywords;
        }
    }
}
