package omniseller.omniseller_be.billing.dto.payos;

public record PaymentLinkState(String status, long amountPaid, String reference) {

    public boolean paid() {
        return "PAID".equals(status);
    }

    public boolean closed() {
        return "CANCELLED".equals(status) || "EXPIRED".equals(status) || "FAILED".equals(status);
    }
}
