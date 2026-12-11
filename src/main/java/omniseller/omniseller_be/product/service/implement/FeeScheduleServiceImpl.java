package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.dto.request.FeeScheduleRequest;
import omniseller.omniseller_be.product.dto.response.FeeScheduleResponse;
import omniseller.omniseller_be.product.entity.FeeSchedule;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.repository.FeeScheduleRepository;
import omniseller.omniseller_be.product.service.FeeScheduleService;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class FeeScheduleServiceImpl implements FeeScheduleService {

    private static final Set<FeeType> MARKETPLACE_FEES = EnumSet.of(FeeType.COMMISSION, FeeType.PAYMENT);
    private static final Set<FeeType> WITHHOLDING_TAXES = EnumSet.of(FeeType.TAX_VAT, FeeType.TAX_PIT);

    private final FeeScheduleRepository feeScheduleRepository;

    public FeeScheduleServiceImpl(FeeScheduleRepository feeScheduleRepository) {
        this.feeScheduleRepository = feeScheduleRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public FeeResolution resolve(Channel channel, String categoryCode, ShopType shopType,
                                 BusinessEntity businessEntity, LocalDate date) {
        List<FeeSchedule> effective = feeScheduleRepository.findEffective(channel, date);
        List<FeeLine> lines = new ArrayList<>();
        List<FeeType> missing = new ArrayList<>();
        for (FeeType type : FeeType.values()) {
            if (WITHHOLDING_TAXES.contains(type) && businessEntity != BusinessEntity.HOUSEHOLD) {
                continue;
            }
            Optional<FeeSchedule> chosen = effective.stream()
                .filter(row -> row.getFeeType() == type)
                .filter(row -> matchesCategory(row, categoryCode))
                .filter(row -> row.getShopType() == null || row.getShopType() == shopType)
                .max(Comparator.comparingInt((FeeSchedule row) -> specificity(row))
                    .thenComparing(FeeSchedule::getEffectiveFrom));
            chosen.map(FeeScheduleServiceImpl::toLine).ifPresent(lines::add);
            if (chosen.isEmpty() && isRequired(type, channel, businessEntity)) {
                missing.add(type);
            }
        }
        return new FeeResolution(lines, missing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeeScheduleResponse> list() {
        return feeScheduleRepository.findAllByOrderByChannelAscFeeTypeAscEffectiveFromDesc().stream()
            .map(FeeScheduleServiceImpl::toResponse)
            .toList();
    }

    @Override
    @Transactional
    public FeeScheduleResponse create(FeeScheduleRequest request) {
        FeeSchedule row = new FeeSchedule();
        apply(row, request);
        return toResponse(feeScheduleRepository.save(row));
    }

    @Override
    @Transactional
    public FeeScheduleResponse update(Long id, FeeScheduleRequest request) {
        FeeSchedule row = feeScheduleRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Fee schedule not found"));
        apply(row, request);
        return toResponse(feeScheduleRepository.save(row));
    }

    private static boolean isRequired(FeeType type, Channel channel, BusinessEntity businessEntity) {
        if (WITHHOLDING_TAXES.contains(type)) {
            return channel != Channel.WEBSITE && businessEntity == BusinessEntity.HOUSEHOLD;
        }
        return channel != Channel.WEBSITE && MARKETPLACE_FEES.contains(type);
    }

    private static boolean matchesCategory(FeeSchedule row, String categoryCode) {
        return row.getCategoryCode() == null
            || (categoryCode != null && categoryCode.startsWith(row.getCategoryCode()));
    }

    private static int specificity(FeeSchedule row) {
        int category = row.getCategoryCode() == null ? 0 : 1000 + row.getCategoryCode().length();
        int shop = row.getShopType() == null ? 0 : 1;
        return category * 2 + shop;
    }

    private static FeeLine toLine(FeeSchedule row) {
        return new FeeLine(row.getFeeType(), row.getRatePct(), row.getFixedAmount(), row.getCapAmount(),
            row.getFeeBase(), row.getSourceUrl());
    }

    private static void apply(FeeSchedule row, FeeScheduleRequest request) {
        row.setChannel(request.channel());
        row.setFeeType(request.feeType());
        row.setCategoryCode(request.categoryCode());
        row.setShopType(request.shopType());
        row.setRatePct(request.ratePct());
        row.setFixedAmount(request.fixedAmount() == null ? 0L : request.fixedAmount());
        row.setCapAmount(request.capAmount());
        row.setFeeBase(request.feeBase() == null ? FeeBase.PRICE : request.feeBase());
        row.setEffectiveFrom(request.effectiveFrom());
        row.setEffectiveTo(request.effectiveTo());
        row.setSourceUrl(request.sourceUrl());
        row.setNote(request.note());
    }

    private static FeeScheduleResponse toResponse(FeeSchedule row) {
        return new FeeScheduleResponse(row.getId(), row.getChannel(), row.getFeeType(), row.getCategoryCode(),
            row.getShopType(), row.getRatePct(), row.getFixedAmount(), row.getCapAmount(), row.getFeeBase(),
            row.getEffectiveFrom(), row.getEffectiveTo(), row.getSourceUrl(), row.getNote());
    }
}
