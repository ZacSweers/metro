-- Copyright (C) 2026 Zac Sweers
-- SPDX-License-Identifier: Apache-2.0
import MetroSort

/-!
# Graph analysis contracts

Proofs behind the checks that `GraphAnalysisContractTest` makes on the Gradle plugin's graph
analysis. Each analyzer returns a table. Each section below gives conditions on such a table that a
test can check one edge at a time, and proves that a table meeting them is the right answer.

The sections cover `LongestPath`, `Dominators` and `GraphAnalyzer.computePathsToRoot`. Betweenness
centrality isn't modeled. `Dominators` adds a virtual root above the in-degree-0 nodes, and this
file states dominance from those nodes directly.

These proofs cover the model in this file. The test ties the Kotlin to the first three sections by
checking their conditions on every acyclic graph of up to five nodes. No test checks the conditions
of the last section.

Run `lake build` in this directory to check the file. It prints an error when a proof fails.
-/

namespace GraphAnalysis

open MetroSort (Reaches Acyclic)

/-- `Walk E s v p` holds when `p` lists the vertices of a walk from `s` to `v` along edges of `E`,
with `v` first. One vertex alone is a walk. -/
inductive Walk (E : Nat → Nat → Prop) (s : Nat) : Nat → List Nat → Prop
  | start : Walk E s s [s]
  | step {u v : Nat} {p : List Nat} : Walk E s u p → E u v → Walk E s v (v :: p)

namespace Walk

variable {E : Nat → Nat → Prop} {s v : Nat} {p : List Nat}

/-- A walk visits the vertex it ends on. -/
theorem last_mem (w : Walk E s v p) : v ∈ p := by
  cases w <;> simp

/-- An edge into the first vertex makes a longer walk. -/
theorem prepend {t : Nat} (e : E t s) (w : Walk E s v p) : Walk E t v (p ++ [t]) := by
  induction w with
  | start => exact (Walk.start (E := E) (s := t)).step e
  | step _ e' ih => exact ih.step e'

end Walk

/-! ## Longest path

`LongestPath.computeLengths` fills a table `h`, where `h v` counts the vertices on the longest walk
that starts at `v`. -/

/-- The conditions that `h` has to meet. -/
structure Heights (E : Nat → Nat → Prop) (h : Nat → Nat) : Prop where
  /-- `HEIGHT_POSITIVE`. A vertex alone is a walk of one. -/
  positive : ∀ v, 1 ≤ h v
  /-- `HEIGHT_DROPS`. An edge adds at least one vertex. -/
  drops : ∀ u v, E u v → h v + 1 ≤ h u
  /-- `HEIGHT_TIGHT`. A vertex above 1 has a successor exactly one lower. -/
  tight : ∀ v, h v = 1 ∨ ∃ w, E v w ∧ h v = h w + 1

namespace Heights

variable {E : Nat → Nat → Prop} {h : Nat → Nat}

/-- No walk from `s` has more than `h s` vertices. -/
theorem walk_le (H : Heights E h) {s v : Nat} {p : List Nat} (w : Walk E s v p) :
    p.length ≤ h s := by
  have bound : p.length + h v ≤ h s + 1 := by
    induction w with
    | start =>
      simp only [List.length_singleton]
      omega
    | step _ e ih =>
      have := H.drops _ _ e
      simp only [List.length_cons]
      omega
  have := H.positive v
  omega

/-- Some walk from `v` has exactly `h v` vertices. -/
theorem attained (H : Heights E h) (v : Nat) : ∃ w p, Walk E v w p ∧ p.length = h v := by
  have upTo : ∀ n v, h v ≤ n → ∃ w p, Walk E v w p ∧ p.length = h v := by
    intro n
    induction n with
    | zero =>
      intro v le
      have := H.positive v
      omega
    | succ n ih =>
      intro v le
      cases H.tight v with
      | inl one => exact ⟨v, [v], .start, by simp [one]⟩
      | inr next =>
        obtain ⟨w, e, eq⟩ := next
        obtain ⟨x, p, walk, len⟩ := ih w (by omega)
        exact ⟨x, p ++ [v], walk.prepend e, by simp [len, eq]⟩
  exact upTo (h v) v (Nat.le_refl _)

/-- A vertex with a predecessor is below it. `longestPathLength` and `paths` read the maximum off
the in-degree-0 nodes because of this. -/
theorem pred_lt (H : Heights E h) {u v : Nat} (e : E u v) : h v < h u := H.drops u v e

end Heights

/-- A table that drops along every edge exists only for an acyclic graph. `computeLengths` has to
reject a cycle, and it does. -/
theorem acyclic_of_drops {E : Nat → Nat → Prop} {h : Nat → Nat}
    (drops : ∀ u v, E u v → h v + 1 ≤ h u) : Acyclic E := by
  have lower : ∀ {u v}, Reaches E u v → h v < h u := by
    intro u v r
    induction r with
    | step e => exact drops _ _ e
    | trans e _ ih => exact Nat.lt_trans ih (drops _ _ e)
  exact fun _ r => Nat.lt_irrefl _ (lower r)

/-! ## Dominators

`Dominators.dominatedBy` returns, for each node, the nodes it dominates. -/

/-- No edge points to `v`. Dominance counts walks from these vertices. -/
def Source (E : Nat → Nat → Prop) (v : Nat) : Prop := ∀ u, ¬ E u v

/-- `d` is on every walk from a source to `v`. -/
def Dominates (E : Nat → Nat → Prop) (d v : Nat) : Prop :=
  ∀ s p, Source E s → Walk E s v p → d ∈ p

/-- `DOMINATOR_EQUATIONS`. `D d v` is a claim that `d` dominates `v`. The claim has to hold exactly
when `d` is `v`, or `v` has predecessors and `d` is claimed for each of them. -/
def DominatorEquations (E : Nat → Nat → Prop) (D : Nat → Nat → Prop) : Prop :=
  ∀ d v, D d v ↔ d = v ∨ (¬ Source E v ∧ ∀ u, E u v → D d u)

/-- Dominance meets the equations on any graph, so the check never rejects the right answer. -/
theorem dominates_equations (E : Nat → Nat → Prop) : DominatorEquations E (Dominates E) := by
  intro d v
  constructor
  · intro dom
    by_cases hd : d = v
    · exact .inl hd
    · refine .inr ⟨?_, ?_⟩
      · intro src
        have := dom v [v] src .start
        simp at this
        exact hd this
      · intro u e s p src w
        have := dom s (v :: p) src (w.step e)
        simp at this
        exact this.resolve_left hd
  · intro h s p src w
    cases h with
    | inl hd => exact hd ▸ w.last_mem
    | inr h =>
      cases w with
      | start => exact absurd src h.1
      | step w' e => exact List.mem_cons_of_mem _ (h.2 _ e s _ src w')

/-- Every claim that meets the equations is true, on any graph. -/
theorem DominatorEquations.sound {E : Nat → Nat → Prop} {D : Nat → Nat → Prop}
    (eqs : DominatorEquations E D) {d v : Nat} (claim : D d v) : Dominates E d v := by
  intro s p src w
  induction w generalizing d with
  | start =>
    cases (eqs d s).mp claim with
    | inl hd => simp [hd]
    | inr h => exact absurd src h.1
  | step _ e ih =>
    cases (eqs d _).mp claim with
    | inl hd => simp [hd]
    | inr h => exact List.mem_cons_of_mem _ (ih (h.2 _ e))

/-- On a graph with a topological order, the equations miss nothing. `rank` is that order. -/
theorem DominatorEquations.complete {E : Nat → Nat → Prop} {D : Nat → Nat → Prop}
    (eqs : DominatorEquations E D) {rank : Nat → Nat} (ordered : ∀ u v, E u v → rank u < rank v)
    {d v : Nat} (dom : Dominates E d v) : D d v := by
  have upTo : ∀ n v, rank v ≤ n → Dominates E d v → D d v := by
    intro n
    induction n with
    | zero =>
      intro v le dom
      cases (dominates_equations E d v).mp dom with
      | inl hd => exact (eqs d v).mpr (.inl hd)
      | inr h =>
        refine (eqs d v).mpr (.inr ⟨h.1, fun u e => ?_⟩)
        have := ordered u v e
        omega
    | succ n ih =>
      intro v le dom
      cases (dominates_equations E d v).mp dom with
      | inl hd => exact (eqs d v).mpr (.inl hd)
      | inr h =>
        refine (eqs d v).mpr (.inr ⟨h.1, fun u e => ?_⟩)
        have := ordered u v e
        exact ih u (by omega) (h.2 u e)
  exact upTo (rank v) v (Nat.le_refl _) dom

/-- On an acyclic graph the equations have one solution, and it's dominance. -/
theorem DominatorEquations.iff_dominates {E : Nat → Nat → Prop} {D : Nat → Nat → Prop}
    (eqs : DominatorEquations E D) {rank : Nat → Nat} (ordered : ∀ u v, E u v → rank u < rank v)
    (d v : Nat) : D d v ↔ Dominates E d v :=
  ⟨eqs.sound, eqs.complete ordered⟩

/-! ## Paths to root

`GraphAnalyzer.computePathsToRoot` returns a path for each node the root reaches. `reached v` says
the node has one, and `dist v` counts its edges. -/

/-- The conditions that the paths have to meet. -/
structure Distances (E : Nat → Nat → Prop) (r : Nat) (reached : Nat → Prop) (dist : Nat → Nat) :
    Prop where
  /-- `DISTANCE_ROOT`. The root reaches itself over no edges. -/
  root : reached r ∧ dist r = 0
  /-- `DISTANCE_CLOSED`. An edge from a reached vertex leads to a reached vertex. -/
  closed : ∀ u v, reached u → E u v → reached v
  /-- `DISTANCE_RELAXED`. That edge adds at most one. -/
  relaxed : ∀ u v, reached u → E u v → dist v ≤ dist u + 1

/-- Every walk from the root ends on a reached vertex and has more than `dist v` vertices. A
reported path with `dist v` edges is then a shortest one, and a vertex with no path has no walk. -/
theorem Distances.walk_ge {E : Nat → Nat → Prop} {r : Nat} {reached : Nat → Prop}
    {dist : Nat → Nat} (H : Distances E r reached dist) {v : Nat} {p : List Nat}
    (w : Walk E r v p) : reached v ∧ dist v + 1 ≤ p.length := by
  induction w with
  | start => exact ⟨H.root.1, by simp [H.root.2]⟩
  | step _ e ih =>
    refine ⟨H.closed _ _ ih.1 e, ?_⟩
    have := H.relaxed _ _ ih.1 e
    simp only [List.length_cons]
    omega

/-! ## Acyclic input

`LongestPath` and the paths to root need an acyclic graph. `GraphAnalyzer` gives them the report's
eager edges, which `analysisEdges` builds from each binding's unwrapped dependencies. -/

/-- `Settled M v` holds when every edge of `M` that leaves `v` leads to a settled vertex. A vertex
with no edges leaving it is settled. -/
inductive Settled (M : Nat → Nat → Prop) : Nat → Prop
  | intro {v : Nat} : (∀ w, M v w → Settled M w) → Settled M v

/-- A settled vertex is on no cycle. -/
theorem Settled.not_cycle {M : Nat → Nat → Prop} {v : Nat} (settled : Settled M v) :
    ¬ Reaches M v v := by
  induction settled with
  | intro _ ih =>
    intro cycle
    cases cycle with
    | step e => exact ih _ e (.step e)
    | trans e r => exact ih _ e (r.append (.step e))

/-- The report's eager edges `M` have no cycle when the compiler accepted the graph and each edge
of `M` meets one of two conditions. Either the compiler treats the edge as eager too, or the edge
points at a settled vertex.

The second covers a binding that the compiler defers without a wrapper. In the report, a graph
input has no eager dependencies, and a graph extension has one on its parent's instance. -/
theorem eager_report_acyclic (g : MetroSort.Graph) {M : Nat → Nat → Prop}
    (agree : ∀ u v, M u v → g.eager u v ∨ Settled M v) (accepted : ∃ D, g.Breaks D) :
    Acyclic M := by
  -- An edge whose target is on a cycle can only meet the first condition.
  have eagerEdge : ∀ {u v}, M u v → Reaches M v v → g.eager u v := by
    intro u v e cycle
    cases agree u v e with
    | inl eager => exact eager
    | inr settled => exact absurd cycle settled.not_cycle
  have eagerPath : ∀ {u v}, Reaches M u v → Reaches M v u → Reaches g.eager u v := by
    intro u v r
    induction r with
    | step e => exact fun back => .step (eagerEdge e (back.append (.step e)))
    | trans e r ih =>
      exact fun back =>
        .trans (eagerEdge e (r.append (back.append (.step e)))) (ih (back.append (.step e)))
  exact fun v cycle => g.breakable_iff_eager_acyclic.mp accepted v (eagerPath cycle cycle)

end GraphAnalysis
