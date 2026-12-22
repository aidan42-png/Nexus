package com.nexus.mobileagent

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.tool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/** Runs the user's local Qwen .litertlm file; no hosted model or API key is used. */
class LocalAiEngine(private val phoneTools: NexusPhoneTools) {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    val isReady: Boolean get() = conversation != null

    suspend fun load(modelPath: String, cachePath: String) = withContext(Dispatchers.IO) {
        close()
        val config = EngineConfig(
            modelPath = modelPath,
            backend = Backend.CPU(),
            cacheDir = cachePath
        )
        val newEngine = Engine(config)
        try {
            newEngine.initialize()
            val instructions = """
                You are OPTIMUS, a capable Android phone assistant running locally as Qwen3.5-4B.
                Infer the user's intended action from natural language, typos, speech-recognition spacing, and common app-name variants (for example, 'Chat GPT' means the installed 'ChatGPT' app). Do not require exact wording. Use the provided phone tools when the user asks you to inspect or operate the phone.
                Read the screen before interacting when needed, take one safe step at a time, and verify the result by reading the screen again. If an app name is approximate, resolve it against installed app names rather than rejecting it.
                Never claim an action succeeded unless its tool confirms it.
                Never make purchases, payments, transfers, send messages, delete data, change security/account settings, or grant permissions.
                If a requested action is consequential or sensitive, explain the steps and ask the user to do it themselves.
            """.trimIndent()
            val conversationConfig = ConversationConfig(
                systemInstruction = Contents.of(instructions),
                tools = listOf(tool(phoneTools))
            )
            val newConversation = newEngine.createConversation(conversationConfig)
            engine = newEngine
            conversation = newConversation
        } catch (error: Throwable) {
            newEngine.close()
            throw error
        }
    }

    suspend fun ask(prompt: String, onChunk: (String) -> Unit) {
        val active = conversation ?: error("Load a Qwen .litertlm model first.")
        withContext(Dispatchers.IO) {
            active.sendMessageAsync(prompt).collect { message ->
                val chunk = message.toString()
                if (chunk.isNotEmpty()) withContext(Dispatchers.Main) { onChunk(chunk) }
            }
        }
    }

    fun close() {
        try { conversation?.close() } catch (_: Exception) { }
        conversation = null
        try { engine?.close() } catch (_: Exception) { }
        engine = null
    }
}
