package io.github.thekshy.acs.rag;

import io.github.thekshy.acs.store.KnowledgeStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 混合检索：双路召回 + RRF 融合。
 *
 * <p>两路召回（模拟生产 Milvus 语义 + ES BM25 双路）：
 * <ul>
 *   <li><b>关键词通道</b>：{@link BM25}（字符 unigram+bigram 词袋倒排打分）</li>
 *   <li><b>语义通道</b>：字符词袋余弦相似度（demo 用字符级共现近似语义向量；
 *       生产替换为 embedding 向量检索，融合层不变）</li>
 * </ul>
 *
 * <p><b>RRF（Reciprocal Rank Fusion）</b>：score(d) = Σ_channel 1/(K + rank_channel(d))，K=60。
 * 只用排名不用原始分值——两路分数量纲不同（BM25 无界、余弦 [0,1]），
 * 按排名融合天然免调参，这是 RRF 相比加权求和的工程优势。
 */
@Component
public class HybridRetriever {

    private static final int RRF_K = 60;

    /**
     * 检索命中。
     *
     * @param docId     文档 ID
     * @param title     标题
     * @param snippet   内容片段（前 120 字）
     * @param rrfScore  融合得分
     * @param channels  命中通道（bm25 / semantic / 两者）
     */
    public record Hit(String docId, String title, String snippet, double rrfScore, List<String> channels) {
    }

    private final KnowledgeStore knowledgeStore;
    private final BM25 bm25;
    private final List<List<String>> docBigrams;
    private final List<Map<String, Long>> docBigramCounts;
    private final List<Double> docNorms;

    public HybridRetriever(KnowledgeStore knowledgeStore) {
        this.knowledgeStore = knowledgeStore;
        List<KnowledgeStore.Doc> docs = knowledgeStore.docs();
        this.docBigrams = docs.stream()
                .map(d -> Tokens.tokenize(d.title() + d.content()))
                .toList();
        this.bm25 = new BM25(docBigrams);
        this.docBigramCounts = docBigrams.stream().map(HybridRetriever::termFreq).toList();
        this.docNorms = docBigramCounts.stream()
                .map(m -> Math.sqrt(m.values().stream().mapToDouble(v -> v * v).sum()))
                .toList();
    }

    /** 检索 topK（融合两路排名） */
    public List<Hit> search(String query, int topK) {
        List<KnowledgeStore.Doc> docs = knowledgeStore.docs();
        List<String> queryTerms = Tokens.tokenize(query);

        List<Integer> bm25Ranking = rankByBm25(queryTerms);
        List<Integer> semanticRanking = rankByCosine(queryTerms);

        Map<Integer, Double> fused = new HashMap<>();
        Map<Integer, Set<String>> channels = new HashMap<>();
        accumulate(fused, channels, bm25Ranking, "bm25");
        accumulate(fused, channels, semanticRanking, "semantic");

        return fused.entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue(Comparator.reverseOrder()))
                .limit(Math.max(topK, 1))
                .map(e -> {
                    KnowledgeStore.Doc doc = docs.get(e.getKey());
                    return new Hit(doc.id(), doc.title(), snippet(doc), e.getValue(),
                            List.copyOf(channels.get(e.getKey())));
                })
                .toList();
    }

    private List<Integer> rankByBm25(List<String> queryTerms) {
        List<Double> scores = new ArrayList<>();
        for (int i = 0; i < knowledgeStore.docs().size(); i++) {
            scores.add(bm25.score(i, queryTerms));
        }
        return orderByScoreDesc(scores);
    }

    private List<Integer> rankByCosine(List<String> queryTerms) {
        Map<String, Long> queryCounts = HybridRetriever.termFreq(queryTerms);
        double queryNorm = Math.sqrt(queryCounts.values().stream().mapToDouble(v -> v * v).sum());
        List<Double> scores = new ArrayList<>();
        for (int i = 0; i < docBigramCounts.size(); i++) {
            scores.add(cosine(queryCounts, queryNorm, i));
        }
        return orderByScoreDesc(scores);
    }

    private double cosine(Map<String, Long> queryCounts, double queryNorm, int docIndex) {
        if (queryNorm == 0 || docNorms.get(docIndex) == 0) {
            return 0;
        }
        double dot = 0;
        for (Map.Entry<String, Long> e : queryCounts.entrySet()) {
            Long docCount = docBigramCounts.get(docIndex).get(e.getKey());
            if (docCount != null) {
                dot += e.getValue() * docCount;
            }
        }
        return dot / (queryNorm * docNorms.get(docIndex));
    }

    /** 只保留得分 &gt; 0 的文档，按得分降序——rank 才有区分度 */
    private List<Integer> orderByScoreDesc(List<Double> scores) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < scores.size(); i++) {
            if (scores.get(i) > 0) {
                order.add(i);
            }
        }
        order.sort((a, b) -> Double.compare(scores.get(b), scores.get(a)));
        return order;
    }

    private void accumulate(Map<Integer, Double> fused, Map<Integer, Set<String>> channels,
                            List<Integer> ranking, String channel) {
        for (int rank = 0; rank < ranking.size(); rank++) {
            int docIndex = ranking.get(rank);
            fused.merge(docIndex, 1.0 / (RRF_K + rank + 1), Double::sum);
            channels.computeIfAbsent(docIndex, k -> new HashSet<>()).add(channel);
        }
    }

    private String snippet(KnowledgeStore.Doc doc) {
        String content = doc.content();
        return content.length() <= 120 ? content : content.substring(0, 120) + "…";
    }

    static Map<String, Long> termFreq(List<String> terms) {
        Map<String, Long> tf = new HashMap<>();
        for (String t : terms) {
            tf.merge(t, 1L, Long::sum);
        }
        return tf;
    }
}
