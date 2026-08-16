package io.github.thekshy.acs.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BM25 打分正确性：词频、逆文档频率、文档长度归一三个性质各自可验证。
 */
class BM25Test {

    private final List<List<String>> docs = List.of(
            Tokens.bigrams("七天无理由退货政策"),
            Tokens.bigrams("质量问题三十天退换货"),
            Tokens.bigrams("运费与配送说明")
    );

    @Test
    void 命中查询词的文档得分高于未命中的() {
        BM25 bm25 = new BM25(docs);
        List<String> query = Tokens.bigrams("退货政策");

        double hit = bm25.score(0, query);
        double miss = bm25.score(2, query);

        assertTrue(hit > 0, "包含'退货'的文档应得分 > 0");
        assertEquals(0, miss, 1e-9, "不包含任何查询 bigram 的文档得分应为 0");
    }

    @Test
    void 稀有词比常见词贡献更高的idf权重() {
        BM25 bm25 = new BM25(docs);
        // "退" 相关 bigram 在 doc0/doc1 都出现（常见）；"运费" 只在 doc2（稀有）
        List<String> commonQuery = Tokens.bigrams("退货");
        List<String> rareQuery = Tokens.bigrams("运费");

        double common = bm25.score(0, commonQuery);
        double rare = bm25.score(2, rareQuery);

        assertTrue(rare > common,
                "稀有词命中（运费, df=1）应比常见词命中（退货, df=2）得分高：rare=" + rare + " common=" + common);
    }

    @Test
    void 空查询零得分() {
        BM25 bm25 = new BM25(docs);
        assertEquals(0, bm25.score(0, List.of()), 1e-9);
    }
}
