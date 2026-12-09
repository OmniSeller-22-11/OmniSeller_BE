package omniseller.omniseller_be.order.service.implement;

import omniseller.omniseller_be.common.dto.ImportedOrder;
import omniseller.omniseller_be.common.service.OrderImportService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class OrderImportServiceImpl implements OrderImportService {

    private static final String UPSERT_HEADER = """
        INSERT INTO order_header (shop_id, external_order_id, status, item_count, total_amount, ordered_at, synced_at)
        VALUES (?, ?, ?, ?, ?, ?, now())
        ON CONFLICT (shop_id, external_order_id, ordered_at) DO UPDATE
        SET status = EXCLUDED.status,
            item_count = EXCLUDED.item_count,
            total_amount = EXCLUDED.total_amount,
            synced_at = now()
        RETURNING id
        """;

    private static final String DELETE_LINES = "DELETE FROM order_line WHERE order_id = ?";

    private static final String INSERT_LINE = """
        INSERT INTO order_line (order_id, product_listing_id, external_item_id, product_name, quantity, unit_price)
        VALUES (?, (
            SELECT listing.id
            FROM product_listing listing
            WHERE listing.shop_id = ?
              AND (listing.external_sku = CAST(? AS VARCHAR) OR listing.external_item_id = CAST(? AS VARCHAR))
            ORDER BY CASE WHEN listing.external_sku = CAST(? AS VARCHAR) THEN 0 ELSE 1 END, listing.id
            LIMIT 1
        ), ?, ?, ?, ?)
        """;

    private final JdbcTemplate jdbcTemplate;

    public OrderImportServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public int upsertOrders(UUID shopId, List<ImportedOrder> orders) {
        for (ImportedOrder order : orders) {
            UUID orderId = jdbcTemplate.queryForObject(UPSERT_HEADER, UUID.class,
                shopId,
                order.externalOrderId(),
                order.status(),
                (short) order.itemCount(),
                order.totalAmount(),
                OffsetDateTime.ofInstant(order.orderedAt(), ZoneOffset.UTC));
            jdbcTemplate.update(DELETE_LINES, orderId);
            jdbcTemplate.batchUpdate(INSERT_LINE, order.lines(), order.lines().size(), (statement, line) -> {
                statement.setObject(1, orderId);
                statement.setObject(2, shopId);
                statement.setString(3, line.sku());
                statement.setString(4, line.externalItemId());
                statement.setString(5, line.sku());
                statement.setString(6, line.externalItemId());
                statement.setString(7, line.productName());
                statement.setShort(8, (short) line.quantity());
                statement.setLong(9, line.unitPrice());
            });
        }
        return orders.size();
    }
}
