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
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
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
    }

    @Test
    void createsBookingAndReturnsConflictWhenTheSlotIsRequestedAgain() throws Exception {
        var customer = new User();
        customer.setName("Test Driver");
        customer.setEmail("pb14-api@example.com");
        customer.setPasswordHash("unused-in-this-test");
        users.saveAndFlush(customer);
        String authorization = "Bearer " + tokens.generateToken(customer);

        var vehicle = vehicles.saveAndFlush(new Vehicle(
                "Nissan", "Leaf", 2019, 20000, 50000,
                "Hatchback", "Test history", null
        ));

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS)
                .truncatedTo(ChronoUnit.SECONDS);
        String request = """
                {"vehicleId":%d,"type":"VIRTUAL","startsAt":"%s"}
                """.formatted(vehicle.getId(), start);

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