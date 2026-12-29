package com.sysscan.repair.advisor

import androidx.lifecycle.ViewModel

/**
 * Guarda a conversa do assistente fora da Activity.
 *
 * Antes a lista de mensagens vivia só no adapter: girar a tela (ou qualquer recriação da
 * Activity) apagava o histórico inteiro da conversa.
 */
class ChatViewModel : ViewModel() {

    val messages: MutableList<ChatMessage> = mutableListOf()

    /** True quando a saudação inicial já foi adicionada (para não duplicar ao recriar). */
    var greetingAdded: Boolean = false
}
