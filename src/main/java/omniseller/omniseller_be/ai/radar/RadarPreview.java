package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.enums.ReminderType;

import java.util.List;
import java.util.Set;

public record RadarPreview(
    List<RadarSignal> signals,
    Set<ReminderType> locked,
    Set<ReminderType> failed,
    int productCount,
    int soldProductCount
) {
}
