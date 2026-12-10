package omniseller.omniseller_be.billing.dto.payos;

public record PaymentNotice(long orderCode, long amount, String reference, boolean success) {
}
