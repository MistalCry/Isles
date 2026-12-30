package com.isles.agent.tool;

import com.isles.agent.search.PageFetcher;
import java.util.List;
import org.jsoup.Jsoup;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/** Optional cover for public posts. No model-supplied URL or generated substitute. */
final class AgentCover {
    private static final String API = "https://api.openverse.org/v1/images/";
    private static final Pattern QUERY = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} +#-]{1,47}");
    private static final Pattern PHOTO = Pattern.compile("https://www\\.flickr\\.com/photos/[\\w@-]+/(\\d+)/?");
    private static final Pattern UNSAFE = Pattern.compile("(?i)\\b(nude|naked|porn|nsfw|sex|fetish|lingerie|bikini|bondage|erotic|blood|gore)\\b|裸|色情|暴力|血腥|密码|密钥|电话|账号|身份证|[0-9]{9}");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    record Source(String title, String author, String page, String license, String licenseUrl, String id) {
        String attribution() {
            return "\n\n配图《" + title + "》 · " + author + "（缩略图）\n" + page + "\n" + license + " " + licenseUrl;
        }
    }
    record Picture(Source source, BufferedImage pixels) {}

    private AgentCover() {}

    static boolean relevant(String query, String subject) {
        if (query == null || !QUERY.matcher(query).matches() || UNSAFE.matcher(query).find()) return false;
        String text = subject.toLowerCase(Locale.ROOT);
        for (String part : query.toLowerCase(Locale.ROOT).split(" +")) {
            if (part.length() > 1 && !text.contains(part)) return false;
        }
        return query.replace(" ", "").length() >= 2 && Pattern.compile("[\\p{L}]{2}").matcher(query).find();
    }

    static Source source(JsonNode hit, String query) {
        String id = hit.path("id").asString("");
        String title = hit.path("title").asString("").strip();
        String author = hit.path("creator").asString("").strip();
        String page = hit.path("foreign_landing_url").asString("");
        String version = hit.path("license_version").asString("");
        String license = hit.path("license").asString("");
        String url = hit.path("license_url").asString("");
        if (!"flickr".equals(hit.path("source").asString("")) || !hit.path("mature").isBoolean()
                || hit.path("mature").asBoolean(true) || !id.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")
                || !PHOTO.matcher(page).matches() || title.isBlank() || title.length() > 120
                || author.isBlank() || author.length() > 80 || !relevant(query, title)
                || UNSAFE.matcher(title + " " + author).find()
                || (title + author).matches("(?is).*(https?:|www\\.|[<>\\p{Cntrl}]).*")) return null;
        String label;
        if ("by".equals(license) && version.matches("(1\\.0|2\\.0|2\\.5|3\\.0|4\\.0)")
                && url.equals("https://creativecommons.org/licenses/by/" + version + "/")) label = "CC BY " + version;
        else if ("cc0".equals(license) && url.equals("https://creativecommons.org/publicdomain/zero/1.0/")) label = "CC0 1.0";
        else return null;
        return new Source(title, author, page, label, url, id);
    }

    private static byte[] get(String url, String type, int limit) throws IOException {
        var call = Jsoup.connect(url).userAgent("IslesMedia/1.0 (https://isles.mistalcry.dpdns.org/)")
                .followRedirects(false).ignoreContentType(true).maxBodySize(limit + 1).timeout(8000);
        // Proxy only the fixed Openverse and Flickr hosts. Do not change the JVM proxy or page fetching.
        String localProxy = System.getenv("ISLES_COVER_PROXY_PORT");
        if (localProxy != null && !localProxy.isBlank()) call.proxy("127.0.0.1", Integer.parseInt(localProxy));
        var response = call.execute();
        if (response.statusCode() != 200 || response.contentType() == null
                || !response.contentType().toLowerCase(Locale.ROOT).startsWith(type)) throw new IOException("unexpected response");
        byte[] bytes = response.bodyAsBytes();
        if (bytes.length > limit) throw new IOException("oversize");
        return bytes;
    }

    static BufferedImage thumbnail(byte[] bytes) throws IOException {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                reader.setInput(input);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (!"JPEG".equalsIgnoreCase(reader.getFormatName()) || width < 300 || height < 160
                        || width > 2048 || height > 2048 || width < height) return null;
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    static Picture choose(String query, String subject, List<PageFetcher.Figure> figures, PageFetcher pages) {
        for (var figure : figures) {
            String license = figure.license().replaceFirst("deed[.][a-zA-Z_-]+$", "");
            String label;
            if (license.matches("https://creativecommons[.]org/licenses/by/(1[.]0|2[.]0|2[.]5|3[.]0|4[.]0)/")) {
                label = "CC BY " + license.split("/")[5];
            } else if (license.equals("https://creativecommons.org/publicdomain/zero/1.0/")) label = "CC0 1.0";
            else continue;
            String title = figure.title(), author = figure.author();
            if (title.length() > 120 || author.length() > 80 || author.isBlank() || title.isBlank()
                    || (title + author).matches("(?is).*(https?:|www\\.|[<>\\p{Cntrl}]).*")
                    || UNSAFE.matcher(title + " " + author).find()) continue;
            boolean match = relevant(query, subject) && relevant(query, title);
            if (!match && !(title.length() >= 4 && subject.contains(title))) continue;
            try {
                byte[] data = pages.readFigure(figure);
                var pixels = data == null ? null : thumbnail(data);
                if (pixels != null) return new Picture(new Source(title, author, figure.page(), label, license, ""), pixels);
            } catch (IOException | RuntimeException ex) {
                // A broken or inaccessible article image must not prevent publication.
            }
            break;
        }
        return find(query, subject);
    }

    static Picture find(String query, String subject) {
        if (!relevant(query, subject)) return null;
        try {
            String url = API + "?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                    + "&license=cc0,by&mature=false&page_size=5";
            for (var item : JSON.readTree(get(url, "application/json", 256_000)).path("results")) {
                var src = source(item, query);
                if (src == null) continue;
                var html = Jsoup.parse(new String(get(src.page(), "text/html", 1_500_000), StandardCharsets.UTF_8));
                if (html.select("a[rel~=\\blicense\\b]").stream().noneMatch(a -> src.licenseUrl().equals(a.attr("href").replaceFirst("deed[.][a-zA-Z_-]+$", "")))) return null;
                var pixels = thumbnail(get(API + src.id() + "/thumb/", "image/jpeg", 2_000_000));
                return pixels == null ? null : new Picture(src, pixels);
            }
        } catch (IOException | RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(AgentCover.class).info("配图未能核验，继续发布文字 type={}", ex.getClass().getSimpleName());
        }
        return null;
    }
}
