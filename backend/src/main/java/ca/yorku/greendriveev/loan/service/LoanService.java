package ca.yorku.greendriveev.loan.service;

import ca.yorku.greendriveev.loan.dto.LoanEstimateRequest;
import ca.yorku.greendriveev.loan.dto.LoanEstimateResponse;

public interface LoanService {
    LoanEstimateResponse estimate(LoanEstimateRequest request);
}
