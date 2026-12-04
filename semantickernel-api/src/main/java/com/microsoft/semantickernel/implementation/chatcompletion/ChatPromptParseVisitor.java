// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import com.azure.core.util.BinaryData;
import javax.annotation.Nullable;

public interface ChatPromptParseVisitor<T> {

    ChatPromptParseVisitor<T> addMessage(String role, String content);

    /**
     * Adds a parsed message that may contain tool call metadata.
     *
     * @param message The parsed message.
     * @return The visitor, possibly a new instance.
     */
    default ChatPromptParseVisitor<T> addMessage(ChatPromptMessage message) {
        return addMessage(message.getRole().toString(), message.getContent());
    }

    ChatPromptParseVisitor<T> addFunction(String name, @Nullable String description,
        @Nullable BinaryData parameters);

    boolean areMessagesEmpty();

    ChatPromptParseVisitor<T> fromRawPrompt(String rawPrompt);

    T get();

    ChatPromptParseVisitor<T> reset();
}
