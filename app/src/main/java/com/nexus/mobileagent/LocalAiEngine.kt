package com.nexus.mobileagent

import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/**
 * Owns the optional user-imported LiteRT-LM model.
 * Model files are selected by the device owner and remain in app-private storage.
 */
class LocalAiEngine {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    val isReady: Boolean
        get() = conversation != null

    suspend fun load(modelPath: String) = withContext(Dispatchers.IO) {
        close()
        val newEngine = Engine(EngineConfig(modelPath = modelPath))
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
        val active = conversation ?: error("Import and load a .litertlm model first.")
        withContext(Dispatchers.IO) {
            active.sendMessageAsync(prompt).collect { message ->
                val chunk = message.text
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
