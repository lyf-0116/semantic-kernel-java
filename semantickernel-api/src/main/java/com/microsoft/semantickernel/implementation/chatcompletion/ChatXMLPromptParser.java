// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import com.azure.core.util.BinaryData;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.semantickernel.exceptions.SKException;
import com.microsoft.semantickernel.localization.SemanticKernelResources;
import com.microsoft.semantickernel.orchestration.ToolCallBehavior;
import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLEventReader;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.events.Attribute;
import javax.xml.stream.events.StartElement;
import javax.xml.stream.events.XMLEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChatXMLPromptParser {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatXMLPromptParser.class);

    private static XMLInputFactory createXMLInputFactory() {
        XMLInputFactory factory = XMLInputFactory.newInstance();

        trySetProperty(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true);
        trySetProperty(factory, XMLConstants.ACCESS_EXTERNAL_DTD, "");
        trySetProperty(factory, XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);

        return factory;
    }

    private static void trySetProperty(XMLInputFactory factory, String property, Object value) {
        try {
            factory.setProperty(property, value);
        } catch (IllegalArgumentException e) {
            // Property not supported by this XMLInputFactory implementation
            LOGGER.trace("XMLInputFactory property '{}' not supported", property);
        }
    }

    public static <T> ChatPromptParseVisitor<T> parse(
        String rawPrompt,
        ChatPromptParseVisitor<T> chatPromptParseVisitor) {
        List<String> prompts = Arrays.asList(
            rawPrompt,
            "<prompt>" + rawPrompt + "</prompt>");

        for (String prompt : prompts) {
            try {
                chatPromptParseVisitor = getChatRequestMessages(prompt, chatPromptParseVisitor);
                chatPromptParseVisitor = getFunctionDefinitions(prompt, chatPromptParseVisitor);

                if (!chatPromptParseVisitor.areMessagesEmpty()) {
                    return chatPromptParseVisitor;
                }
            } catch (SKException e) {
                //ignore
                chatPromptParseVisitor = chatPromptParseVisitor.reset();
            }
        }

        return chatPromptParseVisitor.fromRawPrompt(rawPrompt);
    }

    private static <T> ChatPromptParseVisitor<T> getChatRequestMessages(String prompt,
        ChatPromptParseVisitor<T> chatPromptParseVisitor) {
        try (InputStream is = new ByteArrayInputStream(prompt.getBytes(StandardCharsets.UTF_8))) {
            XMLInputFactory factory = createXMLInputFactory();
            XMLEventReader reader = factory.createXMLEventReader(is);
            while (reader.hasNext()) {
                XMLEvent event = reader.nextEvent();
                if (event.isStartElement()) {
                    String name = getElementName(event);
                    if (name.equals("message")) {
                        ChatPromptMessage message = readMessage(reader, event.asStartElement());
                        chatPromptParseVisitor = chatPromptParseVisitor.addMessage(message);
                    }
                }
            }
        } catch (IOException | XMLStreamException | IllegalArgumentException e) {
            throw new SKException("Failed to parse messages");
        }
        return chatPromptParseVisitor;
    }

    private static ChatPromptMessage readMessage(
        XMLEventReader reader,
        StartElement messageElement) throws XMLStreamException {
        AuthorRole role = parseAuthorRole(getAttributeValue(messageElement, "role"));
        String messageId = getAttributeValue(messageElement, "id");
        String toolCallId = firstAttribute(messageElement,
            "tool-call-id", "toolCallId", "tool_call_id");
        if (toolCallId.isEmpty()) {
            toolCallId = messageId;
        }
        if (role == AuthorRole.TOOL && toolCallId.isEmpty()) {
            throw new SKException("Tool message is missing a tool call id");
        }

        StringBuilder content = new StringBuilder();
        List<ChatPromptFunctionCall> functionCalls = new ArrayList<>();
        FunctionCallBuilder activeFunctionCall = null;
        int depth = 1;

        while (depth > 0 && reader.hasNext()) {
            XMLEvent event = reader.nextEvent();
            if (event.isCharacters()) {
                String data = event.asCharacters().getData();
                if (activeFunctionCall != null) {
                    activeFunctionCall.arguments.append(data);
                } else {
                    content.append(data);
                }
            } else if (event.isStartElement()) {
                depth++;
                StartElement element = event.asStartElement();
                if (isFunctionCallElement(getElementName(element))) {
                    activeFunctionCall = new FunctionCallBuilder(
                        firstAttribute(element, "id", "call-id", "callId"),
                        firstAttribute(element, "name", "function-name", "functionName"),
                        firstAttribute(element, "plugin-name", "pluginName", "plugin"),
                        firstAttribute(element, "arguments", "args", "call-arguments",
                            "callArguments"));
                }
            } else if (event.isEndElement()) {
                depth--;
                String elementName = getElementName(event);
                if (activeFunctionCall != null && isFunctionCallElement(elementName)) {
                    functionCalls.add(activeFunctionCall.build());
                    activeFunctionCall = null;
                }
            }
        }

        String legacyFunctionName = getAttributeValue(messageElement, "name");
        if (role == AuthorRole.ASSISTANT && !legacyFunctionName.isEmpty()) {
            String legacyArguments = getAttributeValue(messageElement, "arguments");
            functionCalls.add(new ChatPromptFunctionCall(
                emptyToNull(messageId),
                legacyFunctionName,
                emptyToNull(getAttributeValue(messageElement, "plugin-name")),
                legacyArguments.isEmpty() ? null : legacyArguments));
        }

        return new ChatPromptMessage(
            role,
            content.toString(),
            emptyToNull(toolCallId),
            functionCalls);
    }

    private static AuthorRole parseAuthorRole(String role) {
        if (role == null || role.trim().isEmpty()) {
            throw new SKException("Message role is missing");
        }
        try {
            return AuthorRole.valueOf(role.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new SKException("Unknown author role: " + role, e);
        }
    }

    private static boolean isFunctionCallElement(String elementName) {
        return "function_call".equals(elementName)
            || "function-call".equals(elementName)
            || "functionCall".equals(elementName)
            || "tool_call".equals(elementName)
            || "tool-call".equals(elementName)
            || "call".equals(elementName);
    }

    private static String firstAttribute(StartElement element, String... attributeNames) {
        for (String attributeName : attributeNames) {
            String value = getAttributeValue(element, attributeName);
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    @Nullable
    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static final class FunctionCallBuilder {

        private final String id;
        private final String name;
        private final String pluginName;
        private final StringBuilder arguments;

        private FunctionCallBuilder(
            String id,
            String name,
            String pluginName,
            String arguments) {
            this.id = id;
            this.name = name;
            this.pluginName = pluginName;
            this.arguments = new StringBuilder(arguments == null ? "" : arguments);
        }

        private ChatPromptFunctionCall build() {
            if (name == null || name.isEmpty()) {
                throw new SKException("Function call is missing a name");
            }
            return new ChatPromptFunctionCall(
                emptyToNull(id),
                name,
                emptyToNull(pluginName),
                arguments.length() == 0 ? null : arguments.toString());
        }
    }

    private static class FunctionDefinition {

        private final String name;
        private final String description;
        @Nullable
        private BinaryData parameters;

        public FunctionDefinition(String name, String description) {
            this.name = name;
            this.description = description;
            this.parameters = null;
        }

        public void setParameters(BinaryData binaryData) {
            this.parameters = binaryData;
        }
    }

    private static <T> ChatPromptParseVisitor<T> getFunctionDefinitions(String prompt,
        ChatPromptParseVisitor<T> chatPromptParseVisitor) {
        // TODO: XML parsing should be done as a chain of XMLEvent handlers. See previous remark.
        // <function pluginName=\"%s\" name=\"%s\"  description=\"%s\">
        //      <parameter name=\"%s\" description=\"%s\" defaultValue=\"%s\" isRequired=\"%s\" type=\"%s\"/>...
        // </function>

        try (InputStream is = new ByteArrayInputStream(prompt.getBytes(StandardCharsets.UTF_8))) {
            XMLInputFactory factory = createXMLInputFactory();
            XMLEventReader reader = factory.createXMLEventReader(is);
            FunctionDefinition functionDefinition = null;
            Map<String, String> parameters = new HashMap<>();
            List<String> requiredParameters = new ArrayList<>();
            while (reader.hasNext()) {
                XMLEvent event = reader.nextEvent();
                if (event.isStartElement()) {
                    String elementName = getElementName(event);
                    if (elementName.equals("function")) {
                        assert functionDefinition == null;
                        assert parameters.isEmpty();
                        assert requiredParameters.isEmpty();
                        String pluginName = getAttributeValue(event, "pluginName");
                        String name = getAttributeValue(event, "name");
                        String description = getAttributeValue(event, "description");
                        // name has to match '^[a-zA-Z0-9_-]{1,64}$'
                        functionDefinition = new FunctionDefinition(
                            ToolCallBehavior.formFullFunctionName(pluginName, name),
                            description);
                    } else if (elementName.equals("parameter")) {
                        String name = getAttributeValue(event, "name");
                        String type = getAttributeValue(event, "type").toLowerCase(Locale.ROOT);
                        String description = getAttributeValue(event, "description");
                        parameters.put(name,
                            String.format("{\"type\": \"%s\", \"description\": \"%s\"}",
                                "string",
                                description));

                        String isRequired = getAttributeValue(event, "isRequired");
                        if (Boolean.parseBoolean(isRequired)) {
                            requiredParameters.add(name);
                        }
                    }
                } else if (event.isEndElement()) {
                    String elementName = getElementName(event);
                    if (elementName.equals("function")) {
                        // Example JSON Schema:
                        // {
                        //    "type": "function",
                        //    "function": {
                        //        "name": "get_current_weather",
                        //        "description": "Get the current weather in a given location",
                        //        "parameters": {
                        //            "type": "object",
                        //            "properties": {
                        //                "location": {
                        //                    "type": "string",
                        //                    "description": "The city and state, e.g. San Francisco, CA",
                        //                },
                        //               "unit": {"type": "string", "enum": ["celsius", "fahrenheit"]},
                        //            },
                        //            "required": ["location"],
                        //        },
                        //    },
                        //}
                        if (functionDefinition == null) {
                            throw new SKException("Failed to parse function definition");
                        }
                        if (!parameters.isEmpty()) {
                            StringBuilder sb = new StringBuilder(
                                "{\"type\": \"object\", \"properties\": {");
                            parameters.forEach((name, value) -> {
                                // make "param": {"type": "string", "description": "desc"},
                                sb.append(String.format("\"%s\": %s,", name, value));
                            });
                            // strip off trailing comma and close the properties object
                            sb.replace(sb.length() - 1, sb.length(), "}");
                            if (!requiredParameters.isEmpty()) {
                                sb.append(", \"required\": [");
                                requiredParameters.forEach(name -> {
                                    sb.append(String.format("\"%s\",", name));
                                });
                                // strip off trailing comma and close the required array
                                sb.replace(sb.length() - 1, sb.length(), "]");
                            }
                            // close the object
                            sb.append("}");
                            //System.out.println(sb.toString());
                            ObjectMapper objectMapper = new ObjectMapper();
                            JsonNode jsonNode = objectMapper.readTree(sb.toString());
                            BinaryData binaryData = BinaryData.fromObject(jsonNode);
                            functionDefinition.setParameters(binaryData);
                        }
                        chatPromptParseVisitor = chatPromptParseVisitor.addFunction(
                            functionDefinition.name,
                            functionDefinition.description,
                            functionDefinition.parameters);
                        functionDefinition = null;
                        parameters.clear();
                        requiredParameters.clear();
                    }
                }
            }
        } catch (IOException | XMLStreamException | IllegalArgumentException e) {
            throw new SKException(
                SemanticKernelResources.getString("error.parsing.prompt"), e);
        }
        return chatPromptParseVisitor;
    }

    private static String getElementName(XMLEvent xmlEvent) {
        if (xmlEvent.isStartElement()) {
            return xmlEvent.asStartElement().getName().getLocalPart();
        } else if (xmlEvent.isEndElement()) {
            return xmlEvent.asEndElement().getName().getLocalPart();
        }
        // TODO: programmer's error - log at debug
        return "";
    }

    private static String getAttributeValue(XMLEvent xmlEvent, String attributeName) {
        if (xmlEvent.isStartElement()) {
            StartElement element = xmlEvent.asStartElement();
            Attribute attribute = element.getAttributeByName(QName.valueOf(attributeName));
            return attribute != null ? attribute.getValue() : "";
        }
        // TODO: programmer's error - log at debug
        return "";
    }
}
