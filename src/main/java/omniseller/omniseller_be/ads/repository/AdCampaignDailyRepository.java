package omniseller.omniseller_be.ads.repository;

import omniseller.omniseller_be.ads.dto.AdWindowTotals;
import omniseller.omniseller_be.ads.entity.AdCampaignDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdCampaignDailyRepository extends JpaRepository<AdCampaignDaily, UUID> {

    @Query("""
        select new omniseller.omniseller_be.ads.dto.AdWindowTotals(
            coalesce(sum(d.spend), 0L), coalesce(sum(d.gmv), 0L), coalesce(sum(d.orders), 0L), count(d),
            min(d.statDate), max(d.statDate))
        from AdCampaignDaily d
        where d.campaign.id = :campaignId and d.statDate between :from and :to
        """)
    AdWindowTotals totals(@Param("campaignId") UUID campaignId, @Param("from") LocalDate from,
                          @Param("to") LocalDate to);

    @Query("select max(d.statDate) from AdCampaignDaily d where d.campaign.id = :campaignId")
    Optional<LocalDate> lastStatDate(@Param("campaignId") UUID campaignId);

    List<AdCampaignDaily> findByCampaignIdAndStatDateBetweenOrderByStatDate(UUID campaignId, LocalDate from,
                                                                            LocalDate to);

    List<AdCampaignDaily> findByCampaignIdInAndStatDateBetween(Collection<UUID> campaignIds, LocalDate from,
                                                               LocalDate to);
}
