package ca.yorku.greendriveev.recommendation.service;

import ca.yorku.greendriveev.catalog.dto.VehicleFilterCriteria;
import ca.yorku.greendriveev.catalog.service.CatalogQueryService;
import ca.yorku.greendriveev.recommendation.dto.RecommendationRequest;
import ca.yorku.greendriveev.recommendation.dto.VehicleMatchDTO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class RecommendationServiceImpl implements RecommendationService {

    private record ModelYear(String make, String model, int year) {
        ModelYear {
            make = normalize(make);
            model = normalize(model);
        }

        private static String normalize(String value) {
            return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        }
    }

    // Sample range configurations.
    private static final Map<ModelYear, Integer> REFERENCE_RANGES = Map.of(
            new ModelYear("Nissan", "Leaf", 2019), 243,
            new ModelYear("Hyundai", "Ioniq 5", 2023), 354
    );

    private final CatalogQueryService catalog;

    public RecommendationServiceImpl(CatalogQueryService catalog) {
        this.catalog = catalog;
    }

    @Override
    public List<VehicleMatchDTO> recommend(RecommendationRequest request) {
        int daysBetweenCharges = switch (request.chargingHabit()) {
            case DAILY -> 1;
            case EVERY_TWO_TO_THREE_DAYS -> 3;
            case WEEKLY -> 7;
        };

        long distanceBetweenChargesKm =
                (long) request.dailyCommuteKm() * daysBetweenCharges;

        var allVehicles = new VehicleFilterCriteria(null, null, null, null);
        var listings = catalog.listVehicles(allVehicles, "price", "asc");
        var matches = new ArrayList<VehicleMatchDTO>();

        for (var vehicle : listings) {
            var modelYear = new ModelYear(
                    vehicle.make(), vehicle.model(), vehicle.year()
            );
            Integer referenceRangeKm = REFERENCE_RANGES.get(modelYear);

            if (referenceRangeKm != null
                    && referenceRangeKm >= distanceBetweenChargesKm) {
                matches.add(new VehicleMatchDTO(
                        vehicle, referenceRangeKm, distanceBetweenChargesKm
                ));
            }
        }

        return List.copyOf(matches);
    }
}