package ca.yorku.greendriveev.appraisal.controller;

import ca.yorku.greendriveev.appraisal.dto.AppraisalResponse;
import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.service.AppraisalService;
import ca.yorku.greendriveev.identity.service.TokenClaims;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/appraisals")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class AppraisalController {

    private final AppraisalService appraisals;

    public AppraisalController(AppraisalService appraisals) {
        this.appraisals = appraisals;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppraisalResponse create(
            @AuthenticationPrincipal TokenClaims customer,
            @Valid @RequestBody VehicleAppraisalRequest request
    ) {
        var saved = appraisals.appraise(customer.userId(), request);
        return AppraisalResponse.from(saved);
    }

    @GetMapping("/{id}")
    public AppraisalResponse getById(
            @AuthenticationPrincipal TokenClaims customer,
            @PathVariable("id") Long appraisalId
    ) {
        var saved = appraisals.getForCustomer(customer.userId(), appraisalId);
        return AppraisalResponse.from(saved);
    }
}