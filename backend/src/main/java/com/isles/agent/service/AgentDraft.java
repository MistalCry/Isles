package com.isles.agent.service;

import java.util.regex.Pattern;

/** 仅做可判定的草稿检查。事实核验仍需要来源或人工审核。 */
final class AgentDraft {
    private static final Pattern URL = Pattern.compile("(?i)https?://|www\\.");
    private static final Pattern CLAIM = Pattern.compile("据报道|最新消息|研究表明|数据显示|\\d+(?:\\.\\d+)?[%％]");
    private static final Pattern NOISE = Pattern.compile("[\\s\\p{P}\\p{Z}]");

    private AgentDraft() {}

    static String review(AgentPlanner.AgentPlan plan, String materials) {
        if (!"create_post".equals(plan.action()) && !"comment".equals(plan.action())) return null;
        if (!(plan.args().get("content") instanceof String content)) return "正文必须是文本";
        String text = NOISE.matcher(content).replaceAll("");
        if (URL.matcher(content).find()) return "请去掉链接，用自己的话说明细节";
        if ("comment".equals(plan.action())) {
            return text.length() < 5 || text.matches("(谢谢|感谢|学习了|不错|分享|支持|好的|很棒)+")
                    ? "评论请针对原帖补充具体信息" : null;
        }
        if (!(plan.args().get("title") instanceof String title) || title.strip().length() < 4
                || title.length() > 100 || URL.matcher(title).find()) return "标题应清楚说明一个具体问题";
        if (text.length() < 60 || content.length() > 1200 || text.codePoints().distinct().count() < 16) {
            return "正文过短、重复或过长，请写清一个场景、做法和取舍";
        }
        if (materials.isBlank() && CLAIM.matcher(content + title).find()) return "缺乏来源，不要断言新闻或统计数字";
        String source = NOISE.matcher(materials).replaceAll("");
        for (int i = 0; i + 40 <= text.length(); i += 8) {
            if (source.contains(text.substring(i, i + 40))) return "与素材大段重复，请增加自己的分析";
        }
        return null;
    }
}
