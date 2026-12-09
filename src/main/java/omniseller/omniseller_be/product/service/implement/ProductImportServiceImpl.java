package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.dto.ImportedProduct;
import omniseller.omniseller_be.common.service.ProductImportService;
import omniseller.omniseller_be.product.enums.StockStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProductImportServiceImpl implements ProductImportService {

    private static final String UPSERT_PRODUCT = """
        INSERT INTO product (workspace_id, sku, name, category_path, price, stock, stock_status, status)
        VALUES (?, ?, ?, ?, ?, ?, ?, 'active')
        ON CONFLICT (workspace_id, sku) DO UPDATE SET updated_at = now()
        RETURNING id
        """;

    private static final String UPSERT_LISTING = """
        INSERT INTO product_listing (product_id, shop_id, external_item_id, external_sku, channel_price, channel_stock,
                                     is_synced, last_synced_at)
        VALUES (?, ?, ?, ?, ?, ?, true, now())
        ON CONFLICT (product_id, shop_id) DO UPDATE
        SET external_item_id = EXCLUDED.external_item_id,
            external_sku = EXCLUDED.external_sku,
            channel_price = EXCLUDED.channel_price,
            channel_stock = EXCLUDED.channel_stock,
            is_synced = true,
            last_synced_at = now()
        """;

    private static final String COUNT_LISTINGS = "SELECT count(*) FROM product_listing WHERE shop_id = ?";

    private final JdbcTemplate jdbcTemplate;

    public ProductImportServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public int upsertProducts(UUID workspaceId, UUID shopId, List<ImportedProduct> products) {
        for (ImportedProduct product : products) {
            int stock = product.stock() == null ? 0 : product.stock();
            UUID productId = jdbcTemplate.queryForObject(UPSERT_PRODUCT, UUID.class,
                workspaceId,
                product.sku(),
                product.name(),
                product.categoryPath(),
                product.price(),
                stock,
                StockStatus.forQuantity(stock).toJson());
            jdbcTemplate.update(UPSERT_LISTING,
                productId,
                shopId,
                product.externalItemId(),
                product.sku(),
                product.price(),
                product.stock());
        }
        return products.size();
    }

    @Override
    @Transactional(readOnly = true)
    public int countListings(UUID shopId) {
        Long count = jdbcTemplate.queryForObject(COUNT_LISTINGS, Long.class, shopId);
        return count == null ? 0 : Math.toIntExact(count);
    }
}
