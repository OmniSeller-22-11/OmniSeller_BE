package omniseller.omniseller_be.site.service.implement;

import jakarta.persistence.EntityManager;
import omniseller.omniseller_be.auth.entity.UserAccount;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import omniseller.omniseller_be.site.dto.response.SiteAssetFile;
import omniseller.omniseller_be.site.dto.response.SiteAssetResponse;
import omniseller.omniseller_be.site.entity.SiteAsset;
import omniseller.omniseller_be.site.repository.SiteAssetRepository;
import omniseller.omniseller_be.site.service.SiteAssetService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SiteAssetServiceImpl implements SiteAssetService {

    private static final String EMPTY_FILE_MESSAGE = "Chưa chọn ảnh để tải lên";
    private static final String UNSUPPORTED_TYPE_MESSAGE = "Chỉ nhận ảnh PNG, JPG, WEBP hoặc GIF";
    private static final String UNREADABLE_FILE_MESSAGE = "Không đọc được tệp ảnh";
    private static final String TOO_LARGE_MESSAGE_TEMPLATE = "Ảnh vượt quá %d MB. Hãy giảm kích thước rồi thử lại";
    private static final String NOT_FOUND_MESSAGE = "Không tìm thấy ảnh";
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] GIF_SIGNATURE = "GIF8".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] RIFF_SIGNATURE = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_SIGNATURE = "WEBP".getBytes(StandardCharsets.US_ASCII);
    private static final int WEBP_SIGNATURE_OFFSET = 8;
    private static final int BYTES_PER_MEGABYTE = 1024 * 1024;

    private final SiteAssetRepository siteAssetRepository;
    private final PlatformAdminService platformAdminService;
    private final EntityManager entityManager;
    private final long maxBytes;
    private final Set<String> allowedTypes;
    private final String urlPrefix;

    public SiteAssetServiceImpl(SiteAssetRepository siteAssetRepository,
                                PlatformAdminService platformAdminService,
                                EntityManager entityManager,
                                @Value("${app.site.asset-max-bytes}") long maxBytes,
                                @Value("${app.site.asset-types}") String allowedTypes,
                                @Value("${app.site.asset-url-prefix}") String urlPrefix) {
        this.siteAssetRepository = siteAssetRepository;
        this.platformAdminService = platformAdminService;
        this.entityManager = entityManager;
        this.maxBytes = maxBytes;
        this.allowedTypes = Arrays.stream(allowedTypes.split(","))
            .map(String::trim)
            .filter(type -> !type.isEmpty())
            .collect(Collectors.toUnmodifiableSet());
        this.urlPrefix = urlPrefix;
    }

    @Override
    @Transactional
    public SiteAssetResponse upload(UUID userId, MultipartFile file) {
        platformAdminService.requirePlatformAdmin(userId);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException(EMPTY_FILE_MESSAGE);
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException(TOO_LARGE_MESSAGE_TEMPLATE.formatted(maxBytes / BYTES_PER_MEGABYTE));
        }
        byte[] data = readBytes(file);
        String contentType = detectImageType(data)
            .filter(allowedTypes::contains)
            .orElseThrow(() -> new BadRequestException(UNSUPPORTED_TYPE_MESSAGE));

        SiteAsset asset = new SiteAsset();
        asset.setContentType(contentType);
        asset.setSizeBytes(data.length);
        asset.setData(data);
        asset.setCreatedBy(entityManager.getReference(UserAccount.class, userId));
        asset.setCreatedAt(Instant.now());
        SiteAsset saved = siteAssetRepository.save(asset);
        return new SiteAssetResponse(saved.getId(), urlPrefix + saved.getId(), contentType, data.length);
    }

    @Override
    @Transactional(readOnly = true)
    public SiteAssetFile getAsset(UUID assetId) {
        return siteAssetRepository.findById(assetId)
            .map(asset -> new SiteAssetFile(asset.getContentType(), asset.getData()))
            .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException(UNREADABLE_FILE_MESSAGE);
        }
    }

    private static Optional<String> detectImageType(byte[] data) {
        if (startsWith(data, PNG_SIGNATURE, 0)) {
            return Optional.of("image/png");
        }
        if (startsWith(data, JPEG_SIGNATURE, 0)) {
            return Optional.of("image/jpeg");
        }
        if (startsWith(data, GIF_SIGNATURE, 0)) {
            return Optional.of("image/gif");
        }
        if (startsWith(data, RIFF_SIGNATURE, 0) && startsWith(data, WEBP_SIGNATURE, WEBP_SIGNATURE_OFFSET)) {
            return Optional.of("image/webp");
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] data, byte[] signature, int offset) {
        if (data.length < offset + signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (data[offset + index] != signature[index]) {
                return false;
            }
        }
        return true;
    }
}
