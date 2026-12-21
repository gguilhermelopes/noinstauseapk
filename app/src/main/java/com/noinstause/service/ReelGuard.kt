package com.noinstause.service

/**
 * Reels só pelas mensagens, e só o reel enviado.
 * O player do reel enviado mostra quem enviou e quando ([Selectors.dmReel]).
 * Ao deslizar para outro reel, ou num player aberto de qualquer outro lugar, isso não aparece.
 * Antes de voltar, espera a situação durar [confirmMs] (com o player coberto): ao abrir pela conversa, o player
 * pode aparecer um instante antes desses elementos.
 */
class ReelGuard(
    private val confirmMs: Long = CONFIRM_MS,
    private val cooldownMs: Long = 1_000,
) {
    enum class Action { NONE, WAIT, BACK }

    private var blockedSince: Long? = null
    private var backAt: Long? = null

    fun onFrame(now: Long, inViewer: Boolean, fromDm: Boolean): Action {
        if (!inViewer || fromDm) {
            blockedSince = null
            return Action.NONE
        }
        val since = blockedSince ?: now.also { blockedSince = it }
        if (now - since < confirmMs) return Action.WAIT
        // Não repete BACK enquanto o Instagram ainda está saindo do player
        if (backAt?.let { now - it < cooldownMs } == true) return Action.NONE
        backAt = now
        return Action.BACK
    }

    companion object {
        const val CONFIRM_MS = 300L
    }
}
