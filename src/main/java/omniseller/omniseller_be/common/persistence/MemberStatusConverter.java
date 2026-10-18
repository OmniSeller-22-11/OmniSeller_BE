package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.workspace.enums.MemberStatus;

@Converter(autoApply = true)
public class MemberStatusConverter implements AttributeConverter<MemberStatus, String> {

    @Override
    public String convertToDatabaseColumn(MemberStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public MemberStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(MemberStatus.class, dbData);
    }
}
