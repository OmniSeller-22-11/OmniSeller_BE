package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.AiBudgetEmailTemplate;
import omniseller.omniseller_be.ai.config.AiBudgetProperties;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.cost.AiCostBudget;
import omniseller.omniseller_be.ai.dto.cost.AiCostDay;
import omniseller.omniseller_be.ai.dto.cost.AiCostReport;
import omniseller.omniseller_be.ai.dto.cost.AiCostWorkspace;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.entity.AiSystemUsage;
import omniseller.omniseller_be.ai.repository.AiSystemUsageRepository;
import omniseller.omniseller_be.ai.service.AiCostService;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.service.MailService;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AiCostServiceImpl implements AiCostService {

    private static final Logger log = LoggerFactory.getLogger(AiCostServiceImpl.class);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final String OK = "ok";
    private static final String WARN = "warn";
    private static final String OVER = "over";
    private static final String DAY = "day";
    private static final String MONTH = "month";
    private static final String COSTS_PATH = "/admin/ai-costs";
    private static final DateTimeFormatter MONTH_KEY = DateTimeFormatter.ofPattern("yyyy-MM");

    private final AiSystemUsageRepository repository;
    private final AiBudgetProperties budget;
    private final AiProperties aiProperties;
    private final PlatformAdminService platformAdminService;
    private final MailService mailService;
    private final AiBudgetEmailTemplate template;
    private final Clock clock;

    @Autowired
    public AiCostServiceImpl(AiSystemUsageRepository repository,
                             AiBudgetProperties budget,
                             AiProperties aiProperties,
                             PlatformAdminService platformAdminService,
                             MailService mailService,
                             AiBudgetEmailTemplate template) {
        this(repository, budget, aiProperties, platformAdminService, mailService, template, Clock.systemUTC());
    }

    AiCostServiceImpl(AiSystemUsageRepository repository,
                      AiBudgetProperties budget,
                      AiProperties aiProperties,
                      PlatformAdminService platformAdminService,
                      MailService mailService,
                      AiBudgetEmailTemplate template,
                      Clock clock) {
        this.repository = repository;
        this.budget = budget;
        this.aiProperties = aiProperties;
        this.platformAdminService = platformAdminService;
        this.mailService = mailService;
        this.template = template;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AiCostReport report(int days) {
        ZoneId zone = ZoneId.of(budget.zone());
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate first = today.minusDays(days - 1L);
        Map<LocalDate, AiCostDay> byDay = new HashMap<>();
        for (Object[] row : repository.dailyCosts(startOf(first, zone), budget.zone())) {
            AiCostDay day = new AiCostDay(date(row[0]), money(row[1]), count(row[2]), count(row[3]), count(row[4]),
                count(row[5]), count(row[6]));
            byDay.put(day.day(), day);
        }
        List<AiCostDay> daily = new ArrayList<>();
        for (LocalDate day = first; !day.isAfter(today); day = day.plusDays(1)) {
            daily.add(byDay.getOrDefault(day, new AiCostDay(day, BigDecimal.ZERO, 0, 0, 0, 0, 0)));
        }
        BigDecimal total = daily.stream().map(AiCostDay::costUsd).reduce(BigDecimal.ZERO, BigDecimal::add);
        long requests = daily.stream().mapToLong(AiCostDay::requests).sum();
        long background = daily.stream().mapToLong(AiCostDay::background).sum();
        long cached = daily.stream().mapToLong(AiCostDay::cached).sum();
        long fallbacks = daily.stream().mapToLong(AiCostDay::fallbacks).sum();
        List<AiCostWorkspace> top = repository.topWorkspaces(startOf(first, zone), budget.topWorkspaces()).stream()
            .map(row -> new AiCostWorkspace((UUID) row[0], (String) row[1], money(row[2]), count(row[3]),
                count(row[4])))
            .toList();
        Double p95 = repository.latencyP95(startOf(first, zone));
        AiProperties.ProviderSettings settings = "openai".equals(aiProperties.provider()) ? aiProperties.openai()
            : aiProperties.ollama();
        return new AiCostReport(days, total, requests, background, pct(cached, requests), pct(fallbacks, requests),
            requests + background == 0 ? null : total.divide(BigDecimal.valueOf(requests + background), 6,
                RoundingMode.HALF_UP),
            p95 == null ? null : Math.round(p95), spend(DAY, today, zone), spend(MONTH, today, zone), daily, top,
            aiProperties.provider(), settings == null ? null : settings.model());
    }

    @Override
    @Transactional
    public int checkBudget() {
        if (!budget.alertEnabled()) {
            return 0;
        }
        ZoneId zone = ZoneId.of(budget.zone());
        LocalDate today = LocalDate.now(clock.withZone(zone));
        int sent = 0;
        for (String period : List.of(DAY, MONTH)) {
            AiCostBudget state = spend(period, today, zone);
            if (OK.equals(state.status())) {
                continue;
            }
            String key = DAY.equals(period) ? today.toString() : MONTH_KEY.format(today);
            if (repository.claimAlert(period + "_" + state.status(), key, state.spentUsd(), clock.instant()) == 0) {
                continue;
            }
            sent += notifyAdmins(period, state);
        }
        return sent;
    }

    @Override
    @Transactional
    public void recordBackground(UUID workspaceId, String purpose, AiGatewayResult result) {
        AiUsage usage = result.usage() == null ? AiUsage.NONE : result.usage();
        if (usage.promptTokens() == 0 && usage.completionTokens() == 0 && usage.costUsd().signum() == 0) {
            return;
        }
        AiSystemUsage row = new AiSystemUsage();
        row.setWorkspaceId(workspaceId);
        row.setPurpose(purpose);
        row.setProvider(result.provider());
        row.setModel(result.model());
        row.setPromptTokens(usage.promptTokens());
        row.setCompletionTokens(usage.completionTokens());
        row.setLatencyMs((int) Math.min(Integer.MAX_VALUE, usage.latencyMs()));
        row.setCostUsd(usage.costUsd());
        row.setCreatedAt(clock.instant());
        repository.save(row);
    }

    private AiCostBudget spend(String period, LocalDate today, ZoneId zone) {
        LocalDate from = DAY.equals(period) ? today : today.withDayOfMonth(1);
        BigDecimal spent = repository.spentSince(startOf(from, zone));
        BigDecimal limit = DAY.equals(period) ? budget.dailyUsd() : budget.monthlyUsd();
        spent = spent == null ? BigDecimal.ZERO : spent;
        if (limit == null || limit.signum() <= 0) {
            return new AiCostBudget(spent, limit, null, OK);
        }
        BigDecimal ratio = spent.multiply(HUNDRED).divide(limit, 1, RoundingMode.HALF_UP);
        String status = ratio.compareTo(HUNDRED) >= 0 ? OVER
            : ratio.compareTo(budget.warnRatio().multiply(HUNDRED)) >= 0 ? WARN : OK;
        return new AiCostBudget(spent, limit, ratio, status);
    }

    private int notifyAdmins(String period, AiCostBudget state) {
        List<String> admins = platformAdminService.adminEmails();
        if (admins.isEmpty() || !mailService.configured()) {
            log.warn("AI spend {} {} budget: {}/{} USD, no admin email sent", period, state.status(), state.spentUsd(),
                state.budgetUsd());
            return 0;
        }
        Map<String, String> values = Map.of(
            "period", template.periods().getOrDefault(period, period),
            "level", template.levels().getOrDefault(state.status(), state.status()),
            "spent", state.spentUsd().setScale(2, RoundingMode.HALF_UP).toPlainString(),
            "budget", state.budgetUsd().setScale(2, RoundingMode.HALF_UP).toPlainString(),
            "ratio", state.ratioPct().toPlainString(),
            "link", budget.frontendUrl() + COSTS_PATH);
        int sent = 0;
        for (String admin : admins) {
            if (mailService.send(new MailMessage(admin, fill(template.subject(), values, false),
                fill(template.html(), values, true), fill(template.text(), values, false),
                "ai-budget-" + period + "-" + state.status() + "-" + admin.hashCode() + "-" + LocalDate.now(clock)))) {
                sent++;
            }
        }
        return sent;
    }

    private static String fill(String text, Map<String, String> values, boolean html) {
        String result = text;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String value = html ? HtmlUtils.htmlEscape(entry.getValue(), "UTF-8") : entry.getValue();
            result = result.replace("{{" + entry.getKey() + "}}", value);
        }
        return result;
    }

    private static Instant startOf(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).toInstant();
    }

    private static BigDecimal pct(long part, long whole) {
        return whole == 0 ? null
            : BigDecimal.valueOf(part).multiply(HUNDRED).divide(BigDecimal.valueOf(whole), 1, RoundingMode.HALF_UP);
    }

    private static LocalDate date(Object value) {
        if (value instanceof LocalDate local) {
            return local;
        }
        if (value instanceof Date sql) {
            return sql.toLocalDate();
        }
        return LocalDate.parse(String.valueOf(value));
    }

    private static BigDecimal money(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(value.toString());
    }

    private static long count(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }
}
