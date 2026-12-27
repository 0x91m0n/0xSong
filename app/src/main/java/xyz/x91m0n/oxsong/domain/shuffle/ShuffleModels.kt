package xyz.x91m0n.oxsong.domain.shuffle

import kotlinx.serialization.Serializable

@Serializable
enum class ShuffleMode(val titleRu: String, val subtitleRu: String, val tag: String) {
    TRUE_CSPRNG_DECK(
        titleRu = "Без повторов",
        subtitleRu = "Каждый трек сыграет по разу до конца списка",
        tag = "NO_REPEAT"
    ),
    ANTI_CLUMP_FAIR(
        titleRu = "Разные артисты",
        subtitleRu = "Старается не ставить одного исполнителя подряд",
        tag = "BALANCED"
    ),
    FORGOTTEN_GEMS(
        titleRu = "Редко слушаемые",
        subtitleRu = "Чаще ставит треки, которые давно не звучали",
        tag = "FRESH"
    ),
    PURE_MEMORYLESS(
        titleRu = "Случайный",
        subtitleRu = "Полностью случайный выбор на каждом шаге",
        tag = "RANDOM"
    )
}

data class DealtTrack(
    val trackId: Long,
    val reason: String
)

data class DealtDeck(
    val mode: ShuffleMode,
    val seedHex: String,
    val cycleNumber: Int,
    val consecutiveArtistClumps: Int,
    val entries: List<DealtTrack>
)
