package omniseller.omniseller_be.common.dto;

import java.time.Instant;

public record ApiResponse<T>(
    boolean success,
    int status,
    T data,
    String message,
    String error,
    Instant timestamp,
    String path
) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, 200, data, null, null, Instant.now(), null);
    }

    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>(true, 201, data, null, null, Instant.now(), null);
    }

    @SuppressWarnings("unchecked")
    public static <T> ApiResponse<T> error(int status, String error, String message, String path) {
        return new ApiResponse<>(false, status, null, message, error, Instant.now(), path);
    }
}
