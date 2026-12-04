package ca.yorku.greendriveev.testdrive;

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
import org.springframework.test.annotation.DirtiesContext;
import com.jayway.jsonpath.JsonPath;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:drive-api;MODE=PostgreSQL;NON_KEYWORDS=YEAR;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext
class TestDriveBookingApiTest {

    private static final String URL = "/api/v1/test-drives";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VehicleRepository vehicles;
    @Autowired JwtService tokens;

    @Test
    void bookingRequiresSignIn() throws Exception {
        mvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(URL).param("vehicleId", "1")).andExpect(status().isUnauthorized());
        mvc.perform(put(URL + "/1")).andExpect(status().isUnauthorized());
        mvc.perform(delete(URL + "/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void ownerCanManageBookingAndFailedEditsPreserveItsSlot() throws Exception {
        String authorization = customerToken("driver@example.com");
        String other = customerToken("other@example.com");
        var vehicle = vehicles.saveAndFlush(new Vehicle(
                "Nissan", "Leaf", 2019, 20000, 50000, "Hatchback", "Test history", null));
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        String request = """
                {"vehicleId":%d,"type":"VIRTUAL","startsAt":"%s","licenceClass":"G2","licenceExpiry":"%s"}
                """.formatted(vehicle.getId(), start, LocalDate.now().plusYears(1));
        mvc.perform(post(URL).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content(request.replace("G2", "G1"))).andExpect(status().isBadRequest());
        String created = mvc.perform(post(URL).header("Authorization", authorization)
                .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.bookingId");
        String path = URL + "/" + id;
        mvc.perform(get(URL).header("Authorization", other).param("vehicleId", vehicle.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(put(path).header("Authorization", other).contentType(MediaType.APPLICATION_JSON)
                .content(request)).andExpect(status().isNotFound());
        mvc.perform(delete(path).header("Authorization", other)).andExpect(status().isNotFound());
        mvc.perform(put(path).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content(request.replace("G2", "G1"))).andExpect(status().isBadRequest());

        Instant later = start.plus(1, ChronoUnit.HOURS);
        String moved = request.replace(start.toString(), later.toString());
        mvc.perform(put(path).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content(moved)).andExpect(status().isOk()).andExpect(jsonPath("$.startsAt").value(later.toString()));
        mvc.perform(post(URL).header("Authorization", other).contentType(MediaType.APPLICATION_JSON)
                .content(request)).andExpect(status().isCreated());
        mvc.perform(put(path).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content(request)).andExpect(status().isConflict());
        mvc.perform(get(URL).header("Authorization", authorization).param("vehicleId", vehicle.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].startsAt").value(later.toString()));
        mvc.perform(delete(path).header("Authorization", authorization)).andExpect(status().isNoContent());
        mvc.perform(post(URL).header("Authorization", other).contentType(MediaType.APPLICATION_JSON)
                .content(moved)).andExpect(status().isCreated());
    }

    private String customerToken(String email) {
        var customer = new User();
        customer.setName("Test Driver");
        customer.setEmail(email);
        customer.setPasswordHash("unused-in-this-test");
        users.saveAndFlush(customer);
        return "Bearer " + tokens.generateToken(customer);
    }

    @Test
    void createsBookingAndReturnsConflictWhenTheSlotIsRequestedAgain() throws Exception {
        String authorization = customerToken("pb14-api@example.com");

        var vehicle = vehicles.saveAndFlush(new Vehicle(
                "Nissan", "Leaf", 2019, 20000, 50000,
                "Hatchback", "Test history", null
        ));

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS)
                .truncatedTo(ChronoUnit.SECONDS);
        String request = """
                {"vehicleId":%d,"type":"VIRTUAL","startsAt":"%s","licenceClass":"G","licenceExpiry":"%s"}
                """.formatted(vehicle.getId(), start, LocalDate.now().plusYears(1));

        mvc.perform(post(URL)
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").isNumber())
                .andExpect(jsonPath("$.vehicleId").value(vehicle.getId().intValue()))
                .andExpect(jsonPath("$.type").value("VIRTUAL"))
                .andExpect(jsonPath("$.startsAt").value(start.toString()));

        mvc.perform(post(URL)
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("This vehicle is already booked for that start time."));
    }
}
