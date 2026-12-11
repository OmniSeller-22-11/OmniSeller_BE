package omniseller.omniseller_be.workspace.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PermissionModule {
    PRODUCT, PRICE, ADS, PROMOTION, REPORT, SHOP, TASK_AI, SETTINGS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
