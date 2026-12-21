package com.noinstause.service

import com.noinstause.service.ReelGuard.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class ReelGuardTest {

    @Test
    fun `reel aberto pela conversa pode ser assistido`() {
        val guard = ReelGuard()
        assertEquals(Action.NONE, guard.onFrame(now = 0, inViewer = true, fromDm = true))
        assertEquals(Action.NONE, guard.onFrame(now = 5_000, inViewer = true, fromDm = true))
    }

    @Test
    fun `reel fora da conversa volta depois de confirmar`() {
        val guard = ReelGuard(confirmMs = 400)
        assertEquals(Action.WAIT, guard.onFrame(now = 0, inViewer = true, fromDm = false))
        assertEquals(Action.WAIT, guard.onFrame(now = 300, inViewer = true, fromDm = false))
        assertEquals(Action.BACK, guard.onFrame(now = 450, inViewer = true, fromDm = false))
        // Cooldown: não repete BACK enquanto o Instagram ainda está saindo do player
        assertEquals(Action.NONE, guard.onFrame(now = 600, inViewer = true, fromDm = false))
    }

    @Test
    fun `instante sem os elementos da conversa ao abrir nao fecha o reel`() {
        val guard = ReelGuard(confirmMs = 400)
        assertEquals(Action.WAIT, guard.onFrame(now = 0, inViewer = true, fromDm = false))
        assertEquals(Action.NONE, guard.onFrame(now = 150, inViewer = true, fromDm = true))
        assertEquals(Action.NONE, guard.onFrame(now = 2_000, inViewer = true, fromDm = true))
    }

    @Test
    fun `fora do player nada acontece`() {
        assertEquals(Action.NONE, ReelGuard().onFrame(now = 0, inViewer = false, fromDm = false))
    }
}
