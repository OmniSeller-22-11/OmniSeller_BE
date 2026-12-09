package omniseller.omniseller_be.site.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum SiteRevisionStatus {
    DRAFT, PUBLISHED, ARCHIVED;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
