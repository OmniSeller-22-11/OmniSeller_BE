package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.workspace.enums.MemberRole;

@Converter(autoApply = true)
public class MemberRoleConverter implements AttributeConverter<MemberRole, String> {

    @Override
    public String convertToDatabaseColumn(MemberRole attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public MemberRole convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(MemberRole.class, dbData);
    }
}
