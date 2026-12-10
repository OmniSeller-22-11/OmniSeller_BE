package omniseller.omniseller_be.ai.radar;

import omniseller.omniseller_be.ai.enums.ReminderType;

import java.util.List;

public interface RadarDetector {

    String feature();

    ReminderType type();

    List<RadarSignal> detect(RadarContext context);
}
