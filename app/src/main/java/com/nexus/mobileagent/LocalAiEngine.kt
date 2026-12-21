package com.nexus.mobileagent

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/** Runs the user's local Qwen .litertlm file; no hosted model or API key is used. */
class LocalAiEngine {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    val isReady: Boolean get() = conversation != null

    suspend fun load(modelPath: String, cachePath: String) = withContext(Dispatchers.IO) {
        close()
        val config = EngineConfig(
            modelPath = modelPath,
            backend = Backend.GPU(),
            cacheDir = cachePath
        )
        val newEngine = Engine(config)
        try {
            newEngine.initialize()
            val newConversation = newEngine.createConversation()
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
                if (!chunk.isNullOrEmpty()) withContext(Dispatchers.Main) { onChunk(chunk) }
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
