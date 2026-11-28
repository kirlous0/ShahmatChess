package com.shahmat.chess.training

import kotlinx.serialization.Serializable

@Serializable
data class EndgameDrill(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val fen: String,
    val goalEn: String,
    val goalAr: String,
    val keyPrincipleEn: String,
    val keyPrincipleAr: String,
    val difficultyStars: Int
)

@Serializable
data class AnalysisPracticePosition(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val fen: String,
    val candidateSans: List<String>,
    val bestSan: String,
    val gmExplanationEn: String,
    val gmExplanationAr: String
)

@Serializable
data class JourneyStage(
    val stageNumber: Int,
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val focusArea: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val recommendedMode: String,
    val targetXp: Int
)

object TrainingCurriculumCatalog {

    val endgameDrills: List<EndgameDrill> = listOf(
        EndgameDrill(
            id = "eg_kq_k",
            titleEn = "Queen & King Checkmate",
            titleAr = "كش مات بالوزير والملك",
            fen = "8/8/8/3k4/8/8/4Q3/4K3 w - - 0 1",
            goalEn = "Drive the enemy King to the edge using the Knight-distance box without causing stalemate.",
            goalAr = "احصر ملك الخصم نحو حافة الرقعة بخطوات الحصان مع الحذر من الـ Stalemate.",
            keyPrincipleEn = "Shrink the Queen's box first, then bring your King to deliver mate.",
            keyPrincipleAr = "قلّص صندوق حركة ملك الخصم بالوزير أولًا ثم قرّب ملكك للحسم.",
            difficultyStars = 1
        ),
        EndgameDrill(
            id = "eg_kr_k",
            titleEn = "Rook & King Box Mate",
            titleAr = "كش مات بالرخ والملك",
            fen = "8/8/8/4k3/8/8/R7/4K3 w - - 0 1",
            goalEn = "Cut off ranks with the Rook and use King opposition to force back-rank checkmate.",
            goalAr = "اقطع الصفوف بالرخ واستخدم مقابلة الملكين لدفع ملك الخصم نحو الحافة.",
            keyPrincipleEn = "Wait with a Rook tempo move when needed so the enemy King steps into opposition!",
            keyPrincipleAr = "استخدم نقلة انتظار بالرخ لإجبار ملك الخصم على الدخول في المقابلة المباشرة.",
            difficultyStars = 2
        ),
        EndgameDrill(
            id = "eg_opposition",
            titleEn = "Direct King & Pawn Opposition",
            titleAr = "المقابلة المباشرة في نهاية الملك والبيدق",
            fen = "4k3/8/8/8/4P3/4K3/8/8 w - - 0 1",
            goalEn = "Advance your King in front of the pawn and seize opposition to escort promotion.",
            goalAr = "قدّم الملك أمام البيدق أولًا وانتزع المقابلة لتأمين مربع الترقية e8.",
            keyPrincipleEn = "King MUST lead IN FRONT of the pawn (1.Kd4! not 1.e5?).",
            keyPrincipleAr = "قاعدة ذهبية: الملك يتقدم أمام البيدق (1.Kd4!) وليس خلفه.",
            difficultyStars = 2
        ),
        EndgameDrill(
            id = "eg_lucena",
            titleEn = "The Lucena Position (Building a Bridge)",
            titleAr = "وضع لوسينا الشهير (بناء الجسر)",
            fen = "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1",
            goalEn = "Win a theoretical Rook + Pawn vs Rook endgame by building a 4th-rank Rook bridge.",
            goalAr = "احسم نهاية الرخ والبيدق عبر تقنية بناء الجسر على الصف الرابع (1.Rc4!).",
            keyPrincipleEn = "Play Rc1-c4 first so when your King emerges and faces checks, Rc4 blocks on b4!",
            keyPrincipleAr = "ضع الرخ في الصف الرابع 1.Rc4 أولًا لتغطية الملك من الكشات المتكررة لاحقًا.",
            difficultyStars = 4
        ),
        EndgameDrill(
            id = "eg_philidor",
            titleEn = "Philidor Third-Rank Defense",
            titleAr = "دفاع فيليدور على الصف الثالث",
            fen = "4k3/R7/8/3KP3/8/8/8/4r3 b - - 0 1",
            goalEn = "Hold the draw as Black by cutting off White's King along the 6th rank (3rd rank from Black's side).",
            goalAr = "حقق التعادل بوضع الرخ على الصف السادس لمنع تقدم ملك الأبيض، ثم الكش من الخلف عند تقدم البيدق.",
            keyPrincipleEn = "Play ...Re6! preventing Kd6; only drop to ...Re1 checks AFTER the pawn steps to e6.",
            keyPrincipleAr = "العب ...Re6 لمنع تقدم الملك، وعندما يدفع البيدق إلى e6 انتقل للخلف ووجّه كشات لا تنتهي.",
            difficultyStars = 4
        ),
        EndgameDrill(
            id = "eg_zugzwang",
            titleEn = "Mutual Zugzwang Breakthrough",
            titleAr = "اختراق الزوغزوانغ المتبادل",
            fen = "8/8/p1p5/1p5p/1P5p/8/PPP4P/3K2k1 w - - 0 1",
            goalEn = "Place your opponent in Zugzwang where every legal move loses critical pawns.",
            goalAr = "ضع خصمك في موقف زوغزوانغ بحيث تؤدي أي نقلة متاحة له لانهيار جناحه.",
            keyPrincipleEn = "Calculate precise King triangulation before touching fixed pawns.",
            keyPrincipleAr = "استثمر مناورات الملك المثلثية لنقل واجب الحركة إلى الخصم.",
            difficultyStars = 5
        )
    )

    val analysisPracticePositions: List<AnalysisPracticePosition> = listOf(
        AnalysisPracticePosition(
            id = "ap_outpost_d5",
            titleEn = "Sicilian Sveshnikov — Seizing the d5 Outpost",
            titleAr = "الصقلي سفيشنيكوف — السيطرة على مربع الارتكاز d5",
            fen = "r1bq1rk1/pp2ppbp/2np1np1/8/3NP3/2N1BP2/PPPQ2PP/R3KB1R w KQ - 3 9",
            candidateSans = listOf("O-O-O", "Bc4", "Nd5", "g4"),
            bestSan = "O-O-O",
            gmExplanationEn = "O-O-O completes development, connects Rooks on the central d-file, and prepares Bh6 + h4 kingside storm.",
            gmExplanationAr = "التبييت الطويل O-O-O يكمل الانتشار ويربط الرخاخ على عمود d المركزي تمهيدًا لـ Bh6 وh4."
        ),
        AnalysisPracticePosition(
            id = "ap_greek_gift",
            titleEn = "Classical Bxh7+ Greek Gift Evaluation",
            titleAr = "تقييم تضحية الفيل الكلاسيكية Bxh7+",
            fen = "r1bq1rk1/ppp2ppp/2np4/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQ1RK1 w - - 0 7",
            candidateSans = listOf("Bg5", "Be3", "Bxf7+", "Na4"),
            bestSan = "Bg5",
            gmExplanationEn = "Premature Bxf7+ fails here because Black's King is safe; Bg5! pins Nf6 and creates genuine positional pressure.",
            gmExplanationAr = "التضحية المتسرعة Bxf7+ غير سليمة هنا؛ بينما Bg5 تربط الحصان وتخلق ضغطًا استراتيجيًا مزعجًا."
        ),
        AnalysisPracticePosition(
            id = "ap_rook_7th",
            titleEn = "Invading the Open c-File & 7th Rank",
            titleAr = "غزو العمود المفتوح والصف السابع",
            fen = "2r3k1/pp3ppp/4p3/3pP3/3P4/2P5/PP4PP/2R3K1 w - - 0 22",
            candidateSans = listOf("Kf2", "Rf1", "b3", "a3"),
            bestSan = "Kf2",
            gmExplanationEn = "In simplified Rook endings, centralizing the King immediately via Kf2-e3 outvalues passive pawn moves!",
            gmExplanationAr = "في نهايات الرخاخ المتكافئة، تفعيل الملك فورًا نحو المركز عبر Kf2-e3 أهم من تحريك البيادق الجانبية."
        ),
        AnalysisPracticePosition(
            id = "ap_back_rank_deflection",
            titleEn = "Deflecting the Back-Rank Defender",
            titleAr = "إبعاد المدافع عن الصف الأخير",
            fen = "3r2k1/5ppp/8/8/8/2Q5/5PPP/3R2K1 w - - 0 28",
            candidateSans = listOf("Rxd8#", "Qc8", "Qa5", "h3"),
            bestSan = "Rxd8#",
            gmExplanationEn = "Always check forcing checks first! Black's back rank is unguarded—Rxd8# is immediate checkmate.",
            gmExplanationAr = "افحص النقلات الإجبارية والكشات أولًا دائمًا! الصف الأخير للأسود بلا متنفس وRxd8# كش مات فوري."
        )
    )

    fun buildPersonalizedJourney(weakestArea: String): List<JourneyStage> {
        val base = listOf(
            JourneyStage(
                1, "stage_foundations",
                "King Safety & Piece Coordination", "أمان الملك وتناغم القطع",
                "KING_SAFETY",
                "Eliminate undefended pieces, castle on time, and master basic checkmates.",
                "التخلص من ترك القطع بلا حماية، التبييت في الوقت المناسب، وإتقان الكش مات الأساسي.",
                "AI_COACH", 100
            ),
            JourneyStage(
                2, "stage_tactics",
                "Tactical Sharpness (Forks, Pins & Skewers)", "الحدة التكتيكية (الشوكة والربط والسيخ)",
                "TACTICS",
                "Build rapid pattern recognition across 1,500 verified offline tactical puzzles.",
                "بناء سرعة البديهة التكتيكية عبر حل الألغاز المصنفة واكتشاف التهديدات المزدوجة.",
                "PUZZLES", 250
            ),
            JourneyStage(
                3, "stage_openings",
                "Opening Principles & Traps", "إتقان الافتتاحيات والفخاخ الشهيرة",
                "OPENING",
                "Build a reliable White and Black repertoire and punish early opening mistakes.",
                "بناء ذخيرة افتتاحيات متينة بالأبيض والأسود وتجنب الفخاخ الافتتاحية الشهيرة.",
                "OPENING_TRAINING", 450
            ),
            JourneyStage(
                4, "stage_strategy",
                "Positional Mastery: Outposts & Open Files", "السيطرة الاستراتيجية والأعمدة المفتوحة",
                "POSITIONAL",
                "Evaluate candidate moves in real master middlegames without relying on luck.",
                "تقييم النقلات المرشحة في وسط الدور وفهم مربعات الارتكاز وهيكل البيادق.",
                "ANALYSIS_PRACTICE", 700
            ),
            JourneyStage(
                5, "stage_endgames",
                "Endgame Precision: Opposition & Lucena", "دقة النهايات: المقابلة ولوسينا وفيليدور",
                "ENDGAME",
                "Convert winning advantages and save difficult Rook & Pawn endgames against Stockfish.",
                "تحويل الأفضليات الطفيفة إلى فوز وإنقاذ النهايات الحرجة أمام المحرك.",
                "ENDGAME_TRAINING", 1000
            ),
            JourneyStage(
                6, "stage_master",
                "Master Gauntlet & Deep Calculation", "تحدي الماستر والحساب العميق",
                "CALCULATION",
                "Compete in Rated Practice & Bot Survival against calibrated 1800–2600 opponents.",
                "مواجهة البوتات المعايرة بمستويات متصاعدة مع مراجعة دقيقة لكل مباراة.",
                "RATED_PRACTICE", 1500
            )
        )
        // Prioritize weakest area highlight while keeping progressive numbering clear
        return base.map { st ->
            if (st.focusArea.equals(weakestArea, ignoreCase = true)) {
                st.copy(
                    titleEn = "★ Priority Focus: ${st.titleEn}",
                    titleAr = "★ أولوية لمستواك: ${st.titleAr}"
                )
            } else st
        }
    }
}
