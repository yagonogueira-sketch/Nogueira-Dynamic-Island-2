package com.seupacote.dynamicisland.characters

import com.seupacote.dynamicisland.data.BodyType
import com.seupacote.dynamicisland.data.IslandSettings

/** Avatar 3D criado no app. */
const val AVATAR_ID = "avatar"

/** Imagem ou animação Lottie importada pelo usuário. */
const val CUSTOM_CHARACTER_ID = "custom"

object Characters {

    /** true quando o personagem ativo é a imagem/Lottie importada. */
    fun isCustom(settings: IslandSettings) =
        settings.characterId == CUSTOM_CHARACTER_ID && settings.customCharacterPath != null

    /** Nome do personagem ativo. */
    fun nameOf(settings: IslandSettings): String =
        if (isCustom(settings)) settings.customCharacterName else settings.avatarName.ifBlank { "Meu avatar" }

    /** Personalidade usada como system prompt na IA. */
    fun personaFor(settings: IslandSettings): String {
        val base = "Responda sempre em português do Brasil, de forma breve e útil. " +
            "Você vive na Ilha Dinâmica do celular do usuário e ajuda com mensagens, tarefas e dúvidas."
        if (!settings.useCharacterPersona) return "Você é um assistente pessoal. $base"
        val custom = settings.customPersona.trim()
        if (custom.isNotEmpty()) return "$custom $base"
        val name = nameOf(settings)
        val gender = if (settings.avatar.body == BodyType.FEMALE) "uma assistente simpática" else "um assistente simpático"
        return "Você é $name, $gender e bem-humorado(a), o avatar 3D do próprio usuário. $base"
    }
}
