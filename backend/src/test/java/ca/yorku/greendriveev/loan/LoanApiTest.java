package ca.yorku.greendriveev.loan;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LoanApiTest {

    @Autowired MockMvc mvc;

    @Test
    void estimate_isPublic_andReturnsTotals() throws Exception {
        mvc.perform(post("/api/v1/loans/estimate").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"price":25000,"downPayment":5000,"annualRate":6,"termMonths":60}"""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.monthlyPayment").value(386.66))
            .andExpect(jsonPath("$.totalPaid").value(23199.36))
            .andExpect(jsonPath("$.totalInterest").value(3199.36));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"price\":0,\"downPayment\":0,\"annualRate\":5,\"termMonths\":60}",
            "{\"price\":-1,\"downPayment\":0,\"annualRate\":5,\"termMonths\":60}",
            "{\"price\":20000,\"downPayment\":-5,\"annualRate\":5,\"termMonths\":60}",
            "{\"price\":20000,\"downPayment\":20001,\"annualRate\":5,\"termMonths\":60}",
            "{\"price\":20000,\"downPayment\":0,\"annualRate\":-1,\"termMonths\":60}",
            "{\"price\":20000,\"downPayment\":0,\"annualRate\":101,\"termMonths\":60}",
            "{\"price\":20000,\"downPayment\":0,\"annualRate\":5,\"termMonths\":0}",
            "{\"price\":20000,\"downPayment\":0,\"annualRate\":5,\"termMonths\":121}",
            "{\"downPayment\":0,\"annualRate\":5,\"termMonths\":60}",
            "{\"price\":\"abc\",\"downPayment\":0,\"annualRate\":5,\"termMonths\":60}"
    })
    void badValues_return400_inStandardErrorFormat(String body) throws Exception {
        mvc.perform(post("/api/v1/loans/estimate").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").isNotEmpty());
    }
}
