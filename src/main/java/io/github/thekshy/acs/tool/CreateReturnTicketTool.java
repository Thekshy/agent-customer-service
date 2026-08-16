package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.store.TicketStore;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/**
 * 工具：创建售后工单（create_return_ticket）——userId 由身份注入覆盖。
 *
 * <p>前置约定（系统提示词）：必须先 query_order 拿到事实、check_return_policy
 * 判定可办理，才允许创建工单——ReAct 链路的"判定在前、执行在后"。
 */
@Component
public class CreateReturnTicketTool implements PlatformTool {

    private final TicketStore ticketStore;

    public CreateReturnTicketTool(TicketStore ticketStore) {
        this.ticketStore = ticketStore;
    }

    @Tool(name = "create_return_ticket", description = """
            为用户创建售后工单（退货/换货/维修）。创建前必须已完成：query_order 核实订单 +
            check_return_policy 确认可办理。未经判定直接创建是错误流程。
            参数：
            - orderId: 订单号
            - type:    工单类型：退货/换货/维修
            - reason:  申请原因（概括用户诉求与政策依据）
            - userId:  用户 ID（系统会自动校准为当前登录用户）
            """)
    public String createReturnTicket(@JsonProperty("orderId") String orderId,
                                     @JsonProperty("type") String type,
                                     @JsonProperty("reason") String reason,
                                     @JsonProperty(value = "userId", required = false) Long userId) {
        if (orderId == null || orderId.isBlank() || type == null || type.isBlank()) {
            return "缺少必要参数（orderId/type）。请先通过 query_order 确认订单信息。";
        }
        String normalizedType = switch (type.trim()) {
            case "退货", "换货", "维修" -> type.trim();
            default -> "退货";
        };
        TicketStore.Ticket ticket = ticketStore.createReturn(
                userId, orderId, normalizedType, reason == null ? "" : reason);
        return "工单已创建：" + ticket.ticketId() + "（" + normalizedType + "，状态：待审核）。\n"
                + "后续流程：商家48小时内审核 → 审核通过寄回商品 → 仓库验收2个工作日 → "
                + "退款原路返回1-7个工作日。请把工单号告知用户。";
    }
}
