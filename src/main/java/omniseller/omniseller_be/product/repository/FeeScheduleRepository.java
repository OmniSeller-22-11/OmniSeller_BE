package omniseller.omniseller_be.product.repository;

import omniseller.omniseller_be.product.entity.FeeSchedule;
import omniseller.omniseller_be.shop.enums.Channel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface FeeScheduleRepository extends JpaRepository<FeeSchedule, Long> {

    @Query("""
        SELECT f FROM FeeSchedule f
        WHERE f.channel = :channel
          AND f.effectiveFrom <= :date
          AND (f.effectiveTo IS NULL OR f.effectiveTo > :date)
        """)
    List<FeeSchedule> findEffective(@Param("channel") Channel channel, @Param("date") LocalDate date);

    List<FeeSchedule> findAllByOrderByChannelAscFeeTypeAscEffectiveFromDesc();
}
