package ca.yorku.greendriveev.recommendation.controller;

import ca.yorku.greendriveev.recommendation.dto.RecommendationRequest;
import ca.yorku.greendriveev.recommendation.dto.VehicleMatchDTO;
import ca.yorku.greendriveev.recommendation.service.RecommendationService;
import ca.yorku.greendriveev.recommendation.service.RecommendationExplanationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recommendations")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final RecommendationExplanationService explanationService;

    public RecommendationController(
            RecommendationService recommendationService,
            RecommendationExplanationService explanationService) {
        this.recommendationService = recommendationService;
        this.explanationService = explanationService;
    }

    @PostMapping
    public List<VehicleMatchDTO> recommend(
            @Valid @RequestBody RecommendationRequest request) {
        return recommendationService.recommend(request);
    }

    public record ExplainedRecommendations(
        List<VehicleMatchDTO> matches,
        String explanation
) {}

    @PostMapping(params = "explain=true")
    public ExplainedRecommendations recommendWithExplanation(
            @Valid @RequestBody RecommendationRequest request) {

        List<VehicleMatchDTO> matches = recommendationService.recommend(request);

        String explanation = matches.isEmpty()
                ? null
                : explanationService.explain(request, matches.getFirst());

        return new ExplainedRecommendations(matches, explanation);
    }
}