package com.noinstause.service

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ids dos elementos do Instagram ("feed_tab" ou completo, como "android:id/list"). */
@Serializable
data class Selectors(
    val tabBar: List<String> = emptyList(),
    val topBar: List<String> = emptyList(),
    val homeTab: List<String> = emptyList(),
    val searchTab: List<String> = emptyList(),
    val reelsTab: List<String> = emptyList(),
    val tabIcon: List<String> = emptyList(),
    val storiesTray: List<String> = emptyList(),
    val feedList: List<String> = emptyList(),
    val reelViewer: List<String> = emptyList(),
    // Só existe no player do reel enviado na conversa: o cabeçalho com quem enviou e quando.
    // ("Responder a …" não serve: aparece também em reels de um perfil aberto pela conversa)
    val dmReel: List<String> = emptyList(),
    // Descrições (não ids) do botão de som de um vídeo do feed quando o som está ligado
    val feedSoundOn: List<String> = emptyList(),
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun load(context: Context): Selectors =
            context.assets.open("selectors.json").bufferedReader().use { json.decodeFromString(it.readText()) }
    }
}
