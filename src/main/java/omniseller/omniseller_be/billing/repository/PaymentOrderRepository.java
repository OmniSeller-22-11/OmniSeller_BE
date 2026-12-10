package omniseller.omniseller_be.billing.repository;

import omniseller.omniseller_be.billing.entity.PaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, UUID> {

    @Query("SELECT o FROM PaymentOrder o JOIN FETCH o.plan WHERE o.orderCode = :orderCode")
    Optional<PaymentOrder> findByOrderCode(@Param("orderCode") long orderCode);

    @Query(value = "SELECT nextval('payment_order_code_seq')", nativeQuery = true)
    long nextOrderCode();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE payment_order
        SET status = 'paid', paid_at = :paidAt, provider_reference = :reference
        WHERE id = :id AND status IN ('pending', 'expired', 'cancelled')
        """, nativeQuery = true)
    int markPaid(@Param("id") UUID id, @Param("reference") String reference, @Param("paidAt") Instant paidAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE payment_order SET status = :status
        WHERE id = :id AND status = 'pending'
        """, nativeQuery = true)
    int close(@Param("id") UUID id, @Param("status") String status);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE payment_order SET status = 'expired'
        WHERE status = 'pending' AND expires_at < :cutoff
        """, nativeQuery = true)
    int expireStale(@Param("cutoff") Instant cutoff);
}
