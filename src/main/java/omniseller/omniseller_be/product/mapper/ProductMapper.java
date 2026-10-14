package omniseller.omniseller_be.product.mapper;

import omniseller.omniseller_be.common.mapper.MapStructConfig;
import omniseller.omniseller_be.product.dto.request.ProductRequest;
import omniseller.omniseller_be.product.dto.response.ProductResponse;
import omniseller.omniseller_be.product.entity.Product;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(config = MapStructConfig.class)
public interface ProductMapper {

    ProductResponse toResponse(Product entity);

    Product toEntity(ProductRequest request);

    void updateEntity(ProductRequest request, @MappingTarget Product entity);
}
