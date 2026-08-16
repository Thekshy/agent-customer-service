package io.github.thekshy.acs.store;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * 售后工单 + 转人工记录（内存）。
 *
 * <p>演示实现：CopyOnWriteArrayList + 原子序号，读多写少场景够用；
 * 生产换数据库 + 状态机（工单流转事件溯源）。
 */
@Component
public class TicketStore {

    /**
     * @param ticketId  工单号（RET-xxxx / ESC-xxxx）
     * @param userId    归属用户
     * @param orderId   关联订单
     * @param type      类型：退货 / 换货 / 维修 / 转人工
     * @param reason    用户原因
     * @param status    状态：待审核 / 处理中 / 已完成
     * @param createdAt 创建时间
     */
    public record Ticket(String ticketId, Long userId, String orderId,
                         String type, String reason, String status, Instant createdAt) {
    }

    private final List<Ticket> tickets = new CopyOnWriteArrayList<>();
    private final AtomicLong returnSeq = new AtomicLong(1000);
    private final AtomicLong escalateSeq = new AtomicLong(1000);

    /** 创建退换修工单 */
    public Ticket createReturn(Long userId, String orderId, String type, String reason) {
        Ticket ticket = new Ticket(
                "RET-" + returnSeq.incrementAndGet(),
                userId, orderId, type, reason, "待审核", Instant.now());
        tickets.add(ticket);
        return ticket;
    }

    /** 创建转人工记录 */
    public Ticket createEscalation(Long userId, String reason) {
        Ticket ticket = new Ticket(
                "ESC-" + escalateSeq.incrementAndGet(),
                userId, null, "转人工", reason, "处理中", Instant.now());
        tickets.add(ticket);
        return ticket;
    }

    /** 某用户的工单（数据范围：按归属查询） */
    public List<Ticket> byUser(Long userId) {
        return tickets.stream().filter(t -> t.userId().equals(userId)).collect(Collectors.toList());
    }

    public List<Ticket> all() {
        return List.copyOf(tickets);
    }
}
