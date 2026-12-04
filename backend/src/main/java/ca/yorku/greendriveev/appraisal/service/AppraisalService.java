package ca.yorku.greendriveev.appraisal.service;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.entity.Appraisal;
import ca.yorku.greendriveev.appraisal.repository.AppraisalRepository;
import ca.yorku.greendriveev.identity.exception.InvalidCredentialsException;
import ca.yorku.greendriveev.repository.UserRepository;
import ca.yorku.greendriveev.appraisal.exception.AppraisalNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppraisalService {

    private final UserRepository users;
    private final ComparableVehicleLookup lookup;
    private final AppraisalCalculator calculator;
    private final AppraisalRepository appraisals;

    public AppraisalService(
            UserRepository users,
            ComparableVehicleLookup lookup,
            AppraisalCalculator calculator,
            AppraisalRepository appraisals
    ) {
        this.users = users;
        this.lookup = lookup;
        this.calculator = calculator;
        this.appraisals = appraisals;
    }

    @Transactional
    public Appraisal appraise(Long customerId, VehicleAppraisalRequest request) {
        var customer = users.findById(customerId)
                .orElseThrow(InvalidCredentialsException::new);

        var reference = lookup.findPriceReference(request);
        var calculation = calculator.calculate(request, reference);

        return appraisals.save(new Appraisal(customer, request, calculation));
    }

    @Transactional(readOnly = true)
    public Appraisal getForCustomer(Long customerId, Long appraisalId) {
        return appraisals.findByIdAndCustomer_Id(appraisalId, customerId)
                .orElseThrow(AppraisalNotFoundException::new);
    }
}