// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.aiservices.openai.chatcompletion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.azure.ai.openai.models.ChatCompletionsFunctionToolCall;
import com.azure.ai.openai.models.ChatRequestAssistantMessage;
import com.azure.ai.openai.models.ChatRequestMessage;
import com.azure.ai.openai.models.ChatRequestToolMessage;
import com.microsoft.semantickernel.contextvariables.converters.ChatHistoryVariableContextVariableTypeConverter;
import com.microsoft.semantickernel.contents.FunctionCallContent;
import com.microsoft.semantickernel.orchestration.FunctionResultMetadata;
import com.microsoft.semantickernel.semanticfunctions.KernelArguments;
import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import com.microsoft.semantickernel.services.chatcompletion.ChatHistory;
import com.microsoft.semantickernel.services.chatcompletion.ChatMessageContent;
import com.microsoft.semantickernel.services.chatcompletion.message.ChatMessageContentType;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class OpenAiChatHistoryXmlRoundTripTest {

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void converterOutputRoundTripsThroughOpenAiParser() {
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
                FunctionResultMetadata.build("call_1"));

        String xml = new ChatHistoryVariableContextVariableTypeConverter()
            .toPromptString(null, chatHistory);

        ParsedPrompt parsedPrompt = OpenAiXMLPromptParser.parse(xml);
        List<ChatRequestMessage> messages = parsedPrompt.getChatRequestMessages();

        assertEquals(3, messages.size());

        ChatRequestAssistantMessage parsedAssistant =
            assertInstanceOf(ChatRequestAssistantMessage.class, messages.get(1));
        ChatCompletionsFunctionToolCall toolCall = assertInstanceOf(
            ChatCompletionsFunctionToolCall.class,
            parsedAssistant.getToolCalls().get(0));

        assertEquals("call_1", toolCall.getId());
        assertEquals("weather-get_weather", toolCall.getFunction().getName());
        assertEquals("{\"city\":\"Seattle\"}", toolCall.getFunction().getArguments());

        ChatRequestToolMessage parsedTool =
            assertInstanceOf(ChatRequestToolMessage.class, messages.get(2));
        assertEquals("call_1", parsedTool.getToolCallId());
        assertEquals("Seattle, 18C", BinaryDataUtils.toString(parsedTool.getContent()));
    }
}
