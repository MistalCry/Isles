package com.isles.analytics.dto;

import java.util.List;

/**
 * 成员分析：成员总数、身份组分布、新增成员趋势。
 */
public record MemberStatsResponse(
        long memberCount,
        List<RoleDistributionResponse> roleDistribution,
        List<TrendPointResponse> newMemberTrend,
        Retention retention,
        Assistant assistant) {

    public record Retention(long day1Eligible, long day1Returned, long day7Eligible, long day7Returned) {
    }

    public record Assistant(long posts, long interactions, long successful, long completed) {
    }
}
