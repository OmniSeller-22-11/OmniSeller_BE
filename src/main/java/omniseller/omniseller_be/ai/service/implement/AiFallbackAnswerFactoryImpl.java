package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.AiGuardrails;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerMetric;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerPatch;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerReason;
import omniseller.omniseller_be.ai.dto.answer.AiAnswerSuggestion;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.context.AiFact;
import omniseller.omniseller_be.ai.dto.context.AiFinding;
import omniseller.omniseller_be.ai.dto.context.AiRuleHit;
import omniseller.omniseller_be.ai.enums.AiConfidence;
import omniseller.omniseller_be.ai.service.AiFallbackAnswerFactory;
import omniseller.omniseller_be.ai.support.VietnameseNumbers;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AiFallbackAnswerFactoryImpl implements AiFallbackAnswerFactory {

    static final String SELECTED_TEXT = "selected_text";
    static final String PRODUCT_PRICE = "product.price";
    static final String CONTRIBUTION_MARGIN = "pricing.contribution_margin";
    static final String PROFIT_AFTER_ADS_PCT = "pricing.profit_after_ads_pct";
    static final String TARGET_MARGIN_PCT = "pricing.target_margin_pct";
    static final String PRICE_FOR_TARGET = "pricing.price_for_target_margin";
    static final String PROFIT_GAIN_AT_TARGET = "pricing.profit_gain_at_target_price";
    static final String MARGIN_AT_TARGET = "pricing.profit_after_ads_pct_at_target_price";
    static final String PROFIT_AFTER_ADS = "pricing.profit_after_ads";
    static final String SELECTED_LENGTH = "text.selected_length";

    private static final List<String> SUMMARY_METRICS = List.of(
        "product.price", "pricing.contribution_margin", "pricing.contribution_margin_pct",
        "pricing.profit_after_ads", "pricing.breakeven_price", "pricing.breakeven_roas",
        "pricing.price_for_target_margin", "pricing.target_roas", "ads.roas_short_window", "ads.roas_long_window",
        "ads.projected_daily_profit", "promo.loss_sku_count", "promo.low_sku_count", "promo.worst_profit_after",
        "promo.safe_discount_value", "listing.score_total", "listing.score_title", "listing.score_description",
        "listing.score_keywords", "listing.score_category", "listing.score_images");
    private static final String MASK = "[cần sửa]";
    private static final String INFO = "info";
    private static final String ADS_TEMPLATE = "ads_advice";
    private static final String PROMO_TEMPLATE = "promo_check";
    private static final String LISTING_TEMPLATE = "listing_check";
    private static final String CONTENT_TEMPLATE = "content_check";
    private static final String CONTENT_HIT_COUNT = "content.hit_count";
    private static final String REPORT_TEMPLATE = "report_explain";
    private static final List<String> REPORT_METRICS = List.of("report.gmv", "report.orders", "report.aov",
        "report.gmv_change_pct", "report.profit");
    private static final String REPORT_CHANNEL_PREFIX = "report.channel.";
    private static final String REPORT_ANOMALY_PREFIX = "report.anomaly.";
    private static final String WARNING = "warning";
    private static final String PRODUCT_NAME = "product.name";
    private static final String TITLE_TOO_LONG = "title.too_long";
    private static final List<String> LISTING_CRITERIA = List.of("title", "description", "keywords", "category", "images");
    private static final Map<String, String> LISTING_LABELS = Map.of("title", "tiêu đề", "description", "mô tả",
        "keywords", "từ khoá", "category", "danh mục", "images", "hình ảnh");
    private static final List<String> SEVERITY_ORDER = List.of("critical", "warning", "info");
    private static final String ROAS_SHORT = "ads.roas_short_window";
    private static final String SHORT_DAYS = "ads.window_days_short_window";
    private static final String CURRENCY = "đ";

    private final AiGuardrails guardrails;

    public AiFallbackAnswerFactoryImpl(AiGuardrails guardrails) {
        this.guardrails = guardrails;
    }

    @Override
    public AiAnswer build(AiContext context) {
        List<AiAnswerMetric> metrics = summaryMetrics(context);
        AiAnswer candidate = candidate(context, metrics);
        boolean keepContent = REPORT_TEMPLATE.equals(context.template());
        AiAnswer floored = heaviestFloor(context)
            .filter(finding -> rank(finding.verdictFloor()) > rank(candidate.verdict()))
            .map(finding -> keepContent ? raised(candidate, finding)
                : answer(finding.verdictFloor(), finding.message(),
                    List.of(new AiAnswerReason(finding.message() + ".", finding.code())), metrics, List.of(), List.of()))
            .orElse(candidate);
        return withFindingReasons(floored, context);
    }

    private AiAnswer raised(AiAnswer candidate, AiFinding finding) {
        List<AiAnswerReason> reasons = new ArrayList<>();
        reasons.add(new AiAnswerReason(finding.message() + ".", finding.code()));
        candidate.reasons().stream().filter(reason -> !finding.code().equals(reason.evidenceRef()))
            .limit(guardrails.maxReasons() - 1L).forEach(reasons::add);
        return new AiAnswer(finding.verdictFloor(), candidate.headline(), reasons, candidate.metrics(),
            candidate.suggestions(), candidate.confidence(), candidate.ruleRefs(), candidate.followUps());
    }

    private AiAnswer withFindingReasons(AiAnswer answer, AiContext context) {
        List<AiAnswerReason> reasons = new ArrayList<>(answer.reasons());
        for (AiFinding finding : context.findings()) {
            boolean cited = reasons.stream().anyMatch(reason -> finding.code().equals(reason.evidenceRef()));
            if (!cited && !INFO.equals(finding.severity()) && reasons.size() < guardrails.maxReasons()) {
                reasons.add(new AiAnswerReason(finding.message() + ".", finding.code()));
            }
        }
        return new AiAnswer(answer.verdict(), answer.headline(), reasons, answer.metrics(), answer.suggestions(),
            answer.confidence(), answer.ruleRefs(), answer.followUps());
    }

    private AiAnswer candidate(AiContext context, List<AiAnswerMetric> metrics) {
        if (!context.ruleHits().isEmpty()) {
            return bannedPhraseAnswer(context, metrics);
        }
        if (REPORT_TEMPLATE.equals(context.template())) {
            Optional<AiAnswer> report = reportAnswer(context, metrics);
            if (report.isPresent()) {
                return report.get();
            }
        }
        if (CONTENT_TEMPLATE.equals(context.template())) {
            return answer("ok", "Chưa phát hiện vi phạm theo bộ luật nội dung",
                List.of(new AiAnswerReason("Đoạn văn không khớp quy định nào của sàn hoặc luật quảng cáo trong bộ luật.",
                    context.fact(CONTENT_HIT_COUNT).map(AiFact::key).orElse(null))),
                metrics, List.of(), List.of());
        }
        if (LISTING_TEMPLATE.equals(context.template())) {
            Optional<AiAnswer> listing = listingAnswer(context, metrics);
            if (listing.isPresent()) {
                return listing.get();
            }
        }
        Optional<AiFact> margin = context.fact(CONTRIBUTION_MARGIN);
        if (margin.isPresent() && margin.get().value().signum() <= 0) {
            return losingPriceAnswer(context, margin.get(), metrics);
        }
        if (PROMO_TEMPLATE.equals(context.template())) {
            Optional<AiAnswer> promo = promoAnswer(context, metrics);
            if (promo.isPresent()) {
                return promo.get();
            }
        }
        if (ADS_TEMPLATE.equals(context.template())) {
            Optional<AiAnswer> ads = adsAnswer(context, metrics);
            if (ads.isPresent()) {
                return ads.get();
            }
        }
        Optional<AiFact> afterAds = context.fact(PROFIT_AFTER_ADS);
        if (afterAds.isPresent() && afterAds.get().value().signum() < 0) {
            String loss = VietnameseNumbers.format(afterAds.get().value().abs()) + CURRENCY;
            return answer("risky", "Sau quảng cáo mỗi đơn lỗ " + loss,
                List.of(new AiAnswerReason("Chi phí quảng cáo mỗi đơn làm lãi chuyển sang lỗ " + loss + ".",
                    afterAds.get().key())),
                metrics, priceSuggestion(context).map(List::of).orElse(List.of()), List.of());
        }
        Optional<AiFact> profitPct = context.fact(PROFIT_AFTER_ADS_PCT);
        Optional<AiFact> targetPct = context.fact(TARGET_MARGIN_PCT);
        if (profitPct.isPresent() && targetPct.isPresent()
            && profitPct.get().value().compareTo(targetPct.get().value()) < 0) {
            return answer("needs_improvement",
                "Biên lãi sau quảng cáo " + percent(profitPct.get()) + " thấp hơn mục tiêu " + percent(targetPct.get()),
                List.of(new AiAnswerReason("Biên lãi sau quảng cáo đang là " + percent(profitPct.get()) + ".",
                    profitPct.get().key())),
                metrics, priceSuggestion(context).map(List::of).orElse(List.of()), List.of());
        }
        Optional<AiFact> length = context.fact(SELECTED_LENGTH);
        int titleLimit = context.fact(AiContextAssemblerImpl.TITLE_LIMIT)
            .map(fact -> fact.value().intValue())
            .orElse(guardrails.titleMaxLength());
        String selected = context.selectedText();
        if (length.isPresent() && selected != null && !selected.contains("\n")
            && length.get().value().intValue() > titleLimit) {
            return answer("needs_improvement",
                "Đoạn chọn dài " + VietnameseNumbers.format(length.get().value()) + " ký tự, vượt giới hạn tiêu đề "
                    + titleLimit + " ký tự",
                List.of(new AiAnswerReason("Tiêu đề quá dài dễ bị cắt khi hiển thị trên sàn.", length.get().key())),
                metrics, List.of(), List.of());
        }
        return answer("ok", "Chưa phát hiện vấn đề theo các quy tắc hiện có",
            List.of(new AiAnswerReason("Không có cụm từ bị cấm và dữ liệu hiện có chưa cho thấy rủi ro.", null)),
            metrics, List.of(), List.of());
    }

    private Optional<AiAnswer> reportAnswer(AiContext context, List<AiAnswerMetric> metrics) {
        Optional<AiFact> gmv = context.fact(AiContextAssemblerImpl.REPORT_GMV);
        Optional<AiFact> orders = context.fact(AiContextAssemblerImpl.REPORT_ORDERS);
        if (gmv.isEmpty() || orders.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> report = context.objects().getOrDefault("report", Map.of());
        String focus = String.valueOf(report.getOrDefault("focus", "gmv"));
        String days = context.fact("report.days").map(fact -> plain(fact.value())).orElse("");
        List<AiAnswerReason> reasons = new ArrayList<>();
        String headline;
        Optional<AiFact> dayGmv = context.fact("report.day.gmv");
        if (AiContextAssemblerImpl.METRIC_DAY.equals(focus) && dayGmv.isPresent()) {
            headline = "Ngày " + report.get("day") + " doanh thu " + money(dayGmv.get().value()) + " từ "
                + context.fact("report.day.orders").map(fact -> plain(fact.value())).orElse("0") + " đơn";
            String anomalyCode = REPORT_ANOMALY_PREFIX + report.get("day_iso");
            boolean flagged = context.findings().stream().anyMatch(finding -> finding.code().equals(anomalyCode));
            context.fact("report.day.deviation_pct").ifPresent(pct -> reasons.add(new AiAnswerReason(
                "Ngày này " + (pct.value().signum() < 0 ? "thấp hơn " : "cao hơn ") + percentAbs(pct.value())
                    + " so với mức thường ngày" + context.fact("report.day.baseline")
                        .map(baseline -> " " + money(baseline.value())).orElse("") + ".",
                flagged ? anomalyCode : pct.key())));
            context.fact("report.day.aov").ifPresent(aov -> reasons.add(new AiAnswerReason(
                "Giá trị đơn trung bình ngày này là " + money(aov.value()) + ".", aov.key())));
        } else {
            Optional<AiFact> pct = context.fact("report.gmv_change_pct");
            headline = switch (focus) {
                case "orders" -> "Kỳ " + days + " ngày có " + plain(orders.get().value()) + " đơn"
                    + context.fact("report.orders_change")
                        .map(change -> ", " + direction(change.value()) + " " + plain(change.value().abs())
                            + " đơn so với kỳ trước").orElse("");
                case "profit" -> context.fact("report.profit")
                    .map(profit -> "Lãi sau phí " + days + " ngày " + money(profit.value()) + context
                        .fact("report.profit_change").map(change -> ", " + direction(change.value()) + " "
                            + money(change.value().abs()) + " so với kỳ trước").orElse(""))
                    .orElse("Chưa tính được lãi vì sản phẩm chưa có giá vốn");
                case "aov" -> "Giá trị đơn trung bình " + context.fact(AiContextAssemblerImpl.REPORT_AOV)
                    .map(aov -> money(aov.value())).orElse("") + context.fact("report.aov_change")
                    .map(change -> ", " + direction(change.value()) + " " + money(change.value().abs())
                        + " so với kỳ trước").orElse("");
                default -> "Doanh thu " + days + " ngày " + money(gmv.get().value()) + pct
                    .map(change -> ", " + direction(change.value()) + " " + percentAbs(change.value())
                        + " so với kỳ trước").orElse("");
            };
        }
        Optional<AiFact> ordersEffect = context.fact("report.orders_effect");
        Optional<AiFact> ordersChange = context.fact("report.orders_change");
        if (ordersEffect.isPresent() && ordersChange.isPresent()) {
            reasons.add(new AiAnswerReason(ordersChange.get().value().signum() == 0 ? "Số đơn không đổi so với kỳ trước."
                : "Số đơn " + direction(ordersChange.get().value()) + " " + plain(ordersChange.get().value().abs())
                    + " đơn, làm doanh thu " + direction(ordersEffect.get().value()) + " "
                    + money(ordersEffect.get().value().abs()) + ".", ordersEffect.get().key()));
        }
        Optional<AiFact> aovEffect = context.fact("report.aov_effect");
        Optional<AiFact> aovChange = context.fact("report.aov_change");
        if (aovEffect.isPresent() && aovChange.isPresent()) {
            reasons.add(new AiAnswerReason(aovEffect.get().value().signum() == 0
                ? "Giá trị đơn trung bình gần như không đổi so với kỳ trước."
                : "Giá trị đơn trung bình " + direction(aovChange.get().value()) + " " + money(aovChange.get().value().abs())
                    + ", làm doanh thu " + direction(aovEffect.get().value()) + " " + money(aovEffect.get().value().abs())
                    + ".", aovEffect.get().key()));
        }
        if (ordersEffect.isEmpty() && orders.get().value().signum() > 0) {
            reasons.add(new AiAnswerReason("Kỳ trước chưa có đơn nên chưa so sánh được.", orders.get().key()));
        }
        if ("profit".equals(focus)) {
            context.fact("report.profit_coverage_pct").ifPresent(coverage -> reasons.add(0, new AiAnswerReason(
                "Lãi tính trên " + percentAbs(coverage.value()) + " doanh thu tiền hàng có giá vốn, chưa trừ quảng cáo.",
                coverage.key())));
        }
        channelReason(context, report).ifPresent(reasons::add);
        context.fact("report.sku_1.share_pct").ifPresent(share -> reasons.add(new AiAnswerReason(
            "SKU " + skuLabel(report) + " đóng góp " + percentAbs(share.value()) + " doanh thu.", share.key())));
        if (orders.get().value().signum() == 0) {
            reasons.add(new AiAnswerReason("Kỳ này chưa có đơn nào.", orders.get().key()));
        }
        List<AiAnswerReason> limited = reasons.stream().limit(guardrails.maxReasons()).toList();
        List<AiAnswerSuggestion> suggestions = new ArrayList<>();
        boolean anomalyDrop = context.findings().stream().anyMatch(finding ->
            finding.code().startsWith(REPORT_ANOMALY_PREFIX) && WARNING.equals(finding.severity()));
        if (anomalyDrop) {
            suggestions.add(new AiAnswerSuggestion("Xem lại ngày doanh thu giảm bất thường",
                "Đối chiếu tồn kho, giá bán, quảng cáo và trạng thái gian hàng của ngày đó với các ngày bình thường.",
                List.of(), null));
        } else if (context.findings().stream().anyMatch(finding -> "report.gmv_drop".equals(finding.code()))) {
            suggestions.add(new AiAnswerSuggestion("Tìm phần doanh thu bị giảm",
                "So từng kênh và từng SKU giữa hai kỳ để biết phần giảm đến từ đâu trước khi chỉnh giá hay quảng cáo.",
                List.of(), null));
        }
        return Optional.of(answer("ok", headline, limited, metrics, suggestions, List.of()));
    }

    private static Optional<AiAnswerReason> channelReason(AiContext context, Map<String, Object> report) {
        Optional<AiFact> biggest = context.facts().stream()
            .filter(fact -> fact.key().startsWith(REPORT_CHANNEL_PREFIX) && fact.key().endsWith(".gmv_change"))
            .filter(fact -> fact.value().signum() != 0)
            .max(Comparator.comparing(fact -> fact.value().abs()));
        if (biggest.isPresent()) {
            String channel = channelOf(biggest.get().key(), ".gmv_change");
            String share = context.fact(REPORT_CHANNEL_PREFIX + channel + ".share_pct")
                .map(fact -> ", chiếm " + percentAbs(fact.value()) + " doanh thu").orElse("");
            return Optional.of(new AiAnswerReason("Kênh " + channelLabel(report, channel) + " "
                + direction(biggest.get().value()) + " " + money(biggest.get().value().abs()) + " so với kỳ trước"
                + share + ".", biggest.get().key()));
        }
        return context.facts().stream()
            .filter(fact -> fact.key().startsWith(REPORT_CHANNEL_PREFIX) && fact.key().endsWith(".share_pct"))
            .filter(fact -> fact.value().signum() > 0)
            .max(Comparator.comparing(AiFact::value))
            .map(fact -> new AiAnswerReason("Kênh " + channelLabel(report, channelOf(fact.key(), ".share_pct"))
                + " chiếm " + percentAbs(fact.value()) + " doanh thu.", fact.key()));
    }

    private static String channelOf(String key, String suffix) {
        return key.substring(REPORT_CHANNEL_PREFIX.length(), key.length() - suffix.length());
    }

    private static String channelLabel(Map<String, Object> report, String channel) {
        if (report.get("channels") instanceof List<?> channels) {
            for (Object item : channels) {
                if (item instanceof Map<?, ?> map && channel.equals(map.get("channel"))) {
                    return String.valueOf(map.get("label"));
                }
            }
        }
        return AiContextAssemblerImpl.channelLabel(channel);
    }

    private static String skuLabel(Map<String, Object> report) {
        if (report.get("skus") instanceof List<?> skus && !skus.isEmpty() && skus.getFirst() instanceof Map<?, ?> top) {
            Object sku = top.get("sku");
            return String.valueOf(sku != null ? sku : top.get("name"));
        }
        return "đứng đầu";
    }

    private static String direction(BigDecimal value) {
        return value.signum() > 0 ? "tăng" : value.signum() < 0 ? "giảm" : "không đổi";
    }

    private static String money(BigDecimal value) {
        return VietnameseNumbers.format(value) + CURRENCY;
    }

    private static String percentAbs(BigDecimal value) {
        return VietnameseNumbers.format(value.abs()) + "%";
    }

    private static Optional<AiFinding> heaviestFloor(AiContext context) {
        return context.findings().stream()
            .filter(finding -> rank(finding.verdictFloor()) >= 0)
            .max(Comparator.comparingInt(finding -> rank(finding.verdictFloor())));
    }

    private static int rank(String verdict) {
        return AiAnswerValidatorImpl.verdictRank(verdict);
    }

    private Optional<AiAnswer> adsAnswer(AiContext context, List<AiAnswerMetric> metrics) {
        Optional<AiFact> roas = context.fact(ROAS_SHORT);
        Optional<AiFact> breakeven = context.fact(AiContextAssemblerImpl.BREAKEVEN_ROAS);
        if (roas.isEmpty() || breakeven.isEmpty()) {
            return Optional.empty();
        }
        Optional<AiFact> target = context.fact(AiContextAssemblerImpl.TARGET_ROAS);
        String window = context.fact(SHORT_DAYS).map(fact -> VietnameseNumbers.format(fact.value()) + " ngày").orElse("");
        String roasText = "ROAS " + window + " " + VietnameseNumbers.format(roas.get().value());
        List<AiAnswerReason> reasons = new ArrayList<>();
        reasons.add(new AiAnswerReason(roasText + ", ROAS hoà vốn " + VietnameseNumbers.format(breakeven.get().value())
            + ".", roas.get().key()));
        List<AiAnswerSuggestion> suggestions = new ArrayList<>();
        if (roas.get().value().compareTo(breakeven.get().value()) < 0) {
            targetRoasSuggestion(context).ifPresent(suggestions::add);
            budgetSuggestion(context, AiContextAssemblerImpl.ADS_BUDGET_DOWN,
                AiContextAssemblerImpl.ADS_PROJECTED_PROFIT_DOWN, "Giảm ngân sách trong lúc chỉnh ROAS")
                .ifPresent(suggestions::add);
            return Optional.of(answer("risky", roasText + " thấp hơn hoà vốn "
                + VietnameseNumbers.format(breakeven.get().value()), reasons, metrics, suggestions, List.of()));
        }
        if (target.isEmpty()) {
            return Optional.of(answer("needs_improvement", roasText + " trên hoà vốn nhưng biên lãi không đủ cho mục tiêu",
                reasons, metrics, suggestions, List.of()));
        }
        if (roas.get().value().compareTo(target.get().value()) < 0) {
            targetRoasSuggestion(context).ifPresent(suggestions::add);
            return Optional.of(answer("needs_improvement", roasText + " có lãi nhưng dưới mục tiêu "
                + VietnameseNumbers.format(target.get().value()), reasons, metrics, suggestions, List.of()));
        }
        budgetSuggestion(context, AiContextAssemblerImpl.ADS_BUDGET_UP, AiContextAssemblerImpl.ADS_PROJECTED_PROFIT_UP,
            "Thử tăng ngân sách một bước").ifPresent(suggestions::add);
        return Optional.of(answer("ok", roasText + " đạt mục tiêu " + VietnameseNumbers.format(target.get().value()),
            reasons, metrics, suggestions, List.of()));
    }

    private Optional<AiAnswer> listingAnswer(AiContext context, List<AiAnswerMetric> metrics) {
        Optional<AiFact> score = context.fact(AiContextAssemblerImpl.LISTING_SCORE);
        if (score.isEmpty()) {
            return Optional.empty();
        }
        List<AiFinding> issues = context.findings().stream()
            .filter(finding -> LISTING_CRITERIA.stream().anyMatch(code -> finding.code().startsWith(code + ".")))
            .sorted(Comparator.comparingInt(finding -> SEVERITY_ORDER.indexOf(finding.severity())))
            .toList();
        List<String> weak = LISTING_CRITERIA.stream()
            .filter(code -> context.fact("listing.score_" + code)
                .filter(fact -> fact.value().compareTo(BigDecimal.valueOf(100)) < 0).isPresent())
            .sorted(Comparator.comparing(code -> context.fact("listing.score_" + code).map(AiFact::value)
                .orElse(BigDecimal.ZERO)))
            .map(LISTING_LABELS::get)
            .toList();
        String verdict = issues.stream().anyMatch(issue -> "critical".equals(issue.severity())) ? "risky"
            : issues.stream().anyMatch(issue -> "warning".equals(issue.severity())) ? "needs_improvement" : "ok";
        String headline = "Listing đạt " + VietnameseNumbers.format(score.get().value()) + " điểm"
            + (weak.isEmpty() ? "" : ", cần cải thiện " + String.join(", ", weak.subList(0, Math.min(2, weak.size()))));
        List<AiAnswerReason> reasons = new ArrayList<>();
        issues.stream().limit(guardrails.maxReasons())
            .forEach(issue -> reasons.add(new AiAnswerReason(issue.message() + ".", issue.code())));
        if (reasons.isEmpty()) {
            reasons.add(new AiAnswerReason("Cả năm tiêu chí đều đạt yêu cầu của sàn.", score.get().key()));
        }
        List<AiAnswerSuggestion> suggestions = new ArrayList<>();
        if (issues.stream().anyMatch(issue -> TITLE_TOO_LONG.equals(issue.code()))) {
            trimmedTitleSuggestion(context).ifPresent(suggestions::add);
        }
        return Optional.of(answer(verdict, headline, reasons, metrics, suggestions, List.of()));
    }

    private static Optional<AiAnswerSuggestion> trimmedTitleSuggestion(AiContext context) {
        Map<String, Object> product = context.objects().get("product");
        Optional<AiFact> max = context.fact(AiContextAssemblerImpl.LISTING_TITLE_MAX);
        if (product == null || max.isEmpty() || !(product.get("name") instanceof String title)
            || !context.patchFields().contains(PRODUCT_NAME)) {
            return Optional.empty();
        }
        int limit = max.get().value().intValue();
        String trimmed = title.substring(0, Math.min(title.length(), limit + 1));
        int cut = trimmed.lastIndexOf(' ');
        trimmed = (cut > 0 && trimmed.length() > limit ? trimmed.substring(0, cut) : trimmed.substring(0,
            Math.min(trimmed.length(), limit))).strip();
        if (trimmed.isEmpty() || trimmed.equals(title)) {
            return Optional.empty();
        }
        return Optional.of(new AiAnswerSuggestion(
            "Rút gọn tiêu đề trong giới hạn của sàn",
            "Cắt phần cuối để tiêu đề không vượt giới hạn, giữ từ khoá chính ở đầu.",
            List.of(new AiAnswerPatch(PRODUCT_NAME, title, trimmed)),
            null));
    }

    private Optional<AiAnswer> promoAnswer(AiContext context, List<AiAnswerMetric> metrics) {
        Optional<AiFact> loss = context.fact(AiContextAssemblerImpl.PROMO_LOSS_COUNT);
        Optional<AiFact> skus = context.fact(AiContextAssemblerImpl.PROMO_SKU_COUNT);
        if (loss.isEmpty() || skus.isEmpty() || skus.get().value().signum() == 0) {
            return Optional.empty();
        }
        Optional<AiFact> low = context.fact(AiContextAssemblerImpl.PROMO_LOW_COUNT);
        Optional<AiFact> worst = context.fact(AiContextAssemblerImpl.PROMO_WORST_PROFIT);
        List<AiAnswerSuggestion> suggestions = new ArrayList<>();
        if (loss.get().value().signum() > 0) {
            safeDiscountSuggestion(context).ifPresent(suggestions::add);
            safeCapSuggestion(context).ifPresent(suggestions::add);
            String worstText = worst.filter(fact -> fact.value().signum() < 0)
                .map(fact -> ", lỗ nhiều nhất " + VietnameseNumbers.format(fact.value().abs()) + CURRENCY + " mỗi đơn")
                .orElse("");
            return Optional.of(answer("risky",
                VietnameseNumbers.format(loss.get().value()) + " SKU lỗ sau khuyến mãi" + worstText,
                List.of(new AiAnswerReason(VietnameseNumbers.format(loss.get().value()) + "/"
                    + VietnameseNumbers.format(skus.get().value()) + " SKU có lãi âm sau khi giảm giá.",
                    loss.get().key())),
                metrics, suggestions, List.of()));
        }
        if (low.isPresent() && low.get().value().signum() > 0) {
            safeDiscountSuggestion(context).ifPresent(suggestions::add);
            return Optional.of(answer("needs_improvement",
                VietnameseNumbers.format(low.get().value()) + " SKU còn lãi nhưng biên dưới mục tiêu sau khuyến mãi",
                List.of(new AiAnswerReason("Không SKU nào lỗ, nhưng "
                    + VietnameseNumbers.format(low.get().value()) + " SKU có biên dưới mục tiêu.", low.get().key())),
                metrics, suggestions, List.of()));
        }
        return Optional.of(answer("ok", "Không SKU nào lỗ sau khuyến mãi",
            List.of(new AiAnswerReason("Cả " + VietnameseNumbers.format(skus.get().value())
                + " SKU giữ được biên mục tiêu sau giảm giá.", skus.get().key())),
            metrics, List.of(), List.of()));
    }

    private static Optional<AiAnswerSuggestion> safeDiscountSuggestion(AiContext context) {
        Optional<AiFact> safe = context.fact(AiContextAssemblerImpl.PROMO_SAFE_VALUE);
        Optional<AiFact> current = context.fact(AiContextAssemblerImpl.PROMO_DISCOUNT_VALUE);
        if (safe.isEmpty() || current.isEmpty() || safe.get().value().signum() <= 0
            || safe.get().value().compareTo(current.get().value()) >= 0
            || !context.patchFields().contains(AiContextAssemblerImpl.PROMOTION_DISCOUNT_VALUE)) {
            return Optional.empty();
        }
        String value = VietnameseNumbers.format(safe.get().value()) + unitText(safe.get());
        return Optional.of(new AiAnswerSuggestion(
            "Giảm mức giảm còn " + value,
            "Với mức giảm " + value + " thì không SKU nào lỗ.",
            List.of(new AiAnswerPatch(AiContextAssemblerImpl.PROMOTION_DISCOUNT_VALUE, plain(current.get().value()),
                plain(safe.get().value()))),
            null));
    }

    private static Optional<AiAnswerSuggestion> safeCapSuggestion(AiContext context) {
        Optional<AiFact> cap = context.fact(AiContextAssemblerImpl.PROMO_SAFE_CAP);
        Optional<AiFact> current = context.fact(AiContextAssemblerImpl.PROMO_MAX_DISCOUNT);
        if (cap.isEmpty() || cap.get().value().signum() <= 0
            || current.filter(value -> value.value().compareTo(cap.get().value()) <= 0).isPresent()
            || !context.patchFields().contains(AiContextAssemblerImpl.PROMOTION_MAX_DISCOUNT)) {
            return Optional.empty();
        }
        String value = VietnameseNumbers.format(cap.get().value()) + CURRENCY;
        return Optional.of(new AiAnswerSuggestion(
            "Đặt mức giảm tối đa " + value,
            "Giới hạn mỗi đơn giảm không quá " + value + " thì không SKU nào lỗ.",
            List.of(new AiAnswerPatch(AiContextAssemblerImpl.PROMOTION_MAX_DISCOUNT,
                current.map(fact -> plain(fact.value())).orElse(null), plain(cap.get().value()))),
            null));
    }

    private static String unitText(AiFact fact) {
        return "%".equals(fact.unit()) ? "%" : CURRENCY;
    }

    private static Optional<AiAnswerSuggestion> targetRoasSuggestion(AiContext context) {
        Optional<AiFact> target = context.fact(AiContextAssemblerImpl.TARGET_ROAS);
        if (target.isEmpty() || !context.patchFields().contains(AiContextAssemblerImpl.CAMPAIGN_TARGET_ROAS)) {
            return Optional.empty();
        }
        String margin = context.fact(TARGET_MARGIN_PCT).map(fact -> " để giữ biên lãi " + percent(fact)).orElse("");
        return Optional.of(new AiAnswerSuggestion(
            "Đặt ROAS mục tiêu " + VietnameseNumbers.format(target.get().value()),
            "Nhập ROAS mục tiêu " + VietnameseNumbers.format(target.get().value()) + " cho GMV Max" + margin + ".",
            List.of(new AiAnswerPatch(AiContextAssemblerImpl.CAMPAIGN_TARGET_ROAS, null, plain(target.get().value()))),
            null));
    }

    private static Optional<AiAnswerSuggestion> budgetSuggestion(AiContext context, String budgetKey, String profitKey,
                                                                 String title) {
        Optional<AiFact> budget = context.fact(budgetKey);
        Optional<AiFact> current = context.fact(AiContextAssemblerImpl.ADS_DAILY_BUDGET);
        Optional<AiFact> profit = context.fact(profitKey);
        if (budget.isEmpty() || current.isEmpty() || profit.isEmpty()
            || !context.patchFields().contains(AiContextAssemblerImpl.CAMPAIGN_DAILY_BUDGET)) {
            return Optional.empty();
        }
        String outcome = profit.get().value().signum() < 0
            ? "lỗ dự kiến " + VietnameseNumbers.format(profit.get().value().abs()) + CURRENCY
            : "lãi dự kiến " + VietnameseNumbers.format(profit.get().value()) + CURRENCY;
        return Optional.of(new AiAnswerSuggestion(
            title,
            "Ngân sách " + VietnameseNumbers.format(budget.get().value()) + CURRENCY + " mỗi ngày, giữ ROAS hiện tại thì "
                + outcome + " mỗi ngày.",
            List.of(new AiAnswerPatch(AiContextAssemblerImpl.CAMPAIGN_DAILY_BUDGET, plain(current.get().value()),
                plain(budget.get().value()))),
            null));
    }

    private AiAnswer bannedPhraseAnswer(AiContext context, List<AiAnswerMetric> metrics) {
        List<AiAnswerReason> reasons = new ArrayList<>();
        List<String> codes = new ArrayList<>();
        String rewritten = Normalizer.normalize(context.selectedText(), Normalizer.Form.NFC);
        for (AiRuleHit hit : context.ruleHits()) {
            String source = hit.source() == null ? "quy định quảng cáo của sàn" : hit.source();
            if (reasons.size() < guardrails.maxReasons()) {
                reasons.add(new AiAnswerReason("Cụm \"" + hit.phrase() + "\" vi phạm " + source + ".", hit.code()));
            }
            if (!codes.contains(hit.code())) {
                codes.add(hit.code());
            }
            rewritten = replace(rewritten, hit.phrase(), hit.replacement() == null ? MASK : hit.replacement());
        }
        rewritten = rewritten.replaceAll("[ \\t]{2,}", " ").replaceAll(" +([,.;:!?])", "$1").strip();
        List<AiAnswerSuggestion> suggestions = rewritten.isEmpty() ? List.of() : List.of(new AiAnswerSuggestion(
            "Viết lại đoạn vi phạm",
            "Bỏ hoặc thay cụm từ vi phạm, phần còn để trống cần bạn viết lại bằng thông tin có thể chứng minh.",
            List.of(new AiAnswerPatch(SELECTED_TEXT, context.selectedText(), rewritten)),
            null));
        boolean critical = context.ruleHits().stream().anyMatch(hit -> hit.severity() == null
            || "critical".equals(hit.severity()));
        boolean warning = context.ruleHits().stream().anyMatch(hit -> "warning".equals(hit.severity()));
        String verdict = critical ? "risky" : warning ? "needs_improvement" : "ok";
        return answer(verdict, "Đoạn văn có cụm từ vi phạm: \"" + context.ruleHits().getFirst().phrase() + "\"",
            reasons, metrics, suggestions, codes);
    }

    private AiAnswer losingPriceAnswer(AiContext context, AiFact margin, List<AiAnswerMetric> metrics) {
        String loss = VietnameseNumbers.format(margin.value().abs()) + CURRENCY;
        return answer("risky", "Giá hiện tại lỗ " + loss + " mỗi đơn trước quảng cáo",
            List.of(new AiAnswerReason("Sau giá vốn, phí sàn, thuế và vận chuyển, mỗi đơn lỗ " + loss + ".",
                margin.key())),
            metrics, priceSuggestion(context).map(List::of).orElse(List.of()), List.of());
    }

    private Optional<AiAnswerSuggestion> priceSuggestion(AiContext context) {
        Optional<AiFact> price = context.fact(PRODUCT_PRICE);
        Optional<AiFact> target = context.fact(PRICE_FOR_TARGET);
        if (price.isEmpty() || target.isEmpty() || !context.patchFields().contains(PRODUCT_PRICE)) {
            return Optional.empty();
        }
        Long impact = context.fact(PROFIT_GAIN_AT_TARGET).map(fact -> fact.value().longValue()).orElse(null);
        String marginAfter = context.fact(MARGIN_AT_TARGET)
            .map(fact -> ", biên lãi sau quảng cáo khi đó là " + percent(fact))
            .or(() -> context.fact(TARGET_MARGIN_PCT)
                .map(fact -> ", biên lãi sau quảng cáo khi đó đạt mục tiêu " + percent(fact)))
            .orElse("");
        return Optional.of(new AiAnswerSuggestion(
            "Đưa giá về mức đạt biên mục tiêu",
            "Giá để đạt biên mục tiêu là " + VietnameseNumbers.format(target.get().value()) + CURRENCY + marginAfter + ".",
            List.of(new AiAnswerPatch(PRODUCT_PRICE, plain(price.get().value()), plain(target.get().value()))),
            impact));
    }

    private static AiAnswer answer(String verdict, String headline, List<AiAnswerReason> reasons,
                                   List<AiAnswerMetric> metrics, List<AiAnswerSuggestion> suggestions,
                                   List<String> ruleRefs) {
        return new AiAnswer(verdict, headline, reasons, metrics, suggestions, AiConfidence.LOW.toJson(), ruleRefs,
            List.of());
    }

    private static List<AiAnswerMetric> summaryMetrics(AiContext context) {
        List<AiAnswerMetric> metrics = new ArrayList<>();
        List<String> keys = new ArrayList<>(SUMMARY_METRICS);
        if (CONTENT_TEMPLATE.equals(context.template())) {
            keys.addFirst(CONTENT_HIT_COUNT);
        }
        if (REPORT_TEMPLATE.equals(context.template())) {
            keys.addAll(0, REPORT_METRICS);
        }
        for (String key : keys) {
            context.fact(key).ifPresent(fact ->
                metrics.add(new AiAnswerMetric(fact.key(), fact.value(), fact.unit(), fact.source())));
        }
        return metrics;
    }

    private static String percent(AiFact fact) {
        return VietnameseNumbers.format(fact.value()) + "%";
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String replace(String text, String phrase, String replacement) {
        return Pattern.compile(Pattern.quote(Normalizer.normalize(phrase, Normalizer.Form.NFC)),
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
            .matcher(text)
            .replaceAll(Matcher.quoteReplacement(replacement));
    }
}
