package com.noinstause.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockRulesTest {

    // Tela principal: barra superior [0..200], stories [200..500], feed [0..2400] e abas [0..648] x [2250..2400]
    private fun home(homeSelected: Boolean = true, stories: Boolean = true) = Screen(
        tabBar = Box(0, 2250, 1080, 2400),
        tabs = listOf(Box(0, 2250, 216, 2400), Box(216, 2250, 432, 2400), Box(432, 2250, 648, 2400)),
        searchTab = Box(216, 2250, 432, 2400),
        reelsTab = Box(432, 2250, 648, 2400),
        homeSelected = homeSelected,
        topBar = Box(0, 0, 1080, 200),
        storiesTray = Box(0, 200, 1080, 500).takeIf { stories },
        feedList = Box(0, 0, 1080, 2400),
    )

    @Test
    fun `botoes de Pesquisa e Reels somem da barra`() {
        assertEquals(
            listOf(
                Block("tab_search", Box(216, 2250, 432, 2400), kind = BlockKind.BUTTON),
                Block("tab_reels", Box(432, 2250, 648, 2400), kind = BlockKind.BUTTON),
            ),
            BlockRules.compute(home(homeSelected = false)),
        )
    }

    @Test
    fun `na Home o feed fica oculto logo abaixo dos stories`() {
        assertEquals(Block("feed", Box(0, 500, 1080, 2250), "Feed oculto"), BlockRules.compute(home()).single { it.key == "feed" })
    }

    @Test
    fun `sem stories na tela o feed fica oculto abaixo da barra superior`() {
        assertEquals(
            Block("feed", Box(0, 200, 1080, 2250), "Feed oculto"),
            BlockRules.compute(home(stories = false)).single { it.key == "feed" },
        )
    }

    @Test
    fun `fora da tela principal nada e coberto`() {
        assertTrue(BlockRules.compute(Screen(feedList = Box(0, 0, 1080, 2400))).isEmpty())
    }

    @Test
    fun `reel que nao e o enviado na conversa fica coberto`() {
        val viewer = Box(0, 98, 1080, 2143)
        assertEquals(listOf(Block("reel", viewer)), BlockRules.compute(Screen(reelViewer = viewer)))
        assertTrue(BlockRules.compute(Screen(reelViewer = viewer, fromDm = true)).isEmpty())
    }

    @Test
    fun `feed oculto contorna a pilula da barra de abas`() {
        val pill = Box(-10, 2240, 658, 2410)
        assertEquals(
            listOf(
                Block("feed", Box(0, 500, 1080, 2240), "Feed oculto"),
                // Pílula = abas + 10px de folga; os pedaços vão até as abas
                Block("feed_r", Box(648, 2240, 1080, 2400), pill = pill),
                Block("feed_t", Box(0, 2240, 648, 2250), pill = pill),
                Block("feed_tl", Box(0, 2250, 20, 2270), pill = pill),
                Block("feed_tr", Box(628, 2250, 648, 2270), pill = pill),
                Block("feed_bl", Box(0, 2380, 20, 2400), pill = pill),
                Block("feed_br", Box(628, 2380, 648, 2400), pill = pill),
            ),
            BlockRules.compute(home(), pillPadX = 10, pillPadY = 10).filter { it.key.startsWith("feed") },
        )
    }
}
