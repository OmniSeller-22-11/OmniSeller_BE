package omniseller.omniseller_be.shop.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import omniseller.omniseller_be.shop.enums.ImportReportType;

import java.time.Instant;

@Entity
@Table(name = "sync_import_file")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SyncImportFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false, unique = true)
    private SyncJob job;

    @Column(name = "report_type", nullable = false, length = 10)
    private ImportReportType reportType;

    @Column(nullable = false, length = 255)
    private String filename;

    @Column(name = "content_type", length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private Integer sizeBytes;

    @Column(nullable = false)
    private byte[] data;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
