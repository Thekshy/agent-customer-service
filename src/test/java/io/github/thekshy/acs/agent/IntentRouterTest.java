package io.github.thekshy.acs.agent;

import io.github.thekshy.acs.config.RoutingProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 意图路由：关键词打分、置信度、阈值兜底。
 */
class IntentRouterTest {

    private IntentRouter router(RoutingProperties props) {
        return new IntentRouter.RuleBasedIntentRouter(props);
    }

    private RoutingProperties props() {
        RoutingProperties p = new RoutingProperties();
        p.setFallbackAgent("general");
        p.setThreshold(0.5);

        RoutingProperties.Rule afterSales = new RoutingProperties.Rule();
        afterSales.setAgent("after-sales");
        afterSales.setKeywords(List.of("退", "换货", "退款", "物流", "订单", "坏了", "保修"));
        RoutingProperties.Rule preSales = new RoutingProperties.Rule();
        preSales.setAgent("pre-sales");
        preSales.setKeywords(List.of("推荐", "尺码", "库存", "价格", "想买"));
        p.setRules(List.of(afterSales, preSales));
        return p;
    }

    @Test
    void 售后消息路由到售后agent() {
        IntentRouter.RouteResult result = router(props()).route("我的订单怎么还没发货，物流到哪了");
        assertEquals("after-sales", result.agent());
        assertTrue(result.aboveThreshold());
    }

    @Test
    void 售前消息路由到售前agent() {
        assertEquals("pre-sales", router(props()).route("想买羽绒服，推荐一下哪个好").agent());
    }

    @Test
    void 零命中落兜底() {
        IntentRouter.RouteResult result = router(props()).route("今天天气不错呀");
        assertEquals("general", result.agent());
        assertFalse(result.aboveThreshold());
        assertEquals(0, result.confidence(), 1e-9);
    }

    @Test
    void 多关键词命中置信度高于单关键词() {
        IntentRouter router = router(props());
        double one = router.route("羽绒服多少钱").confidence();
        double two = router.route("推荐个便宜的有货的").confidence();
        assertTrue(two > one, "双命中(" + two + ") 应高于单命中(" + one + ")");
    }

    @Test
    void 空消息落兜底且不抛异常() {
        IntentRouter.RouteResult result = router(props()).route("  ");
        assertEquals("general", result.agent());
    }
}
