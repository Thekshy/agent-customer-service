package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.store.ProductStore;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工具：商品查询（query_product）——售前导购数据源。
 */
@Component
public class QueryProductTool implements PlatformTool {

    private final ProductStore productStore;

    public QueryProductTool(ProductStore productStore) {
        this.productStore = productStore;
    }

    @Tool(name = "query_product", description = """
            查询商品目录：按商品 ID 精确查，或按关键词（品类/名称）模糊搜。
            用户咨询商品参数、价格、库存、推荐时调用。
            参数：
            - productId: 商品 ID（如 P1001），与 keyword 二选一
            - keyword:   搜索关键词（如"羽绒服"、"数码"），与 productId 二选一
            """)
    public String queryProduct(@JsonProperty(value = "productId", required = false) String productId,
                               @JsonProperty(value = "keyword", required = false) String keyword) {
        if (productId != null && !productId.isBlank()) {
            return productStore.byId(productId)
                    .map(this::format)
                    .orElse("未找到商品 " + productId + "，可用 keyword 重新检索。");
        }
        List<ProductStore.Product> found = productStore.search(keyword);
        if (found.isEmpty()) {
            return "未找到匹配商品（keyword=" + keyword + "）。可换关键词或建议用户浏览商品分类页。";
        }
        StringBuilder sb = new StringBuilder("匹配到 " + found.size() + " 个商品：\n");
        found.forEach(p -> sb.append(format(p)).append('\n'));
        return sb.toString();
    }

    private String format(ProductStore.Product p) {
        return String.format("- [%s] %s | %s | ¥%.0f | 库存%d\n  规格: %s\n  卖点: %s",
                p.id(), p.name(), p.category(), p.priceYuan(), p.stock(), p.specs(), p.description());
    }
}
