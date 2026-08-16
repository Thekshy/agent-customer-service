package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.store.TicketStore;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/**
 * 工具：转人工（escalate_human）——ReAct 链路的兜底出口。
 *
 * <p>触发条件（系统提示词约定）：用户明确要求 / 情绪激动 / 工具连续失败 /
 * 政策判定无法满足用户诉求。转人工是<b>低摩擦</b>能力，匿名用户也可用。
 */
@Component
public class EscalateHumanTool implements PlatformTool {

    private final TicketStore ticketStore;

    public EscalateHumanTool(TicketStore ticketStore) {
        this.ticketStore = ticketStore;
    }

    @Tool(name = "escalate_human", description = """
            转接人工客服（兜底出口）。以下情况必须调用：用户明确要求人工、用户情绪激动、
            连续两次工具调用未能解决、诉求超出平台政策无法满足。
            参数：
            - reason:   转人工原因（概括当前问题与已尝试的处理）
            - urgency:  紧急程度：普通/紧急
            - userId:   用户 ID（如已知）
            """)
    public String escalateHuman(@JsonProperty("reason") String reason,
                                @JsonProperty(value = "urgency", required = false) String urgency,
                                @JsonProperty(value = "userId", required = false) Long userId) {
        TicketStore.Ticket ticket = ticketStore.createEscalation(userId, reason);
        boolean urgent = "紧急".equals(urgency);
        return "已创建转人工工单 " + ticket.ticketId() + "（"
                + (urgent ? "紧急，预计5分钟内接入" : "普通，当前排队12人，预计3分钟内接入")
                + "）。请安抚用户并告知保留会话，人工坐席将带着本会话上下文接入。";
    }
}
