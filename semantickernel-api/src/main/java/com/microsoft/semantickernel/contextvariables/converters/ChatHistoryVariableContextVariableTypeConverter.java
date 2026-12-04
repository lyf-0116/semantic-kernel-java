// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.contextvariables.converters;

import static com.microsoft.semantickernel.contextvariables.ContextVariableTypes.convert;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.semantickernel.contextvariables.ContextVariableTypeConverter;
import com.microsoft.semantickernel.contextvariables.ContextVariableTypes;
import com.microsoft.semantickernel.contents.FunctionCallContent;
import com.microsoft.semantickernel.exceptions.SKException;
import com.microsoft.semantickernel.semanticfunctions.KernelArguments;
import com.microsoft.semantickernel.services.chatcompletion.ChatHistory;
import com.microsoft.semantickernel.services.chatcompletion.ChatMessageContent;
import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

/**
 * A {@link ContextVariableTypeConverter} for
 * {@code com.microsoft.semantickernel.chathistory.ChatHistory} variables. Use
 * {@code ContextVariableTypes.getGlobalVariableTypeForClass(ChatHistory.class)} to get an instance
 * of this class.
 *
 * @see ContextVariableTypes#getGlobalVariableTypeForClass(Class)
 */
public class ChatHistoryVariableContextVariableTypeConverter extends
    ContextVariableTypeConverter<ChatHistory> {

    /**
     * Initializes a new instance of the {@link ChatHistoryVariableContextVariableTypeConverter}
     * class.
     */
    public ChatHistoryVariableContextVariableTypeConverter() {
        super(
            ChatHistory.class,
            s -> convert(s, ChatHistory.class),
            ChatHistoryVariableContextVariableTypeConverter::toXmlString,
            x -> {
                throw new UnsupportedOperationException(
                    "ChatHistoryVariableConverter does not support fromPromptString");
            });
    }

    /*
     * Converts a {@link ChatHistory} to an XML string.
     */
    private static String toXmlString(ChatHistory chatHistory) {
        String messages = chatHistory
            .getMessages()
            .stream()
            .map(ChatHistoryVariableContextVariableTypeConverter::toMessageXml)
            .collect(Collectors.joining("\n"));

        return String.format("<messages>%n%s%n</messages>", messages);
    }

    private static String toMessageXml(ChatMessageContent<?> message) {
        StringBuilder xml = new StringBuilder();
        xml.append("<message role=\"")
            .append(escapeXmlString(message.getAuthorRole().toString()))
            .append('"');

        if (message.getAuthorRole() == AuthorRole.TOOL && message.getMetadata() != null) {
            appendAttribute(xml, "id", message.getMetadata().getId());
        }

        String content = message.getContent();
        boolean hasTextContent = content != null && !content.isEmpty();
        List<FunctionCallContent> functionCalls = FunctionCallContent.getFunctionCalls(message);

        if (functionCalls == null || functionCalls.isEmpty()) {
            if (!hasTextContent) {
                xml.append("/>");
            } else {
                xml.append('>').append(escapeXmlString(content)).append("</message>");
            }
            return xml.toString();
        }

        xml.append('>');
        if (hasTextContent) {
            xml.append(escapeXmlString(content));
        }

        for (FunctionCallContent functionCall : functionCalls) {
            xml.append("<function_call");
            appendAttribute(xml, "id", functionCall.getId());
            appendAttribute(xml, "name", functionCall.getFunctionName());
            appendAttribute(xml, "plugin-name", functionCall.getPluginName());
            appendAttribute(xml, "arguments", toArgumentsJson(functionCall.getArguments()));
            xml.append("/>");
        }

        xml.append("</message>");
        return xml.toString();
    }

    private static void appendAttribute(StringBuilder xml, String name, @Nullable String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        xml.append(' ')
            .append(name)
            .append("=\"")
            .append(escapeXmlString(value))
            .append('"');
    }

    private static String toArgumentsJson(@Nullable KernelArguments arguments) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (arguments != null) {
            arguments.forEach((name, variable) -> values.put(name,
                variable == null ? null : variable.getValue()));
        }

        try {
            return new ObjectMapper().writeValueAsString(values);
        } catch (JsonProcessingException e) {
            throw new SKException("Failed to serialize function call arguments", e);
        }
    }
}
