package io.github.thekshy.acs.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * 中文轻量分词：字符 unigram + bigram 混合词袋。
 *
 * <p>bigram 保留相邻字的组合语义（"退货"是一个概念）；混入 unigram 提升对词形变化的
 * 鲁棒性——查询说"能退吗"而文档写"退货"时，靠单字"退"兜住召回。
 * 相比引入分词器（HanLP/jieka）零依赖、行为确定、可单测。生产换分词器 + embedding。
 */
public final class Tokens {

    private Tokens() {
    }

    /** "七天无理由" → ["七","七天","天","天无","无","无理","理","理由"]（unigram 与 bigram 混合） */
    public static List<String> tokenize(String text) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        String normalized = text.replaceAll("\\s+", "");
        for (int i = 0; i < normalized.length(); i++) {
            result.add(normalized.substring(i, i + 1));
            if (i + 1 < normalized.length()) {
                result.add(normalized.substring(i, i + 2));
            }
        }
        return result;
    }

    /** 仅字符二元组（保留做对比实验与测试用） */
    public static List<String> bigrams(String text) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        String normalized = text.replaceAll("\\s+", "");
        if (normalized.length() == 1) {
            result.add(normalized);
            return result;
        }
        for (int i = 0; i < normalized.length() - 1; i++) {
            result.add(normalized.substring(i, i + 2));
        }
        return result;
    }
}
