package ca.yorku.greendriveev.appraisal.exception;

public class EstimateUnavailableException extends RuntimeException {

    public EstimateUnavailableException(int required, int found) {
        super("Estimate unavailable. At least " + required
                + " comparable listings are required. Found " + found + ".");
    }
}