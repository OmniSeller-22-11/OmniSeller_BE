package omniseller.omniseller_be.billing.service;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;

public interface PayosSigner {

    String signPaymentRequest(PaymentLinkRequest request);

    String signData(JsonNode data);

    boolean verify(JsonNode data, String signature);
}
