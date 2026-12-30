package com.isles.ai.service;

import com.isles.ai.dto.AiContextPost;
import com.isles.common.time.ClockTimes;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 检索重排（优化 4）：在 SQL 候选集上做轻量 BM25 + 关键词覆盖 + 标题命中 + 热度/时效的混合排序。
 *
 * <p>不引入向量模型或外部检索服务：中文按二元组（bigram）切分，英文/数字按词切分，
 * 既能让无空格的中文长问句召回相关帖子，也能抑制“热门但只沾一个泛词”的结果。
 * 所有计算都在内存中完成，纯函数、可单测、无额外网络调用。
 */
public final class RetrievalRanker {

    private static final int MAX_QUERY_TERMS = 16;
    private static final int MAX_PHRASES = 6;
    private static final double K1 = 1.2;
    private static final double B = 0.75;
    private static final double TITLE_WEIGHT = 2.2;
    private static final double CONTENT_WEIGHT = 1.0;
    private static final double COVERAGE_WEIGHT = 0.9;
    private static final double PHRASE_WEIGHT = 0.7;
    private static final double POPULARITY_WEIGHT = 0.15;
    private static final double RECENCY_WEIGHT = 0.05;

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z0-9]+|[\\u4e00-\\u9fff]+");
    private static final Pattern ASCII_WORD = Pattern.compile("[a-z0-9]+");
    private static final Pattern TRAILING_PARTICLE = Pattern.compile("[吗呢吧啊]+$");

    /** 长中文问句里常见的疑问/语气片段；按长度倒序移除，避免“怎么样”残留出“么样”。 */
    private static final List<String> QUERY_STOP_WORDS = List.of(
            "为什么", "怎么样", "怎么办", "有没有", "有哪些", "是多少", "是否", "哪些", "哪个", "什么",
            "怎么", "如何", "可以", "能否", "可否", "这个", "那个", "现在", "最近", "大家", "请问",
            "谢谢", "一下", "的话", "就是", "以及", "还有", "关于", "多少");

    private static final Set<String> ENGLISH_STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "were", "have", "has",
            "what", "how", "why", "when", "where", "which", "who", "can", "could", "should", "would",
            "about", "into", "than", "then", "there", "their", "you", "your", "our", "its", "not", "but");

    private RetrievalRanker() {
    }

    /**
     * SQL 候选召回词：英文/数字词 + 中文二元组。用于 LIKE 参数，不直接用于打分。
     */
    public static List<String> searchTerms(String question) {
        if (question == null || question.isBlank()) {
            return List.of();
        }
        Set<String> terms = new LinkedHashSet<>();
        Matcher matcher = TOKEN_PATTERN.matcher(question.toLowerCase(Locale.ROOT));
        while (matcher.find() && terms.size() < MAX_QUERY_TERMS) {
            String token = matcher.group();
            if (ASCII_WORD.matcher(token).matches()) {
                if (token.length() >= 2 && !ENGLISH_STOP_WORDS.contains(token)) {
                    terms.add(token);
                }
                continue;
            }
            String cleaned = stripQueryStopWords(token);
            if (cleaned.length() < 2) {
                continue;
            }
            for (int i = 0; i + 1 < cleaned.length() && terms.size() < MAX_QUERY_TERMS; i++) {
                terms.add(cleaned.substring(i, i + 2));
            }
        }
        return List.copyOf(terms);
    }

    /**
     * 用于精确短语加分的片段（清洗后的英文词/中文连续片段）。
     */
    public static List<String> searchPhrases(String question) {
        if (question == null || question.isBlank()) {
            return List.of();
        }
        Set<String> phrases = new LinkedHashSet<>();
        Matcher matcher = TOKEN_PATTERN.matcher(question.toLowerCase(Locale.ROOT));
        while (matcher.find() && phrases.size() < MAX_PHRASES) {
            String token = matcher.group();
            if (ASCII_WORD.matcher(token).matches()) {
                if (token.length() >= 2 && !ENGLISH_STOP_WORDS.contains(token)) {
                    phrases.add(token);
                }
            } else {
                String cleaned = stripQueryStopWords(token);
                if (cleaned.length() >= 2) {
                    phrases.add(cleaned);
                }
            }
        }
        return List.copyOf(phrases);
    }

    /**
     * 对候选帖子重排并截取 TopN；候选为空/无查询词时保持原顺序（SQL 已按热度排序）。
     */
    public static List<AiContextPost> rank(String question, List<AiContextPost> candidates, int topN) {
        if (candidates == null || candidates.isEmpty() || topN <= 0) {
            return List.of();
        }
        List<String> queryTerms = searchTerms(question);
        List<String> phrases = searchPhrases(question);
        if (queryTerms.isEmpty()) {
            return candidates.size() <= topN ? List.copyOf(candidates) : List.copyOf(candidates.subList(0, topN));
        }

        List<Doc> docs = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            docs.add(new Doc(candidates.get(i), i));
        }

        Map<String, Integer> df = new HashMap<>();
        double totalTitleLen = 0;
        double totalContentLen = 0;
        double maxPopularity = 0;
        for (Doc doc : docs) {
            Set<String> seen = new LinkedHashSet<>();
            seen.addAll(doc.titleTokens);
            seen.addAll(doc.contentTokens);
            for (String term : queryTerms) {
                if (seen.contains(term)) {
                    df.merge(term, 1, Integer::sum);
                }
            }
            totalTitleLen += doc.titleTokens.size();
            totalContentLen += doc.contentTokens.size();
            maxPopularity = Math.max(maxPopularity, Math.log1p(doc.popularity));
        }
        int n = docs.size();
        double avgTitleLen = Math.max(1.0, totalTitleLen / n);
        double avgContentLen = Math.max(1.0, totalContentLen / n);

        Map<String, Double> idf = new HashMap<>();
        double effectiveIdfSum = 0;
        for (String term : queryTerms) {
            int termDf = df.getOrDefault(term, 0);
            if (termDf > 0) {
                double value = Math.log(1.0 + (n - termDf + 0.5) / (termDf + 0.5));
                idf.put(term, value);
                effectiveIdfSum += value;
            }
        }
        if (idf.isEmpty()) {
            return candidates.size() <= topN ? List.copyOf(candidates) : List.copyOf(candidates.subList(0, topN));
        }

        List<Scored> scored = new ArrayList<>(docs.size());
        for (Doc doc : docs) {
            double titleScore = 0;
            double contentScore = 0;
            double coveredIdf = 0;
            for (String term : queryTerms) {
                Double termIdf = idf.get(term);
                if (termIdf == null) {
                    continue;
                }
                int tfTitle = doc.titleTf.getOrDefault(term, 0);
                int tfContent = doc.contentTf.getOrDefault(term, 0);
                titleScore += termIdf * bm25(tfTitle, doc.titleTokens.size(), avgTitleLen);
                contentScore += termIdf * bm25(tfContent, doc.contentTokens.size(), avgContentLen);
                if (tfTitle > 0 || tfContent > 0) {
                    coveredIdf += termIdf;
                }
            }
            double coverage = effectiveIdfSum <= 0 ? 0 : coveredIdf / effectiveIdfSum;
            double phraseScore = phraseScore(phrases, doc.titleLower, doc.contentLower);
            double popularity = maxPopularity <= 0 ? 0 : Math.log1p(doc.popularity) / maxPopularity;
            double recency = recencyScore(doc.post.getCreatedAt());
            double score = TITLE_WEIGHT * titleScore
                    + CONTENT_WEIGHT * contentScore
                    + COVERAGE_WEIGHT * coverage
                    + PHRASE_WEIGHT * phraseScore
                    + POPULARITY_WEIGHT * popularity
                    + RECENCY_WEIGHT * recency;
            scored.add(new Scored(doc, score));
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed().thenComparingInt(s -> s.doc.index));
        List<AiContextPost> result = new ArrayList<>(Math.min(topN, scored.size()));
        for (int i = 0; i < scored.size() && i < topN; i++) {
            result.add(scored.get(i).doc.post);
        }
        return result;
    }

    private static String stripQueryStopWords(String chineseRun) {
        String value = chineseRun;
        for (String stop : QUERY_STOP_WORDS) {
            if (value.contains(stop)) {
                value = value.replace(stop, "");
            }
        }
        return TRAILING_PARTICLE.matcher(value).replaceAll("");
    }

    private static double bm25(int tf, int docLength, double avgLength) {
        if (tf <= 0) {
            return 0;
        }
        double lengthNorm = 1 - B + B * (docLength / Math.max(avgLength, 1.0));
        return tf * (K1 + 1) / (tf + K1 * lengthNorm);
    }

    private static double phraseScore(List<String> phrases, String titleLower, String contentLower) {
        if (phrases.isEmpty()) {
            return 0;
        }
        double total = 0;
        for (String phrase : phrases) {
            if (titleLower.contains(phrase)) {
                total += 1.0;
            } else if (contentLower.contains(phrase)) {
                total += 0.4;
            }
        }
        return total / phrases.size();
    }

    private static double recencyScore(LocalDateTime createdAt) {
        if (createdAt == null) {
            return 0;
        }
        long days = Math.max(0, ChronoUnit.DAYS.between(createdAt, ClockTimes.nowUtc()));
        return 1.0 / (1.0 + days / 30.0);
    }

    private static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String token = matcher.group();
            if (ASCII_WORD.matcher(token).matches()) {
                if (token.length() >= 2) {
                    tokens.add(token);
                }
            } else {
                for (int i = 0; i + 1 < token.length(); i++) {
                    tokens.add(token.substring(i, i + 2));
                }
            }
        }
        return tokens;
    }

    private static Map<String, Integer> termFrequency(List<String> tokens) {
        Map<String, Integer> tf = new HashMap<>();
        for (String token : tokens) {
            tf.merge(token, 1, Integer::sum);
        }
        return tf;
    }

    private static long longValue(Long value) {
        return value == null ? 0 : value;
    }

    private record Doc(AiContextPost post,
                       int index,
                       String titleLower,
                       String contentLower,
                       List<String> titleTokens,
                       List<String> contentTokens,
                       Map<String, Integer> titleTf,
                       Map<String, Integer> contentTf,
                       long popularity) {

        Doc(AiContextPost post, int index) {
            this(post,
                    index,
                    lower(post.getTitle()),
                    lower(post.getContent()),
                    tokenize(post.getTitle()),
                    tokenize(post.getContent()),
                    Map.of(),
                    Map.of(),
                    longValue(post.getViewCount()) + longValue(post.getLikeCount()) * 3
                            + longValue(post.getCommentCount()) * 5);
        }

        Doc {
            titleTf = termFrequency(titleTokens);
            contentTf = termFrequency(contentTokens);
        }

        private static String lower(String value) {
            return value == null ? "" : value.toLowerCase(Locale.ROOT);
        }
    }

    private record Scored(Doc doc, double score) {
    }
}
