package ca.yorku.greendriveev.loan.controller;

import ca.yorku.greendriveev.loan.dto.LoanEstimateRequest;
import ca.yorku.greendriveev.loan.dto.LoanEstimateResponse;
import ca.yorku.greendriveev.loan.service.LoanService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** PB-11: public loan calculator. */
@RestController
@RequestMapping("/api/v1/loans")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class LoanController {

    private final LoanService loans;

    public LoanController(LoanService loans) {
        this.loans = loans;
    }

    @PostMapping("/estimate")
    public LoanEstimateResponse estimate(@Valid @RequestBody LoanEstimateRequest request) {
        return loans.estimate(request);
    }
}
