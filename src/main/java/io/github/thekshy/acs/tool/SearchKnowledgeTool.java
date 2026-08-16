package io.github.thekshy.acs.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.thekshy.acs.rag.HybridRetriever;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工具：知识库检索（search_knowledge）⭐ 混合检索亮点
 *
 * <p>双路召回（BM25 关键词 + 字符 bigram 余弦）+ RRF 融合，
 * 真实现、可单测（见 rag 包）。生产替换语义通道为 embedding 向量检索，融合层不变。
 */
@Component
public class SearchKnowledgeTool implements PlatformTool {

    private final HybridRetriever retriever;

    public SearchKnowledgeTool(HybridRetriever retriever) {
        this.retriever = retriever;
    }

    @Tool(name = "search_knowledge", description = """
            检索客服知识库（平台政策/流程/FAQ）。
            涉及政策条款、办理流程、规则解释的问题必须先调用本工具，不要凭记忆回答政策细节。
            返回命中文档的标题、片段、融合得分和命中通道。
            参数：
            - query: 检索问题（用用户原始表述即可，如"羽绒服穿了5天能退吗"）
            - topK:  返回条数，默认 3，可选
            """)
    public String searchKnowledge(@JsonProperty("query") String query,
                                  @JsonProperty(value = "topK", required = false) Integer topK) {
        int limit = (topK == null || topK <= 0) ? 3 : Math.min(topK, 5);
        List<HybridRetriever.Hit> hits = retriever.search(query, limit);
        if (hits.isEmpty()) {
            return "知识库未检索到相关内容（query=" + query + "）。请基于常识谨慎回答，或建议转人工。";
        }
        StringBuilder sb = new StringBuilder("知识库检索结果（混合检索 BM25+语义，RRF 融合）：\n");
        for (int i = 0; i < hits.size(); i++) {
            HybridRetriever.Hit hit = hits.get(i);
            sb.append(String.format("%d. [%s|%s] %s\n   %s\n   得分=%.4f\n",
                    i + 1, hit.docId(), String.join("+", hit.channels()), hit.title(),
                    hit.snippet(), hit.rrfScore()));
        }
        return sb.toString();
    }
}
