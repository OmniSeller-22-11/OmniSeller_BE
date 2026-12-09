package omniseller.omniseller_be.site.dto.response;

import omniseller.omniseller_be.site.enums.SiteRevisionStatus;

import java.time.Instant;
import java.util.UUID;

public record SiteRevisionResponse(UUID id, SiteRevisionStatus status, String note, String publishedByName, Instant publishedAt) {}
