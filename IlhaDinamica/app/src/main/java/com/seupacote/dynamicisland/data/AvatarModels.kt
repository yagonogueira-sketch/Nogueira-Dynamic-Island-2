package com.seupacote.dynamicisland.data

import kotlinx.serialization.Serializable
import kotlin.random.Random

/*
 * Avatar 3D personalizável (estilo dos avatares de redes sociais).
 * Tudo é salvo nas configurações como JSON.
 */

@Serializable
enum class BodyType(val label: String) { MALE("Homem"), FEMALE("Mulher") }

@Serializable
enum class FaceShape(val label: String) { ROUND("Redondo"), OVAL("Oval"), SQUARE("Quadrado"), HEART("Coração") }

@Serializable
enum class EyeShape(val label: String) { ROUND("Redondos"), ALMOND("Amendoados"), BIG("Grandes"), SLEEPY("Sonolentos") }

@Serializable
enum class BrowStyle(val label: String) { NATURAL("Naturais"), THICK("Grossas"), THIN("Finas"), ARCHED("Arqueadas") }

@Serializable
enum class HairStyle(val label: String) {
    BALD("Careca"),
    BUZZ("Raspado"),
    SHORT("Curto"),
    SIDE_PART("Repartido"),
    SPIKY("Espetado"),
    QUIFF("Topete"),
    MOHAWK("Moicano"),
    CURLY("Cacheado"),
    AFRO("Black power"),
    MAN_BUN("Coque baixo"),
    BOB("Chanel"),
    LONG("Longo"),
    WAVY("Ondulado"),
    PONYTAIL("Rabo de cavalo"),
    BUN("Coque alto"),
    BRAIDS("Tranças"),
    PIGTAILS("Maria-chiquinha"),
}

@Serializable
enum class BeardStyle(val label: String) {
    NONE("Sem barba"),
    STUBBLE("Por fazer"),
    MUSTACHE("Bigode"),
    GOATEE("Cavanhaque"),
    CHIN_STRAP("Contorno"),
    FULL("Cheia"),
    LONG("Longa"),
}

@Serializable
enum class TopStyle(val label: String) {
    TSHIRT("Camiseta"),
    HOODIE("Moletom"),
    JACKET("Jaqueta"),
    SHIRT_TIE("Camisa e gravata"),
    BLAZER("Blazer"),
    SWEATER("Suéter"),
    TANK("Regata"),
    CROP("Cropped"),
    DRESS("Vestido"),
    JERSEY("Camisa de time"),
}

@Serializable
enum class BottomStyle(val label: String) { JEANS("Jeans"), PANTS("Calça"), JOGGER("Moletom"), SHORTS("Bermuda"), SKIRT("Saia") }

@Serializable
enum class GlassesStyle(val label: String) { NONE("Sem óculos"), ROUND("Redondos"), SQUARE("Quadrados"), CAT("Gatinho"), SUN("Escuros") }

@Serializable
enum class HeadwearStyle(val label: String) { NONE("Nada"), CAP("Boné"), BEANIE("Gorro"), HEADPHONES("Fone"), BANDANA("Faixa") }

@Serializable
enum class EarringStyle(val label: String) { NONE("Sem brinco"), STUD("Ponto de luz"), HOOP("Argola") }

/** Animação do avatar quando chega mensagem. */
@Serializable
enum class AvatarMove(val label: String) {
    WAVE("Acenar"),
    JUMP("Pular de alegria"),
    DANCE("Dançar"),
    THUMBS_UP("Joinha"),
    PHONE("Mostrar o celular"),
    HEARTS("Mandar corações"),
    SPIN("Girar"),
    PEEK("Espiar"),
}

@Serializable
data class AvatarConfig(
    val body: BodyType = BodyType.MALE,
    val skin: Int = 2,
    val face: FaceShape = FaceShape.ROUND,
    val eyes: EyeShape = EyeShape.ROUND,
    val eyeColor: Int = 0,
    val brows: BrowStyle = BrowStyle.NATURAL,
    val hair: HairStyle = HairStyle.SHORT,
    val hairColor: Int = 1,
    val beard: BeardStyle = BeardStyle.NONE,
    val lipColor: Int = 0,
    val top: TopStyle = TopStyle.HOODIE,
    val topColor: Int = 3,
    val bottom: BottomStyle = BottomStyle.JEANS,
    val bottomColor: Int = 9,
    val shoeColor: Int = 0,
    val glasses: GlassesStyle = GlassesStyle.NONE,
    val headwear: HeadwearStyle = HeadwearStyle.NONE,
    val earrings: EarringStyle = EarringStyle.NONE,
    val freckles: Boolean = false,
    /** Animação quando chega mensagem de contato. */
    val move: AvatarMove = AvatarMove.WAVE,
)

object AvatarPalettes {
    val skin = listOf(
        0xFFFFE3D1, 0xFFF9D1B5, 0xFFEFBE97, 0xFFDDA67A,
        0xFFC58A5D, 0xFFA36A45, 0xFF7E4E31, 0xFF5B3623,
    )
    val hair = listOf(
        0xFF1E1B1B, 0xFF3B2A20, 0xFF6B4630, 0xFF9C7048, 0xFFE3C47F, 0xFFF3E0B5,
        0xFFB5542A, 0xFF9E9E9E, 0xFFEDEDED, 0xFFF48FB1, 0xFF42A5F5, 0xFF8E5FD8, 0xFF43A047,
    )
    val eyes = listOf(0xFF5D4037, 0xFF2E1B12, 0xFF8D6E3F, 0xFF4E8A3A, 0xFF3D7FC4, 0xFF78909C, 0xFF7B4FA0)
    val clothes = listOf(
        0xFF212121, 0xFFF5F5F5, 0xFF9E9E9E, 0xFFE53935, 0xFFFF7043, 0xFFFFCA28,
        0xFF66BB6A, 0xFF26A69A, 0xFF42A5F5, 0xFF1E5AA8, 0xFF3949AB, 0xFF8E24AA,
        0xFFEC407A, 0xFF8D6E63, 0xFF556B2F, 0xFFD7CCC8,
    )
    /** 0 = natural (sem batom). */
    val lips = listOf(0x00000000L, 0xFFD08C7F, 0xFFE57373, 0xFFC62828, 0xFF8E2C48, 0xFFF06292)
}

/** Item da paleta com índice seguro. */
fun <T> List<T>.at(i: Int): T = this[i.coerceIn(0, size - 1)]

/** Avatares prontos para começar. */
object AvatarPresets {
    fun male() = AvatarConfig(
        body = BodyType.MALE, hair = HairStyle.SHORT, beard = BeardStyle.STUBBLE, top = TopStyle.HOODIE,
        bottom = BottomStyle.JEANS, lipColor = 0, earrings = EarringStyle.NONE,
    )

    fun female() = AvatarConfig(
        body = BodyType.FEMALE, hair = HairStyle.LONG, hairColor = 2, beard = BeardStyle.NONE, top = TopStyle.CROP,
        topColor = 12, bottom = BottomStyle.JEANS, lipColor = 1, earrings = EarringStyle.HOOP, eyes = EyeShape.ALMOND,
        brows = BrowStyle.ARCHED, face = FaceShape.OVAL,
    )

    fun random(body: BodyType = if (Random.nextBoolean()) BodyType.MALE else BodyType.FEMALE): AvatarConfig {
        val r = Random
        val maleHair = listOf(HairStyle.SHORT, HairStyle.SIDE_PART, HairStyle.SPIKY, HairStyle.QUIFF, HairStyle.CURLY, HairStyle.BUZZ, HairStyle.AFRO, HairStyle.MAN_BUN)
        val femaleHair = listOf(HairStyle.LONG, HairStyle.WAVY, HairStyle.BOB, HairStyle.PONYTAIL, HairStyle.BUN, HairStyle.BRAIDS, HairStyle.CURLY, HairStyle.AFRO, HairStyle.PIGTAILS)
        val male = body == BodyType.MALE
        return AvatarConfig(
            body = body,
            skin = r.nextInt(AvatarPalettes.skin.size),
            face = FaceShape.entries.random(r),
            eyes = EyeShape.entries.random(r),
            eyeColor = r.nextInt(AvatarPalettes.eyes.size),
            brows = BrowStyle.entries.random(r),
            hair = (if (male) maleHair else femaleHair).random(r),
            hairColor = r.nextInt(AvatarPalettes.hair.size),
            beard = if (male) BeardStyle.entries.random(r) else BeardStyle.NONE,
            lipColor = if (male) 0 else r.nextInt(AvatarPalettes.lips.size),
            top = TopStyle.entries.filter { male.not() || it != TopStyle.DRESS && it != TopStyle.CROP }.random(r),
            topColor = r.nextInt(AvatarPalettes.clothes.size),
            bottom = BottomStyle.entries.filter { male.not() || it != BottomStyle.SKIRT }.random(r),
            bottomColor = r.nextInt(AvatarPalettes.clothes.size),
            shoeColor = r.nextInt(AvatarPalettes.clothes.size),
            glasses = if (r.nextFloat() < 0.3f) GlassesStyle.entries.random(r) else GlassesStyle.NONE,
            headwear = if (r.nextFloat() < 0.25f) HeadwearStyle.entries.random(r) else HeadwearStyle.NONE,
            earrings = if (!male && r.nextBoolean()) EarringStyle.entries.random(r) else EarringStyle.NONE,
            freckles = r.nextFloat() < 0.2f,
            move = AvatarMove.entries.random(r),
        )
    }
}
