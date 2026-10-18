package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.workspace.enums.PermissionModule;

@Converter(autoApply = true)
public class PermissionModuleConverter implements AttributeConverter<PermissionModule, String> {

    @Override
    public String convertToDatabaseColumn(PermissionModule attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public PermissionModule convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(PermissionModule.class, dbData);
    }
}
