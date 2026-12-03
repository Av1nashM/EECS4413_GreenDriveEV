package ca.yorku.greendriveev.chat.service;

public class ChatUnavailableException extends RuntimeException {

    public ChatUnavailableException() {
        super("The shopping assistant is currently unavailable.");
    }

    public ChatUnavailableException(Throwable cause) {
        super("The shopping assistant is currently unavailable.", cause);
    }
}