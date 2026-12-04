// Copyright (c) Microsoft. All rights reserved.
package com.microsoft.semantickernel.implementation.chatcompletion;

import javax.annotation.Nullable;

/**
 * A function call parsed from a chat message XML element.
 */
public final class ChatPromptFunctionCall {

    @Nullable
    private final String id;
    private final String name;
    @Nullable
    private final String pluginName;
    @Nullable
    private final String arguments;

    /**
     * Creates a new parsed function call.
     *
     * @param id         The tool call id.
     * @param name       The function name.
     * @param pluginName The plugin name, if any.
     * @param arguments  The JSON encoded function arguments.
     */
    public ChatPromptFunctionCall(
        @Nullable String id,
        String name,
        @Nullable String pluginName,
        @Nullable String arguments) {
        this.id = id;
        this.name = name;
        this.pluginName = pluginName;
        this.arguments = arguments;
    }

    /**
     * Gets the tool call id.
     *
     * @return The tool call id, or {@code null} if it was not present.
     */
    @Nullable
    public String getId() {
        return id;
    }

    /**
     * Gets the function name.
     *
     * @return The function name.
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the plugin name.
     *
     * @return The plugin name, or {@code null} if the function is not in a plugin.
     */
    @Nullable
    public String getPluginName() {
        return pluginName;
    }

    /**
     * Gets the JSON encoded function arguments.
     *
     * @return The arguments JSON, or {@code null} if no arguments were present.
     */
    @Nullable
    public String getArguments() {
        return arguments;
    }
}
