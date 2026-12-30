package com.isles.agent.follow;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 事件跟进来源与证据策略（V22）。
 *
 * <p>原则：宁可漏发，不发传闻、不发无来源进展、不把中间进展写成终局。
 * 模型只负责判断与起草，是否可信、来源是否来自本次检索、是否为终局都由本类做确定性校验。
 */
public final class FollowUpSourcePolicy {

    /** 社交/UGC/传闻高发平台：不作为「可靠来源」单独印证实质进展。 */
    private static final List<String> BLOCKED_DOMAINS = List.of(
            "weibo.com", "weibo.cn", "tieba.baidu.com", "douyin.com", "tiktok.com",
            "x.com", "twitter.com", "facebook.com", "instagram.com", "reddit.com",
            "zhihu.com", "xiaohongshu.com", "t.me", "telegram.me");

    private static final Pattern RUMOR = Pattern.compile(
            "传闻|网传|据说|爆料|疑似|小道消息|未经证实|消息人士|据传|或传|猜测|可能曝光");

    private static final Pattern UNCERTAIN = Pattern.compile(
            "计划|拟|预计|有望|或将|即将|预告|筹备|测试中|可能|正在|考虑|将|待定|尚未|仍未|拟于");

    private static final Pattern CONCLUSIVE = Pattern.compile(
            "正式|确认|宣布|发布|上线|生效|完成|结束|结果|判决|终止|达成|落地|公布|官宣|定档|实装|推出|获批|通过|收官|已");

    private FollowUpSourcePolicy() {
    }

    public record Candidate(String url, String title, String snippet, String pageText, String engine,
                            String publishedDate) {

        public Candidate(String url, String title, String snippet, String pageText, String engine) {
            this(url, title, snippet, pageText, engine, null);
        }

        public Candidate withPageText(String text) {
            return new Candidate(url, title, snippet, text == null ? "" : text, engine, publishedDate);
        }
    }

    /** 常见二级公共后缀：可注册域名需保留三段（如 example.com.cn、example.co.uk）。 */
    private static final Set<String> SECOND_LEVEL_SUFFIXES = Set.of(
            "com.cn", "net.cn", "org.cn", "gov.cn", "edu.cn", "ac.cn",
            "co.uk", "org.uk", "ac.uk", "gov.uk",
            "com.au", "net.au", "org.au", "edu.au",
            "co.jp", "ne.jp", "or.jp", "ac.jp",
            "com.tw", "org.tw", "net.tw", "edu.tw",
            "com.hk", "org.hk", "net.hk", "edu.hk",
            "co.kr", "or.kr", "ne.kr",
            "com.br", "com.sg", "com.my", "com.mx", "com.ar", "com.co", "com.pe",
            "com.vn", "com.ph", "com.id", "co.id", "co.th", "com.tr", "com.pl",
            "co.in", "com.in", "net.in", "org.in", "ac.in",
            "co.nz", "org.nz", "net.nz", "ac.nz");

    private static final List<DateTimeFormatter> PUBLISHED_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"));

    /**
     * URL 归一化：只接受公网 http/https，去掉 fragment、默认端口与 userinfo，统一小写 scheme/host。
     *
     * @return 归一化 URL；非法或内网地址返回 null
     */
    public static String normalizeUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim();
        if (text.length() > 1024) {
            return null;
        }
        try {
            URI uri = URI.create(text);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return null;
            }
            if (uri.getHost() == null || uri.getHost().isBlank() || uri.getUserInfo() != null) {
                return null;
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            if (host.startsWith("[") && host.endsWith("]")) {
                host = host.substring(1, host.length() - 1);
            }
            while (host.endsWith(".")) {
                host = host.substring(0, host.length() - 1);
            }
            if (host.isBlank() || isNonPublicHost(host)) {
                return null;
            }
            int port = uri.getPort();
            String authorityHost = host.contains(":") ? "[" + host + "]" : host;
            String authority = authorityHost + (port == -1 || port == 80 || port == 443 ? "" : ":" + port);
            String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
            String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
            return scheme + "://" + authority + path + query;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public static String host(String normalizedUrl) {
        if (normalizedUrl == null) {
            return null;
        }
        try {
            URI uri = URI.create(normalizedUrl);
            String host = uri.getHost();
            if (host == null) {
                return null;
            }
            host = host.toLowerCase(Locale.ROOT);
            if (host.startsWith("[") && host.endsWith("]")) {
                host = host.substring(1, host.length() - 1);
            }
            while (host.endsWith(".")) {
                host = host.substring(0, host.length() - 1);
            }
            return host.isBlank() ? null : host;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /**
     * 非公网来源地址过滤：拒绝 localhost/内网域名、IPv4/IPv6 私有/回环/保留地址、
     * 十进制/十六进制/简写形式 IP 字面量，避免把内网地址当作外部证据来源。
     */
    static boolean isNonPublicHost(String host) {
        if (host == null || host.isBlank()) {
            return true;
        }
        String h = host.toLowerCase(Locale.ROOT);
        if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local")
                || h.endsWith(".internal") || h.endsWith(".lan") || h.endsWith(".home")
                || h.endsWith(".arpa") || h.endsWith(".localdomain")) {
            return true;
        }
        if (h.contains(":")) {
            try {
                InetAddress address = InetAddress.getByName(h);
                return !isPublicAddress(address);
            } catch (RuntimeException | java.net.UnknownHostException ex) {
                return true;
            }
        }
        if (isAllNumericLabels(h)) {
            return !isPublicIpv4Literal(h);
        }
        // 单标签主机名（如 intranet）不可能是公网来源
        if (!h.contains(".")) {
            return true;
        }
        return false;
    }

    private static boolean isAllNumericLabels(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length == 0) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || !part.matches("0[xX][0-9a-fA-F]+|[0-9]+")) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPublicIpv4Literal(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) {
            // 简写/十进制/十六进制 IPv4（如 127.1、2130706433、0x7f000001）一律拒绝
            return false;
        }
        int[] octets = new int[4];
        for (int i = 0; i < 4; i++) {
            String part = parts[i];
            if (part.isEmpty() || part.length() > 3 || !part.matches("[0-9]+")) {
                return false;
            }
            if (part.length() > 1 && part.charAt(0) == '0') {
                // 前导零可能被解析为八进制，直接拒绝
                return false;
            }
            int value = Integer.parseInt(part);
            if (value > 255) {
                return false;
            }
            octets[i] = value;
        }
        return isPublicIpv4(octets[0], octets[1], octets[2], octets[3]);
    }

    private static boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address && bytes.length == 4) {
            return isPublicIpv4(bytes[0] & 0xff, bytes[1] & 0xff, bytes[2] & 0xff, bytes[3] & 0xff);
        }
        if (address instanceof Inet6Address && bytes.length == 16) {
            int first = bytes[0] & 0xff;
            // fc00::/7 唯一本地地址
            if ((first & 0xfe) == 0xfc) {
                return false;
            }
            // 2001:db8::/32 文档示例地址
            if (first == 0x20 && (bytes[1] & 0xff) == 0x01
                    && (bytes[2] & 0xff) == 0x0d && (bytes[3] & 0xff) == 0xb8) {
                return false;
            }
            // 2001:2::/48 基准测试地址
            if (first == 0x20 && (bytes[1] & 0xff) == 0x01
                    && (bytes[2] & 0xff) == 0x00 && (bytes[3] & 0xff) == 0x02
                    && (bytes[4] & 0xff) == 0x00 && (bytes[5] & 0xff) == 0x00) {
                return false;
            }
            // 3fff::/20 文档示例地址（RFC 9637）
            if (first == 0x3f && (bytes[1] & 0xff) == 0xff && (bytes[2] & 0xf0) == 0x00) {
                return false;
            }
            // 100::/64 丢弃专用地址
            boolean discard = first == 0x01;
            for (int i = 1; i < 8 && discard; i++) {
                discard = bytes[i] == 0;
            }
            if (discard) {
                return false;
            }
            // 64:ff9b::/96 / 64:ff9b:1::/48 NAT64 地址
            if (first == 0x00 && (bytes[1] & 0xff) == 0x64
                    && (bytes[2] & 0xff) == 0xff && (bytes[3] & 0xff) == 0x9b) {
                return false;
            }
            // 2001:10::/28 / 2001:20::/28 ORCHID 地址
            if (first == 0x20 && (bytes[1] & 0xff) == 0x01 && (bytes[2] & 0xff) == 0x00
                    && ((bytes[3] & 0xf0) == 0x10 || (bytes[3] & 0xf0) == 0x20)) {
                return false;
            }
            boolean prefixZero = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) {
                    prefixZero = false;
                    break;
                }
            }
            if (prefixZero) {
                int b10 = bytes[10] & 0xff;
                int b11 = bytes[11] & 0xff;
                // IPv4 映射/兼容地址按内嵌 IPv4 判定
                if ((b10 == 0 && b11 == 0) || (b10 == 0xff && b11 == 0xff)) {
                    return isPublicIpv4(bytes[12] & 0xff, bytes[13] & 0xff, bytes[14] & 0xff,
                            bytes[15] & 0xff);
                }
            }
        }
        return true;
    }

    private static boolean isPublicIpv4(int a, int b, int c, int d) {
        if (a == 0 || a == 10 || a == 127 || a >= 224) {
            return false;
        }
        if (a == 100 && b >= 64 && b <= 127) {
            return false;
        }
        if (a == 169 && b == 254) {
            return false;
        }
        if (a == 172 && b >= 16 && b <= 31) {
            return false;
        }
        if (a == 192 && b == 168) {
            return false;
        }
        if (a == 192 && b == 0 && (c == 0 || c == 2)) {
            return false;
        }
        if (a == 192 && b == 88 && c == 99) {
            return false;
        }
        if (a == 198 && (b == 18 || b == 19)) {
            return false;
        }
        if (a == 198 && b == 51 && c == 100) {
            return false;
        }
        if (a == 203 && b == 0 && c == 113) {
            return false;
        }
        return !(a == 255 && b == 255 && c == 255 && d == 255);
    }

    /** 是否可作为可靠来源：公网 URL + 非社交/UGC 平台 + 标题/摘要不含传闻字样。 */
    public static boolean isReliable(String url, String title, String snippet) {
        String normalized = normalizeUrl(url);
        if (normalized == null) {
            return false;
        }
        String host = host(normalized);
        if (host == null) {
            return false;
        }
        for (String blocked : BLOCKED_DOMAINS) {
            if (host.equals(blocked) || host.endsWith("." + blocked)) {
                return false;
            }
        }
        String text = (title == null ? "" : title) + " " + (snippet == null ? "" : snippet);
        if (text.isBlank()) {
            return false;
        }
        return !RUMOR.matcher(text).find();
    }

    /**
     * 来源是否足以支撑「终局」结论：有明确收束词且不含计划/预告/可能等中间态表述。
     */
    public static boolean isConclusive(String title, String snippet, String pageText) {
        String text = (title == null ? "" : title) + " " + (snippet == null ? "" : snippet) + " "
                + (pageText == null ? "" : pageText);
        if (text.isBlank()) {
            return false;
        }
        if (RUMOR.matcher(text).find()) {
            return false;
        }
        if (UNCERTAIN.matcher(text).find()) {
            return false;
        }
        return CONCLUSIVE.matcher(text).find();
    }

    /**
     * 可注册域名（近似 eTLD+1）：子域名归同一独立来源，如 news.example.com 与
     * www.example.com 不算两个独立来源；example.com.cn 这类二级后缀保留三段。
     * IP 字面量以自身为独立标识。无法解析时返回 null。
     */
    public static String registrableDomain(String urlOrHost) {
        if (urlOrHost == null || urlOrHost.isBlank()) {
            return null;
        }
        String host = urlOrHost.contains("://") ? host(normalizeUrl(urlOrHost)) : host("https://" + urlOrHost);
        if (host == null) {
            return null;
        }
        if (host.contains(":") || isAllNumericLabels(host)) {
            return host;
        }
        String[] labels = host.split("\\.");
        if (labels.length <= 2) {
            return host;
        }
        String lastTwo = labels[labels.length - 2] + "." + labels[labels.length - 1];
        if (SECOND_LEVEL_SUFFIXES.contains(lastTwo) && labels.length >= 3) {
            return labels[labels.length - 3] + "." + lastTwo;
        }
        return lastTwo;
    }

    /** 候选来源中不同可注册域名的数量（独立来源数）。 */
    public static int independentDomainCount(Collection<Candidate> candidates) {
        Set<String> domains = new HashSet<>();
        if (candidates != null) {
            for (Candidate candidate : candidates) {
                String domain = candidate == null ? null : registrableDomain(candidate.url());
                if (domain != null) {
                    domains.add(domain);
                }
            }
        }
        return domains.size();
    }

    /**
     * 来源是否属于「旧文」：带可解析发布时间且早于事件首帖创建时间时，旧文章不能证明新进展，
     * 不计入新证据。无发布时间或无法解析时不因此拒绝（仍需满足双源印证）。
     * 仅有日期精度时按日比较，首帖同日发布的来源不算旧文。
     */
    public static boolean isStaleEvidence(Candidate candidate, LocalDateTime rootCreatedAt) {
        if (candidate == null || rootCreatedAt == null
                || candidate.publishedDate() == null || candidate.publishedDate().isBlank()) {
            return false;
        }
        String raw = candidate.publishedDate().trim();
        LocalDate dateOnly = parseDateOnly(raw);
        if (dateOnly != null) {
            return dateOnly.isBefore(rootCreatedAt.toLocalDate());
        }
        LocalDateTime published = parsePublishedAt(raw);
        return published != null && published.isBefore(rootCreatedAt);
    }

    private static LocalDate parseDateOnly(String raw) {
        for (String pattern : List.of("yyyy-MM-dd", "yyyy/MM/dd")) {
            try {
                return LocalDate.parse(raw, DateTimeFormatter.ofPattern(pattern));
            } catch (DateTimeParseException ignored) {
                // 继续尝试下一种格式
            }
        }
        return null;
    }

    /** 解析来源发布时间并统一为 UTC 本地时间；无法解析返回 null。无时区信息时按 UTC 理解。 */
    static LocalDateTime parsePublishedAt(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim();
        try {
            return OffsetDateTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // 继续尝试下一种格式
        }
        try {
            return OffsetDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME)
                    .withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // 继续尝试下一种格式
        }
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
            // 继续尝试下一种格式
        }
        for (DateTimeFormatter formatter : PUBLISHED_FORMATTERS) {
            try {
                return LocalDateTime.parse(text, formatter);
            } catch (DateTimeParseException ignored) {
                // 继续尝试下一种格式
            }
        }
        return null;
    }

    public static String hashCandidate(Candidate candidate) {
        String text = (candidate.title() == null ? "" : candidate.title()) + "\n"
                + (candidate.snippet() == null ? "" : candidate.snippet());
        return sha256(text);
    }

    public static String fingerprint(String outcome, String content, List<String> urls) {
        StringBuilder builder = new StringBuilder();
        builder.append(outcome == null ? "" : outcome).append('|')
                .append(content == null ? "" : content).append('|');
        if (urls != null) {
            urls.stream().sorted().forEach(url -> builder.append(url).append('|'));
        }
        return sha256(builder.toString());
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            return String.format("%064x", (long) (value == null ? 0 : value.hashCode()));
        }
    }

    /** 公开检索关键词净化：去掉 URL、@提及、控制字符与多余空白。 */
    public static String sanitizeTopic(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replaceAll("(?i)https?://\\S+", " ")
                .replaceAll("(?i)www\\.\\S+", " ")
                // 站内 ID 化提及 @[ULID:昵称] 与普通 @昵称 一律清除
                .replaceAll("@\\[[^\\]]*\\]", " ")
                .replaceAll("@[\\p{L}\\p{N}_.·-]+", " ")
                // 单独出现的 26 位 ULID 同样不得进入外部检索词
                .replaceAll("(?i)\\b[0-9a-hjkmnp-tv-z]{26}\\b", " ")
                .replaceAll("[\\p{Cntrl}]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return text.length() <= 80 ? text : text.substring(0, 80).trim();
    }
}
