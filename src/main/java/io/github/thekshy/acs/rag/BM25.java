package io.github.thekshy.acs.rag;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BM25 相关性打分（ Robertson-Sparck Jones 经验参数）。
 *
 * <p>score(D,Q) = Σ IDF(q) · tf·(k1+1) / (tf + k1·(1-b+b·|D|/avgdl))，
 * 其中 IDF 采用经典非负形式 log(1 + (N-df+0.5)/(df+0.5))。
 *
 * <p>作为混合检索的<b>关键词通道</b>：精确匹配字面，补语义通道的召回盲区
 * （型号、单号、专有名词这类 embedding 表示不好的查询）。
 */
public final class BM25 {

    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private final int docCount;
    private final double avgDocLen;
    private final List<Map<String, Long>> docTermFreqs;
    private final Map<String, Integer> docFreq;

    /**
     * @param tokenizedDocs 每篇文档的分词结果（term 列表）
     */
    public BM25(List<List<String>> tokenizedDocs) {
        this.docCount = tokenizedDocs.size();
        this.docTermFreqs = tokenizedDocs.stream().map(BM25::countTerms).toList();
        this.docFreq = new HashMap<>();
        for (Map<String, Long> tf : docTermFreqs) {
            for (String term : tf.keySet()) {
                docFreq.merge(term, 1, Integer::sum);
            }
        }
        this.avgDocLen = tokenizedDocs.stream().mapToInt(List::size).average().orElse(1);
    }

    /** 单文档得分：查询词在文档上的 BM25 累加 */
    public double score(int docIndex, List<String> queryTerms) {
        Map<String, Long> tf = docTermFreqs.get(docIndex);
        double docLen = tf.values().stream().mapToLong(Long::longValue).sum();
        double score = 0;
        for (String term : queryTerms) {
            Long freq = tf.get(term);
            if (freq == null) {
                continue;
            }
            double idf = idf(term);
            double tfComponent = freq * (K1 + 1)
                    / (freq + K1 * (1 - B + B * docLen / Math.max(avgDocLen, 1)));
            score += idf * tfComponent;
        }
        return score;
    }

    private double idf(String term) {
        int df = docFreq.getOrDefault(term, 0);
        return Math.log(1 + (docCount - df + 0.5) / (df + 0.5));
    }

    private static Map<String, Long> countTerms(List<String> terms) {
        Map<String, Long> tf = new HashMap<>();
        for (String t : terms) {
            tf.merge(t, 1L, Long::sum);
        }
        return tf;
    }
}
