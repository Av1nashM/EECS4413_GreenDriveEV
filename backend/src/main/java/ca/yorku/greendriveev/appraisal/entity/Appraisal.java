package ca.yorku.greendriveev.appraisal.entity;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.dto.VehicleCondition;
import ca.yorku.greendriveev.appraisal.service.AppraisalCalculation;
import ca.yorku.greendriveev.appraisal.service.AppraisalPriceReference;
import ca.yorku.greendriveev.model.AccidentStatus;
import ca.yorku.greendriveev.model.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "vehicle_appraisals")
public class Appraisal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, length = 100)
    private String make;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(name = "model_year", nullable = false)
    private int year;

    @Column(nullable = false)
    private int mileageKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_condition", nullable = false, length = 20)
    private VehicleCondition condition;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AccidentStatus accidentStatus;

    @Column(nullable = false, length = 40)
    private String rulesVersion;

    @Column(nullable = false)
    private int comparableCount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal medianAskingPriceCad;

    @Column(nullable = false, precision = 11, scale = 1)
    private BigDecimal medianMileageKm;

    @Column(nullable = false, precision = 7, scale = 5)
    private BigDecimal mileageAdjustmentPercent;

    @Column(nullable = false)
    private int conditionAdjustmentPercent;

    @Column(nullable = false)
    private int accidentAdjustmentPercent;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal estimatedValueCad;

    protected Appraisal() {}

    public Appraisal(
            User customer,
            VehicleAppraisalRequest request,
            AppraisalCalculation calculation
    ) {
        this.customer = customer;
        this.make = request.make();
        this.model = request.model();
        this.year = request.year();
        this.mileageKm = request.mileageKm();
        this.condition = request.condition();
        this.accidentStatus = request.accidentStatus();

        var reference = calculation.reference();
        this.comparableCount = reference.comparableCount();
        this.medianAskingPriceCad = reference.medianAskingPriceCad();
        this.medianMileageKm = reference.medianMileageKm();
        this.rulesVersion = calculation.rulesVersion();
        this.mileageAdjustmentPercent = calculation.mileageAdjustmentPercent();
        this.conditionAdjustmentPercent = calculation.conditionAdjustmentPercent();
        this.accidentAdjustmentPercent = calculation.accidentAdjustmentPercent();
        this.estimatedValueCad = calculation.estimatedValueCad();
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public VehicleAppraisalRequest submittedVehicle() {
        return new VehicleAppraisalRequest(
                make, model, year, mileageKm, condition, accidentStatus
        );
    }

    public AppraisalCalculation savedCalculation() {
        var reference = new AppraisalPriceReference(
                comparableCount, medianAskingPriceCad, medianMileageKm
        );
        return new AppraisalCalculation(
                rulesVersion, reference, mileageAdjustmentPercent,
                conditionAdjustmentPercent, accidentAdjustmentPercent, estimatedValueCad
        );
    }
}