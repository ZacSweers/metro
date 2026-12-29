-- Copyright (C) 2026 Zac Sweers
-- SPDX-License-Identifier: Apache-2.0

/-!
# MetroSort contract

A model of the contract that `analyze` in `MetroSort.kt` follows, with proofs of the facts that its
deferral search and its tests rely on.

These proofs cover the model in this file. `AnalysisContractTest` ties the Kotlin to the rules by
checking `analyze` against `ContractRule` on every three-vertex graph.

The model covers three of those rules: `ORDER_EDGES`, `HARD_CYCLE` and `MINIMAL_DEFERRALS`. It has
no roots, components or deferral priority. Read a `Graph` as the part of the dependency graph that
the roots reach.

Run `lean MetroSort.lean` in this directory to check the file. It prints nothing when every proof
holds. It needs core Lean only, and no build or CI step runs it.
-/

namespace MetroSort

/-- `Reaches E u v` holds when one or more edges of `E` lead from `u` to `v`. -/
inductive Reaches (E : Nat → Nat → Prop) : Nat → Nat → Prop
  | step {u v : Nat} : E u v → Reaches E u v
  | trans {u v w : Nat} : E u v → Reaches E v w → Reaches E u w

/-- No vertex reaches itself. -/
def Acyclic (E : Nat → Nat → Prop) : Prop := ∀ v, ¬ Reaches E v v

/-- A path stays a path when the graph gains edges. -/
theorem Reaches.mono {E E' : Nat → Nat → Prop} (h : ∀ u v, E u v → E' u v) :
    ∀ {u v}, Reaches E u v → Reaches E' u v := by
  intro u v r
  induction r with
  | step e => exact .step (h _ _ e)
  | trans e _ ih => exact .trans (h _ _ e) ih

/-- Two paths that meet join into one. -/
theorem Reaches.append {E : Nat → Nat → Prop} {u v w : Nat}
    (first : Reaches E u v) (second : Reaches E v w) : Reaches E u w := by
  induction first with
  | step e => exact .trans e second
  | trans e _ ih => exact .trans e (ih second)

/-- A dependency graph over vertex ids, as in `AnalysisInput`. `edge u v` means `u` depends on `v`.
`deferrable u v` marks an edge that `u` drops when it's deferred, like a `Provider<V>` parameter. -/
structure Graph where
  edge : Nat → Nat → Prop
  deferrable : Nat → Nat → Prop

namespace Graph

variable (g : Graph)

/-- The edges that constrain creation order once the vertices in `D` are deferred. -/
def hard (D : Nat → Prop) (u v : Nat) : Prop := g.edge u v ∧ ¬ (g.deferrable u v ∧ D u)

/-- The edges that no deferral drops. -/
def eager (u v : Nat) : Prop := g.edge u v ∧ ¬ g.deferrable u v

/-- Deferring `D` leaves no cycle. -/
def Breaks (D : Nat → Prop) : Prop := Acyclic (g.hard D)

/-- `ORDER_EDGES`. Every edge that `D` doesn't drop points to an earlier position. -/
def RespectsOrder (D : Nat → Prop) (pos : Nat → Nat) : Prop :=
  ∀ u v, g.hard D u v → pos v < pos u

/-- `MINIMAL_DEFERRALS`. Dropping any one vertex from `D` brings a cycle back. -/
def Irredundant (D : Nat → Prop) : Prop := ∀ x, D x → ¬ g.Breaks (fun v => D v ∧ v ≠ x)

/-- No smaller set inside `D` breaks every cycle. -/
def InclusionMinimal (D : Nat → Prop) : Prop :=
  ∀ D' : Nat → Prop, (∀ v, D' v → D v) → (∃ x, D x ∧ ¬ D' x) → ¬ g.Breaks D'

/-! ## Certificates

`analyze` returns either an order with its deferrals or a hard cycle. Each one proves its own claim,
so a test only has to check it. -/

/-- An order is a certificate. If every remaining edge points to an earlier position, the deferrals
broke every cycle. -/
theorem breaks_of_order {D : Nat → Prop} {pos : Nat → Nat} (h : g.RespectsOrder D pos) :
    g.Breaks D := by
  have drops : ∀ {u v}, Reaches (g.hard D) u v → pos v < pos u := by
    intro u v r
    induction r with
    | step e => exact h _ _ e
    | trans e _ ih => exact Nat.lt_trans ih (h _ _ e)
  exact fun _ r => Nat.lt_irrefl _ (drops r)

/-- `HARD_CYCLE`. A cycle of eager edges is a certificate too. No deferrals break it. -/
theorem hard_cycle_unbreakable {v : Nat} (cycle : Reaches g.eager v v) (D : Nat → Prop) :
    ¬ g.Breaks D :=
  fun h => h v (cycle.mono (fun _ _ e => ⟨e.1, fun c => e.2 c.1⟩))

/-- Some deferrals break every cycle exactly when the eager edges have no cycle. `analyze` reports
a hard cycle in one case and an order in the other. -/
theorem breakable_iff_eager_acyclic : (∃ D, g.Breaks D) ↔ Acyclic g.eager := by
  constructor
  · intro ⟨D, h⟩ v cycle
    exact g.hard_cycle_unbreakable cycle D h
  · intro h
    exact ⟨fun _ => True, fun v r => h v (r.mono (fun _ _ e => ⟨e.1, fun d => e.2 ⟨d, trivial⟩⟩))⟩

/-! ## Deferral search

`findMinimalDeferralSet` skips work in three places. Each theorem below is the reason one of them
is safe. -/

/-- Deferring more vertices never adds a cycle. The search gives up once every candidate together
fails, and it drops candidates one at a time, because of this. -/
theorem breaks_mono {D D' : Nat → Prop} (sub : ∀ v, D v → D' v) (h : g.Breaks D) : g.Breaks D' :=
  fun v r => h v (r.mono (fun _ _ e => ⟨e.1, fun c => e.2 ⟨c.1, sub _ c.2⟩⟩))

/-- Checking single removals is enough. If no one vertex can be dropped, no smaller set works. -/
theorem inclusionMinimal_of_irredundant {D : Nat → Prop} (h : g.Irredundant D) :
    g.InclusionMinimal D := by
  intro D' sub ⟨x, hx, hx'⟩ breaks
  apply h x hx
  apply g.breaks_mono _ breaks
  intro v hv
  exact ⟨sub v hv, fun eq => hx' (eq ▸ hv)⟩

/-- `mayBreakLastCycle`. A failed check leaves a cycle whose edges all start on its stack `S`.
Deferring only a vertex `c` off that stack keeps the cycle, so the search skips `c`. -/
theorem cycle_survives {D S : Nat → Prop} {v c : Nat}
    (cycle : Reaches (fun u w => g.hard D u w ∧ S u) v v) (off : ¬ S c) :
    ¬ g.Breaks (fun u => u = c) :=
  fun h => h v (cycle.mono (fun _ _ e => ⟨e.1.1, fun d => off (d.2 ▸ e.2)⟩))

/-- A path either survives deferring `x` as well, or it passes through `x`. -/
private theorem reaches_split {D : Nat → Prop} {x : Nat} :
    ∀ {u v}, Reaches (g.hard D) u v →
      Reaches (g.hard (fun w => D w ∨ w = x)) u v ∨
        ((u = x ∨ Reaches (g.hard D) u x) ∧ Reaches (g.hard D) x v) := by
  intro u v r
  induction r with
  | @step u v e =>
    by_cases hu : u = x
    · subst hu
      exact .inr ⟨.inl rfl, .step e⟩
    · exact .inl (.step ⟨e.1, fun c => c.2.elim (fun d => e.2 ⟨c.1, d⟩) hu⟩)
  | @trans u v w e r ih =>
    by_cases hu : u = x
    · subst hu
      exact .inr ⟨.inl rfl, .trans e r⟩
    · have e' : g.hard (fun w => D w ∨ w = x) u v :=
        ⟨e.1, fun c => c.2.elim (fun d => e.2 ⟨c.1, d⟩) hu⟩
      cases ih with
      | inl r' => exact .inl (.trans e' r')
      | inr h =>
        refine .inr ⟨.inr ?_, h.2⟩
        cases h.1 with
        | inl hv =>
          subst hv
          exact .step e
        | inr hvx => exact .trans e hvx

/-- `isAcyclicAfterRestoringEdges`. If deferring `D` and `x` broke every cycle, a cycle that
appears when `x` gets its edges back passes through `x`. Searching from `x` is enough. -/
theorem breaks_after_restoring {D : Nat → Prop} {x : Nat}
    (before : g.Breaks (fun v => D v ∨ v = x)) (through : ¬ Reaches (g.hard D) x x) :
    g.Breaks D := by
  intro v cycle
  cases g.reaches_split (x := x) cycle with
  | inl r => exact before v r
  | inr h =>
    apply through
    cases h.1 with
    | inl hv =>
      subst hv
      exact h.2
    | inr hvx => exact h.2.append hvx

/-- The `remainingCount == 2` exit. Once neither of two vertices breaks every cycle alone, the
pair has nothing to drop. -/
theorem pair_irredundant {a b : Nat} (ha : ¬ g.Breaks (fun v => v = a))
    (hb : ¬ g.Breaks (fun v => v = b)) : g.Irredundant (fun v => v = a ∨ v = b) := by
  intro x hx breaks
  cases hx with
  | inl hxa =>
    apply hb
    apply g.breaks_mono _ breaks
    intro v ⟨hv, hne⟩
    cases hv with
    | inl h => exact absurd (h.trans hxa.symm) hne
    | inr h => exact h
  | inr hxb =>
    apply ha
    apply g.breaks_mono _ breaks
    intro v ⟨hv, hne⟩
    cases hv with
    | inl h => exact h
    | inr h => exact absurd (h.trans hxb.symm) hne

end Graph

/-! ## Checks to run

The certificate rules again, as functions over edge lists. Each comes with a proof that a passing
check gives the property above. `certificateViolation` in the Kotlin tests makes these checks too. -/

/-- A finite graph as two edge lists, like the `analysisInput` test builder takes. -/
structure EdgeList where
  eager : List (Nat × Nat)
  deferrable : List (Nat × Nat)

namespace EdgeList

variable (l : EdgeList)

def toGraph : Graph where
  edge u v := (u, v) ∈ l.eager ∨ (u, v) ∈ l.deferrable
  deferrable u v := (u, v) ∈ l.deferrable

/-- `ORDER_EDGES`. Every edge has a deferred source or points to an earlier slot in `order`. -/
def respectsOrder (deferred order : List Nat) : Bool :=
  l.eager.all (fun (u, v) => order.idxOf v < order.idxOf u) &&
    l.deferrable.all (fun (u, v) => deferred.contains u || order.idxOf v < order.idxOf u)

theorem respectsOrder_sound {deferred order : List Nat}
    (h : l.respectsOrder deferred order = true) : l.toGraph.Breaks (fun v => v ∈ deferred) := by
  apply l.toGraph.breaks_of_order (pos := order.idxOf)
  intro u v ⟨he, hsoft⟩
  simp [respectsOrder] at h
  cases he with
  | inl hin => exact h.1 u v hin
  | inr hin =>
    cases h.2 u v hin with
    | inl hd => exact absurd ⟨hin, hd⟩ hsoft
    | inr hlt => exact hlt

def isEager (u v : Nat) : Bool := l.eager.contains (u, v) && !l.deferrable.contains (u, v)

/-- Follows eager edges from `current` through `rest` and then to `last`. -/
def eagerPath (last : Nat) : Nat → List Nat → Bool
  | current, [] => l.isEager current last
  | current, next :: rest => l.isEager current next && eagerPath last next rest

/-- `HARD_CYCLE`. Each vertex has an eager edge to the next one, and the last to the first. -/
def isEagerCycle : List Nat → Bool
  | [] => false
  | first :: rest => l.eagerPath first first rest

theorem isEager_sound {u v : Nat} (h : l.isEager u v = true) : l.toGraph.eager u v := by
  simp [isEager] at h
  exact ⟨.inl h.1, h.2⟩

theorem eagerPath_sound {last : Nat} {rest : List Nat} :
    ∀ {current : Nat}, l.eagerPath last current rest = true →
      Reaches l.toGraph.eager current last := by
  induction rest with
  | nil =>
    intro current h
    exact .step (l.isEager_sound h)
  | cons next rest ih =>
    intro current h
    simp [eagerPath] at h
    exact .trans (l.isEager_sound h.1) (ih h.2)

theorem isEagerCycle_sound {cycle : List Nat} (h : l.isEagerCycle cycle = true)
    (D : Nat → Prop) : ¬ l.toGraph.Breaks D := by
  cases cycle with
  | nil => simp [isEagerCycle] at h
  | cons first rest => exact l.toGraph.hard_cycle_unbreakable (l.eagerPath_sound h) D

end EdgeList

/-! ## Examples -/

/-- `A <-> B` from the `metroSort` KDoc. A is 0, B is 1, and `B -> A` is a `Provider<A>`. -/
def providerCycle : EdgeList := { eager := [(0, 1)], deferrable := [(1, 0)] }

-- Deferring B and creating it before A passes.
example : providerCycle.respectsOrder [1] [1, 0] = true := by decide

-- With nothing deferred, neither order passes.
example : providerCycle.respectsOrder [] [1, 0] = false := by decide
example : providerCycle.respectsOrder [] [0, 1] = false := by decide

-- The cycle uses a deferrable edge, so it isn't a hard cycle.
example : providerCycle.isEagerCycle [0, 1] = false := by decide

/-- The same cycle with both edges eager. -/
def eagerCycle : EdgeList := { eager := [(0, 1), (1, 0)], deferrable := [] }

example : eagerCycle.isEagerCycle [0, 1] = true := by decide

end MetroSort
