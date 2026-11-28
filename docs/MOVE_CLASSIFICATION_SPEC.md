# Original SHAHMAT Move Classification & Accuracy Specification

> **Originality Notice:** This specification documents SHAHMAT's clean-room, original move classification and accuracy algorithm (`com.shahmat.chess.classification.MoveClassifier`). It does not copy proprietary closed-source code, thresholds, or visual assets from any third-party commercial platform.

---

## 1. Unified-Depth Pre/Post Position Search

Given a position $B_t$, played move $m_t$, and resulting position $B_{t+1}$:
1. Query Stockfish 17 NNUE on $B_t$ with `MultiPV = 2` at unified depth $d$ to obtain top candidate $(m_1^*, E_1)$ and second candidate $(m_2^*, E_2)$.
2. Query Stockfish 17 NNUE on $B_{t+1}$ to obtain evaluation $E_{\text{after}}$ (negated into the mover's perspective).

---

## 2. Logistic Win-Probability Mapping

Centipawn evaluations $c \in [-4000, +4000]$ are mapped to expected win probability $W(c) \in [0, 1]$ using the calibrated fishtest logistic curve:

$$W(c) = \frac{1}{1 + \exp(-0.00368208 \cdot c)}$$

For forced mate scores $\pm M_k$ ($k$ moves to mate):
- Winning mate $+M_k \mapsto \text{clamp}(1.0 - 0.001 \cdot \min(k, 30),\; 0.96,\; 0.999)$
- Losing mate $-M_k \mapsto \text{clamp}(0.001 \cdot \min(k, 30),\; 0.001,\; 0.04)$

The expected win-probability loss of move $m_t$ is:

$$\Delta W = \max\bigl(0,\; W(E_1) - W(E_{\text{after}})\bigr)$$

To reflect player rating context (`playerEstimatedElo`), thresholds scale mildly by factor $\kappa(\text{Elo}) \in [0.85, 1.18]$ so beginners receive fair pedagogical grading without masking genuine blunders.

---

## 3. All 11 Move Categories Decision Rules

Evaluated in strict priority order:

| Rank | Category | Symbol | Decision Rule |
|---|---|---|---|
| 1 | **Forced** | `□` | $|\text{LegalMoves}(B_t)| = 1$. |
| 2 | **Book** | `📖` | Full played SAN prefix exists in the bundled 3,865-line ECO encyclopedia (`plyIndex <= 20`) and $\Delta W \le 0.045$. |
| 3 | **Brilliant** | `!!` | $\Delta W \le 0.022$, post-move position is non-losing ($W(E_{\text{after}}) \ge 0.46$), position was not already trivially won ($W(E_1) \le 0.91$), **and** $m_t$ executes a verified sound material sacrifice (moving piece $\ge 300\text{ cp}$ onto an enemy-attacked square with net immediate material offer $\ge 180\text{ cp}$ or leaving a friendly major/minor piece en prise for tactical compensation). |
| 4 | **Great** | `!` | $\Delta W \le 0.025$ **and** either: (a) *Only Winning/Saving Move*: $W(E_1) - W(E_2) \ge 0.16$ while $m_t = m_1^*$, or (b) $m_t$ finds a forced checkmate $\le 5$ moves when $E_2$ is non-mating. |
| 5 | **Miss** | `✕` | The opponent's immediately preceding move was a `Mistake` or `Blunder` creating a clear tactical Refutation ($W(E_1) \ge 0.72$), and $m_t$ fails to capitalize ($\Delta W \ge 0.13$), yet $W(E_{\text{after}}) \ge 0.35$ (missed win rather than self-mate). |
| 6 | **Best** | `★` | $m_t = m_1^*$ or $\Delta W \le 0.008 \cdot \kappa$. |
| 7 | **Excellent** | `✓` | $\Delta W \le 0.026 \cdot \kappa$. |
| 8 | **Good** | `○` | $\Delta W \le 0.058 \cdot \kappa$. |
| 9 | **Inaccuracy** | `?!` | $\Delta W \le 0.115 \cdot \kappa$. |
| 10 | **Mistake** | `?` | $\Delta W \le 0.220 \cdot \kappa$ (and does not drop a non-losing position directly into forced mate). |
| 11 | **Blunder** | `??` | $\Delta W > 0.220 \cdot \kappa$ **or** overlooks forced mate against the mover from a playable position. |

---

## 4. Per-Move & Game Accuracy vs. Performance Estimate

### Accuracy Score (`0.0% – 100.0%`)
Each non-book ply receives a ply accuracy score:

$$A_i = \text{clamp}\bigl(103.1668 \cdot \exp(-4.354 \cdot \Delta W_i) - 3.1669,\; 0,\; 100\bigr)$$

Game accuracy combines volatility-weighted mean and harmonic mean across all plies of that color so a single catastrophic blunder noticeably lowers overall accuracy even in an otherwise quiet game.

### Game Performance Estimate (`performanceEstimateElo`) — Distinct Metric
SHAHMAT **never** equates Accuracy `%` with Elo (since 98% accuracy in a 10-move quiet exchange does not imply 2700 Elo). Instead, `GameReviewEngine` computes `performanceEstimateElo` separately from reference opponent strength, average centipawn/win-probability loss weighted by position complexity (`W(E_1) - W(E_2)`), and actual game result, clearly labeled as a single-game estimate (`~Elo`).
