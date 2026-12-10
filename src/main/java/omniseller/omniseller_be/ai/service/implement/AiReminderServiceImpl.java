package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.config.RadarProperties;
import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.mapper.AiReminderMapper;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.ai.service.RadarService;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AiReminderServiceImpl implements AiReminderService {

    private final AiReminderRepository aiReminderRepository;
    private final AiReminderMapper mapper;
    private final RadarService radarService;
    private final PermissionEvaluator permissionEvaluator;
    private final RadarProperties properties;
    private final Clock clock;

    @Autowired
    public AiReminderServiceImpl(AiReminderRepository aiReminderRepository,
                                 AiReminderMapper mapper,
                                 RadarService radarService,
                                 PermissionEvaluator permissionEvaluator,
                                 RadarProperties properties) {
        this(aiReminderRepository, mapper, radarService, permissionEvaluator, properties, Clock.systemUTC());
    }

    AiReminderServiceImpl(AiReminderRepository aiReminderRepository,
                          AiReminderMapper mapper,
                          RadarService radarService,
                          PermissionEvaluator permissionEvaluator,
                          RadarProperties properties,
                          Clock clock) {
        this.aiReminderRepository = aiReminderRepository;
        this.mapper = mapper;
        this.radarService = radarService;
        this.permissionEvaluator = permissionEvaluator;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiReminderResponse> getActiveReminders(UUID workspaceId) {
        Instant now = clock.instant();
        return permissionEvaluator.visible(aiReminderRepository.findRanked(workspaceId, ReminderStatus.OPEN),
                AiReminder::getShopId).stream()
            .map(card -> mapper.toResponse(card)
                .withPrepared(card.getPreparedUntil() != null && card.getPreparedUntil().isAfter(now)))
            .toList();
    }

    @Override
    public void dismissReminder(UUID reminderId) {
        AiReminder reminder = find(reminderId);
        reminder.setStatus(ReminderStatus.DISMISSED);
        reminder.setSnoozedUntil(null);
        aiReminderRepository.save(reminder);
    }

    @Override
    public void resolveReminder(UUID reminderId) {
        AiReminder reminder = find(reminderId);
        reminder.setStatus(ReminderStatus.RESOLVED);
        reminder.setResolvedAt(clock.instant());
        reminder.setSnoozedUntil(null);
        aiReminderRepository.save(reminder);
    }

    @Override
    public AiReminderResponse snoozeReminder(UUID reminderId, int days) {
        if (!properties.snoozeDays().contains(days)) {
            throw new BadRequestException("Chỉ hoãn được " + properties.snoozeDays() + " ngày");
        }
        AiReminder reminder = find(reminderId);
        if (reminder.getStatus() != ReminderStatus.OPEN && reminder.getStatus() != ReminderStatus.SNOOZED) {
            throw new BadRequestException("Việc này đã đóng");
        }
        Instant until = clock.instant().plus(Duration.ofDays(days));
        reminder.setStatus(ReminderStatus.SNOOZED);
        reminder.setSnoozedUntil(until);
        return mapper.toResponse(aiReminderRepository.save(reminder));
    }

    @Override
    public int scanAndCreateReminders(UUID workspaceId) {
        return radarService.scan(workspaceId);
    }

    private AiReminder find(UUID reminderId) {
        AiReminder reminder = aiReminderRepository.findById(reminderId)
            .orElseThrow(() -> new NotFoundException("Reminder not found"));
        permissionEvaluator.requireShop(reminder.getShopId());
        return reminder;
    }
}
