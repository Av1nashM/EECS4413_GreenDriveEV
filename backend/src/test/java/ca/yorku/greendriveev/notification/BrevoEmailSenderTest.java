package ca.yorku.greendriveev.notification;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BrevoEmailSenderTest {

    @Test
    void withoutApiKey_isDisabled_andSendDoesNotThrow() {
        BrevoEmailSender sender = new BrevoEmailSender("", "from@example.com", "GreenDriveEV");
        assertFalse(sender.isEnabled());
        assertDoesNotThrow(() -> sender.send("to@example.com", "To", "Subject", "Body"));
    }

    @Test
    void withoutSenderEmail_isDisabled() {
        assertFalse(new BrevoEmailSender("key", "", "GreenDriveEV").isEnabled());
    }

    @Test
    void payload_escapesQuotesAndNewlines() {
        String json = BrevoEmailSender.buildPayload("from@example.com", "Green \"Drive\"",
            "to@example.com", "Jane", "Hi", "Line 1\nLine 2");
        assertTrue(json.contains("\"name\":\"Green \\\"Drive\\\"\""));
        assertTrue(json.contains("\"textContent\":\"Line 1\\nLine 2\""));
        assertTrue(json.contains("\"to\":[{\"email\":\"to@example.com\",\"name\":\"Jane\"}]"));
    }
}
