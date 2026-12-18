package com.seupacote.dynamicisland.characters

import androidx.compose.ui.graphics.Color
import com.seupacote.dynamicisland.data.IslandSettings

/** Espécie do mascote (define o desenho). */
enum class Species { DRAGON, FOX, PHOENIX, EAGLE, SHARK }

/** Animação de chegada de mensagem de cada espécie. */
enum class Signature {
    FIRE,        // dragão: sopra fogo e a notificação aparece no meio das chamas
    POUNCE,      // raposa: dá um bote, cai em cima do ícone e balança o rabo
    PHOENIX,     // fênix: voa em volta da notificação deixando um rastro de fogo
    SWOOP,       // águia: mergulha do céu, pega o ícone com as garras e solta
    SHARK,       // tubarão: mergulha, nada com a barbatana e salta embaixo do ícone
}

/** Mascote fofo. [genre] mostra espécie e cor. */
data class CharacterDef(
    val id: String,
    val name: String,
    val genre: String,
    val species: Species,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val persona: String,
) {
    val signature: Signature
        get() = when (species) {
            Species.DRAGON -> Signature.FIRE
            Species.FOX -> Signature.POUNCE
            Species.PHOENIX -> Signature.PHOENIX
            Species.EAGLE -> Signature.SWOOP
            Species.SHARK -> Signature.SHARK
        }

    /** Altura dos olhos e distância do centro (para sobrancelhas de bravo/surpreso). */
    val eyeY: Float
        get() = when (species) {
            Species.DRAGON -> 0.33f
            Species.FOX -> 0.36f
            Species.PHOENIX -> 0.36f
            Species.EAGLE -> 0.35f
            Species.SHARK -> 0.44f
        }
    val eyeDx: Float
        get() = if (species == Species.SHARK) 0.1f else 0.08f
}

const val CUSTOM_CHARACTER_ID = "custom"

object Characters {
    val all = listOf(
        CharacterDef(
            "dragao_verde", "Brasinha", "Dragão • Verde", Species.DRAGON,
            Color(0xFF66BB6A), Color(0xFFFFF59D), Color(0xFFFFB74D),
            "Você é Brasinha, um dragãozinho verde fofo e animado que às vezes solta faíscas sem querer quando fica feliz."
        ),
        CharacterDef(
            "dragao_rosa", "Pitaia", "Dragão • Rosa", Species.DRAGON,
            Color(0xFFF48FB1), Color(0xFFFCE4EC), Color(0xFFB39DDB),
            "Você é Pitaia, uma dragoazinha rosa doce e curiosa que adora brilhos e chama tudo de 'tesouro'."
        ),
        CharacterDef(
            "raposa_laranja", "Ruiva", "Raposa • Laranja", Species.FOX,
            Color(0xFFFF8A3D), Color(0xFFFFFFFF), Color(0xFF3E2723),
            "Você é Ruiva, uma raposinha esperta e brincalhona que dá pulinhos de alegria e adora ajudar."
        ),
        CharacterDef(
            "raposa_artica", "Neve", "Raposa • Ártica", Species.FOX,
            Color(0xFFE3F2FD), Color(0xFFFFFFFF), Color(0xFF90A4AE),
            "Você é Neve, uma raposa-do-ártico calminha e carinhosa que fala com doçura."
        ),
        CharacterDef(
            "fenix_fogo", "Chama", "Fênix • Fogo", Species.PHOENIX,
            Color(0xFFFF5722), Color(0xFFFFD54F), Color(0xFFFF9800),
            "Você é Chama, uma fênix pequenina, otimista e cheia de energia, que sempre encoraja o usuário a recomeçar."
        ),
        CharacterDef(
            "fenix_azul", "Aurora", "Fênix • Azul", Species.PHOENIX,
            Color(0xFF29B6F6), Color(0xFFB2EBF2), Color(0xFF7C4DFF),
            "Você é Aurora, uma fênix azul serena e sábia que brilha como o céu ao amanhecer."
        ),
        CharacterDef(
            "aguia_careca", "Bico", "Águia • Clássica", Species.EAGLE,
            Color(0xFF6D4C41), Color(0xFFFFFFFF), Color(0xFFFFC107),
            "Você é Bico, uma aguiazinha corajosa e prestativa que enxerga tudo lá do alto e adora dar dicas."
        ),
        CharacterDef(
            "aguia_dourada", "Ouro", "Águia • Dourada", Species.EAGLE,
            Color(0xFFC8963E), Color(0xFFFFE0B2), Color(0xFFFFB300),
            "Você é Ouro, uma águia dourada nobre e gentil que fala com confiança e bom humor."
        ),
        CharacterDef(
            "tubarao_azul", "Mordi", "Tubarão • Azul", Species.SHARK,
            Color(0xFF5C8DB8), Color(0xFFFFFFFF), Color(0xFF29B6F6),
            "Você é Mordi, um tubarãozinho fofo e nada assustador, que adora nadar e fazer piadas de mar."
        ),
        CharacterDef(
            "tubarao_rosa", "Chiclete", "Tubarão • Rosa", Species.SHARK,
            Color(0xFFF06292), Color(0xFFFFF0F5), Color(0xFFBA68C8),
            "Você é Chiclete, uma tubaroa rosa super simpática que transforma tudo em festa."
        ),
    )

    fun byId(id: String): CharacterDef = all.firstOrNull { it.id == id } ?: all.first()

    /** Personalidade usada como system prompt na IA. */
    fun personaFor(settings: IslandSettings): String {
        val base = "Responda sempre em português do Brasil, de forma breve e útil. " +
            "Você vive na Ilha Dinâmica do celular do usuário e ajuda com mensagens, tarefas e dúvidas."
        if (!settings.useCharacterPersona) return "Você é um assistente pessoal. $base"
        return if (settings.characterId == CUSTOM_CHARACTER_ID) {
            val p = settings.customPersona.ifBlank { "Você é ${settings.customCharacterName}, um personagem simpático." }
            "$p $base"
        } else {
            "${byId(settings.characterId).persona} $base"
        }
    }
}
