package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.order.enums.OrderStatus;

@Converter(autoApply = true)
public class OrderStatusConverter implements AttributeConverter<OrderStatus, String> {

    @Override
    public String convertToDatabaseColumn(OrderStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public OrderStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(OrderStatus.class, dbData);
    }
}
