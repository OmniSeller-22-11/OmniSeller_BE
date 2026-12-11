package omniseller.omniseller_be.ai.controller;

import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.FeatureLockedException;
import omniseller.omniseller_be.common.exception.FeatureNotAvailableException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.exception.QuotaExceededException;
import omniseller.omniseller_be.common.exception.RateLimitExceededException;
import omniseller.omniseller_be.common.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AiStreamErrorMapper {

    private static final Logger log = LoggerFactory.getLogger(AiStreamErrorMapper.class);
    private static final String GENERIC_MESSAGE = "Đã có lỗi khi hỏi AI, vui lòng thử lại";

    public ApiResponse<?> toResponse(RuntimeException exception, String path) {
        if (exception instanceof FeatureLockedException locked) {
            Map<String, String> data = new LinkedHashMap<>();
            data.put("feature", locked.getFeature());
            data.put("requiredPlan", locked.getRequiredPlan());
            return new ApiResponse<>(false, 403, data, locked.getMessage(), "FEATURE_LOCKED", Instant.now(), path);
        }
        if (exception instanceof NotFoundException) {
            return ApiResponse.error(404, "Not Found", exception.getMessage(), path);
        }
        if (exception instanceof BadRequestException) {
            return ApiResponse.error(400, "Bad Request", exception.getMessage(), path);
        }
        if (exception instanceof QuotaExceededException) {
            return ApiResponse.error(429, "Quota Exceeded", exception.getMessage(), path);
        }
        if (exception instanceof RateLimitExceededException) {
            return ApiResponse.error(429, "RATE_LIMITED", exception.getMessage(), path);
        }
        if (exception instanceof FeatureNotAvailableException) {
            return ApiResponse.error(403, "Feature Not Available", exception.getMessage(), path);
        }
        if (exception instanceof ForbiddenException) {
            return ApiResponse.error(403, "Forbidden", exception.getMessage(), path);
        }
        if (exception instanceof ServiceUnavailableException) {
            return ApiResponse.error(503, "Service Unavailable", exception.getMessage(), path);
        }
        log.error("AI stream failed", exception);
        return ApiResponse.error(500, "Internal Server Error", GENERIC_MESSAGE, path);
    }
}
