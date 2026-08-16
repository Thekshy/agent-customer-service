package io.github.thekshy.acs.model;

import java.util.Map;

/**
 * 单 Tool 直调入参（{@code POST /api/tools/{name}/invoke}，仅 admin）。
 *
 * @param arguments 工具参数的 JSON 表示（key = @Tool 参数名）
 */
public record ToolInvokeRequest(
        Map<String, Object> arguments
) {
}
