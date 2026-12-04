package ca.yorku.greendriveev.chat.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public interface ChatService {
    record Turn(@NotBlank @Size(max = 1000) String question,
                @NotBlank @Size(max = 4000) String answer) {}

    record VehicleLink(Long id, String label) {}

    record Reply(String response, List<VehicleLink> vehicles) {}

    Reply answer(String question, List<Turn> history);
}
