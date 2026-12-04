package ca.yorku.greendriveev.appraisal;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.dto.VehicleCondition;
import ca.yorku.greendriveev.appraisal.repository.AppraisalRepository;
import ca.yorku.greendriveev.appraisal.service.AppraisalService;
import ca.yorku.greendriveev.appraisal.service.ComparableVehicleLookup;
import ca.yorku.greendriveev.model.AccidentStatus;
import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.UserRepository;
import ca.yorku.greendriveev.repository.VehicleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:appraisal-persistence-tests;"
                + "MODE=PostgreSQL;NON_KEYWORDS=YEAR;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
@Transactional
class AppraisalPersistenceTest {

    @Autowired AppraisalService service;
    @Autowired AppraisalRepository appraisals;
    @Autowired ComparableVehicleLookup lookup;
    @Autowired UserRepository users;
    @Autowired VehicleRepository vehicles;
    @Autowired EntityManager entityManager;

    @Test
    void ownerCanRetrieveOriginalEstimateAfterCataloguePricesChange() {
        var owner = saveCustomer("owner@example.com");
        var other = saveCustomer("other@example.com");
        saveLeaf(18000, 40000);
        var secondLeaf = saveLeaf(21000, 60001);

        var request = new VehicleAppraisalRequest(
                "Nissan", "Leaf", 2019, 50000,
                VehicleCondition.FAIR, AccidentStatus.ACCIDENT_REPORTED
        );
        Long appraisalId = service.appraise(owner.getId(), request).getId();

        secondLeaf.setPrice(33000);
        entityManager.flush();
        entityManager.clear();

        // Today's reference changed from $19,500 to $25,500.
        assertEquals(new BigDecimal("25500.00"),
                lookup.findPriceReference(request).medianAskingPriceCad());

        var stored = appraisals.findByIdAndCustomer_Id(appraisalId, owner.getId())
                .orElseThrow();
        var calculation = stored.savedCalculation();

        assertNotNull(stored.getCreatedAt());
        assertEquals(request, stored.submittedVehicle());
        assertEquals("v1", calculation.rulesVersion());
        assertEquals(2, calculation.reference().comparableCount());
        assertEquals(new BigDecimal("19500.00"), calculation.reference().medianAskingPriceCad());
        assertEquals(new BigDecimal("50000.5"), calculation.reference().medianMileageKm());
        assertEquals(new BigDecimal("0.00005"), calculation.mileageAdjustmentPercent());
        assertEquals(-5, calculation.conditionAdjustmentPercent());
        assertEquals(-10, calculation.accidentAdjustmentPercent());
        assertEquals(new BigDecimal("16575.01"), calculation.estimatedValueCad());
        assertTrue(appraisals.findByIdAndCustomer_Id(appraisalId, other.getId()).isEmpty());
    }

    private User saveCustomer(String email) {
        var user = new User();
        user.setName("Appraisal Customer");
        user.setEmail(email);
        user.setPasswordHash("unused-in-this-test");
        return users.save(user);
    }

    private Vehicle saveLeaf(double price, int mileage) {
        return vehicles.save(new Vehicle(
                "Nissan", "Leaf", 2019, price, mileage,
                "Hatchback", "Test history", null
        ));
    }
}