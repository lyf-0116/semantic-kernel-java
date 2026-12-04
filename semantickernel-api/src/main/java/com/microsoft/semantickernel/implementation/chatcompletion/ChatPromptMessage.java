// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * A chat message parsed from XML prompt markup.
 */
public final class ChatPromptMessage {

    private final AuthorRole role;
    private final String content;
    @Nullable
    private final String toolCallId;
    private final List<ChatPromptFunctionCall> functionCalls;

    /**
     * Creates a new parsed chat message.
     *
     * @param role          The validated author role.
     * @param content       The text content, never {@code null}.
     * @param toolCallId    The id of the tool call produced by a {@link AuthorRole#TOOL} message.
     * @param functionCalls The function calls carried by an assistant message.
     */
    public ChatPromptMessage(
        AuthorRole role,
        String content,
        @Nullable String toolCallId,
        @Nullable List<ChatPromptFunctionCall> functionCalls) {
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.content = content == null ? "" : content;
        this.toolCallId = toolCallId;
        this.functionCalls = functionCalls == null
            ? Collections.emptyList()
            : Collections.unmodifiableList(new ArrayList<>(functionCalls));
    }

    /**
     * Gets the author role.
     *
     * @return The author role.
     */
    public AuthorRole getRole() {
        return role;
    }

    /**
     * Gets the text content.
     *
     * @return The text content, possibly empty.
     */
    public String getContent() {
        return content;
    }

    /**
     * Gets the tool call id for a tool result message.
     *
     * @return The tool call id, or {@code null} for non-tool messages.
     */
    @Nullable
    public String getToolCallId() {
        return toolCallId;
    }

    /**
     * Gets the function calls in an assistant message.
     *
     * @return An unmodifiable list of function calls.
     */
    public List<ChatPromptFunctionCall> getFunctionCalls() {
        return functionCalls;
    }
}
