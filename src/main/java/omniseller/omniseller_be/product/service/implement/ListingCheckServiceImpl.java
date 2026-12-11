package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.product.dto.request.ListingDraftRequest;
import omniseller.omniseller_be.product.dto.response.ListingCheckResponse;
import omniseller.omniseller_be.product.dto.response.ListingCriterion;
import omniseller.omniseller_be.product.dto.response.ListingIssue;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.listing.ListingRules;
import omniseller.omniseller_be.product.service.ListingCheckService;
import omniseller.omniseller_be.product.service.ProductService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ListingCheckServiceImpl implements ListingCheckService {

    static final String TITLE = "title";
    static final String DESCRIPTION = "description";
    static final String KEYWORDS = "keywords";
    static final String CATEGORY = "category";
    static final String IMAGES = "images";
    private static final String CRITICAL = "critical";
    private static final String WARNING = "warning";
    private static final String INFO = "info";
    private static final int FULL = 100;
    private static final Map<String, Integer> PENALTY = Map.of(CRITICAL, 100, WARNING, 60, INFO, 25);
    private static final Map<String, String> LABELS = Map.of(TITLE, "Tiêu đề", DESCRIPTION, "Mô tả",
        KEYWORDS, "Từ khoá", CATEGORY, "Danh mục", IMAGES, "Hình ảnh");
    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern CATEGORY_SEPARATOR = Pattern.compile("\\s*[>/|›»]\\s*");
    private static final int MIN_REPEAT_WORD = 3;
    private static final int MIN_CAPS_TITLE = 10;

    private final ProductService productService;
    private final ListingRules rules;

    public ListingCheckServiceImpl(ProductService productService, ListingRules rules) {
        this.productService = productService;
        this.rules = rules;
    }

    @Override
    public ListingCheckResponse evaluate(ListingDraftRequest draft) {
        String channel = rules.channelOrDefault(draft.channel());
        ListingRules.ChannelLimits limits = rules.limits(channel);
        String title = draft.name() == null ? "" : draft.name().strip();
        String description = draft.description() == null ? "" : draft.description().strip();
        List<String> tags = draft.tags() == null ? List.of() : draft.tags().stream()
            .filter(tag -> tag != null && !tag.isBlank()).toList();
        int images = draft.images() == null ? 0 : (int) draft.images().stream()
            .filter(image -> image != null && !image.isBlank()).count();
        int depth = categoryDepth(draft.categoryPath());

        List<ListingCriterion> criteria = List.of(
            criterion(TITLE, titleIssues(title, limits)),
            criterion(DESCRIPTION, descriptionIssues(description, limits)),
            criterion(KEYWORDS, keywordIssues(title, tags, limits)),
            criterion(CATEGORY, categoryIssues(depth, limits)),
            criterion(IMAGES, imageIssues(images, limits)));
        int weightTotal = criteria.stream().mapToInt(ListingCriterion::weight).sum();
        int score = weightTotal == 0 ? 0 : BigDecimal.valueOf(criteria.stream()
                .mapToLong(item -> (long) item.score() * item.weight()).sum())
            .divide(BigDecimal.valueOf(weightTotal), 0, RoundingMode.HALF_UP).intValue();
        return new ListingCheckResponse(channel, rules.version(), score, criteria, limits, title.length(),
            description.length(), images, tags.size(), depth);
    }

    @Override
    public ListingCheckResponse check(UUID workspaceId, UUID productId, String channel) {
        ProductResponse product = productService.getProduct(workspaceId, productId);
        return evaluate(new ListingDraftRequest(product.name(), product.description(), product.categoryPath(),
            product.tags(), product.images(), channel));
    }

    @Override
    public int titleMax(String channel) {
        return rules.limits(rules.channelOrDefault(channel)).titleMax();
    }

    private ListingCriterion criterion(String code, List<ListingIssue> issues) {
        int penalty = issues.stream().mapToInt(issue -> PENALTY.getOrDefault(issue.severity(), 0)).sum();
        String status = issues.stream().anyMatch(issue -> !INFO.equals(issue.severity())) ? "fail"
            : issues.isEmpty() ? "pass" : "warn";
        return new ListingCriterion(code, LABELS.get(code), Math.max(0, FULL - penalty),
            rules.weights().getOrDefault(code, 0), status, List.copyOf(issues));
    }

    private List<ListingIssue> titleIssues(String title, ListingRules.ChannelLimits limits) {
        List<ListingIssue> issues = new ArrayList<>();
        if (title.isEmpty()) {
            issues.add(new ListingIssue("title.missing", CRITICAL, "Chưa có tiêu đề"));
            return issues;
        }
        if (title.length() > limits.titleMax()) {
            issues.add(new ListingIssue("title.too_long", CRITICAL, "Tiêu đề dài %d ký tự, vượt giới hạn %d ký tự của sàn"
                .formatted(title.length(), limits.titleMax())));
        } else if (title.length() < limits.titleMin()) {
            issues.add(new ListingIssue("title.too_short", WARNING, "Tiêu đề ngắn %d ký tự, nên từ %d ký tự để đủ từ khoá"
                .formatted(title.length(), limits.titleMin())));
        }
        long letters = title.codePoints().filter(Character::isLetter).count();
        long upper = title.codePoints().filter(Character::isUpperCase).count();
        if (title.length() >= MIN_CAPS_TITLE && letters > 0
            && BigDecimal.valueOf(upper).divide(BigDecimal.valueOf(letters), 4, RoundingMode.HALF_UP)
                .compareTo(rules.capsRatioMax()) > 0) {
            issues.add(new ListingIssue("title.caps", INFO, "Tiêu đề viết hoa quá nhiều, dễ bị coi là spam"));
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        WORDS.matcher(title.toLowerCase(Locale.ROOT)).results()
            .map(match -> match.group())
            .filter(word -> word.length() >= MIN_REPEAT_WORD)
            .forEach(word -> counts.merge(word, 1, Integer::sum));
        counts.entrySet().stream().filter(entry -> entry.getValue() > rules.repeatedWordMax()).findFirst()
            .ifPresent(entry -> issues.add(new ListingIssue("title.repeated_word", INFO,
                "Tiêu đề lặp từ \"%s\" %d lần, dễ bị coi là nhồi từ khoá".formatted(entry.getKey(), entry.getValue()))));
        return issues;
    }

    private List<ListingIssue> descriptionIssues(String description, ListingRules.ChannelLimits limits) {
        List<ListingIssue> issues = new ArrayList<>();
        if (description.isEmpty()) {
            issues.add(new ListingIssue("description.missing", WARNING, "Chưa có mô tả"));
            return issues;
        }
        if (description.length() > limits.descriptionMax()) {
            issues.add(new ListingIssue("description.too_long", CRITICAL, "Mô tả dài %d ký tự, vượt giới hạn %d ký tự"
                .formatted(description.length(), limits.descriptionMax())));
        } else if (description.length() < limits.descriptionMin()) {
            issues.add(new ListingIssue("description.too_short", WARNING, "Mô tả ngắn %d ký tự, sàn yêu cầu tối thiểu %d ký tự"
                .formatted(description.length(), limits.descriptionMin())));
        }
        if (description.length() > rules.paragraphLength() && !description.contains("\n")) {
            issues.add(new ListingIssue("description.wall_of_text", INFO,
                "Mô tả là một khối chữ, nên chia đoạn hoặc gạch đầu dòng"));
        }
        return issues;
    }

    private List<ListingIssue> keywordIssues(String title, List<String> tags, ListingRules.ChannelLimits limits) {
        List<ListingIssue> issues = new ArrayList<>();
        if (tags.size() < limits.tagsMin()) {
            issues.add(new ListingIssue("keywords.too_few", WARNING, "Mới có %d từ khoá, nên có ít nhất %d từ khoá"
                .formatted(tags.size(), limits.tagsMin())));
        }
        String foldedTitle = fold(title);
        if (!tags.isEmpty() && !title.isEmpty() && tags.stream().noneMatch(tag -> foldedTitle.contains(fold(tag)))) {
            issues.add(new ListingIssue("keywords.not_in_title", INFO, "Tiêu đề chưa chứa từ khoá nào trong danh sách"));
        }
        return issues;
    }

    private List<ListingIssue> categoryIssues(int depth, ListingRules.ChannelLimits limits) {
        if (depth == 0) {
            return List.of(new ListingIssue("category.missing", WARNING, "Chưa chọn danh mục"));
        }
        if (depth < limits.categoryDepthMin()) {
            return List.of(new ListingIssue("category.shallow", INFO, "Danh mục mới có %d cấp, nên chọn tới cấp %d"
                .formatted(depth, limits.categoryDepthMin())));
        }
        return List.of();
    }

    private List<ListingIssue> imageIssues(int images, ListingRules.ChannelLimits limits) {
        if (images < limits.imagesMin()) {
            return List.of(new ListingIssue("images.too_few", WARNING, "Mới có %d ảnh, cần ít nhất %d ảnh"
                .formatted(images, limits.imagesMin())));
        }
        if (images < limits.imagesRecommended()) {
            return List.of(new ListingIssue("images.below_recommended", INFO, "Có %d ảnh, nên đủ %d ảnh để khách xem kỹ"
                .formatted(images, limits.imagesRecommended())));
        }
        return List.of();
    }

    private static int categoryDepth(String path) {
        if (path == null || path.isBlank()) {
            return 0;
        }
        return (int) CATEGORY_SEPARATOR.splitAsStream(path.strip()).filter(part -> !part.isBlank()).count();
    }

    private static String fold(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replace('đ', 'd');
        return MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }
}
