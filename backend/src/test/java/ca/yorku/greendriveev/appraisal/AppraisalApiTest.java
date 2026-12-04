package ca.yorku.greendriveev.appraisal;

import ca.yorku.greendriveev.appraisal.repository.AppraisalRepository;
import ca.yorku.greendriveev.identity.service.JwtService;
import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.UserRepository;
import ca.yorku.greendriveev.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.equalTo;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:appraisal-api-tests;"
                + "MODE=PostgreSQL;NON_KEYWORDS=YEAR;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AppraisalApiTest {

    private static final String URL = "/api/v1/appraisals";
    private static final String REQUEST = """
            {
              "make": "Nissan",
              "model": "Leaf",
              "year": 2019,
              "mileageKm": 70000,
              "condition": "FAIR",
              "accidentStatus": "ACCIDENT_REPORTED"
            }
            """;

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VehicleRepository vehicles;
    @Autowired AppraisalRepository appraisals;
    @Autowired JwtService tokens;

    @Test
    void requiresSignIn() throws Exception {
        mvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingVehicleDetails() throws Exception {
        mvc.perform(post(URL)
                        .header("Authorization", customerAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("mileageKm")));
    }

    @Test
    void reportsInsufficientDataWithoutSavingAnAppraisal() throws Exception {
        saveLeaf(18000, 40000);
        long countBefore = appraisals.count();

        mvc.perform(post(URL)
                        .header("Authorization", customerAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.message", containsString("Found 1")))
                .andExpect(jsonPath("$.calculation").doesNotExist());

        assertEquals(countBefore, appraisals.count());
    }

    @Test
    void returnsTheSavedEstimateAndItsInputs() throws Exception {
        saveLeaf(18000, 40000);
        saveLeaf(21000, 60000);

        mvc.perform(post(URL)
                        .header("Authorization", customerAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.appraisalId").isNumber())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.vehicle.mileageKm").value(70000))
                .andExpect(jsonPath("$.calculation.rulesVersion").value("v1"))
                .andExpect(jsonPath("$.calculation.reference.comparableCount").value(2))
                .andExpect(jsonPath("$.calculation.mileageAdjustmentPercent").value(-2.0))
                .andExpect(jsonPath("$.calculation.estimatedValueCad").value(16185.0));
    }

    @Test
    void ownerCanRetrieveTheSavedAppraisal() throws Exception {
        String owner = customerAuthorization();
        long id = createAppraisalFor(owner);

        mvc.perform(get(URL + "/{id}", id)
                        .header("Authorization", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appraisalId").value(equalTo(id), Long.class))
                .andExpect(jsonPath("$.vehicle.model").value("Leaf"))
                .andExpect(jsonPath("$.calculation.rulesVersion").value("v1"))
                .andExpect(jsonPath("$.calculation.estimatedValueCad").value(16185.0));
    }

    @Test
    void anotherCustomersAppraisalAndAMissingAppraisalBothReturn404() throws Exception {
        String owner = customerAuthorization();
        String otherCustomer = customerAuthorization();
        long id = createAppraisalFor(owner);

        mvc.perform(get(URL + "/{id}", id)
                        .header("Authorization", otherCustomer))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Appraisal not found."))
                .andExpect(jsonPath("$.calculation").doesNotExist());

        mvc.perform(get(URL + "/{id}", Long.MAX_VALUE)
                        .header("Authorization", otherCustomer))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Appraisal not found."));
    }

    @Test
    void retrievingAnAppraisalRequiresSignIn() throws Exception {
        mvc.perform(get(URL + "/{id}", 1))
                .andExpect(status().isUnauthorized());
    }

    private String customerAuthorization() {
        var customer = new User();
        customer.setName("Appraisal Customer");
        customer.setEmail("pb29-" + UUID.randomUUID() + "@example.com");
        customer.setPasswordHash("unused-in-this-test");
        users.saveAndFlush(customer);
        return "Bearer " + tokens.generateToken(customer);
    }

    private void saveLeaf(double price, int mileage) {
        vehicles.saveAndFlush(new Vehicle(
                "Nissan", "Leaf", 2019, price, mileage,
                "Hatchback", "Test history", null
        ));
    }

    private long createAppraisalFor(String authorization) throws Exception {
        saveLeaf(18000, 40000);
        saveLeaf(21000, 60000);

        var result = mvc.perform(post(URL)
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isCreated())
                .andReturn();

        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.appraisalId");
        return id.longValue();
    }
}