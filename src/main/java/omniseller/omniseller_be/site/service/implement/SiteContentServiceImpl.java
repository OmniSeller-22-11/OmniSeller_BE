package omniseller.omniseller_be.site.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import omniseller.omniseller_be.site.dto.response.SiteContentResponse;
import omniseller.omniseller_be.site.dto.response.SiteRevisionResponse;
import omniseller.omniseller_be.site.entity.SiteRevision;
import omniseller.omniseller_be.site.enums.SiteRevisionStatus;
import omniseller.omniseller_be.site.mapper.SiteMapper;
import omniseller.omniseller_be.site.repository.SiteRevisionRepository;
import omniseller.omniseller_be.site.service.SiteContentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SiteContentServiceImpl implements SiteContentService {

    private static final String NO_DRAFT_MESSAGE = "Chưa có bản nháp để xuất bản";
    private static final String TOO_LARGE_MESSAGE = "Nội dung trang vượt quá dung lượng cho phép";
    private static final String INVALID_CONTENT_MESSAGE = "Nội dung trang không hợp lệ";
    private static final String REVISION_NOT_FOUND_MESSAGE = "Không tìm thấy phiên bản đã xuất bản";
    private static final List<SiteRevisionStatus> HISTORY_STATUSES =
        List.of(SiteRevisionStatus.PUBLISHED, SiteRevisionStatus.ARCHIVED);

    private final SiteRevisionRepository siteRevisionRepository;
    private final PlatformAdminService platformAdminService;
    private final SiteMapper siteMapper;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;
    private final int maxContentBytes;
    private final int historySize;

    public SiteContentServiceImpl(SiteRevisionRepository siteRevisionRepository,
                                  PlatformAdminService platformAdminService,
                                  SiteMapper siteMapper,
                                  ObjectMapper objectMapper,
                                  EntityManager entityManager,
                                  @Value("${app.site.max-content-bytes}") int maxContentBytes,
                                  @Value("${app.site.revision-history-size}") int historySize) {
        this.siteRevisionRepository = siteRevisionRepository;
        this.platformAdminService = platformAdminService;
        this.siteMapper = siteMapper;
        this.objectMapper = objectMapper;
        this.entityManager = entityManager;
        this.maxContentBytes = maxContentBytes;
        this.historySize = historySize;
    }

    @Override
    @Transactional(readOnly = true)
    public SiteContentResponse getPublished() {
        return siteRevisionRepository.findFirstByStatus(SiteRevisionStatus.PUBLISHED)
            .map(siteMapper::toContentResponse)
            .orElseGet(SiteContentResponse::empty);
    }

    @Override
    @Transactional(readOnly = true)
    public SiteContentResponse getDraft(UUID userId) {
        platformAdminService.requirePlatformAdmin(userId);
        return siteRevisionRepository.findFirstByStatus(SiteRevisionStatus.DRAFT)
            .or(() -> siteRevisionRepository.findFirstByStatus(SiteRevisionStatus.PUBLISHED))
            .map(siteMapper::toContentResponse)
            .orElseGet(SiteContentResponse::empty);
    }

    @Override
    @Transactional
    public SiteContentResponse saveDraft(UUID userId, Map<String, Object> content) {
        platformAdminService.requirePlatformAdmin(userId);
        requireWithinLimit(content);
        SiteRevision draft = writeDraft(userId, content);
        return siteMapper.toContentResponse(draft);
    }

    @Override
    @Transactional
    public SiteContentResponse publish(UUID userId, String note) {
        platformAdminService.requirePlatformAdmin(userId);
        SiteRevision draft = siteRevisionRepository.findFirstByStatus(SiteRevisionStatus.DRAFT)
            .orElseThrow(() -> new BadRequestException(NO_DRAFT_MESSAGE));
        siteRevisionRepository.findFirstByStatus(SiteRevisionStatus.PUBLISHED).ifPresent(current -> {
            current.setStatus(SiteRevisionStatus.ARCHIVED);
            siteRevisionRepository.saveAndFlush(current);
        });

        Instant now = Instant.now();
        SiteRevision published = new SiteRevision();
        published.setStatus(SiteRevisionStatus.PUBLISHED);
        published.setContent(new LinkedHashMap<>(draft.getContent()));
        published.setNote(blankToNull(note));
        published.setCreatedBy(userReference(userId));
        published.setCreatedAt(now);
        published.setUpdatedAt(now);
        published.setPublishedAt(now);
        return siteMapper.toContentResponse(siteRevisionRepository.save(published));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SiteRevisionResponse> listRevisions(UUID userId) {
        platformAdminService.requirePlatformAdmin(userId);
        return siteRevisionRepository.findByStatusInOrderByPublishedAtDesc(HISTORY_STATUSES, PageRequest.of(0, historySize))
            .stream()
            .map(siteMapper::toRevisionResponse)
            .toList();
    }

    @Override
    @Transactional
    public SiteContentResponse restoreRevision(UUID userId, UUID revisionId) {
        platformAdminService.requirePlatformAdmin(userId);
        SiteRevision source = siteRevisionRepository.findById(revisionId)
            .filter(revision -> HISTORY_STATUSES.contains(revision.getStatus()))
            .orElseThrow(() -> new NotFoundException(REVISION_NOT_FOUND_MESSAGE));
        return siteMapper.toContentResponse(writeDraft(userId, new LinkedHashMap<>(source.getContent())));
    }

    private SiteRevision writeDraft(UUID userId, Map<String, Object> content) {
        Instant now = Instant.now();
        SiteRevision draft = siteRevisionRepository.findFirstByStatus(SiteRevisionStatus.DRAFT).orElseGet(() -> {
            SiteRevision created = new SiteRevision();
            created.setStatus(SiteRevisionStatus.DRAFT);
            created.setCreatedAt(now);
            return created;
        });
        draft.setContent(content);
        draft.setCreatedBy(userReference(userId));
        draft.setUpdatedAt(now);
        return siteRevisionRepository.save(draft);
    }

    private void requireWithinLimit(Map<String, Object> content) {
        try {
            if (objectMapper.writeValueAsBytes(content).length > maxContentBytes) {
                throw new BadRequestException(TOO_LARGE_MESSAGE);
            }
        } catch (JsonProcessingException ex) {
            throw new BadRequestException(INVALID_CONTENT_MESSAGE);
        }
    }

    private UserAccount userReference(UUID userId) {
        return entityManager.getReference(UserAccount.class, userId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
