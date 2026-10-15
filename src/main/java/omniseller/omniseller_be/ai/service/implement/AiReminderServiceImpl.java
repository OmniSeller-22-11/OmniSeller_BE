package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ads.entity.AdCampaign;
import omniseller.omniseller_be.ads.repository.AdCampaignRepository;
import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.enums.ReminderType;
import omniseller.omniseller_be.ai.enums.Severity;
import omniseller.omniseller_be.ai.mapper.AiReminderMapper;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.product.entity.Product;
import omniseller.omniseller_be.product.enums.StockStatus;
import omniseller.omniseller_be.product.repository.ProductRepository;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AiReminderServiceImpl implements AiReminderService {

    private final AiReminderRepository aiReminderRepository;
    private final AiReminderMapper mapper;
    private final AdCampaignRepository adCampaignRepository;
    private final ProductRepository productRepository;
    private final WorkspaceRepository workspaceRepository;

    public AiReminderServiceImpl(AiReminderRepository aiReminderRepository,
                                  AiReminderMapper mapper,
                                  AdCampaignRepository adCampaignRepository,
                                  ProductRepository productRepository,
                                  WorkspaceRepository workspaceRepository) {
        this.aiReminderRepository = aiReminderRepository;
        this.mapper = mapper;
        this.adCampaignRepository = adCampaignRepository;
        this.productRepository = productRepository;
        this.workspaceRepository = workspaceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiReminderResponse> getActiveReminders(UUID workspaceId) {
        return aiReminderRepository
            .findByWorkspaceIdAndStatusOrderBySeverityAscCreatedAtDesc(workspaceId, ReminderStatus.OPEN)
            .stream()
            .map(mapper::toResponse)
            .toList();
    }

    @Override
    public void dismissReminder(UUID reminderId) {
        AiReminder reminder = aiReminderRepository.findById(reminderId)
            .orElseThrow(() -> new NotFoundException("Reminder not found"));
        reminder.setStatus(ReminderStatus.DISMISSED);
        aiReminderRepository.save(reminder);
    }

    @Override
    public void resolveReminder(UUID reminderId) {
        AiReminder reminder = aiReminderRepository.findById(reminderId)
            .orElseThrow(() -> new NotFoundException("Reminder not found"));
        reminder.setStatus(ReminderStatus.RESOLVED);
        reminder.setResolvedAt(Instant.now());
        aiReminderRepository.save(reminder);
    }

    @Override
    public int scanAndCreateReminders(UUID workspaceId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));

        int count = 0;

        // 1. Ad campaigns with roas_actual < roas_breakeven
        List<AdCampaign> campaigns = adCampaignRepository.findByWorkspaceId(workspaceId);
        for (AdCampaign campaign : campaigns) {
            if (campaign.getRoasActual() != null && campaign.getRoasBreakeven() != null
                && campaign.getRoasActual().compareTo(campaign.getRoasBreakeven()) < 0) {
                if (!aiReminderRepository.existsByWorkspaceIdAndTargetProductIdAndReminderTypeAndStatus(
                    workspaceId, campaign.getProduct().getId(), ReminderType.ADS_BELOW_BREAKEVEN, ReminderStatus.OPEN)) {
                    AiReminder reminder = new AiReminder();
                    reminder.setWorkspace(workspace);
                    reminder.setReminderType(ReminderType.ADS_BELOW_BREAKEVEN);
                    reminder.setSeverity(Severity.CRITICAL);
                    reminder.setTargetProduct(campaign.getProduct());
                    reminder.setTitle("Quảng cáo đang dưới điểm hoà vốn");
                    reminder.setSubtitle("ROAS " + campaign.getRoasActual() + " / Hoà vốn " + campaign.getRoasBreakeven());
                    reminder.setActionLabel("Xử lý");
                    reminder.setStatus(ReminderStatus.OPEN);
                    reminder.setCreatedAt(Instant.now());
                    aiReminderRepository.save(reminder);
                    count++;
                }
            }
        }

        // 2. Products with stock_status = LOW
        List<Product> products = productRepository.findByWorkspaceId(workspaceId, PageRequest.of(0, 1000)).getContent();
        for (Product product : products) {
            if (product.getStockStatus() == StockStatus.LOW) {
                if (!aiReminderRepository.existsByWorkspaceIdAndTargetProductIdAndReminderTypeAndStatus(
                    workspaceId, product.getId(), ReminderType.STOCK_LOW, ReminderStatus.OPEN)) {
                    AiReminder reminder = new AiReminder();
                    reminder.setWorkspace(workspace);
                    reminder.setReminderType(ReminderType.STOCK_LOW);
                    reminder.setSeverity(Severity.WARNING);
                    reminder.setTargetProduct(product);
                    reminder.setTitle("Tồn kho có thể hết trong vài ngày");
                    reminder.setSubtitle("Còn " + product.getStock() + " sản phẩm");
                    reminder.setActionLabel("Kiểm tra kho");
                    reminder.setStatus(ReminderStatus.OPEN);
                    reminder.setCreatedAt(Instant.now());
                    aiReminderRepository.save(reminder);
                    count++;
                }
            }

            // 3. Products missing keywords (tags.size() < 3)
            if (product.getTags() != null && product.getTags().size() < 3) {
                if (!aiReminderRepository.existsByWorkspaceIdAndReminderTypeAndStatus(
                    workspaceId, ReminderType.MISSING_KEYWORDS, ReminderStatus.OPEN)) {
                    AiReminder reminder = new AiReminder();
                    reminder.setWorkspace(workspace);
                    reminder.setReminderType(ReminderType.MISSING_KEYWORDS);
                    reminder.setSeverity(Severity.INFO);
                    reminder.setTargetProduct(null);
                    reminder.setTitle("Có thể cải thiện tiêu đề");
                    reminder.setSubtitle("Một số sản phẩm thiếu từ khoá quan trọng");
                    reminder.setActionLabel("Tối ưu");
                    reminder.setStatus(ReminderStatus.OPEN);
                    reminder.setCreatedAt(Instant.now());
                    aiReminderRepository.save(reminder);
                    count++;
                }
            }
        }

        return count;
    }
}
