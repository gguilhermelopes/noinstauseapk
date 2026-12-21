package com.noinstause.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Lê só os elementos usados, buscando por id, e só os que fazem sentido na tela atual. A busca roda
 * dentro do Instagram numa única chamada por id; percorrer a árvore inteira nó a nó levava ~150 ms
 * (picos de quase 1 s). Cada chamada custa ~1 ms, então a geometria das abas, que não muda, fica
 * em cache.
 */
class ScreenReader(private val sel: Selectors) {
    private var cachedBar: Box? = null
    private var cachedTabs: List<Pair<String, Box>> = emptyList()

    fun read(root: AccessibilityNodeInfo): Screen {
        val reelViewer = root.findVisible(sel.reelViewer)
        if (reelViewer != null) {
            return Screen(reelViewer = reelViewer.box(), fromDm = root.findVisible(sel.dmReel) != null)
        }
        // Abas só valem dentro da barra da tela principal: fora dela, "Reels" pode ser a aba de um perfil
        val bar = root.findVisible(sel.tabBar) ?: return Screen()
        val barBox = bar.box()
        if (barBox != cachedBar) {
            cachedBar = barBox
            cachedTabs = (0 until bar.childCount).mapNotNull(bar::getChild)
                .filter { it.isVisibleToUser }
                .map { it.viewIdResourceName.orEmpty().substringAfter(":id/") to it.box() }
                .filterNot { it.second.isEmpty }
        }
        fun tab(ids: List<String>) = cachedTabs.firstOrNull { it.first in ids }?.second
        // O Instagram marca como selecionado o ícone dentro da aba, não a aba
        val selectedIcon = root.findVisibleAll(sel.tabIcon).firstOrNull { it.isSelected }?.box()
        val homeSelected = selectedIcon != null && tab(sel.homeTab)?.contains(selectedIcon) == true
        return Screen(
            tabBar = barBox,
            tabs = cachedTabs.map { it.second },
            searchTab = tab(sel.searchTab),
            reelsTab = tab(sel.reelsTab),
            homeSelected = homeSelected,
            // O resto só interessa na Home
            topBar = if (homeSelected) root.findVisible(sel.topBar)?.box() else null,
            storiesTray = if (homeSelected) root.findVisible(sel.storiesTray)?.box() else null,
            feedList = if (homeSelected) root.findVisible(sel.feedList)?.box() else null,
        )
    }
}

fun AccessibilityNodeInfo.findVisible(ids: List<String>): AccessibilityNodeInfo? = findVisibleAll(ids).firstOrNull()

private fun AccessibilityNodeInfo.findVisibleAll(ids: List<String>): List<AccessibilityNodeInfo> =
    ids.flatMap { id -> findAccessibilityNodeInfosByViewId(if (':' in id) id else "$packageName:id/$id") }
        .filter { it.isVisibleToUser }

private fun AccessibilityNodeInfo.box() = Rect().also(::getBoundsInScreen).let { Box(it.left, it.top, it.right, it.bottom) }

private fun Box.contains(other: Box) =
    other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom
