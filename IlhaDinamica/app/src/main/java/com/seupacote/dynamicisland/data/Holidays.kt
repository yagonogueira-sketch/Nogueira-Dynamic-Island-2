package com.seupacote.dynamicisland.data

import java.util.Calendar

/**
 * Fantasias por data e pelo horário:
 *  - Carnaval (sábado antes até a quarta de cinzas): máscara no canto
 *  - Páscoa (semana santa até o domingo): orelhas de coelho
 *  - São João (o mês de junho): chapéu de palha
 *  - Halloween (25 a 31 de outubro): abóbora no canto e fantasmas passando
 *  - Natal (1 a 26 de dezembro): gorro vermelho ou gorro verde
 *  - Ano Novo (27 de dezembro a 2 de janeiro): gravatinha borboleta branca
 *  - À noite (21h às 6h59 por padrão): gorro de pijama no lugar do chapéu
 */
object Holidays {

    /** Domingo de Páscoa (algoritmo de Meeus/Jones/Butcher). */
    fun easter(year: Int): Calendar {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
    }

    private fun dayIndex(c: Calendar) = c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR)

    /** Feriado de hoje (ou null). */
    fun holiday(now: Calendar = Calendar.getInstance()): CostumePick? {
        val month = now.get(Calendar.MONTH)
        val day = now.get(Calendar.DAY_OF_MONTH)
        val today = dayIndex(now)
        val easter = easter(now.get(Calendar.YEAR))
        val easterIdx = dayIndex(easter)
        return when {
            today in (easterIdx - 51)..(easterIdx - 46) -> CostumePick.CARNIVAL
            today in (easterIdx - 7)..easterIdx -> CostumePick.EASTER
            month == Calendar.JUNE -> CostumePick.SAO_JOAO
            month == Calendar.OCTOBER && day >= 25 -> CostumePick.HALLOWEEN
            month == Calendar.DECEMBER && day <= 26 -> CostumePick.CHRISTMAS
            (month == Calendar.DECEMBER && day >= 27) || (month == Calendar.JANUARY && day <= 2) -> CostumePick.NEW_YEAR
            else -> null
        }
    }

    fun isNight(s: IslandSettings, now: Calendar = Calendar.getInstance()): Boolean {
        val h = now.get(Calendar.HOUR_OF_DAY)
        val start = s.nightStartHour
        val end = s.nightEndHour
        return if (start > end) h >= start || h < end else h in start until end
    }

    /** Fantasia que a ilha veste agora. */
    fun costume(s: IslandSettings, night: Boolean, now: Calendar = Calendar.getInstance()): Costume {
        val pick = when (s.costumePick) {
            CostumePick.AUTO -> holiday(now)
            CostumePick.OFF -> null
            else -> s.costumePick
        }
        val byDate = when (pick) {
            CostumePick.EASTER -> Costume.EASTER
            CostumePick.CARNIVAL -> Costume.CARNIVAL
            CostumePick.SAO_JOAO -> Costume.SAO_JOAO
            CostumePick.HALLOWEEN -> Costume.HALLOWEEN
            CostumePick.CHRISTMAS -> if (s.christmasStyle == ChristmasStyle.SANTA) Costume.SANTA else Costume.GREEN_HAT
            CostumePick.NEW_YEAR -> Costume.NEW_YEAR
            else -> Costume.NONE
        }
        // À noite o gorro de pijama substitui o chapéu (enfeites de canto continuam)
        return if (night && s.pajamaHat && s.nightMood && (byDate == Costume.NONE || byDate.hat)) Costume.PAJAMA else byDate
    }

    /**
     * Sono pela hora: começa leve às 21h, aumenta até a madrugada e
     * vai passando perto do amanhecer.
     */
    fun sleepiness(s: IslandSettings, now: Calendar = Calendar.getInstance()): Float {
        if (!s.nightMood || !isNight(s, now)) return 0f
        val h = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f
        // horas desde o início da noite
        val since = if (h >= s.nightStartHour) h - s.nightStartHour else h + 24f - s.nightStartHour
        val total = ((s.nightEndHour + 24 - s.nightStartHour) % 24).coerceAtLeast(1).toFloat()
        val rise = (0.3f + since / 3f * 0.4f).coerceAtMost(0.8f)            // 21h → 0,3 ... 0h → 0,7
        val dawn = ((total - since) / 1.5f).coerceIn(0f, 1f)                // última 1h30 vai acordando
        return (rise * (0.5f + 0.5f * dawn)).coerceIn(0f, 0.8f)
    }
}
