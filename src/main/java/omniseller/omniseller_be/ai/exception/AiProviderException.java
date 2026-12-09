package omniseller.omniseller_be.ai.exception;

import omniseller.omniseller_be.common.exception.ServiceUnavailableException;

public class AiProviderException extends ServiceUnavailableException {

    private static final String USER_MESSAGE = "Chưa kiểm tra được lúc này, vui lòng thử lại sau";

    public enum Reason {
        TRANSPORT,
        HTTP_ERROR,
        INVALID_ENVELOPE,
        TRUNCATED,
        REFUSED,
        UNEXPECTED_FINISH,
        EMPTY_CONTENT,
        CONTRACT_MISMATCH,
        CONTRACT_VIOLATION
    }

    private final Reason reason;
    private final String detail;

    public AiProviderException(Reason reason, String detail) {
        super(USER_MESSAGE);
        this.reason = reason;
        this.detail = detail;
    }

    public Reason getReason() {
        return reason;
    }

    public String getDetail() {
        return detail;
    }
}
