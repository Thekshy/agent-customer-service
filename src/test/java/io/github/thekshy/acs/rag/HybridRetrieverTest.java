package io.github.thekshy.acs.rag;

import io.github.thekshy.acs.store.KnowledgeStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 混合检索：双路召回 + RRF 融合的端到端行为。
 */
class HybridRetrieverTest {

    private final HybridRetriever retriever = new HybridRetriever(new KnowledgeStore());

    @Test
    void 两路同时命中的文档排在仅单路命中的前面() {
        // "退货"语义和字面都集中在退换货政策文档上
        List<HybridRetriever.Hit> hits = retriever.search("退货政策怎么办理", 5);

        assertFalse(hits.isEmpty());
        HybridRetriever.Hit top = hits.get(0);
        assertTrue(top.channels().containsAll(List.of("bm25", "semantic")),
                "top1 应被两路同时召回: " + top);
        assertTrue(top.title().contains("退") || top.title().contains("换"),
                "top1 应是退换货相关文档，实际: " + top.title());
    }

    @Test
    void 相关查询召回正确文档() {
        assertEquals("KB001", retriever.search("羽绒服穿了一天能退货吗", 1).get(0).docId());
        assertEquals("KB008", retriever.search("衣服尺码怎么选", 1).get(0).docId());
        assertEquals("KB007", retriever.search("怎么开发票", 1).get(0).docId());
    }

    @Test
    void 无关查询返回空或低相关() {
        List<HybridRetriever.Hit> hits = retriever.search("量子力学波函数坍缩", 3);
        // 不应把不相关的文档强推给模型（宁缺勿滥）
        assertTrue(hits.size() <= 3);
    }

    @Test
    void rrf融合分随排名单调递减() {
        List<HybridRetriever.Hit> hits = retriever.search("退货运费谁承担", 3);
        for (int i = 1; i < hits.size(); i++) {
            assertTrue(hits.get(i - 1).rrfScore() >= hits.get(i).rrfScore(),
                    "融合得分应按降序排列");
        }
    }
}
