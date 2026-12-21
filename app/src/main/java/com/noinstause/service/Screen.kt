package com.noinstause.service

import kotlin.math.max
import kotlin.math.min

/** Retângulo próprio (em vez de android.graphics.Rect) para a lógica rodar em teste JVM puro. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
    val isEmpty get() = width <= 0 || height <= 0

    fun intersect(other: Box) =
        Box(max(left, other.left), max(top, other.top), min(right, other.right), min(bottom, other.bottom))

    fun clipTop(limit: Int) = copy(top = max(top, limit))

    fun clipBottom(limit: Int) = copy(bottom = min(bottom, limit))
}

/**
 * O que importa da tela atual do Instagram (só elementos visíveis).
 * [tabBar] e as abas só existem na tela principal; fora dela ficam nulos/vazios.
 */
data class Screen(
    val tabBar: Box? = null,
    val tabs: List<Box> = emptyList(),
    val searchTab: Box? = null,
    val reelsTab: Box? = null,
    val homeSelected: Boolean = false,
    val topBar: Box? = null,
    val storiesTray: Box? = null,
    val feedList: Box? = null,
    val reelViewer: Box? = null,
    val fromDm: Boolean = false,
)
