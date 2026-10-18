package omniseller.omniseller_be.workspace.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PermissionModule {
    PRODUCT, SHOP, TASK_AI, SETTINGS;

    @JsonValue
    public String toJson() { return name().toLowerCase(); }
}
