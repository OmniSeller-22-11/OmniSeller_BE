package omniseller.omniseller_be.ads.service.implement;

import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.entity.AdCampaignDaily;
import omniseller.omniseller_be.ads.repository.AdCampaignDailyRepository;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.common.dto.AdsImportResult;
import omniseller.omniseller_be.common.dto.ImportedAdStat;
import omniseller.omniseller_be.common.service.AdsImportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AdsImportServiceImpl implements AdsImportService {

    private static final String SOURCE_FILE = "file";
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private final AdCampaignRepository campaignRepository;
    private final AdCampaignDailyRepository dailyRepository;

    public AdsImportServiceImpl(AdCampaignRepository campaignRepository, AdCampaignDailyRepository dailyRepository) {
        this.campaignRepository = campaignRepository;
        this.dailyRepository = dailyRepository;
    }

    @Override
    @Transactional
    public AdsImportResult upsertDailyStats(UUID shopId, List<ImportedAdStat> stats) {
        List<AdCampaign> campaigns = campaignRepository.findByShopId(shopId);
        Map<String, AdCampaign> byExternalId = new HashMap<>();
        Map<String, AdCampaign> byName = new HashMap<>();
        for (AdCampaign campaign : campaigns) {
            if (campaign.getExternalCampaignId() != null) {
                byExternalId.put(campaign.getExternalCampaignId(), campaign);
            }
            byName.putIfAbsent(nameKey(campaign.getName()), campaign);
        }
        List<ImportedAdStat> unmatched = new ArrayList<>();
        Map<String, Matched> matched = new LinkedHashMap<>();
        for (ImportedAdStat stat : stats) {
            AdCampaign campaign = stat.externalCampaignId() == null ? null : byExternalId.get(stat.externalCampaignId());
            if (campaign == null) {
                campaign = byName.get(nameKey(stat.campaignName()));
                if (campaign != null && stat.externalCampaignId() != null && campaign.getExternalCampaignId() == null) {
                    campaign.setExternalCampaignId(stat.externalCampaignId());
                    byExternalId.put(stat.externalCampaignId(), campaign);
                }
            }
            if (campaign == null) {
                unmatched.add(stat);
            } else {
                matched.put(key(campaign.getId(), stat.date()), new Matched(campaign, stat));
            }
        }
        if (!matched.isEmpty()) {
            write(matched);
        }
        return new AdsImportResult(matched.size(), List.copyOf(unmatched));
    }

    private void write(Map<String, Matched> matched) {
        LocalDate from = matched.values().stream().map(item -> item.stat().date()).min(Comparator.naturalOrder())
            .orElseThrow();
        LocalDate to = matched.values().stream().map(item -> item.stat().date()).max(Comparator.naturalOrder())
            .orElseThrow();
        List<UUID> campaignIds = matched.values().stream().map(item -> item.campaign().getId()).distinct().toList();
        Map<String, AdCampaignDaily> existing = new HashMap<>();
        for (AdCampaignDaily day : dailyRepository.findByCampaignIdInAndStatDateBetween(campaignIds, from, to)) {
            existing.put(key(day.getCampaign().getId(), day.getStatDate()), day);
        }
        Instant now = Instant.now();
        List<AdCampaignDaily> rows = new ArrayList<>();
        matched.forEach((key, item) -> {
            AdCampaignDaily day = existing.get(key);
            if (day == null) {
                day = new AdCampaignDaily();
                day.setCampaign(item.campaign());
                day.setStatDate(item.stat().date());
            }
            day.setSpend(item.stat().spend());
            day.setGmv(item.stat().gmv());
            day.setOrders(item.stat().orders());
            day.setImpressions(item.stat().impressions());
            day.setClicks(item.stat().clicks());
            day.setSource(SOURCE_FILE);
            day.setUpdatedAt(now);
            rows.add(day);
        });
        dailyRepository.saveAll(rows);
    }

    private static String key(UUID campaignId, LocalDate date) {
        return campaignId + "|" + date;
    }

    private static String nameKey(String name) {
        if (name == null) {
            return "";
        }
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return SPACES.matcher(normalized).replaceAll(" ").strip();
    }

    private record Matched(AdCampaign campaign, ImportedAdStat stat) {
    }
}
