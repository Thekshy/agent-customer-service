package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.store.OrderStore;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工具：物流轨迹查询（query_logistics）——userId 由身份注入覆盖（同 query_order）。
 */
@Component
public class QueryLogisticsTool implements PlatformTool {

    private final OrderStore orderStore;

    public QueryLogisticsTool(OrderStore orderStore) {
        this.orderStore = orderStore;
    }

    @Tool(name = "query_logistics", description = """
            查询订单的物流轨迹（最近节点）。用户问"到哪了/什么时候到/快递"时调用。
            参数：
            - orderId: 订单号
            - userId:  用户 ID（系统会自动校准为当前登录用户）
            """)
    public String queryLogistics(@JsonProperty("orderId") String orderId,
                                 @JsonProperty(value = "userId", required = false) Long userId) {
        if (orderId == null || orderId.isBlank()) {
            return "缺少订单号，请先向用户确认。";
        }
        var order = orderStore.findByUser(orderId, userId);
        if (order.isEmpty()) {
            return "订单 " + orderId + " 不存在或不属于当前用户，无法查询物流。";
        }
        List<OrderStore.TrackingEvent> events = orderStore.trackingOf(orderId);
        if (events.isEmpty()) {
            return "订单 " + orderId + " 状态为「" + order.get().status() + "」，暂无物流轨迹"
                    + ("待发货".equals(order.get().status()) ? "（商家备货中，发货后24小时内可查）。" : "。");
        }
        OrderStore.TrackingEvent latest = events.get(events.size() - 1);
        StringBuilder sb = new StringBuilder("订单 " + orderId + " 最新动态：\n");
        for (OrderStore.TrackingEvent e : events) {
            sb.append(String.format("- %s [%s] %s%n", e.time(), e.node(), e.description()));
        }
        sb.append("当前状态：").append(latest.node());
        return sb.toString();
    }
}
