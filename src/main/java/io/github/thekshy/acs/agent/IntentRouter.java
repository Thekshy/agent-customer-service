package io.github.thekshy.acs.agent;

import io.github.thekshy.acs.config.RoutingProperties;
import org.springframework.stereotype.Component;

/**
 * 意图路由器：把用户消息映射到目标 agent。
 *
 * <p>评分与置信度：每条规则统计 keywords 在消息中的命中数 score，
 * 置信度取 {@code score / (score + 1)}（单调递增、单命中 0.5、双命中 0.67）。
 * 最高分规则胜出；置信度低于阈值或零命中 → 兜底 agent。
 *
 * <p>可插拔：接口隔离规则实现，替换为小模型/LLM 分类时上层零改动。
 */
public interface IntentRouter {

    RouteResult route(String message);

    /**
     * 路由结果。
     *
     * @param agent      目标 agent 名
     * @param confidence 置信度 [0,1)
     * @param aboveThreshold 是否达到路由阈值（未达到时 agent 为兜底，除非调用方做会话粘性）
     */
    record RouteResult(String agent, double confidence, boolean aboveThreshold) {
    }

    /**
     * 关键词规则实现（默认）。
     */
    @Component
    class RuleBasedIntentRouter implements IntentRouter {

        private final RoutingProperties properties;

        public RuleBasedIntentRouter(RoutingProperties properties) {
            this.properties = properties;
        }

        @Override
        public RouteResult route(String message) {
            if (message == null || message.isBlank()) {
                return fallback(0);
            }
            String text = message.toLowerCase();

            String bestAgent = null;
            int bestScore = 0;
            for (RoutingProperties.Rule rule : properties.getRules()) {
                int score = 0;
                for (String kw : rule.getKeywords()) {
                    if (text.contains(kw.toLowerCase())) {
                        score++;
                    }
                }
                // 平分时先声明的规则胜出（规则有序，YAML 顺序即优先级）
                if (score > bestScore) {
                    bestScore = score;
                    bestAgent = rule.getAgent();
                }
            }

            if (bestAgent == null) {
                return fallback(0);
            }
            double confidence = (double) bestScore / (bestScore + 1);
            if (confidence < properties.getThreshold()) {
                return fallback(confidence);
            }
            return new RouteResult(bestAgent, confidence, true);
        }

        private RouteResult fallback(double confidence) {
            return new RouteResult(properties.getFallbackAgent(), confidence, false);
        }
    }
}
