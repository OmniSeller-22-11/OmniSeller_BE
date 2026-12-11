package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.common.dto.ImportedOrder;
import omniseller.omniseller_be.common.dto.ImportedOrderLine;
import omniseller.omniseller_be.shop.SyncTestFixtures;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderImportParserTest {

    private final OrderImportParser parser =
        new OrderImportParser(SyncTestFixtures.mappingProvider(), SyncTestFixtures.properties());

    @Test
    void groupsShopeeLinesIntoOrdersAndRejectsWholeOrdersWithBadRows() {
        String csv = String.join("\n",
            "Mã đơn hàng,Ngày đặt hàng,Trạng Thái Đơn Hàng,SKU sản phẩm,Tên sản phẩm,SKU phân loại hàng,Tên phân loại hàng,Giá gốc,Giá ưu đãi,Số lượng",
            "2412010AAA,2024-12-01 10:22,Hoàn thành,AO-01,Áo thun,AO-01-L,Size L,\"200.000\",\"150.000\",2",
            "2412010AAA,2024-12-01 10:22,Hoàn thành,QUAN-01,Quần jean,,,\"300.000\",\"250.000\",1",
            "2412010BBB,2024-12-02 08:00,Đã hủy,AO-01,Áo thun,AO-01-M,Size M,200000,150000,1",
            "2412010CCC,2024-12-02 09:00,Đang vận chuyển,AO-01,Áo thun,AO-01-M,Size M,200000,150000,1",
            "2412010DDD,ngày sai,Hoàn thành,AO-01,Áo thun,AO-01-M,Size M,200000,150000,1",
            "2.41201E+17,2024-12-02 09:00,Hoàn thành,AO-01,Áo thun,AO-01-M,Size M,200000,150000,1",
            "2412010EEE,2024-12-03 09:00,Hoàn thành,AO-01,Áo thun,AO-01-M,Size M,200000,150000,1",
            "2412010EEE,2024-12-03 09:00,Hoàn thành,AO-01,Áo thun,AO-01-S,Size S,200000,150000,abc",
            ",2024-12-03 09:00,Hoàn thành,AO-01,Áo thun,AO-01-S,Size S,200000,150000,1",
            "2412010FFF,2024-12-03 09:00,Trạng thái lạ,AO-01,Áo thun,AO-01-S,Size S,200000,150000,1",
            "");

        OrderImportBatch batch = parser.parse(read(csv));

        Map<String, ImportedOrder> orders = batch.orders().stream()
            .collect(Collectors.toMap(ImportedOrder::externalOrderId, Function.identity()));
        assertThat(orders).containsOnlyKeys("2412010AAA", "2412010BBB", "2412010CCC");
        ImportedOrder first = orders.get("2412010AAA");
        assertThat(first.status()).isEqualTo("completed");
        assertThat(first.orderedAt()).isEqualTo(Instant.parse("2024-12-01T03:22:00Z"));
        assertThat(first.totalAmount()).isEqualTo(550_000L);
        assertThat(first.itemCount()).isEqualTo(3);
        assertThat(first.lines()).containsExactly(
            new ImportedOrderLine(null, "AO-01-L", "Áo thun - Size L", 2, 150_000L),
            new ImportedOrderLine(null, "QUAN-01", "Quần jean", 1, 250_000L));
        assertThat(orders.get("2412010BBB").status()).isEqualTo("cancelled");
        assertThat(orders.get("2412010CCC").status()).isEqualTo("shipping");
        assertThat(batch.failedOrders()).isEqualTo(5);
        assertThat(batch.errors()).extracting(SyncRowError::row).containsExactly(6, 7, 9, 10, 11);
        assertThat(batch.errors().get(0).message()).contains("ngày sai");
        assertThat(batch.errors().get(1).message()).contains("số khoa học");
        assertThat(batch.errors().get(2).message()).contains("Số lượng 'abc'");
        assertThat(batch.errors().get(3).message()).isEqualTo("Thiếu mã đơn hàng");
        assertThat(batch.errors().get(4).message()).contains("Trạng thái lạ");
    }

    @Test
    void skipsTikTokDescriptionRowAndDerivesUnitPriceFromSubtotal() {
        String csv = String.join("\n",
            "Order ID,Order Status,Created Time,Seller SKU,Product Name,Variation,Quantity,SKU Subtotal After Discount",
            "Platform unique order ID.,Order status,Order creation time,Seller SKU,Product name,Variation,Quantity,Subtotal",
            "576000000000000001,Completed,01/12/2024 10:22:33,AO-01-L,Áo thun,L,3,\"450,000\"",
            "576000000000000002,Awaiting shipment,02/12/2024 08:00:00,AO-01-M,Áo thun,M,2,\"301,000\"");

        OrderImportBatch batch = parser.parse(read(csv));

        assertThat(batch.errors()).isEmpty();
        assertThat(batch.orders()).hasSize(2);
        ImportedOrder first = batch.orders().get(0);
        assertThat(first.orderedAt()).isEqualTo(Instant.parse("2024-12-01T03:22:33Z"));
        assertThat(first.lines()).containsExactly(new ImportedOrderLine(null, "AO-01-L", "Áo thun - L", 3, 150_000L));
        assertThat(batch.orders().get(1).status()).isEqualTo("packing");
        assertThat(batch.orders().get(1).lines().get(0).unitPrice()).isEqualTo(150_500L);
    }

    @Test
    void reportsMissingRequiredColumnsByTheirDisplayName() {
        String csv = "Mã đơn hàng,Số lượng,Giá ưu đãi\nA1,1,1000\n";

        assertThatThrownBy(() -> parser.parse(read(csv)))
            .isInstanceOf(ImportFileException.class)
            .hasMessageContaining("Ngày đặt hàng")
            .hasMessageContaining("Trạng Thái Đơn Hàng");
    }

    @Test
    void requiresAPriceColumn() {
        String csv = "Mã đơn hàng,Ngày đặt hàng,Trạng Thái Đơn Hàng,Số lượng\nA1,2024-12-01,Hoàn thành,1\n";

        assertThatThrownBy(() -> parser.parse(read(csv)))
            .isInstanceOf(ImportFileException.class)
            .hasMessageContaining("Giá ưu đãi");
    }

    private static ImportTable read(String csv) {
        return new CsvTableReader(1_000).read(csv.getBytes(StandardCharsets.UTF_8));
    }
}
