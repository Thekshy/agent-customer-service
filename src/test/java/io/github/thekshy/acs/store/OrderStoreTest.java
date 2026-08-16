package io.github.thekshy.acs.store;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 订单数据范围约束：userId 是查询条件，不是事后校验——横向越权从查询层面就不可能。
 */
class OrderStoreTest {

    private final OrderStore store = new OrderStore();

    @Test
    void 本人订单可查() {
        Optional<OrderStore.Order> order = store.findByUser("202608120001", 1001L);
        assertTrue(order.isPresent());
        assertEquals("已签收", order.get().status());
    }

    @Test
    void 他人订单查询返回不存在_横向越权被查询条件挡住() {
        // 用户 1002 拿着用户 1001 的订单号来查
        Optional<OrderStore.Order> order = store.findByUser("202608120001", 1002L);
        assertTrue(order.isEmpty(), "跨用户查询必须查不到，与'订单不存在'不可区分（不泄露存在性）");
    }

    @Test
    void 距签收天数用于政策判定() {
        // seed：订单 202608120001 签收于 5 天前
        assertEquals(5, store.findByUser("202608120001", 1001L).orElseThrow().daysSinceSigned());
        // 未签收订单返回 -1
        assertEquals(-1, store.findByUser("202608150002", 1001L).orElseThrow().daysSinceSigned());
    }

    @Test
    void 运输中订单有物流轨迹_待发货没有() {
        assertEquals(3, store.trackingOf("202608150002").size());
        assertTrue(store.trackingOf("202608160004").isEmpty());
    }
}
