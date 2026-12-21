package com.noinstause.service

enum class BlockKind { CONTENT, BUTTON }

/** [pill]: pílula da barra de abas, desenhada por cima do fundo nos pedaços que a contornam. */
data class Block(
    val key: String,
    val box: Box,
    val label: String? = null,
    val kind: BlockKind = BlockKind.CONTENT,
    val pill: Box? = null,
)

/** Decide o que cobrir na tela atual do Instagram. Função pura: sem Android, testável. */
object BlockRules {

    /**
     * [pillPadX]/[pillPadY]: folga entre os botões e a borda da barra de abas flutuante ("pílula"),
     * em px. O overlay do feed contorna a pílula em vez de parar no topo da barra.
     */
    fun compute(screen: Screen, pillPadX: Int = 0, pillPadY: Int = 0): List<Block> {
        val blocks = mutableListOf<Block>()

        // Reel que não é o enviado na conversa: fica coberto até o serviço voltar da tela
        if (screen.reelViewer != null && !screen.fromDm) blocks += Block("reel", screen.reelViewer)

        if (screen.tabBar != null) {
            // Botões de Pesquisa/Explorar e Reels somem da barra
            screen.searchTab?.let { blocks += Block("tab_search", it, kind = BlockKind.BUTTON) }
            screen.reelsTab?.let { blocks += Block("tab_reels", it, kind = BlockKind.BUTTON) }

            // Home: só os stories. O feed passa por baixo da barra superior, então o overlay começa
            // abaixo dos stories ou, se eles saíram da tela, abaixo da barra
            if (screen.homeSelected && screen.feedList != null) {
                val top = screen.storiesTray?.bottom ?: screen.topBar?.bottom ?: screen.feedList.top
                val tabs = union(screen.tabs)
                val pill = tabs?.let { Box(it.left - pillPadX, it.top - pillPadY, it.right + pillPadX, it.bottom + pillPadY) }
                blocks += aroundPill("feed", screen.feedList.clipTop(top), "Feed oculto", tabs, pill)
            }
        }

        return blocks.filterNot { it.box.isEmpty }
    }

    private fun union(boxes: List<Box>): Box? {
        if (boxes.isEmpty()) return null
        return Box(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom })
    }

    // Divide o retângulo em volta das abas. Os pedaços vão até as abas (não só até a borda da
    // pílula) e redesenham a pílula, senão o conteúdo aparece nos cantos arredondados.
    private fun aroundPill(key: String, box: Box, label: String?, tabs: Box?, pill: Box?): List<Block> {
        if (tabs == null || pill == null || box.bottom <= pill.top) return listOf(Block(key, box, label))
        fun piece(suffix: String, area: Box) = Block("${key}_$suffix", area.intersect(box), pill = pill)
        // A curva da pílula também invade os cantos das abas das pontas
        val c = 2 * (tabs.top - pill.top)
        val corners = if (c <= 0) emptyList() else listOf(
            piece("tl", Box(tabs.left, tabs.top, tabs.left + c, tabs.top + c)),
            piece("tr", Box(tabs.right - c, tabs.top, tabs.right, tabs.top + c)),
            piece("bl", Box(tabs.left, tabs.bottom - c, tabs.left + c, tabs.bottom)),
            piece("br", Box(tabs.right - c, tabs.bottom - c, tabs.right, tabs.bottom)),
        )
        return listOf(
            Block(key, box.clipBottom(pill.top), label),
            piece("l", Box(box.left, pill.top, tabs.left, box.bottom)),
            piece("r", Box(tabs.right, pill.top, box.right, box.bottom)),
            piece("t", Box(tabs.left, pill.top, tabs.right, tabs.top)),
            piece("b", Box(tabs.left, tabs.bottom, tabs.right, box.bottom)),
        ) + corners
    }
}
