package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.ImportReportType;

@Converter(autoApply = true)
public class ImportReportTypeConverter implements AttributeConverter<ImportReportType, String> {

    @Override
    public String convertToDatabaseColumn(ImportReportType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ImportReportType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ImportReportType.class, dbData);
    }
}
