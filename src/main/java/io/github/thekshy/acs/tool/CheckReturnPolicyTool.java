package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工具：退换货政策判定（check_return_policy）——规则引擎，真实现。
 *
 * <p>输入是结构化事实（由模型从 query_order 结果中抽取），输出是政策判定：
 * 这是"LLM 负责理解与抽取，规则引擎负责判定"的分工——政策边界用代码保证一致性，
 * 不让模型自由发挥裁量权（可复现、可单测、可审计）。
 */
@Component
public class CheckReturnPolicyTool implements PlatformTool {

    /** 不支持无理由退货的类目（对应知识库 KB001/KB012） */
    private static final List<String> NO_REASON_CATEGORIES = List.of("食品", "虚拟", "定制", "贴身");

    @Tool(name = "check_return_policy", description = """
            判定订单是否可退换货。先用 query_order 查到订单事实，再把事实填进本工具参数。
            规则：质量问题30天内可退换换修（商家承担运费）；非质量问题7天内无理由退货（买家承担运费）；
            超期或特殊类目不支持。参数：
            - daysSincePurchase: 距签收的自然日天数（未签收填 -1）
            - orderStatus:       订单状态（如 已签收/运输中/已取消）
            - itemCategory:      商品类目（服装/数码/家居/食品/虚拟/定制）
            - isQualityIssue:    是否质量问题
            """)
    public String checkReturnPolicy(@JsonProperty("daysSincePurchase") Integer daysSincePurchase,
                                    @JsonProperty("orderStatus") String orderStatus,
                                    @JsonProperty("itemCategory") String itemCategory,
                                    @JsonProperty(value = "isQualityIssue", required = false) Boolean isQualityIssue) {
        int days = daysSincePurchase == null ? -1 : daysSincePurchase;
        boolean quality = Boolean.TRUE.equals(isQualityIssue);
        String category = itemCategory == null ? "服装" : itemCategory;

        if ("已取消".equals(orderStatus)) {
            return decision(false, "订单已取消，不适用退换货流程。");
        }
        if (days < 0) {
            return decision(true, "订单尚未签收。运输中可联系客服尝试拦截拒收（运费商家承担），"
                    + "或签收后再申请售后。");
        }
        if (quality) {
            if (days <= 30) {
                return decision(true, "质量问题在30天保障期内：支持退货/换货/维修，来回运费商家承担，"
                        + "需提供照片或视频凭证，审核通过后48小时内处理。");
            }
            return decision(true, "超过30天质量保障期：电子产品类可走保修（1年质保），"
                    + "其他类目建议走付费维修或人工协商。可调用 escalate_human 升级处理。");
        }
        if (NO_REASON_CATEGORIES.contains(category)) {
            return decision(false, category + " 类商品不支持7天无理由退货"
                    + (category.equals("虚拟") ? "（一经售出概不退换，充值失败除外）。"
                    : "（商品特性限制）。质量问题仍可退换。"));
        }
        if (days <= 7) {
            return decision(true, "在7天无理由期内：商品未经使用、不影响二次销售可退货，"
                    + "运费买家承担；尺码不合支持免费换货一次。");
        }
        return decision(false, "超过7天无理由期（已" + days + "天）且非质量问题，不支持退货。"
                + "如商品有质量问题请如实告知并重新判定。");
    }

    private String decision(boolean allowed, String detail) {
        return (allowed ? "【可办理】" : "【不可办理】") + detail;
    }
}
