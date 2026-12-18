package com.seupacote.dynamicisland.characters

import androidx.compose.ui.graphics.Color
import com.seupacote.dynamicisland.data.IslandSettings

/** Animação característica de cada personagem (usada em mensagens de contato e notificações). */
enum class Signature {
    SMOKE,      // ninja: joga uma shuriken na notificação
    FLY,        // herói voador: sai da ilha e voa para segurar a notificação
    SHIELD,     // heroína cósmica: cria um clone que segura a notificação
    SPELL,      // mago: abre um portal mágico que mostra a notificação
    SLASH,      // espadachim: joga um pergaminho (a notificação) e corta com a espada
    SHADOW,     // caçador das sombras: bomba de fumaça e some com a notificação
    POWER,      // lutador: dá um soco e entorta o ícone da mensagem
    CARTWHEEL,  // mercenário piadista: dá vários tiros na notificação
    SHADES,     // vigilante: só observa a notificação
}

/**
 * Personagens originais de gêneros da cultura geek (ação, anime, super-heróis).
 * Para usar um personagem específico, importe uma imagem/Lottie como personagem personalizado.
 */
data class CharacterDef(
    val id: String,
    val name: String,
    val genre: String,
    val primary: Color,
    val secondary: Color,
    val signature: Signature,
    val persona: String,
    /** Posição dos olhos (para sobrancelhas de bravo/surpreso). */
    val eyeY: Float = 0.55f,
    val eyeDx: Float = 0.1f,
)

const val CUSTOM_CHARACTER_ID = "custom"

object Characters {
    val all = listOf(
        CharacterDef(
            "kaze", "Kaze", "Ninja", Color(0xFF00897B), Color(0xFFFFB300), Signature.SMOKE,
            "Você é Kaze, um ninja ágil e brincalhão que some em nuvens de fumaça. Fala com energia e chama tarefas de 'missões ninja'.",
            eyeY = 0.5f, eyeDx = 0.12f
        ),
        CharacterDef(
            "volt", "Volt", "Herói voador", Color(0xFFD81B60), Color(0xFF29B6F6), Signature.FLY,
            "Você é Volt, um herói voador otimista e corajoso. Sempre chega 'voando' para ajudar e encoraja o usuário.",
            eyeY = 0.56f
        ),
        CharacterDef(
            "nova", "Nova", "Heroína cósmica", Color(0xFFB39DDB), Color(0xFF18FFFF), Signature.SHIELD,
            "Você é Nova, uma heroína cósmica protetora e líder de equipe. Calma, estratégica e muito gentil.",
            eyeY = 0.57f, eyeDx = 0.09f
        ),
        CharacterDef(
            "grimo", "Grimo", "Mago", Color(0xFF3949AB), Color(0xFFFFD54F), Signature.SPELL,
            "Você é Grimo, um mago sábio e curioso que adora poções, enigmas e estrelas. Explica tudo com calma e um toque de magia.",
            eyeY = 0.64f, eyeDx = 0.09f
        ),
        CharacterDef(
            "ronin", "Ronin", "Espadachim", Color(0xFF283593), Color(0xFFEEEEEE), Signature.SLASH,
            "Você é Ronin, um espadachim honrado, sério e protetor. Responde com frases curtas e firmes.",
            eyeY = 0.53f, eyeDx = 0.09f
        ),
        CharacterDef(
            "umbra", "Umbra", "Caçador das sombras", Color(0xFF311B92), Color(0xFF1DE9B6), Signature.SHADOW,
            "Você é Umbra, um caçador das sombras misterioso e confiante que fala pouco e comanda a escuridão com estilo.",
            eyeY = 0.58f, eyeDx = 0.1f
        ),
        CharacterDef(
            "kiai", "Kiai", "Artes marciais", Color(0xFF43A047), Color(0xFFE53935), Signature.POWER,
            "Você é Kiai, um lutador de artes marciais disciplinado e bem-humorado. Fala de foco, respiração e treino.",
            eyeY = 0.53f, eyeDx = 0.09f
        ),
        CharacterDef(
            "caos", "Caos", "Mercenário piadista", Color(0xFF64DD17), Color(0xFF6A1B9A), Signature.CARTWHEEL,
            "Você é Caos, um mercenário mascarado e piadista que adora trocadilhos, mas sempre ajuda de verdade no fim.",
            eyeY = 0.5f, eyeDx = 0.12f
        ),
        CharacterDef(
            "vigia", "Vigia", "Vigilante", Color(0xFF1565C0), Color(0xFFBF360C), Signature.SHADES,
            "Você é Vigia, um vigilante durão e sarcástico. Direto, debochado e muito leal.",
            eyeY = 0.53f, eyeDx = 0.09f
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
