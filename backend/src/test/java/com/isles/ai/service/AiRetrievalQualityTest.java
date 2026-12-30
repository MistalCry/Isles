package com.isles.ai.service;

import com.isles.ai.config.AiProperties;
import com.isles.ai.dto.AiContextPost;
import com.isles.ai.mapper.AiContextMapper;
import com.isles.common.time.ClockTimes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 优化 4 的离线中文检索质量评估：固定语料 + 标准答案，对比“原关键词检索”与“中文二元组召回 + 混合重排”。
 *
 * <p>语料为构造的社区帖子，刻意让热门但只沾泛词的帖子排在前面；评估只看检索排序，不调用大模型、不产生外部费用。
 */
class AiRetrievalQualityTest {

    private static final int TOP_N = 5;
    private static final int HYBRID_CANDIDATES = 40;
    private static final Pattern LIKE_WILDCARD = Pattern.compile("[%_\\\\]");

    private record Golden(String question, Set<String> expected) {
    }

    private final AiContextService keywordService = new AiContextService(mock(AiContextMapper.class), AiProperties.defaults());

    @Test
    void hybrid_recall_plus_rerank_improves_chinese_top5_and_mrr() {
        List<AiContextPost> corpus = corpus();
        List<Golden> golden = List.of(
                new Golden("VRChat 安卓面捕为什么费电", Set.of("vrchat-face")),
                new Golden("想找一家能安静自习的咖啡店", Set.of("coffee-study")),
                new Golden("国际象棋新手怎么开局", Set.of("chess-openings")),
                new Golden("周末去露营要带哪些装备", Set.of("camping-gear")),
                new Golden("Minecraft 建服务器怎么防熊", Set.of("minecraft-server")),
                new Golden("AI 法草案对开发者有什么影响", Set.of("ai-law")),
                new Golden("哈利波特拍成剧集好看吗", Set.of("hp-series")),
                new Golden("安卓手机发烫是怎么回事", Set.of("phone-heat")),
                new Golden("最近有什么好玩的独立游戏", Set.of("indie-games")),
                new Golden("想学播客剪辑怎么开始", Set.of("podcast-editing")));

        Metrics baseline = evaluate(corpus, golden, false);
        Metrics hybrid = evaluate(corpus, golden, true);

        System.out.printf(Locale.ROOT,
                "AI retrieval golden=%d baseline(hit@5=%.2f, mrr=%.2f) hybrid+rerank(hit@5=%.2f, mrr=%.2f)%n",
                golden.size(), baseline.hitAt5(), baseline.mrr(), hybrid.hitAt5(), hybrid.mrr());

        assertThat(baseline.hitAt5()).isLessThan(0.6);
        assertThat(hybrid.hitAt5()).isEqualTo(1.0);
        assertThat(hybrid.mrr()).isGreaterThan(baseline.mrr());
        assertThat(hybrid.mrr()).isGreaterThanOrEqualTo(0.95);
    }

    private Metrics evaluate(List<AiContextPost> corpus, List<Golden> golden, boolean hybrid) {
        int hits = 0;
        double reciprocalRank = 0;
        for (Golden item : golden) {
            List<String> patterns;
            int limit;
            if (hybrid) {
                patterns = RetrievalRanker.searchTerms(item.question()).stream().map(this::likePattern).toList();
                limit = HYBRID_CANDIDATES;
            } else {
                patterns = keywordService.extractKeywords(item.question()).stream().map(this::likePattern).toList();
                limit = TOP_N;
            }
            List<AiContextPost> candidates = corpus.stream()
                    .filter(post -> matches(post, patterns))
                    .sorted(Comparator.comparingLong(this::popularity).reversed()
                            .thenComparing(AiContextPost::getId, Comparator.reverseOrder()))
                    .limit(limit)
                    .toList();
            List<AiContextPost> top = hybrid
                    ? RetrievalRanker.rank(item.question(), candidates, TOP_N)
                    : candidates;
            if (top.stream().anyMatch(post -> item.expected().contains(post.getId()))) {
                hits++;
            }
            for (int i = 0; i < top.size(); i++) {
                if (item.expected().contains(top.get(i).getId())) {
                    reciprocalRank += 1.0 / (i + 1);
                    break;
                }
            }
        }
        return new Metrics((double) hits / golden.size(), reciprocalRank / golden.size());
    }

    private boolean matches(AiContextPost post, List<String> patterns) {
        String title = post.getTitle() == null ? "" : post.getTitle().toLowerCase(Locale.ROOT);
        String content = post.getContent() == null ? "" : post.getContent().toLowerCase(Locale.ROOT);
        for (String pattern : patterns) {
            String needle = pattern.substring(1, pattern.length() - 1).toLowerCase(Locale.ROOT);
            if (title.contains(needle) || content.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private String likePattern(String keyword) {
        return "%" + LIKE_WILDCARD.matcher(keyword).replaceAll("") + "%";
    }

    private long popularity(AiContextPost post) {
        long view = post.getViewCount() == null ? 0 : post.getViewCount();
        long like = post.getLikeCount() == null ? 0 : post.getLikeCount();
        long comment = post.getCommentCount() == null ? 0 : post.getCommentCount();
        return view + like * 3 + comment * 5;
    }

    private List<AiContextPost> corpus() {
        List<AiContextPost> posts = new ArrayList<>();
        posts.add(post("ai-law", "AI 法草案首次审议：6 章 81 条，开发者最关心哪一条？",
                "AI 法草案 开发者 关注 训练数据 责任 合规", 500, 30, 10, 3));
        posts.add(post("vrchat-face", "VRChat 安卓面部追踪，省了硬件钱但费电？",
                "安卓 摄像头 面部追踪 功耗 发热 手机", 200, 10, 5, 2));
        posts.add(post("vrchat-event", "VRChat 跨年活动推荐", "活动 推荐 聚会", 5000, 200, 80, 1));
        posts.add(post("camping-gear", "周末露营装备清单：帐篷、睡袋与照明",
                "露营 装备 清单 帐篷 睡袋 照明", 120, 8, 2, 4));
        posts.add(post("camping-food", "露营吃什么？三款快手野餐食谱", "露营 野餐 食谱", 900, 50, 12, 2));
        posts.add(post("coffee-study", "咖啡店适合自习吗？我去了 12 家店",
                "咖啡店 自习 环境 插座 噪音", 300, 20, 8, 5));
        posts.add(post("coffee-machine", "家用咖啡机推荐：从入门到进阶", "咖啡机 推荐 咖啡", 3000, 100, 30, 1));
        posts.add(post("minecraft-server", "Minecraft 建筑服务器：从选址到防熊",
                "Minecraft 建筑 服务器 选址 防熊", 250, 15, 6, 6));
        posts.add(post("chess-openings", "国际象棋开局怎么学？给新手的三个建议",
                "国际象棋 开局 学习 新手 建议", 180, 12, 4, 4));
        posts.add(post("hp-series", "哈利·波特剧集首播三天 4680 万：还原原著还是炒冷饭？",
                "哈利波特 剧集 改编 原著 争议", 800, 40, 20, 2));
        posts.add(post("phone-heat", "安卓手机发热怎么解？面捕与游戏的功耗对比",
                "安卓 手机 发热 功耗 游戏 面捕", 400, 25, 9, 3));
        posts.add(post("indie-games", "2026 独立游戏推荐：十款小体量佳作",
                "独立游戏 推荐 2026 佳作", 600, 35, 10, 5));
        posts.add(post("podcast-editing", "播客剪辑入门：从录音到上线",
                "播客 剪辑 入门 录音 上线", 150, 9, 3, 7));
        posts.add(post("travel", "周末短途旅行推荐", "旅行 推荐 周末", 7000, 300, 100, 1));
        return posts;
    }

    private AiContextPost post(String id, String title, String content, long views, long likes, long comments,
                               long daysAgo) {
        AiContextPost post = new AiContextPost();
        post.setId(id);
        post.setChannelId("ch-1");
        post.setChannelName("测试频道");
        post.setAuthorId("u-1");
        post.setTitle(title);
        post.setContent(content);
        post.setViewCount(views);
        post.setLikeCount(likes);
        post.setCommentCount(comments);
        post.setCreatedAt(ClockTimes.nowUtc().minusDays(daysAgo));
        return post;
    }

    private record Metrics(double hitAt5, double mrr) {
    }
}
