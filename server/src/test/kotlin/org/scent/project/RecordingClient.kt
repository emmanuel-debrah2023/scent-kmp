package org.scent.project

import ai.koog.agents.core.tools.ToolDescriptor
import ai.koog.prompt.Prompt
import ai.koog.prompt.dsl.ModerationResult
import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.message.LLMChoice
import ai.koog.prompt.message.Message

/** Passes calls through to [inner] and keeps each reply's text, so an eval can look at rejected ones. */
internal class RecordingClient(
    private val inner: LLMClient,
) : LLMClient() {
    val replies = mutableListOf<String>()

    override suspend fun execute(
        prompt: Prompt,
        model: LLModel,
        tools: List<ToolDescriptor>,
    ): Message.Assistant = inner.execute(prompt, model, tools).also { replies += it.textContent() }

    override suspend fun executeMultipleChoices(
        prompt: Prompt,
        model: LLModel,
        tools: List<ToolDescriptor>,
    ): LLMChoice = inner.executeMultipleChoices(prompt, model, tools)

    override suspend fun moderate(
        prompt: Prompt,
        model: LLModel,
    ): ModerationResult = inner.moderate(prompt, model)

    override fun llmProvider(): LLMProvider = inner.llmProvider()

    override fun close() = inner.close()
}
