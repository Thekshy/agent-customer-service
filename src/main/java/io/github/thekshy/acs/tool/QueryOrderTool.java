package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.store.OrderStore;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/**
 * 工具：订单查询（query_order）⭐ 参数注入核心演示点
 *
 * <p>签名里的 {@code userId} 参数会出现在给模型的 schema 里，但<b>后端执行时
 * 会用登录身份强制覆盖它</b>（见权限矩阵 inject-identity + ToolSecurityGuard）。
 * 即使 prompt 注入诱导模型传别人的 userId，也只能查到当前登录用户自己的订单。
 */
@Component
public class QueryOrderTool implements PlatformTool {

    private final OrderStore orderStore;

    public QueryOrderTool(OrderStore orderStore) {
        this.orderStore = orderStore;
    }

    @Tool(name = "query_order", description = """
            查询订单详情（状态/商品/金额/时间）。用户提到订单号或"我的订单"时调用。
            返回订单不存在时，请先和用户核对订单号是否正确。
            参数：
            - orderId: 订单号（如 202608120001）
            - userId:  用户 ID（系统会自动校准为当前登录用户）
            """)
    public String queryOrder(@JsonProperty("orderId") String orderId,
                             @JsonProperty(value = "userId", required = false) Long userId) {
        if (orderId == null || orderId.isBlank()) {
            return "缺少订单号。请向用户确认订单号（订单详情页可查看）。";
        }
        return orderStore.findByUser(orderId, userId)
                .map(this::format)
                .orElse("订单 " + orderId + " 不存在或不属于当前用户（userId=" + userId + "）。"
                        + "请核对订单号；若用户坚称订单存在，可能不是当前账号下的订单。");
    }

    private String format(OrderStore.Order o) {
        return String.format("""
                        订单 %s | %s | %s | ¥%.0f
                        下单时间: %s | 签收时间: %s
                        距签收: %s""",
                o.orderId(), o.status(), o.productSummary(), o.amountYuan(),
                o.purchasedAt(), o.signedAt() == null ? "未签收" : o.signedAt(),
                o.daysSinceSigned() < 0 ? "未签收" : o.daysSinceSigned() + " 天");
    }
}
