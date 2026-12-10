package omniseller.omniseller_be.billing.service;

import com.fasterxml.jackson.databind.JsonNode;
import omniseller.omniseller_be.billing.dto.payos.PaymentLink;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkState;
import omniseller.omniseller_be.billing.dto.payos.PaymentNotice;

import java.util.Optional;

public interface PaymentGateway {

    String provider();

    boolean configured();

    PaymentLink createLink(PaymentLinkRequest request);

    Optional<PaymentNotice> readWebhook(JsonNode payload);

    PaymentLinkState fetchState(long orderCode);
}
