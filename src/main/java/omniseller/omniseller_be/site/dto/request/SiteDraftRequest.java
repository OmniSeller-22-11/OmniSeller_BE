package omniseller.omniseller_be.site.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record SiteDraftRequest(@NotNull Map<String, Object> content) {}
