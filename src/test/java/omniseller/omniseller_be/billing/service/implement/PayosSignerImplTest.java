package omniseller.omniseller_be.billing.service.implement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.billing.dto.payos.PaymentLinkRequest;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayosSignerImplTest {

    private static final String WEBHOOK_DATA = """
        {"orderCode":100001,"amount":699000,"description":"TT100001","accountNumber":"12345678",
         "reference":"FT123","transactionDateTime":"2026-12-10 10:00:00","currency":"VND","paymentLinkId":"abc",
         "code":"00","desc":"success","counterAccountBankId":null,"counterAccountBankName":"",
         "counterAccountName":null,"counterAccountNumber":"null","virtualAccountName":"","virtualAccountNumber":""}
        """;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PayosSignerImpl signer = new PayosSignerImpl(BillingFixtures.properties(), objectMapper);

    @Test
    void paymentRequestSignatureCoversTheFiveFieldsInAlphabeticalOrder() {
        PaymentLinkRequest request = new PaymentLinkRequest(100001, 699_000, "TT100001", "Gói Premium",
            "http://localhost:3000/settings/plans", "http://localhost:3000/settings/plans", Instant.EPOCH);

        assertEquals("f0c32f6751a70a22d641ee75fea79057dcec78539a2d4e578e7bc7fe86b5f25d",
            signer.signPaymentRequest(request));
    }

    @Test
    void webhookDataIsSortedAndNullLikeValuesBecomeEmpty() throws Exception {
        JsonNode data = objectMapper.readTree(WEBHOOK_DATA);

        assertEquals("dc354613be68458c1feedcdf742b937778ae1d5b8a247919903d118bb8e90db2", signer.signData(data));
        assertTrue(signer.verify(data, "DC354613BE68458C1FEEDCDF742B937778AE1D5B8A247919903D118BB8E90DB2"));
    }

    @Test
    void nestedArraysAreSerialisedWithSortedKeys() throws Exception {
        JsonNode data = objectMapper.readTree("{\"b\":[{\"z\":1,\"a\":\"x\"}],\"a\":2}");

        assertEquals("f5a75ecdcdfdb8b789a7b2c7defda44ff832f7b251b046f355c70b5287fc3633", signer.signData(data));
    }

    @Test
    void tamperedDataOrMissingSignatureFailsVerification() throws Exception {
        JsonNode data = objectMapper.readTree(WEBHOOK_DATA.replace("699000", "1000"));

        assertFalse(signer.verify(data, "dc354613be68458c1feedcdf742b937778ae1d5b8a247919903d118bb8e90db2"));
        assertFalse(signer.verify(data, null));
        assertFalse(signer.verify(null, "abc"));
    }

    @Test
    void missingChecksumKeyRefusesToSign() {
        PayosSignerImpl unconfigured = new PayosSignerImpl(BillingFixtures.properties(""), objectMapper);

        assertThrows(IllegalStateException.class, () -> unconfigured.signData(objectMapper.createObjectNode()));
    }
}
