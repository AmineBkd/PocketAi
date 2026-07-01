package com.example.pocketaichat.inference

import com.example.pocketaichat.data.model.InferenceConfig
import com.example.pocketaichat.data.model.ChatMessage
import com.example.pocketaichat.data.model.MessageRole
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class AndroidLlmEngine : LlmInferenceEngine {

    private var engine: Engine? = null
    private var currentModelPath: String? = null
    private var currentConfig: InferenceConfig = InferenceConfig()
    
    private val activeConversations = mutableMapOf<String, com.google.ai.edge.litertlm.Conversation>()

    override val isModelLoaded: Boolean
        get() = engine != null

    override suspend fun loadModel(modelPath: String, config: InferenceConfig) {
        withContext(Dispatchers.IO) {
            // Unload existing model first
            activeConversations.values.forEach { it.close() }
            activeConversations.clear()
            engine?.close()
            engine = null

            var newEngine: Engine? = null
            try {
                // Try GPU backend first
                val engineConfig = EngineConfig(
                    modelPath = modelPath,
                    backend = com.google.ai.edge.litertlm.Backend.GPU()
                )
                newEngine = Engine(engineConfig)
                newEngine.initialize()
            } catch (e: Exception) {
                // Fallback to CPU backend if GPU compilation fails (e.g. missing OpenCL ops)
                e.printStackTrace()
                val engineConfig = EngineConfig(
                    modelPath = modelPath
                )
                newEngine = Engine(engineConfig)
                newEngine.initialize()
            }
            
            engine = newEngine
            currentModelPath = modelPath
            currentConfig = config
        }
    }

    override fun generateResponse(conversationId: String, messages: List<ChatMessage>): Flow<String> = flow<String> {
        val eng = engine
            ?: throw IllegalStateException("Model not loaded. Call loadModel() first.")

        val samplerConfig = SamplerConfig(
            temperature = currentConfig.temperature.toDouble(),
            topK = currentConfig.topK,
            topP = currentConfig.topP.toDouble()
        )

        val conversationConfig = ConversationConfig(
            samplerConfig = samplerConfig
        )

        var isNewNativeConversation = false
        val conversation = activeConversations.getOrPut(conversationId) {
            isNewNativeConversation = true
            eng.createConversation(conversationConfig)
        }

        val validMessages = messages.filter { 
            !(it.role == com.example.pocketaichat.data.model.MessageRole.AI && 
              (it.isStreaming || it.isError || it.content.isBlank())) 
        }
        
        val promptToSend = if (isNewNativeConversation && validMessages.size > 1) {
            val isGemma4 = currentConfig.architecture.lowercase().contains("gemma4")
            
            val endTurn = if (isGemma4) "<turn|>\n" else "<end_of_turn>\n"
            val startModel = if (isGemma4) "<|turn>model\n" else "<start_of_turn>model\n"
            val startUser = if (isGemma4) "<|turn>user\n" else "<start_of_turn>user\n"
            
            buildString {
                validMessages.forEachIndexed { index, msg ->
                    if (index == 0) {
                        append(msg.content)
                    } else {
                        val rolePrefix = if (msg.role == com.example.pocketaichat.data.model.MessageRole.USER) startUser else startModel
                        append(endTurn)
                        append(rolePrefix)
                        append(msg.content)
                    }
                }
            }
        } else {
            validMessages.lastOrNull()?.content ?: ""
        }

        if (promptToSend.isBlank()) return@flow

        conversation.sendMessageAsync(promptToSend).collect { message ->
            val text = message.contents.contents
                .filterIsInstance<com.google.ai.edge.litertlm.Content.Text>()
                .joinToString("") { it.text }
            if (text.isNotEmpty()) {
                emit(text)
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun generateResponseComplete(conversationId: String, messages: List<ChatMessage>): String {
        val eng = engine
            ?: throw IllegalStateException("Model not loaded. Call loadModel() first.")

        return withContext(Dispatchers.IO) {
            val samplerConfig = SamplerConfig(
                temperature = currentConfig.temperature.toDouble(),
                topK = currentConfig.topK,
                topP = currentConfig.topP.toDouble()
            )

            val conversationConfig = ConversationConfig(
                samplerConfig = samplerConfig
            )

            var isNewNativeConversation = false
            val conversation = activeConversations.getOrPut(conversationId) {
                isNewNativeConversation = true
                eng.createConversation(conversationConfig)
            }

            val validMessages = messages.filter { 
                !(it.role == com.example.pocketaichat.data.model.MessageRole.AI && 
                  (it.isStreaming || it.isError || it.content.isBlank())) 
            }
            
            val promptToSend = if (isNewNativeConversation && validMessages.size > 1) {
                val isGemma4 = currentConfig.architecture.lowercase().contains("gemma4")
                
                val endTurn = if (isGemma4) "<turn|>\n" else "<end_of_turn>\n"
                val startModel = if (isGemma4) "<|turn>model\n" else "<start_of_turn>model\n"
                val startUser = if (isGemma4) "<|turn>user\n" else "<start_of_turn>user\n"
                
                buildString {
                    validMessages.forEachIndexed { index, msg ->
                        if (index == 0) {
                            append(msg.content)
                        } else {
                            val rolePrefix = if (msg.role == com.example.pocketaichat.data.model.MessageRole.USER) startUser else startModel
                            append(endTurn)
                            append(rolePrefix)
                            append(msg.content)
                        }
                    }
                }
            } else {
                validMessages.lastOrNull()?.content ?: ""
            }

            if (promptToSend.isBlank()) return@withContext ""

            val result = StringBuilder()
            conversation.sendMessageAsync(promptToSend).collect { message ->
                val text = message.contents.contents
                    .filterIsInstance<com.google.ai.edge.litertlm.Content.Text>()
                    .joinToString("") { it.text }
                result.append(text)
            }
            result.toString()
        }
    }

    override fun clearHistory(conversationId: String) {
        activeConversations.remove(conversationId)?.close()
    }

    override fun cancelGeneration() {
        activeConversations.values.forEach { it.cancelProcess() }
    }

    override suspend fun unloadModel() {
        withContext(Dispatchers.IO) {
            activeConversations.values.forEach { it.close() }
            activeConversations.clear()
            engine?.close()
            engine = null
            currentModelPath = null
        }
    }
}
