package ca.yorku.greendriveev.recommendation;

import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.recommendation.dto.ChargingHabit;
import ca.yorku.greendriveev.recommendation.dto.RecommendationRequest;
import ca.yorku.greendriveev.recommendation.dto.VehicleMatchDTO;
import ca.yorku.greendriveev.recommendation.service.RecommendationService;
import ca.yorku.greendriveev.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recommendation-tests;"
                + "MODE=PostgreSQL;NON_KEYWORDS=YEAR;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@Transactional
class RecommendationServiceTest {

    @Autowired
    private RecommendationService recommendations;

    @Autowired
    private VehicleRepository vehicles;

    @BeforeEach
    void seedCatalogue() {
        vehicles.save(new Vehicle(
                "Hyundai", "Ioniq 5", 2023, 50000, 10000,
                "SUV", "Test history", null
        ));
        vehicles.save(new Vehicle(
                "Nissan", "Leaf", 2019, 20000, 50000,
                "Hatchback", "Test history", null
        ));
        vehicles.save(new Vehicle(
                "Nissan", "Leaf", 2018, 15000, 40000,
                "Hatchback", "Test history", null
        ));
    }

    @Test
    void sameCommuteProducesDifferentMatchesDependingOnChargingHabit() {
        var daily = recommendations.recommend(
                new RecommendationRequest(40, ChargingHabit.DAILY)
        );
        var weeklyRequest = new RecommendationRequest(40, ChargingHabit.WEEKLY);
        var weekly = recommendations.recommend(weeklyRequest);

        assertEquals(List.of("Leaf", "Ioniq 5"), daily.stream()
                .map(match -> match.vehicle().model())
                .toList());
        assertEquals(2019, daily.get(0).vehicle().year());
        assertEquals(40L, daily.get(0).distanceBetweenChargesKm());

        assertEquals(1, weekly.size());
        VehicleMatchDTO match = weekly.get(0);
        assertEquals("Ioniq 5", match.vehicle().model());
        assertEquals(280L, match.distanceBetweenChargesKm());
        assertEquals(354, match.referenceRangeKm());

        assertEquals(weekly, recommendations.recommend(weeklyRequest));
    }

    @Test
    void vehicleMatchesAtItsExactRangeAndDropsOutAboveIt() {
        var exact = recommendations.recommend(
                new RecommendationRequest(118, ChargingHabit.EVERY_TWO_TO_THREE_DAYS)
        );
        var above = recommendations.recommend(
                new RecommendationRequest(119, ChargingHabit.EVERY_TWO_TO_THREE_DAYS)
        );

        assertEquals(1, exact.size());
        assertEquals("Ioniq 5", exact.get(0).vehicle().model());
        assertEquals(354L, exact.get(0).distanceBetweenChargesKm());
        assertTrue(above.isEmpty());
    }
}