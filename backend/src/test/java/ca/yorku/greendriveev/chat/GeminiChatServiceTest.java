package ca.yorku.greendriveev.chat;

import ca.yorku.greendriveev.catalog.dto.VehicleSummaryDTO;
import ca.yorku.greendriveev.catalog.service.CatalogQueryService;
import ca.yorku.greendriveev.chat.service.ChatService;
import ca.yorku.greendriveev.chat.service.GeminiChatService;
import ca.yorku.greendriveev.model.AccidentStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GeminiChatServiceTest {
    @Test
    void sendsPreviousTurnsInOrderAndLinksOnlySuppliedListings() {
        var model = mock(ChatModel.class);
        var catalog = mock(CatalogQueryService.class);
        var beans = new DefaultListableBeanFactory();
        beans.registerSingleton("chatModel", model);
        var service = new GeminiChatService(beans.getBeanProvider(ChatModel.class), catalog);
        var leaf = new VehicleSummaryDTO(3L, "Nissan", "Leaf", 2019, 18000, 40000,
                "Hatchback", AccidentStatus.UNKNOWN, null);
        when(catalog.listVehicles(any(), eq("price"), eq("asc"))).thenReturn(List.of(leaf));
        var answer = new AssistantMessage("The Leaf. [[vehicle:3]] [[vehicle:3]] [[vehicle:999]]");
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(answer))));

        var reply = service.answer("How much is it?", List.of(new ChatService.Turn("Which EV?", "The Leaf.")));

        assertEquals("The Leaf.", reply.response());
        assertEquals(List.of(new ChatService.VehicleLink(3L, "2019 Nissan Leaf · Listing #3")), reply.vehicles());
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(prompt.capture());
        var messages = prompt.getValue().getInstructions();
        assertEquals(4, messages.size());
        assertEquals("Which EV?", assertInstanceOf(UserMessage.class, messages.get(1)).getText());
        assertEquals("The Leaf.", assertInstanceOf(AssistantMessage.class, messages.get(2)).getText());
        assertTrue(messages.get(3).getText().contains("CAD 18000.00"));
        assertTrue(messages.get(3).getText().endsWith("How much is it?"));
    }
}
