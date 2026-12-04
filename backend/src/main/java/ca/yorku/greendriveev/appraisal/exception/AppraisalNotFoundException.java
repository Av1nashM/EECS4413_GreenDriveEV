package ca.yorku.greendriveev.appraisal.exception;

public class AppraisalNotFoundException extends RuntimeException {

    public AppraisalNotFoundException() {
        super("Appraisal not found.");
    }
}