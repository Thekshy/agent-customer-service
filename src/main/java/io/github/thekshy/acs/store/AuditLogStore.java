package io.github.thekshy.acs.store;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * 工具调用审计日志（内存环形缓冲）。
 *
 * <p>安全五层纵深的最后一层：<b>敏感工具调用全审计</b>——谁（userId/role）、
 * 何时、调了什么工具、参数是什么、放行还是拒绝。出安全问题可回放追溯。
 *
 * <p>演示实现为进程内有界队列；生产替换为异步写 ELK / 数据库。
 */
@Component
public class AuditLogStore {

    /**
     * 单条审计记录。
     *
     * @param time     发生时间
     * @param userId   调用者用户 ID（可能为 null = 匿名）
     * @param role     调用者角色
     * @param toolName 工具名
     * @param allowed  是否放行
     * @param reason   放行/拒绝原因（如 identity-injected / role-denied / no-identity）
     * @param args     工具参数 JSON（注入后的最终值）
     */
    public record AuditEntry(
            Instant time,
            Long userId,
            String role,
            String toolName,
            boolean allowed,
            String reason,
            String args
    ) {
    }

    private final Deque<AuditEntry> buffer = new ArrayDeque<>();
    private final int capacity;

    public AuditLogStore() {
        this(500);
    }

    public AuditLogStore(int capacity) {
        this.capacity = capacity;
    }

    public synchronized void record(Long userId, String role, String toolName,
                                    boolean allowed, String reason, String args) {
        if (buffer.size() >= capacity) {
            buffer.pollFirst();
        }
        buffer.addLast(new AuditEntry(Instant.now(), userId, role, toolName, allowed, reason, args));
    }

    /** 最近 n 条（时间倒序） */
    public synchronized List<AuditEntry> recent(int n) {
        List<AuditEntry> result = new ArrayList<>();
        var it = buffer.descendingIterator();
        while (it.hasNext() && result.size() < n) {
            result.add(it.next());
        }
        return result;
    }

    public synchronized int count() {
        return buffer.size();
    }
}
