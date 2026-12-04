// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChatXMLPromptParserTest {

    @Test
    void parsesMessageTextAndFunctionCallChildrenSeparately() {
        String prompt = "<messages>"
            + "<message role=\"user\">What is the weather?</message>"
            + "<message role=\"assistant\">"
            + "<function_call id=\"call_1\" name=\"get_weather\" "
            + "plugin-name=\"weather\" arguments=\"{&quot;city&quot;:&quot;Seattle&quot;}\"/>"
            + "</message>"
            + "<message role=\"tool\" id=\"call_1\">Seattle, 18C</message>"
            + "<message role=\"system\"/>"
            + "</messages>";

        RecordingChatPromptVisitor visitor = parse(prompt);

        assertEquals(4, visitor.messages.size());

        ChatPromptMessage userMessage = visitor.messages.get(0);
        assertEquals("user", userMessage.getRole().toString());
        assertEquals("What is the weather?", userMessage.getContent());

        ChatPromptMessage assistantMessage = visitor.messages.get(1);
        assertEquals("assistant", assistantMessage.getRole().toString());
        assertEquals("", assistantMessage.getContent());
        assertEquals(1, assistantMessage.getFunctionCalls().size());

        ChatPromptFunctionCall functionCall = assistantMessage.getFunctionCalls().get(0);
        assertEquals("call_1", functionCall.getId());
        assertEquals("get_weather", functionCall.getName());
        assertEquals("weather", functionCall.getPluginName());
        assertEquals("{\"city\":\"Seattle\"}", functionCall.getArguments());

        ChatPromptMessage toolMessage = visitor.messages.get(2);
        assertEquals("tool", toolMessage.getRole().toString());
        assertEquals("call_1", toolMessage.getToolCallId());
        assertEquals("Seattle, 18C", toolMessage.getContent());

        ChatPromptMessage emptySystemMessage = visitor.messages.get(3);
        assertEquals("system", emptySystemMessage.getRole().toString());
        assertEquals("", emptySystemMessage.getContent());
        assertNull(emptySystemMessage.getToolCallId());
    }

    @Test
    void parsesArgumentsAsCallElementTextWithoutMergingIntoContent() {
        String prompt = "<message role=\"assistant\">"
            + "<function_call id=\"call_2\" name=\"get_time\">"
            + "{\"timezone\":\"UTC\"}"
            + "</function_call>"
            + "</message>";

        RecordingChatPromptVisitor visitor = parse(prompt);

        assertEquals(1, visitor.messages.size());
        ChatPromptMessage assistantMessage = visitor.messages.get(0);
        assertEquals("", assistantMessage.getContent());
        assertEquals(1, assistantMessage.getFunctionCalls().size());
        assertEquals("{\"timezone\":\"UTC\"}",
            assistantMessage.getFunctionCalls().get(0).getArguments());
    }

    @Test
    void parsesLegacyCallAttributesOnMessage() {
        String prompt = "<message role=\"assistant\" id=\"call_legacy\" "
            + "name=\"legacy_function\" plugin-name=\"plugin\" "
            + "arguments=\"{&quot;value&quot;:1}\"/>";

        RecordingChatPromptVisitor visitor = parse(prompt);

        assertEquals(1, visitor.messages.size());
        ChatPromptMessage message = visitor.messages.get(0);
        assertEquals(1, message.getFunctionCalls().size());
        ChatPromptFunctionCall call = message.getFunctionCalls().get(0);
        assertEquals("call_legacy", call.getId());
        assertEquals("legacy_function", call.getName());
        assertEquals("plugin", call.getPluginName());
        assertEquals("{\"value\":1}", call.getArguments());
    }

    @Test
    void unknownRoleFallsBackToRawPromptInsteadOfEnteringVisitor() {
        String prompt = "<message role=\"wizard\">hello</message>";
        RecordingChatPromptVisitor initialVisitor = new RecordingChatPromptVisitor();

        RecordingChatPromptVisitor result = parse(prompt, initialVisitor);

        assertSame(initialVisitor, result);
        assertEquals(prompt, result.rawPrompt);
        assertTrue(result.messages.isEmpty());
    }

    @Test
    void toolMessageWithoutIdFallsBackToRawPrompt() {
        String prompt = "<messages><message role=\"tool\">result</message></messages>";
        RecordingChatPromptVisitor initialVisitor = new RecordingChatPromptVisitor();

        RecordingChatPromptVisitor result = parse(prompt, initialVisitor);

        assertSame(initialVisitor, result);
        assertEquals(prompt, result.rawPrompt);
        assertTrue(result.messages.isEmpty());
    }

    private static RecordingChatPromptVisitor parse(String prompt) {
        return parse(prompt, new RecordingChatPromptVisitor());
    }

    private static RecordingChatPromptVisitor parse(
        String prompt,
        RecordingChatPromptVisitor visitor) {
        return (RecordingChatPromptVisitor) ChatXMLPromptParser.parse(prompt, visitor);
    }
}
