// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import com.azure.core.util.BinaryData;
import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;

public class RecordingChatPromptVisitor implements ChatPromptParseVisitor<RecordingChatPromptVisitor> {

    public final List<ChatPromptMessage> messages = new ArrayList<>();
    public final List<FunctionDefinitionRecord> functions = new ArrayList<>();
    @Nullable
    public String rawPrompt;

    @Override
    public ChatPromptParseVisitor<RecordingChatPromptVisitor> addMessage(String role,
        String content) {
        messages.add(new ChatPromptMessage(
            AuthorRole.valueOf(role.toUpperCase(Locale.ROOT)),
            content,
            null,
            null));
        return this;
    }

    @Override
    public ChatPromptParseVisitor<RecordingChatPromptVisitor> addMessage(ChatPromptMessage message) {
        messages.add(message);
        return this;
    }

    @Override
    public ChatPromptParseVisitor<RecordingChatPromptVisitor> addFunction(
        String name,
        @Nullable String description,
        @Nullable BinaryData parameters) {
        functions.add(new FunctionDefinitionRecord(name, description, parameters));
        return this;
    }

    @Override
    public boolean areMessagesEmpty() {
        return messages.isEmpty();
    }

    @Override
    public ChatPromptParseVisitor<RecordingChatPromptVisitor> fromRawPrompt(String rawPrompt) {
        this.rawPrompt = rawPrompt;
        messages.clear();
        return this;
    }

    @Override
    public RecordingChatPromptVisitor get() {
        return this;
    }

    @Override
    public ChatPromptParseVisitor<RecordingChatPromptVisitor> reset() {
        messages.clear();
        functions.clear();
        rawPrompt = null;
        return this;
    }

    public static final class FunctionDefinitionRecord {
        final String name;
        @Nullable
        final String description;
        @Nullable
        final BinaryData parameters;

        FunctionDefinitionRecord(
            String name,
            @Nullable String description,
            @Nullable BinaryData parameters) {
            this.name = name;
            this.description = description;
            this.parameters = parameters;
        }
    }
}
