package omniseller.omniseller_be.audit.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

public class AuditLogId implements Serializable {

    private Long id;
    private Instant createdAt;

    public AuditLogId() {}

    public AuditLogId(Long id, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AuditLogId that = (AuditLogId) o;
        return Objects.equals(id, that.id) && Objects.equals(createdAt, that.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, createdAt);
    }
}
