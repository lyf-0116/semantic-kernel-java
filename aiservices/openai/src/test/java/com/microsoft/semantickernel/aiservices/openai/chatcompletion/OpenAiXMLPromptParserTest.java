// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.aiservices.openai.chatcompletion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.azure.ai.openai.models.ChatCompletionsFunctionToolCall;
import com.azure.ai.openai.models.ChatRequestAssistantMessage;
import com.azure.ai.openai.models.ChatRequestMessage;
import com.azure.ai.openai.models.ChatRequestToolMessage;
import com.azure.ai.openai.models.ChatRequestUserMessage;
import java.util.List;
import org.junit.jupiter.api.Test;

class OpenAiXMLPromptParserTest {

    @Test
    void parsesToolCallHistoryIntoOpenAiMessages() {
        String prompt = "<messages>"
            + "<message role=\"user\">What is the weather in Seattle?</message>"
            + "<message role=\"assistant\">"
            + "<function_call id=\"call_1\" name=\"get_weather\" plugin-name=\"weather\" "
            + "arguments=\"{&quot;city&quot;:&quot;Seattle&quot;}\"/>"
            + "</message>"
            + "<message role=\"tool\" id=\"call_1\">Seattle, 18C</message>"
            + "</messages>";

        ParsedPrompt parsedPrompt = OpenAiXMLPromptParser.parse(prompt);
        List<ChatRequestMessage> messages = parsedPrompt.getChatRequestMessages();

        assertEquals(3, messages.size());
        assertInstanceOf(ChatRequestUserMessage.class, messages.get(0));
        assertEquals("What is the weather in Seattle?",
            BinaryDataUtils.toString(((ChatRequestUserMessage) messages.get(0)).getContent()));

        ChatRequestAssistantMessage assistantMessage =
            assertInstanceOf(ChatRequestAssistantMessage.class, messages.get(1));
        assertNotNull(assistantMessage.getToolCalls());
        assertEquals(1, assistantMessage.getToolCalls().size());

        ChatCompletionsFunctionToolCall toolCall = assertInstanceOf(
            ChatCompletionsFunctionToolCall.class,
            assistantMessage.getToolCalls().get(0));
        assertEquals("call_1", toolCall.getId());
        assertEquals("weather-get_weather", toolCall.getFunction().getName());
        assertEquals("{\"city\":\"Seattle\"}", toolCall.getFunction().getArguments());

        ChatRequestToolMessage toolMessage =
            assertInstanceOf(ChatRequestToolMessage.class, messages.get(2));
        assertEquals("call_1", toolMessage.getToolCallId());
        assertEquals("Seattle, 18C", BinaryDataUtils.toString(toolMessage.getContent()));
    }

    @Test
    void missingToolCallIdDoesNotProduceUntrackedToolMessage() {
        ParsedPrompt parsedPrompt = OpenAiXMLPromptParser.parse(
            "<messages><message role=\"tool\">result</message></messages>");

        List<ChatRequestMessage> messages = parsedPrompt.getChatRequestMessages();
        assertEquals(1, messages.size());
        assertInstanceOf(ChatRequestUserMessage.class, messages.get(0));
        assertTrue(BinaryDataUtils.toString(
            ((ChatRequestUserMessage) messages.get(0)).getContent())
            .contains("<message role=\"tool\">result</message>"));
    }
}
