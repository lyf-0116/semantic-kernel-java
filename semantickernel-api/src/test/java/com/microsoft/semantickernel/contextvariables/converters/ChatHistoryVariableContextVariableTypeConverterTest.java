// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.contextvariables.converters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.semantickernel.contents.FunctionCallContent;
import com.microsoft.semantickernel.implementation.chatcompletion.ChatPromptMessage;
import com.microsoft.semantickernel.implementation.chatcompletion.ChatPromptFunctionCall;
import com.microsoft.semantickernel.implementation.chatcompletion.ChatXMLPromptParser;
import com.microsoft.semantickernel.implementation.chatcompletion.RecordingChatPromptVisitor;
import com.microsoft.semantickernel.orchestration.FunctionResultMetadata;
import com.microsoft.semantickernel.semanticfunctions.KernelArguments;
import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import com.microsoft.semantickernel.services.chatcompletion.ChatHistory;
import com.microsoft.semantickernel.services.chatcompletion.ChatMessageContent;
import com.microsoft.semantickernel.services.chatcompletion.message.ChatMessageContentType;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class ChatHistoryVariableContextVariableTypeConverterTest {

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void serializesToolCallTriplesAndRoundTripsThroughXmlParser() {
        FunctionCallContent functionCall = new FunctionCallContent(
            "get_weather",
            "weather",
            "call_1",
            KernelArguments.builder()
                .withVariable("city", "Seattle")
                .build());

        ChatMessageContent assistantMessage = new ChatMessageContent(
            AuthorRole.ASSISTANT,
            Collections.singletonList(functionCall),
            null,
            null,
            StandardCharsets.UTF_8,
            null,
            ChatMessageContentType.TEXT);

        ChatHistory chatHistory = new ChatHistory()
            .addUserMessage("What is the weather in Seattle?")
            .addMessage(assistantMessage)
            .addMessage(AuthorRole.TOOL, "Seattle, 18C", StandardCharsets.UTF_8,
                FunctionResultMetadata.build("call_1"))
            .addMessage(new ChatMessageContent<>(AuthorRole.SYSTEM, (String) null));

        String xml = new ChatHistoryVariableContextVariableTypeConverter()
            .toPromptString(null, chatHistory);

        assertTrue(xml.contains("<message role=\"user\">What is the weather in Seattle?</message>"),
            xml);
        assertTrue(xml.contains(
            "<function_call id=\"call_1\" name=\"get_weather\" plugin-name=\"weather\" "
                + "arguments=\"{&quot;city&quot;:&quot;Seattle&quot;}\"/>"),
            xml);
        assertTrue(xml.contains("<message role=\"tool\" id=\"call_1\">Seattle, 18C</message>"),
            xml);
        assertTrue(xml.contains("<message role=\"system\"/>"), xml);
        assertFalse(xml.contains(">null</message>"), xml);

        RecordingChatPromptVisitor visitor = (RecordingChatPromptVisitor) ChatXMLPromptParser.parse(
            xml,
            new RecordingChatPromptVisitor());

        assertEquals(4, visitor.messages.size());

        ChatPromptMessage parsedAssistant = visitor.messages.get(1);
        assertEquals(AuthorRole.ASSISTANT, parsedAssistant.getRole());
        assertEquals("", parsedAssistant.getContent());
        assertEquals(1, parsedAssistant.getFunctionCalls().size());

        ChatPromptFunctionCall parsedCall = parsedAssistant.getFunctionCalls().get(0);
        assertEquals("call_1", parsedCall.getId());
        assertEquals("get_weather", parsedCall.getName());
        assertEquals("weather", parsedCall.getPluginName());
        assertEquals("{\"city\":\"Seattle\"}", parsedCall.getArguments());

        ChatPromptMessage parsedTool = visitor.messages.get(2);
        assertEquals(AuthorRole.TOOL, parsedTool.getRole());
        assertEquals("call_1", parsedTool.getToolCallId());
        assertEquals("Seattle, 18C", parsedTool.getContent());

        assertNotNull(visitor.messages.get(3));
        assertEquals(AuthorRole.SYSTEM, visitor.messages.get(3).getRole());
        assertEquals("", visitor.messages.get(3).getContent());
    }
}
