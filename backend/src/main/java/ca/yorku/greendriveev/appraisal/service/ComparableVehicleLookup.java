package ca.yorku.greendriveev.appraisal.service;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.catalog.dto.VehicleFilterCriteria;
import ca.yorku.greendriveev.catalog.dto.VehicleSummaryDTO;
import ca.yorku.greendriveev.catalog.service.CatalogQueryService;
import ca.yorku.greendriveev.appraisal.exception.EstimateUnavailableException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class ComparableVehicleLookup {

    private final CatalogQueryService catalog;
    private static final int MINIMUM_COMPARABLES = 2;

    public ComparableVehicleLookup(CatalogQueryService catalog) {
        this.catalog = catalog;
    }

    public List<VehicleSummaryDTO> findComparables(VehicleAppraisalRequest request) {
        var criteria = new VehicleFilterCriteria(
                request.make(), null, request.year(), null
        );

        return catalog.listVehicles(criteria, "price", "asc").stream()
                .filter(vehicle -> vehicle.model() != null
                        && request.model().equalsIgnoreCase(vehicle.model().strip()))
                .filter(vehicle -> Double.isFinite(vehicle.price()) && vehicle.price() > 0)
                .filter(vehicle -> vehicle.mileage() >= 0)
                .toList();
    }

    public AppraisalPriceReference findPriceReference(VehicleAppraisalRequest request) {
        List<VehicleSummaryDTO> comparables = findComparables(request);
        int count = comparables.size();

        if (count < MINIMUM_COMPARABLES) {
            throw new EstimateUnavailableException(MINIMUM_COMPARABLES, count);
        }

        int lowerMiddle = (count - 1) / 2;
        int upperMiddle = count / 2;

        BigDecimal lowerPrice = BigDecimal.valueOf(comparables.get(lowerMiddle).price());
        BigDecimal upperPrice = BigDecimal.valueOf(comparables.get(upperMiddle).price());
        BigDecimal medianPrice = lowerPrice.add(upperPrice)
                .divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);

        List<Integer> mileages = comparables.stream()
        .map(VehicleSummaryDTO::mileage)
        .sorted()
        .toList();

        long middleMileageSum = (long) mileages.get(lowerMiddle) + mileages.get(upperMiddle);
        BigDecimal medianMileage = BigDecimal.valueOf(middleMileageSum).divide(BigDecimal.valueOf(2));

        return new AppraisalPriceReference(count, medianPrice, medianMileage);
    }
}