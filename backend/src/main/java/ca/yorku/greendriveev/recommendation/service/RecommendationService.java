package ca.yorku.greendriveev.recommendation.service;

import ca.yorku.greendriveev.recommendation.dto.RecommendationRequest;
import ca.yorku.greendriveev.recommendation.dto.VehicleMatchDTO;

import java.util.List;

public interface RecommendationService {
    List<VehicleMatchDTO> recommend(RecommendationRequest request);
}
