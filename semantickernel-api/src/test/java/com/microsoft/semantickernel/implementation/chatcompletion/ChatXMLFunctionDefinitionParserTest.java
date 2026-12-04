// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChatXMLFunctionDefinitionParserTest {

    @Test
    void parsesFunctionDefinitionsAlongsideMessages() {
        String closingFunction = "</" + "function>";
        String prompt = "<function pluginName=\"weather\" name=\"get_weather\" "
            + "description=\"Gets the weather\">"
            + "<parameter name=\"city\" description=\"City\" type=\"string\" isRequired=\"true\"/>"
            + closingFunction
            + "<message role=\"user\">weather?</message>";

        RecordingChatPromptVisitor visitor = (RecordingChatPromptVisitor)
            ChatXMLPromptParser.parse(prompt, new RecordingChatPromptVisitor());

        assertEquals(1, visitor.messages.size());
        assertEquals(1, visitor.functions.size());
        assertEquals("weather-get_weather", visitor.functions.get(0).name);
        assertNotNull(visitor.functions.get(0).parameters);
        assertTrue(visitor.functions.get(0).parameters.toString().contains("city"));
    }
}
