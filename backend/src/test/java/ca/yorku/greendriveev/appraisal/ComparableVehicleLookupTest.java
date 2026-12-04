package ca.yorku.greendriveev.appraisal;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.dto.VehicleCondition;
import ca.yorku.greendriveev.appraisal.service.ComparableVehicleLookup;
import ca.yorku.greendriveev.catalog.dto.VehicleSummaryDTO;
import ca.yorku.greendriveev.model.AccidentStatus;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.VehicleRepository;
import ca.yorku.greendriveev.appraisal.exception.EstimateUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:appraisal-lookup-tests;"
                + "MODE=PostgreSQL;NON_KEYWORDS=YEAR;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@Transactional
class ComparableVehicleLookupTest {

    @Autowired ComparableVehicleLookup lookup;
    @Autowired VehicleRepository vehicles;

    @Test
    void returnsOnlyMatchingMakeModelAndYearInPriceOrder() {
        var higherPrice = save("Nissan", "Leaf", 2019, 21000, 40000);
        var lowerPrice = save("Nissan", "Leaf", 2019, 18000, 60000);

        save("Nissan", "Leaf Plus", 2019, 23000, 30000);
        save("Nissan", "Leaf", 2018, 16000, 70000);
        save("Other Make", "Leaf", 2019, 17000, 50000);

        var matches = lookup.findComparables(leafRequest());

        assertEquals(
                List.of(lowerPrice.getId(), higherPrice.getId()),
                matches.stream().map(VehicleSummaryDTO::id).toList()
        );
    }

    @Test
    void returnsNoComparablesWhenMatchingListingsHaveUnusableData() {
        save("Nissan", "Leaf", 2019, 0, 50000);
        save("Nissan", "Leaf", 2019, 19000, -1);

        assertTrue(lookup.findComparables(leafRequest()).isEmpty());
    }

    @Test
    void returnsNoComparablesWhenTheRequestedModelIsAbsent() {
        save("Nissan", "Leaf Plus", 2019, 23000, 30000);

        assertTrue(lookup.findComparables(leafRequest()).isEmpty());
    }

    private VehicleAppraisalRequest leafRequest() {
        return new VehicleAppraisalRequest(
                " nissan ", " LEAF ", 2019, 52000,
                VehicleCondition.GOOD, AccidentStatus.UNKNOWN
        );
    }

    private Vehicle save(String make, String model, int year, double price, int mileage) {
        return vehicles.save(new Vehicle(
                make, model, year, price, mileage,
                "Hatchback", "Test history", null
        ));
    }

    @Test
    void averagesTheTwoMiddleAskingPricesAtTheMinimumCount() {
        save("Nissan", "Leaf", 2019, 21000, 40000);
        save("Nissan", "Leaf", 2019, 18000, 60000);

        var reference = lookup.findPriceReference(leafRequest());

        assertEquals(2, reference.comparableCount());
        assertEquals(new BigDecimal("19500.00"), reference.medianAskingPriceCad());
    }

    @Test
    void usesTheMiddleAskingPriceWhenThereAreThreeListings() {
        save("Nissan", "Leaf", 2019, 40000, 10000);
        save("Nissan", "Leaf", 2019, 18000, 60000);
        save("Nissan", "Leaf", 2019, 21000, 40000);

        var reference = lookup.findPriceReference(leafRequest());

        assertEquals(3, reference.comparableCount());
        assertEquals(new BigDecimal("21000.00"), reference.medianAskingPriceCad());
    }

    @Test
    void reportsInsufficientEvidenceWithZeroOrOneUsableListing() {
        assertThrows(EstimateUnavailableException.class,
                () -> lookup.findPriceReference(leafRequest()));

        save("Nissan", "Leaf", 2019, 18000, 60000);
        save("Nissan", "Leaf", 2019, 0, 40000);

        var exception = assertThrows(EstimateUnavailableException.class,
                () -> lookup.findPriceReference(leafRequest()));

        assertTrue(exception.getMessage().contains("Found 1"));
    }

    @Test
    void calculatesMedianMileageIndependentlyOfPriceOrder() {
        save("Nissan", "Leaf", 2019, 17000, 90000);
        save("Nissan", "Leaf", 2019, 18000, 40000);
        save("Nissan", "Leaf", 2019, 21000, 60001);
        save("Nissan", "Leaf", 2019, 22000, 50000);

        var reference = lookup.findPriceReference(leafRequest());

        assertEquals(new BigDecimal("19500.00"), reference.medianAskingPriceCad());
        assertEquals(new BigDecimal("55000.5"), reference.medianMileageKm());
    }

}