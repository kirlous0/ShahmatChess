package com.shahmat.chess.themes

import kotlinx.serialization.Serializable

/**
 * All 15 Required Board Themes + Custom Color Theme Engine (Section 10).
 */
@Serializable
enum class BoardThemePreset(
    val titleEn: String,
    val titleAr: String,
    val lightSquareArgb: Long,
    val darkSquareArgb: Long,
    val frameArgb: Long,
    val lastMoveHighlightArgb: Long,
    val xpCost: Int = 0 // For offline local Themes Store progression
) {
    CLASSIC_WOOD("Classic Wood", "خشب كلاسيكي", 0xFFF0D9B5, 0xFFB58863, 0xFF4A321F, 0x77CDD26A),
    DARK_WOOD("Dark Wood", "خشب الجوز الداكن", 0xFFD8B994, 0xFF6B4226, 0xFF2B180C, 0x77E2C044),
    MARBLE("Marble", "رخام إيطالي", 0xFFECEAE4, 0xFF8C949E, 0xFF2E343B, 0x7764B5F6),
    GLASS("Glass", "زجاج بلوري", 0xFFD9E6F2, 0xFF56738C, 0xFF1A2634, 0x774DD0E1),
    STONE("Stone", "حجر البازلت", 0xFFD4D2CC, 0xFF6E706B, 0xFF2B2C29, 0x77AED581),
    METAL("Metal", "معدن مصقول", 0xFFDDE2E6, 0xFF5A6570, 0xFF21262B, 0x7790CAF9),
    MODERN_MINIMAL("Modern Minimal", "عصري هادئ", 0xFFEEEED2, 0xFF769656, 0xFF262922, 0x77F6F669),
    EMERALD("Emerald", "زمردي ملكي", 0xFFE3EFE8, 0xFF2E7D5B, 0xFF123526, 0x77FFD54F),
    MIDNIGHT("Midnight", "منتصف الليل", 0xFFC5CCE0, 0xFF344163, 0xFF111625, 0x777986CB),
    ROYAL("Royal Obsidian", "ملكي فاخر", 0xFFE8DFCA, 0xFF4A3F35, 0xFF1A1612, 0x77D4AF37),
    CARBON("Carbon", "كاربون داكن", 0xFF9EA4AD, 0xFF2D323A, 0xFF121519, 0x7726C6DA),
    PREMIUM_GOLD("Premium Gold", "ذهبي فاخر", 0xFFF5E6C4, 0xFF8C6B2F, 0xFF2C200B, 0x77FFD700, xpCost = 100),
    LIGHT_CHESS("Light Chess", "شطرنج نهاري", 0xFFF9F7F2, 0xFFC8C2B4, 0xFF7A7365, 0x77FFB74D),
    DARK_CHESS("Dark Chess", "شطرنج ليلي", 0xFF7A828E, 0xFF232830, 0xFF0E1014, 0x77D4AF37),
    CUSTOM_COLORS("Custom Colors", "ألوان مخصصة", 0xFFEADBC4, 0xFF6F4E37, 0xFF201A15, 0x77D4AF37);

    companion object {
        fun fromId(id: String): BoardThemePreset =
            entries.firstOrNull { it.name == id } ?: ROYAL
    }
}

/**
 * All 10 Required Piece Styles (Section 10).
 */
@Serializable
enum class PieceSetStyle(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String
) {
    CLASSIC_STAUNTON("Classic Staunton", "ستونتون الكلاسيكي", "Tournament standard proportions", "التصميم العالمي المعتمد للبطولات"),
    MODERN("Modern", "عصري أنيق", "Clean geometric silhouettes", "خطوط هندسية عصرية واضحة"),
    MINIMAL("Minimal", "بسيط (Minimal)", "Ultra-clean iconic outlines", "تجرّد بصري فائق الوضوح"),
    NEO("Neo", "نيو الاحترافي", "Bold high-contrast contours", "تباين عالٍ ومثالي للعب السريع"),
    GLASS("Glass", "زجاجي شفاف", "Translucent specular highlights", "لمعان زجاجي وانعكاسات ضوئية"),
    WOOD("Wood", "خشبي منحوت", "Warm carved timber grain", "ملمس خشبي دافئ ومنحوت"),
    PIECES_3D("3D Pieces", "قطع ثلاثية الأبعاد 3D", "Layered isometric depth & bevels", "عمق وظلال ثلاثية الأبعاد"),
    FLAT_PIECES("Flat Pieces", "قطع مسطحة 2D", "Crisp editorial flat design", "تصميم مسطح هادئ للقراءة التحليلية"),
    ROYAL("Royal", "تاج ملكي", "Gold-accented regal crowns", "تطعيمات ذهبية ملكية فاخرة"),
    ARTISTIC("Artistic", "فني زخرفي", "Calligraphic & sculptural curves", "منحنيات فنية مستوحاة من التراث");

    companion object {
        fun fromId(id: String): PieceSetStyle =
            entries.firstOrNull { it.name == id } ?: CLASSIC_STAUNTON
    }
}

@Serializable
data class ExportableThemePack(
    val name: String,
    val lightSquareArgb: Long,
    val darkSquareArgb: Long,
    val whitePieceArgb: Long,
    val blackPieceArgb: Long,
    val pieceSetId: String
)
