package io.github.thekshy.acs.store;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * 订单库（内存 seed）。
 *
 * <p><b>数据范围约束（横向越权防护）的关键落点</b>：{@link #findByUser} 把
 * userId 作为查询条件的一部分——不是查到订单再比对，而是查询本身就带上归属。
 * 上游即使被 prompt 注入诱导传了别人的订单号，也查不出数据，只会得到"不存在"。
 */
@Component
public class OrderStore {

    /**
     * @param orderId        订单号
     * @param userId         归属用户（数据范围锚点）
     * @param status         状态：待发货/已发货/运输中/派送中/已签收/已取消
     * @param productSummary 商品摘要
     * @param amountYuan     实付金额
     * @param purchasedAt    下单时间
     * @param signedAt       签收时间（未签收为 null）
     */
    public record Order(String orderId, Long userId, String status,
                        String productSummary, double amountYuan,
                        Instant purchasedAt, Instant signedAt) {

        /** 距离签收的自然日天数（未签收返回 -1）——退换货政策判定输入 */
        public long daysSinceSigned() {
            return signedAt == null ? -1 : ChronoUnit.DAYS.between(signedAt, Instant.now());
        }
    }

    /**
     * 物流轨迹节点。
     */
    public record TrackingEvent(Instant time, String node, String description) {
    }

    private final List<Order> orders;
    private final java.util.Map<String, List<TrackingEvent>> tracking;

    public OrderStore() {
        Instant now = Instant.now();
        this.orders = List.of(
                // 用户 1001：已签收 5 天，还在 7 天无理由期内（演示核心案例）
                new Order("202608120001", 1001L, "已签收", "极地男士羽绒服 90白鸭绒 ×1",
                        899.0, now.minus(8, ChronoUnit.DAYS), now.minus(5, ChronoUnit.DAYS)),
                // 用户 1001：运输中
                new Order("202608150002", 1001L, "运输中", "主动降噪无线耳机 Pro ×1",
                        1299.0, now.minus(2, ChronoUnit.DAYS), null),
                // 用户 1002：已签收 25 天（超 7 天无理由，质量问题仍可退）
                new Order("202608100003", 1002L, "已签收", "电竞机械键盘 87键 ×1",
                        499.0, now.minus(28, ChronoUnit.DAYS), now.minus(25, ChronoUnit.DAYS)),
                // 用户 1002：待发货
                new Order("202608160004", 1002L, "待发货", "真空保温杯 500ml ×2",
                        258.0, now.minus(1, ChronoUnit.DAYS), null),
                // 用户 1003：已取消
                new Order("202608090005", 1003L, "已取消", "智能手表运动版 46mm ×1",
                        1499.0, now.minus(9, ChronoUnit.DAYS), null)
        );

        this.tracking = java.util.Map.of(
                "202608150002", List.of(
                        new TrackingEvent(now.minus(48, ChronoUnit.HOURS), "已发货", "包裹已从杭州转运中心发出"),
                        new TrackingEvent(now.minus(24, ChronoUnit.HOURS), "运输中", "包裹到达上海转运中心"),
                        new TrackingEvent(now.minus(6, ChronoUnit.HOURS), "运输中", "包裹离开上海转运中心，发往下一站")
                ),
                "202608160004", List.of(),
                "202608120001", List.of(
                        new TrackingEvent(now.minus(6, ChronoUnit.DAYS), "已签收", "包裹已由本人签收，签收人：快递柜")
                ),
                "202608100003", List.of(
                        new TrackingEvent(now.minus(26, ChronoUnit.DAYS), "已签收", "包裹已由前台代收")
                ),
                "202608090005", List.of()
        );
    }

    /**
     * 按订单号 + 用户归属查询（数据范围约束：userId 是查询条件，不是事后校验）。
     */
    public Optional<Order> findByUser(String orderId, Long userId) {
        return orders.stream()
                .filter(o -> o.orderId().equals(orderId) && o.userId().equals(userId))
                .findFirst();
    }

    /** 物流轨迹（无轨迹返回空列表） */
    public List<TrackingEvent> trackingOf(String orderId) {
        return tracking.getOrDefault(orderId, List.of());
    }

    public List<Order> all() {
        return orders;
    }
}
