package ca.yorku.greendriveev.appraisal.repository;

import ca.yorku.greendriveev.appraisal.entity.Appraisal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AppraisalRepository extends JpaRepository<Appraisal, Long> {

    Optional<Appraisal> findByIdAndCustomer_Id(Long id, Long customerId);
}