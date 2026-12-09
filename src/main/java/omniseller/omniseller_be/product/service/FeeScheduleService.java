package omniseller.omniseller_be.product.service;

import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.request.FeeScheduleRequest;
import omniseller.omniseller_be.product.dto.response.FeeScheduleResponse;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;

import java.time.LocalDate;
import java.util.List;

public interface FeeScheduleService {

    FeeResolution resolve(Channel channel, String categoryCode, ShopType shopType,
                          BusinessEntity businessEntity, LocalDate date);

    List<FeeScheduleResponse> list();

    FeeScheduleResponse create(FeeScheduleRequest request);

    FeeScheduleResponse update(Long id, FeeScheduleRequest request);
}
