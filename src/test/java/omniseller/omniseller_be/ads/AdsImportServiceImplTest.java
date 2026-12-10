package omniseller.omniseller_be.ads;

import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.entity.AdCampaignDaily;
import omniseller.omniseller_be.ads.repository.AdCampaignDailyRepository;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.ads.service.implement.AdsImportServiceImpl;
import omniseller.omniseller_be.common.dto.AdsImportResult;
import omniseller.omniseller_be.common.dto.ImportedAdStat;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdsImportServiceImplTest {

    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private final AdCampaignRepository campaigns = mock(AdCampaignRepository.class);
    private final AdCampaignDailyRepository daily = mock(AdCampaignDailyRepository.class);
    private final AdsImportServiceImpl service = new AdsImportServiceImpl(campaigns, daily);

    @Test
    void matchesCampaignsByExternalIdThenByNameAndRemembersTheId() {
        AdCampaign byId = campaign("Chiến dịch A", "111");
        AdCampaign byName = campaign("Bình  giữ nhiệt GMV Max", null);
        when(campaigns.findByShopId(SHOP_ID)).thenReturn(List.of(byId, byName));
        AdCampaignDaily stored = new AdCampaignDaily();
        stored.setCampaign(byId);
        stored.setStatDate(DAY);
        stored.setSpend(1L);
        when(daily.findByCampaignIdInAndStatDateBetween(any(), eq(DAY), eq(DAY))).thenReturn(List.of(stored));

        AdsImportResult result = service.upsertDailyStats(SHOP_ID, List.of(
            stat("111", "Tên đã đổi"),
            stat("222", "bình giữ nhiệt gmv max"),
            stat("222", "Tên khác nhưng cùng ID"),
            stat(null, "Không có")));

        assertThat(result.written()).isEqualTo(2);
        assertThat(result.unmatched()).extracting(ImportedAdStat::campaignName).containsExactly("Không có");
        assertThat(byName.getExternalCampaignId()).isEqualTo("222");
        ArgumentCaptor<List<AdCampaignDaily>> saved = ArgumentCaptor.captor();
        verify(daily).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(2).contains(stored)
            .allSatisfy(day -> assertThat(day.getSpend()).isEqualTo(100_000L))
            .allSatisfy(day -> assertThat(day.getSource()).isEqualTo("file"));
    }

    private static AdCampaign campaign(String name, String externalId) {
        AdCampaign campaign = new AdCampaign();
        campaign.setId(UUID.randomUUID());
        campaign.setName(name);
        campaign.setExternalCampaignId(externalId);
        return campaign;
    }

    private static ImportedAdStat stat(String externalId, String name) {
        return new ImportedAdStat(2, DAY, externalId, name, 100_000L, 400_000L, 2, null, null);
    }
}
