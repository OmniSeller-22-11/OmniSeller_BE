package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.workspace.enums.OnboardingStep;

@Converter(autoApply = true)
public class OnboardingStepConverter implements AttributeConverter<OnboardingStep, String> {

    @Override
    public String convertToDatabaseColumn(OnboardingStep attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public OnboardingStep convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(OnboardingStep.class, dbData);
    }
}
