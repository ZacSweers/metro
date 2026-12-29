// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import dev.zacsweers.metro.compiler.diagnostics.DiagnosticHeadlines
import dev.zacsweers.metro.compiler.diagnostics.DiagnosticSection
import dev.zacsweers.metro.compiler.diagnostics.LocatedItem
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnosticId
import dev.zacsweers.metro.compiler.diagnostics.MetroSeverity
import dev.zacsweers.metro.compiler.diagnostics.Note
import dev.zacsweers.metro.compiler.diagnostics.Style
import dev.zacsweers.metro.compiler.diagnostics.Text
import dev.zacsweers.metro.compiler.diagnostics.TraceEntry
import dev.zacsweers.metro.compiler.diagnostics.buildText
import dev.zacsweers.metro.compiler.diagnostics.textOf
import org.jetbrains.kotlin.name.FqName

/**
 * Adapts binding-graph data into structured diagnostic sections.
 *
 * These helpers stay in the graph package so generic graph validation and IR-specific reporting use
 * the same type-key, trace, and chain rendering inputs.
 *
 * Type spans use [BaseTypeKey.renderDiagnostic], so a key prints the way an error report shows it.
 */
public fun BaseTypeKey<*, *, *>.toTypeSpan(): Text.Span.Type =
  Text.Span.Type(
    fqName = renderDiagnostic(short = false),
    simpleRender = renderDiagnostic(short = true),
    fqRender = renderDiagnostic(short = false),
  )

public fun BaseTypeKey<*, *, *>.toText(): Text = Text(listOf(toTypeSpan()))

public fun BaseContextualTypeKey<*, *, *>.toTypeSpan(): Text.Span.Type =
  Text.Span.Type(
    fqName = renderDiagnostic(short = false),
    simpleRender = renderDiagnostic(short = true),
    fqRender = renderDiagnostic(short = false),
  )

public fun BaseContextualTypeKey<*, *, *>.toText(): Text = Text(listOf(toTypeSpan()))

public fun BaseBindingStack.BaseEntry<*, *, *>.toTraceEntry(): TraceEntry =
  TraceEntry(
    key = displayTypeKey.toText(),
    usage = usage,
    context = graphContext?.let(::textOf),
  )

/** Converts a non-root binding stack to a trace section, or null when there is nothing to show. */
public fun BaseBindingStack<*, *, *, *, *>.toTraceSection(): DiagnosticSection.BindingTrace? {
  if (graphFqName == FqName.ROOT || entries.isEmpty()) return null
  return DiagnosticSection.BindingTrace(
    graphName = graphFqName.asString(),
    entries = entries.map { it.toTraceEntry() },
  )
}

/**
 * Builds the compact dependency path rendered under a missing-binding headline.
 *
 * The chain is a quick summary, for example `AppGraph.repo -> RepositoryImpl -> Dependency`. The
 * detailed trace section still carries the full binding context. Returns null when the stack is too
 * shallow for the summary to add useful signal.
 */
public fun BaseBindingStack<*, *, *, *, *>.toChainSection(): DiagnosticSection.Chain? {
  // entries[0] is innermost, usually the missing type. Render the chain from the graph outward.
  val outermost = entries.lastOrNull() ?: return null
  val explicitRoot = outermost.chainRoot
  if (entries.size < 2 && explicitRoot == null) return null
  val outermostFirst = entries.asReversed()
  val items = buildList {
    // The outermost entry is usually the graph accessor. Its context, such as `AppGraph.repo`, is a
    // better chain root than the accessor return type.
    if (explicitRoot != null) {
      add(textOf(explicitRoot))
    } else if (outermost.isSynthetic && outermost.graphContext != null) {
      add(textOf(outermost.graphContext!!))
    }
    for (entry in outermostFirst) {
      add(entry.displayTypeKey.toText())
    }
  }
  return if (items.size < 2) null else DiagnosticSection.Chain(items)
}

/** A private `@Multibinds` declaration can request its own collection inside the graph. */
public inline fun privateBindingAccessorDiagnostic(
  hasPrivateBinding: Boolean,
  declaresPrivateMultibinds: Boolean,
  renderKey: () -> String,
): MetroDiagnostic? {
  if (!hasPrivateBinding || declaresPrivateMultibinds) {
    return null
  }

  return MetroDiagnostic(
    id = MetroDiagnosticId.PRIVATE_BINDING_ERROR,
    severity = MetroSeverity.ERROR,
    title =
      textOf(
        "Cannot expose @GraphPrivate binding '${renderKey()}' as a graph accessor. @GraphPrivate bindings are confined to the graph they are provided in.",
      ),
  )
}

/** Shows the two declarations that disagree about whether a collection may be empty. */
public fun conflictingMultibindsDiagnostic(
  typeKey: BaseTypeKey<*, *, *>,
  allowsEmpty: LocationDiagnostic,
  requiresEntries: LocationDiagnostic,
): MetroDiagnostic {
  return MetroDiagnostic(
    id = MetroDiagnosticId.MULTIBINDING_CONFLICT,
    severity = MetroSeverity.ERROR,
    title =
      buildText {
        appendCode("@Multibinds")
        append(" declarations for ")
        append(typeKey.toText())
        append(" disagree on ")
        appendCode("allowEmpty")
      },
    sections =
      listOf(
        DiagnosticSection.Locations(
          textOf("Allows an empty collection:"),
          listOf(allowsEmpty.toLocatedItem()),
        ),
        DiagnosticSection.Locations(
          textOf("Requires at least one entry:"),
          listOf(requiresEntries.toLocatedItem()),
        ),
      ),
    notes =
      listOf(
        Note.help(
          "Use the same value for `allowEmpty` on both declarations. It defaults to `false`.",
        ),
      ),
  )
}

/** The diagnostic for a multibinding with no contributions that does not allow empty. */
public fun emptyMultibindingDiagnostic(
  typeKey: BaseTypeKey<*, *, *>,
  extraNotes: List<Note> = emptyList(),
): MetroDiagnostic {
  return MetroDiagnostic(
    id = MetroDiagnosticId.EMPTY_MULTIBINDING,
    severity = MetroSeverity.ERROR,
    title =
      buildText {
        append("Multibinding ")
        append(typeKey.toText())
        append(" was unexpectedly empty")
      },
    notes =
      buildList {
        add(
          Note.help(
            "annotate its declaration with `@Multibinds(allowEmpty = true)` if it can legitimately be empty",
          ),
        )
        addAll(extraNotes)
      },
  )
}

/** Scope renders for an incompatible-scope diagnostic, disambiguated where short names collide. */
public class IncompatibleScopeRenders(
  public val bindingScope: String,
  public val graphScopes: List<String>,
)

/**
 * Renders the binding scope and graph scopes with short names, upgrading to full renders whenever a
 * binding scope and a graph scope would otherwise print identically.
 */
public fun <S : Any> disambiguateIncompatibleScopes(
  bindingScope: S,
  graphScopes: Collection<S>,
  shortRender: (S) -> String,
  fullRender: (S) -> String,
): IncompatibleScopeRenders {
  val bindingShort = shortRender(bindingScope)
  val graphShorts = graphScopes.map(shortRender)
  val bindingRender = if (bindingShort in graphShorts) fullRender(bindingScope) else bindingShort
  val graphRenders = graphScopes.mapIndexed { index, scope ->
    if (graphShorts[index] == bindingShort) {
      fullRender(scope)
    } else {
      graphShorts[index]
    }
  }
  return IncompatibleScopeRenders(bindingRender, graphRenders)
}

/** The diagnostic for a scoped binding referenced by a graph without a matching scope. */
public fun incompatibleScopeDiagnostic(
  graphName: String,
  renders: IncompatibleScopeRenders,
  trace: DiagnosticSection.BindingTrace?,
  notes: List<Note> = emptyList(),
): MetroDiagnostic {
  return MetroDiagnostic(
    id = MetroDiagnosticId.INCOMPATIBLY_SCOPED_BINDINGS,
    severity = MetroSeverity.ERROR,
    title =
      buildText {
        append(graphName, Style.EMPHASIS)
        if (renders.graphScopes.isEmpty()) {
          append(" (unscoped) may not reference scoped bindings")
        } else {
          append(
            " (scopes ${renders.graphScopes.joinToString { "'$it'" }}) may not reference bindings from different scopes",
          )
        }
      },
    sections = listOfNotNull(trace),
    notes = notes,
  )
}

/** The diagnostic for map multibinding contributions that share the same map key. */
public fun duplicateMapKeysDiagnostic(
  typeKey: BaseTypeKey<*, *, *>,
  mapKeyRender: String,
  locations: List<LocatedItem>,
  trace: DiagnosticSection.BindingTrace? = null,
  extraNotes: List<Note> = emptyList(),
): MetroDiagnostic {
  return MetroDiagnostic(
    id = MetroDiagnosticId.DUPLICATE_MAP_KEYS,
    severity = MetroSeverity.ERROR,
    title =
      buildText {
        append(DiagnosticHeadlines.DUPLICATE_MAP_KEYS_PREFIX)
        append(typeKey.toText())
      },
    sections =
      buildList {
        add(
          DiagnosticSection.Locations(
            header = textOf("The following bindings contribute the same map key '$mapKeyRender'"),
            items = locations,
          ),
        )
        trace?.let(::add)
      },
    notes = extraNotes,
  )
}

/**
 * The diagnostic for a graph extension binding that replaces a binding inherited from an ancestor
 * graph.
 *
 * [ancestorGraphName] is the nearest ancestor that declares [typeKey]. Pass false for
 * [ancestorBindingCanBePrivate] when the inherited binding is a scoped `@Inject` class.
 */
public fun parentBindingOverrideDiagnostic(
  typeKey: BaseTypeKey<*, *, *>,
  severity: MetroSeverity,
  graphName: String,
  ancestorGraphName: String,
  locations: List<LocatedItem>,
  inheritedLocations: List<LocatedItem>,
  extraNotes: List<Note> = emptyList(),
  ancestorBindingCanBePrivate: Boolean = true,
): MetroDiagnostic {
  // A scoped @Inject class isn't declared in a graph, so @GraphPrivate can't hide it.
  val help =
    if (ancestorBindingCanBePrivate) {
      "give one of the bindings a qualifier, or mark the ancestor's binding @GraphPrivate"
    } else {
      "give one of the bindings a qualifier"
    }

  return MetroDiagnostic(
    id = MetroDiagnosticId.PARENT_BINDING_OVERRIDE,
    severity = severity,
    title =
      buildText {
        append(graphName, Style.EMPHASIS)
        append(" overrides ")
        append(typeKey.toText())
        append(" inherited from ")
        append(ancestorGraphName, Style.EMPHASIS)
      },
    sections =
      listOf(
        DiagnosticSection.Locations(
          header = textOf("Declared in $graphName"),
          items = locations,
        ),
        DiagnosticSection.Locations(
          header = textOf("Inherited from $ancestorGraphName"),
          items = inheritedLocations,
        ),
      ),
    notes =
      buildList {
        addAll(extraNotes)
        add(Note.help(help))
      },
  )
}

/** Explains how distinct map key annotations can emit the same key. */
public fun unwrappedMapKeysNote(mapKeys: List<String>): Note {
  return Note.note(
    "These bindings use ${mapKeys.joinToString()} with unwrapValue = true. " +
      "Metro uses the value inside each annotation as the map key, and those values are equal.",
  )
}
