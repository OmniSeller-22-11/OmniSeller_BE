package omniseller.omniseller_be.site.dto.request;

import jakarta.validation.constraints.Size;

public record PublishSiteRequest(@Size(max = 200) String note) {}
