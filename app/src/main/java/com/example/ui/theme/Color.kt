package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 6 продуманных цветовых схем Velaris в эстетике Pure Wellness & Athletic Precision:
 * - 4 воздушные светлые схемы (Скандинавский Шалфей, Небесный Кварц, Тёплый Терракот, Утренняя Лаванда);
 * - 2 глубокие тёмные схемы (Ночной Оникс AMOLED и Глубокий Океан).
 */
enum class VelarisThemeId(
    val id: String,
    val titleRu: String,
    val subtitleRu: String
) {
    DAWN(
        id = "theme_dawn",
        titleRu = "Ночной Оникс (Тёмная)",
        subtitleRu = "Глубокий тёмный фон без бликов, тёплый янтарь на сжатии и нефрит на отдыхе"
    ),
    OCEAN(
        id = "theme_ocean",
        titleRu = "Глубокий Океан (Тёмная)",
        subtitleRu = "Ночной морской сланец, сияющий циан на усилии и мягкая бирюза на расслаблении"
    ),
    AURORA(
        id = "theme_aurora",
        titleRu = "Альпийский Шалфей (Светлая)",
        subtitleRu = "Фарфорово-белый фон, белоснежные карточки, глубокий изумруд и свежая мята"
    ),
    SKY(
        id = "theme_sky",
        titleRu = "Небесный Кварц (Светлая)",
        subtitleRu = "Воздушный облачно-голубой стиль One UI, чистый белый и небесная лазурь"
    ),
    SUNSET(
        id = "theme_sunset",
        titleRu = "Тёплый Терракот (Светлая)",
        subtitleRu = "Кремово-миндальный фон, благородный терракотовый импульс и спокойный шалфей"
    ),
    SAKURA(
        id = "theme_sakura",
        titleRu = "Утренняя Лаванда (Светлая)",
        subtitleRu = "Жемчужно-сиреневая дымка, белоснежные карточки и чистый ирисовый индиго"
    );

    companion object {
        fun fromId(id: String?): VelarisThemeId =
            entries.firstOrNull { it.id == id || it.name.equals(id, ignoreCase = true) } ?: DAWN
    }
}

/**
 * Семантические цветовые токены палитры Velaris.
 * Поддерживает как светлые (`isDark = false`), так и тёмные (`isDark = true`) схемы с высоким контрастом.
 */
data class VelarisPalette(
    val themeId: VelarisThemeId,
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceVariant: Color,
    val readerSurface: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val onPrimaryAccent: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val buttonGradientStart: Color,
    val buttonGradientEnd: Color,
    val selectedContainer: Color,
    val selectedBorder: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val mountainFar: Color,
    val mountainMid: Color,
    val mountainNear: Color,
    val warningAccent: Color,
    val successAccent: Color,
    val errorAccent: Color,
    val phaseHoldAccent: Color,
    val phaseRelaxAccent: Color,
    val phasePrepAccent: Color,
    val phasePauseAccent: Color,
    val outline: Color
)

/**
 * 1. Ночной Оникс (Тёмная AMOLED Wellness) — благородный глубокий фон, янтарный импульс и нефритовый выдох.
 */
val DawnPalette = VelarisPalette(
    themeId = VelarisThemeId.DAWN,
    isDark = true,
    backgroundTop = Color(0xFF0B1210),
    backgroundMid = Color(0xFF090F0D),
    backgroundBottom = Color(0xFF060A08),
    surface = Color(0xFF121C18),
    surfaceElevated = Color(0xFF1A2822),
    surfaceVariant = Color(0xFF23352D),
    readerSurface = Color(0xFF101815),
    primaryAccent = Color(0xFFE5A93C),
    secondaryAccent = Color(0xFF34D399),
    onPrimaryAccent = Color(0xFF181104),
    heroGradientStart = Color(0xFF162921),
    heroGradientEnd = Color(0xFF0D1713),
    buttonGradientStart = Color(0xFFD99B26),
    buttonGradientEnd = Color(0xFFF5B942),
    selectedContainer = Color(0xFF1F382C),
    selectedBorder = Color(0xFFE5A93C),
    disabledContainer = Color(0xFF1B2420),
    disabledContent = Color(0xFF6E7D76),
    textPrimary = Color(0xFFF4F7F5),
    textSecondary = Color(0xFFB8C7C0),
    mountainFar = Color(0xFF1E352B),
    mountainMid = Color(0xFF162820),
    mountainNear = Color(0xFF0F1C16),
    warningAccent = Color(0xFFF59E0B),
    successAccent = Color(0xFF34D399),
    errorAccent = Color(0xFFF87171),
    phaseHoldAccent = Color(0xFFF5B041),
    phaseRelaxAccent = Color(0xFF34D399),
    phasePrepAccent = Color(0xFF38BDF8),
    phasePauseAccent = Color(0xFFFBBF24),
    outline = Color(0xFF3A5247)
)

/**
 * 2. Глубокий Океан (Тёмная Wellness) — ночной морской сланец, сияющий циан на сжатии и изумрудный штиль на отдыхе.
 */
val OceanPalette = VelarisPalette(
    themeId = VelarisThemeId.OCEAN,
    isDark = true,
    backgroundTop = Color(0xFF0B131E),
    backgroundMid = Color(0xFF09101A),
    backgroundBottom = Color(0xFF060B12),
    surface = Color(0xFF121E2E),
    surfaceElevated = Color(0xFF19293E),
    surfaceVariant = Color(0xFF223650),
    readerSurface = Color(0xFF0F1926),
    primaryAccent = Color(0xFF38BDF8),
    secondaryAccent = Color(0xFF2DD4BF),
    onPrimaryAccent = Color(0xFF061523),
    heroGradientStart = Color(0xFF15283E),
    heroGradientEnd = Color(0xFF0D1827),
    buttonGradientStart = Color(0xFF0284C7),
    buttonGradientEnd = Color(0xFF38BDF8),
    selectedContainer = Color(0xFF1A334F),
    selectedBorder = Color(0xFF38BDF8),
    disabledContainer = Color(0xFF182332),
    disabledContent = Color(0xFF6B7F99),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFFB4C6DC),
    mountainFar = Color(0xFF1A334D),
    mountainMid = Color(0xFF14273D),
    mountainNear = Color(0xFF0E1D2E),
    warningAccent = Color(0xFFFBBF24),
    successAccent = Color(0xFF34D399),
    errorAccent = Color(0xFFF87171),
    phaseHoldAccent = Color(0xFF38BDF8),
    phaseRelaxAccent = Color(0xFF2DD4BF),
    phasePrepAccent = Color(0xFF818CF8),
    phasePauseAccent = Color(0xFFFBBF24),
    outline = Color(0xFF334E6B)
)

/**
 * 3. Небесный Кварц (Светлая) — воздушный голубой фон One UI, белоснежные карточки и чистая лазурь.
 */
val SkyPalette = VelarisPalette(
    themeId = VelarisThemeId.SKY,
    isDark = false,
    backgroundTop = Color(0xFFF2F7FF),
    backgroundMid = Color(0xFFEAF2FE),
    backgroundBottom = Color(0xFFE2ECFC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF0F6FE),
    surfaceVariant = Color(0xFFE0ECFB),
    readerSurface = Color(0xFFF9FBFF),
    primaryAccent = Color(0xFF007AFF),
    secondaryAccent = Color(0xFF0284C7),
    onPrimaryAccent = Color(0xFFFFFFFF),
    heroGradientStart = Color(0xFFFFFFFF),
    heroGradientEnd = Color(0xFFEAF3FF),
    buttonGradientStart = Color(0xFF007AFF),
    buttonGradientEnd = Color(0xFF0284C7),
    selectedContainer = Color(0xFFDBEAFE),
    selectedBorder = Color(0xFF007AFF),
    disabledContainer = Color(0xFFE2E8F0),
    disabledContent = Color(0xFF94A3B8),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    mountainFar = Color(0xFFDBEAFE),
    mountainMid = Color(0xFFBFDBFE),
    mountainNear = Color(0xFF93C5FD),
    warningAccent = Color(0xFFD97706),
    successAccent = Color(0xFF059669),
    errorAccent = Color(0xFFDC2626),
    phaseHoldAccent = Color(0xFF007AFF),
    phaseRelaxAccent = Color(0xFF0D9488),
    phasePrepAccent = Color(0xFF0284C7),
    phasePauseAccent = Color(0xFFD97706),
    outline = Color(0xFFCBD5E1)
)

/**
 * 4. Альпийский Шалфей (Светлая) — фарфоровый светлый фон, белые карточки, глубокий изумруд и свежая мята.
 */
val AuroraPalette = VelarisPalette(
    themeId = VelarisThemeId.AURORA,
    isDark = false,
    backgroundTop = Color(0xFFF3FAF6),
    backgroundMid = Color(0xFFEAF6EF),
    backgroundBottom = Color(0xFFE0F2E8),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEF9F3),
    surfaceVariant = Color(0xFFDDF3E7),
    readerSurface = Color(0xFFF9FEFB),
    primaryAccent = Color(0xFF0F766E),
    secondaryAccent = Color(0xFF15803D),
    onPrimaryAccent = Color(0xFFFFFFFF),
    heroGradientStart = Color(0xFFFFFFFF),
    heroGradientEnd = Color(0xFFE3F7ED),
    buttonGradientStart = Color(0xFF0F766E),
    buttonGradientEnd = Color(0xFF0D9488),
    selectedContainer = Color(0xFFCCFBF1),
    selectedBorder = Color(0xFF0F766E),
    disabledContainer = Color(0xFFE2E8F0),
    disabledContent = Color(0xFF94A3B8),
    textPrimary = Color(0xFF0F291E),
    textSecondary = Color(0xFF3B5E4F),
    mountainFar = Color(0xFFD1FAE5),
    mountainMid = Color(0xFFA7F3D0),
    mountainNear = Color(0xFF6EE7B7),
    warningAccent = Color(0xFFD97706),
    successAccent = Color(0xFF15803D),
    errorAccent = Color(0xFFDC2626),
    phaseHoldAccent = Color(0xFF0F766E),
    phaseRelaxAccent = Color(0xFF16A34A),
    phasePrepAccent = Color(0xFF0284C7),
    phasePauseAccent = Color(0xFFD97706),
    outline = Color(0xFFB7E4C7)
)

/**
 * 5. Тёплый Терракот (Светлая) — кремово-миндальный фон, белые карточки, терракота на сжатии и шалфей на отдыхе.
 */
val SunsetPalette = VelarisPalette(
    themeId = VelarisThemeId.SUNSET,
    isDark = false,
    backgroundTop = Color(0xFFFAF7F2),
    backgroundMid = Color(0xFFF6F0E8),
    backgroundBottom = Color(0xFFF0E8DC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFAF3EB),
    surfaceVariant = Color(0xFFF3E7D8),
    readerSurface = Color(0xFFFFFDF9),
    primaryAccent = Color(0xFFD95D39),
    secondaryAccent = Color(0xFF3D7A5A),
    onPrimaryAccent = Color(0xFFFFFFFF),
    heroGradientStart = Color(0xFFFFFFFF),
    heroGradientEnd = Color(0xFFF9EFE4),
    buttonGradientStart = Color(0xFFE0633F),
    buttonGradientEnd = Color(0xFFC84B28),
    selectedContainer = Color(0xFFFDE8DF),
    selectedBorder = Color(0xFFD95D39),
    disabledContainer = Color(0xFFE7E5E4),
    disabledContent = Color(0xFFA8A29E),
    textPrimary = Color(0xFF1C1917),
    textSecondary = Color(0xFF57534E),
    mountainFar = Color(0xFFFCE7DB),
    mountainMid = Color(0xFFF8D0B8),
    mountainNear = Color(0xFFF2B591),
    warningAccent = Color(0xFFD97706),
    successAccent = Color(0xFF2E7D5B),
    errorAccent = Color(0xFFDC2626),
    phaseHoldAccent = Color(0xFFD95D39),
    phaseRelaxAccent = Color(0xFF2E7D5B),
    phasePrepAccent = Color(0xFFD97706),
    phasePauseAccent = Color(0xFFD97706),
    outline = Color(0xFFE2D4C5)
)

/**
 * 6. Утренняя Лаванда (Светлая) — жемчужно-сиреневая дымка, белоснежные карточки и чистый ирисовый индиго.
 */
val SakuraPalette = VelarisPalette(
    themeId = VelarisThemeId.SAKURA,
    isDark = false,
    backgroundTop = Color(0xFFF8F6FF),
    backgroundMid = Color(0xFFF2EEFF),
    backgroundBottom = Color(0xFFEBE4FF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF5F1FF),
    surfaceVariant = Color(0xFFEAE3FF),
    readerSurface = Color(0xFFFCFAFF),
    primaryAccent = Color(0xFF6366F1),
    secondaryAccent = Color(0xFF0D9488),
    onPrimaryAccent = Color(0xFFFFFFFF),
    heroGradientStart = Color(0xFFFFFFFF),
    heroGradientEnd = Color(0xFFF0EBFF),
    buttonGradientStart = Color(0xFF6366F1),
    buttonGradientEnd = Color(0xFF4F46E5),
    selectedContainer = Color(0xFFE0E7FF),
    selectedBorder = Color(0xFF6366F1),
    disabledContainer = Color(0xFFE2E8F0),
    disabledContent = Color(0xFF94A3B8),
    textPrimary = Color(0xFF1E1B4B),
    textSecondary = Color(0xFF4C4975),
    mountainFar = Color(0xFFE0E7FF),
    mountainMid = Color(0xFFC7D2FE),
    mountainNear = Color(0xFFA5B4FC),
    warningAccent = Color(0xFFD97706),
    successAccent = Color(0xFF059669),
    errorAccent = Color(0xFFDC2626),
    phaseHoldAccent = Color(0xFF6366F1),
    phaseRelaxAccent = Color(0xFF0D9488),
    phasePrepAccent = Color(0xFF7C3AED),
    phasePauseAccent = Color(0xFFD97706),
    outline = Color(0xFFD4CEEE)
)

fun paletteForTheme(themeId: VelarisThemeId): VelarisPalette = when (themeId) {
    VelarisThemeId.DAWN -> DawnPalette
    VelarisThemeId.OCEAN -> OceanPalette
    VelarisThemeId.SKY -> SkyPalette
    VelarisThemeId.AURORA -> AuroraPalette
    VelarisThemeId.SUNSET -> SunsetPalette
    VelarisThemeId.SAKURA -> SakuraPalette
}
