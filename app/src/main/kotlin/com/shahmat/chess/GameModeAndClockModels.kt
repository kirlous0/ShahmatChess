package com.shahmat.chess

import kotlinx.serialization.Serializable

/**
 * Complete SHAHMAT Game Modes Catalog:
 * Includes Dedicated Classic Chess Mode (Part 7) + All 20 Specialized Modes.
 */
@Serializable
enum class GameModeType(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String
) {
    CLASSIC_CHESS(
        "Classic Chess", "الشطرنج الكلاسيكي الرسمي",
        "Standard FIDE chess vs Stockfish or Local 2-Player with Classical & Custom clocks",
        "شطرنج FIDE القياسي ضد المحرك أو لاعبين محليين بأزمنة كلاسيكية ومفتوحة"
    ),
    PLAY_VS_COMPUTER(
        "Play vs Computer", "اللعب ضد الكمبيوتر",
        "Calibrated 100–3200 Elo bots with 10 distinct styles",
        "منافسة بوتات معايرة من 100 إلى 3200 Elo بعشر شخصيات لعب"
    ),
    LOCAL_2_PLAYERS(
        "Local 2 Players", "لاعبان على نفس الهاتف",
        "Over-the-board pass-and-play with smooth 180° auto-rotate & dual clocks",
        "تنافس مباشر وجهاً لوجه مع تدوير سلس 180° وساعة مستقلة"
    ),
    AI_COACH_MODE(
        "AI Coach Mode", "المدرب الذكي AI Coach",
        "Interactive grandmaster coaching & feedback after every move",
        "العب مع مدرب ذكي يشرح الأفكار والتهديدات بعد كل نقلة"
    ),
    RATED_PRACTICE(
        "Rated Practice", "مباريات التقييم المحلي",
        "Structured local Elo assessment against calibrated bots",
        "اختبر مستواك العملي واحصل على تقييم محلي تقديري"
    ),
    PUZZLE_MODE(
        "Puzzle Mode", "حل الألغاز التكتيكية",
        "1,500 verified puzzles across 15 tactical & endgame themes",
        "1500 لغز محقق ومصنف في 15 فئة تكتيكية واستراتيجية"
    ),
    PUZZLE_RUSH(
        "Puzzle Rush", "سباق الألغاز السريع",
        "Solve as many tactical puzzles as possible in 3 minutes",
        "حل أكبر عدد ممكن من الألغاز خلال 3 دقائق حماسية"
    ),
    PUZZLE_SURVIVAL(
        "Puzzle Survival", "تحدي البقاء في الألغاز",
        "Keep solving with 3 lives—each solved puzzle raises the bar",
        "استمر في الحل بثلاث محاولات فقط مع تصاعد تدريجي للصعوبة"
    ),
    PUZZLE_STREAK(
        "Puzzle Streak", "سلسلة الألغاز المتتالية",
        "Zero-mistake streak climbing from beginner to master tactics",
        "ابنِ أطول سلسلة إجابات صحيحة دون خطأ واحد"
    ),
    DAILY_OFFLINE_PUZZLE(
        "Daily Offline Puzzle", "اللغز اليومي دون إنترنت",
        "Curated daily tactical challenge seeded by calendar date",
        "تحدٍّ يومي متجدد تلقائيًا وفق التاريخ دون اتصال بالإنترنت"
    ),
    OPENING_TRAINING(
        "Opening Training", "التدرب على الافتتاحيات",
        "Learn 3,865 ECO openings, main lines, plans & famous traps",
        "احفظ خطوط وأفكار 3865 افتتاحية وفخاخها الشهيرة عمليًا"
    ),
    ENDGAME_TRAINING(
        "Endgame Training", "تدريبات النهايات الاحترافية",
        "Master Opposition, Lucena, Philidor & mates vs Stockfish",
        "أتقن المقابلة ولوسينا وفيليدور والكش مات الأساسي ضد المحرك"
    ),
    BLINDFOLD_CHESS(
        "Blindfold Chess", "الشطرنج الأعمى (Blindfold)",
        "Train visualization with progressive piece-hiding assists",
        "قوِّ خيالك البصري باللعب دون رؤية القطع مع مساعدات تدريجية"
    ),
    CUSTOM_POSITION(
        "Custom Position", "إنشاء وضع مخصص",
        "Place pieces freely on the board, edit FEN & play or analyze",
        "صمّم أي وضع من الصفر وحرّك القطع بحرية للتحليل أو اللعب"
    ),
    CONTINUE_FROM_POSITION(
        "Continue From Position", "استكمال اللعب من وضع محفوظ",
        "Resume or play out any saved position, FEN, or PGN archive",
        "استكمل اللعب ضد البوت أو صديق من أي وضع أو مباراة محفوظة"
    ),
    CHESS960(
        "Chess960 (Fischer Random)", "شطرنج فيشر العشوائي 960",
        "All 960 official starting setups with full Chess960 castling",
        "دعم كامل لجميع أوضاع 960 القانونية وقواعد التبييت الخاصة بها"
    ),
    HANDICAP_MODE(
        "Handicap Mode", "وضع الأفضلية المادية",
        "Play with Queen, Rook, Knight, or Bishop material odds",
        "ابدأ المباراة بأفضلية مادية (وزير، رخ، حصان، أو فيل)"
    ),
    SURVIVAL_AGAINST_BOTS(
        "Survival Against Bots", "البطولة المتدرجة ضد البوتات",
        "Defeat escalating bot levels from 400 Elo upward in one run",
        "واجه سلسلة بوتات تزداد قوتها تدريجيًا بعد كل انتصار"
    ),
    TIME_CHALLENGE(
        "Time Challenge", "تحديات الساعة والوقت",
        "Bullet, Blitz, Rapid, Classical, Increment & Delay controls",
        "مباريات Bullet وBlitz وRapid وClassical مع إضافات وتأخير"
    ),
    ANALYSIS_PRACTICE(
        "Analysis Practice", "تدريب تقييم المواقف",
        "Find the Grandmaster candidate move in real master positions",
        "اختر النقلة الأفضل في مواقف حقيقية وقارن تفكيرك بالمحرك"
    ),
    TRAINING_JOURNEY(
        "Training Journey", "المسار التدريبي الشخصي",
        "Adaptive 6-stage curriculum tailored to your recurring weaknesses",
        "خطة تدريبية متكاملة تتطور تلقائيًا لمعالجة نقاط ضعفك"
    )
}

@Serializable
enum class TimeControlCategory(val titleEn: String, val titleAr: String) {
    UNLIMITED("Unlimited", "بلا وقت"),
    BULLET("Bullet", "طلقة (Bullet)"),
    BLITZ("Blitz", "خاطف (Blitz)"),
    RAPID("Rapid", "سريع (Rapid)"),
    CLASSICAL("Classical", "كلاسيكي (Classical)"),
    CUSTOM("Custom", "مخصص")
}

@Serializable
data class TimeControlConfig(
    val label: String,
    val category: TimeControlCategory,
    val initialSecondsWhite: Int,
    val initialSecondsBlack: Int = initialSecondsWhite,
    val incrementSeconds: Int = 0,
    val delaySeconds: Int = 0
) {
    val isTimed: Boolean get() = category != TimeControlCategory.UNLIMITED && initialSecondsWhite > 0

    companion object {
        val UNLIMITED = TimeControlConfig("∞", TimeControlCategory.UNLIMITED, 0, 0, 0, 0)

        val CLASSICAL_PRESETS = listOf(
            TimeControlConfig("30+0", TimeControlCategory.CLASSICAL, 1800, 1800, 0, 0),
            TimeControlConfig("30+20", TimeControlCategory.CLASSICAL, 1800, 1800, 20, 0),
            TimeControlConfig("60+0", TimeControlCategory.CLASSICAL, 3600, 3600, 0, 0),
            TimeControlConfig("90+30", TimeControlCategory.CLASSICAL, 5400, 5400, 30, 0),
            TimeControlConfig("120+0", TimeControlCategory.CLASSICAL, 7200, 7200, 0, 0),
            UNLIMITED
        )

        val PRESETS = listOf(
            UNLIMITED,
            TimeControlConfig("1+0", TimeControlCategory.BULLET, 60, 60, 0, 0),
            TimeControlConfig("1+1", TimeControlCategory.BULLET, 60, 60, 1, 0),
            TimeControlConfig("2+1", TimeControlCategory.BULLET, 120, 120, 1, 0),
            TimeControlConfig("3+0", TimeControlCategory.BLITZ, 180, 180, 0, 0),
            TimeControlConfig("3+2", TimeControlCategory.BLITZ, 180, 180, 2, 0),
            TimeControlConfig("5+0", TimeControlCategory.BLITZ, 300, 300, 0, 0),
            TimeControlConfig("5+3", TimeControlCategory.BLITZ, 300, 300, 3, 0),
            TimeControlConfig("10+0", TimeControlCategory.RAPID, 600, 600, 0, 0),
            TimeControlConfig("10+5", TimeControlCategory.RAPID, 600, 600, 5, 0),
            TimeControlConfig("15+10", TimeControlCategory.RAPID, 900, 900, 10, 0),
            TimeControlConfig("30+0", TimeControlCategory.CLASSICAL, 1800, 1800, 0, 0),
            TimeControlConfig("60+0", TimeControlCategory.CLASSICAL, 3600, 3600, 0, 0),
            TimeControlConfig("90+30", TimeControlCategory.CLASSICAL, 5400, 5400, 30, 0),
            TimeControlConfig("120+0", TimeControlCategory.CLASSICAL, 7200, 7200, 0, 0)
        )

        fun buildCustom(
            minutesWhite: Int,
            minutesBlack: Int = minutesWhite,
            incrementSeconds: Int = 0,
            delaySeconds: Int = 0,
            isClassicalCustom: Boolean = false
        ): TimeControlConfig {
            val secW = (minutesWhite.coerceIn(1, 240)) * 60
            val secB = (minutesBlack.coerceIn(1, 240)) * 60
            val inc = incrementSeconds.coerceIn(0, 180)
            val dly = delaySeconds.coerceIn(0, 60)
            val cat = when {
                isClassicalCustom || minutesWhite >= 30 -> TimeControlCategory.CLASSICAL
                else -> TimeControlCategory.CUSTOM
            }
            val baseLabel = if (minutesWhite == minutesBlack) "$minutesWhite+$inc" else "${minutesWhite}v${minutesBlack}+$inc"
            val fullLabel = if (dly > 0) "$baseLabel (d$dly)" else baseLabel
            return TimeControlConfig(
                label = fullLabel,
                category = cat,
                initialSecondsWhite = secW,
                initialSecondsBlack = secB,
                incrementSeconds = inc,
                delaySeconds = dly
            )
        }
    }
}

enum class AppScreenRoute {
    SPLASH,
    ONBOARDING,
    HOME,
    PLAY_MENU,
    GAME,
    AI_COACH,
    ANALYSIS,
    GAME_REVIEW,
    PUZZLES,
    OPENINGS,
    TRAINING,
    TOURNAMENTS,
    STANDALONE_CLOCK,
    PROFILE,
    ARCHIVE,
    THEMES,
    SETTINGS,
    PRIVACY_OFFLINE,
    LICENSES
}
