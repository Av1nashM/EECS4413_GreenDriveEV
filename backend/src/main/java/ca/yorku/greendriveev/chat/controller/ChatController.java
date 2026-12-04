package ca.yorku.greendriveev.chat.controller;

import ca.yorku.greendriveev.chat.service.ChatService;
import ca.yorku.greendriveev.chat.service.ChatService.Turn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/chat")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    public record ChatRequest(
            @NotBlank @Size(max = 1000) String message,
            @Size(max = 8) List<@NotNull @Valid Turn> history
    ) {}

    @PostMapping
    public ChatService.Reply ask(@Valid @RequestBody ChatRequest request) {
        return chatService.answer(request.message().trim(),
                request.history() == null ? List.of() : request.history());
    }
}
