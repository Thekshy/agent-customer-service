package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.store.OrderStore;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工具：全量订单查询（list_all_orders）⭐ 权限矩阵演示点
 *
 * <p>这是<b>坐席视角</b>的运营工具：客服坐席（agent 角色）处理纠纷时需要跨用户
 * 查订单，普通顾客（customer 角色）无权使用——权限矩阵里 required-roles 限定
 * [agent, admin]。用 customer 身份演示时会看到：模型即使决定调用，执行层也会拒绝。
 */
@Component
public class ListAllOrdersTool implements PlatformTool {

    private final OrderStore orderStore;

    public ListAllOrdersTool(OrderStore orderStore) {
        this.orderStore = orderStore;
    }

    @Tool(name = "list_all_orders", description = """
            按状态列出平台近期订单（坐席运营视角，跨用户）。
            仅客服坐席可用；普通用户请求查看多个订单时应拒绝并引导提供自己的订单号。
            参数：
            - status: 订单状态过滤（如 已签收/运输中），可选，缺省全部
            """)
    public String listAllOrders(@JsonProperty(value = "status", required = false) String status) {
        List<OrderStore.Order> found = orderStore.all().stream()
                .filter(o -> status == null || status.isBlank() || o.status().equals(status))
                .toList();
        if (found.isEmpty()) {
            return "没有匹配状态的订单。";
        }
        StringBuilder sb = new StringBuilder("近期订单（" + found.size() + " 条）：\n");
        for (OrderStore.Order o : found) {
            sb.append(String.format("- %s | 用户%d | %s | %s | ¥%.0f%n",
                    o.orderId(), o.userId(), o.status(), o.productSummary(), o.amountYuan()));
        }
        return sb.toString();
    }
}
