// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.Nullability
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity
import dev.zacsweers.metro.gradle.analysis.AccessorMetadata
import dev.zacsweers.metro.gradle.analysis.BindingMetadata
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement

private const val MULTIBINDING_ELEMENT_CLASS_ID = "dev/zacsweers/metro/internal/MultibindingElement"

/** Accessor keys and notes, merged across every walk of one target. */
internal class DependencyAccessors(
  target: GraphExtensionType,
  parents: List<ReportContext>,
  private val byDistance: Comparator<String>,
) {
  private val reserved = mutableSetOf<String>()
  private val reusable: Map<String, List<AccessorMetadata>>
  private val candidates = mutableMapOf<String, AccessorCandidate>()

  /** Keys that no accessor can cover. Each has a note in [notes]. */
  private val excludedKeys = mutableSetOf<String>()

  /** Things to change by hand, in the order they're found. */
  val notes = mutableSetOf<String>()

  init {
    // A contributed interface from a previous run is already visible in its parents.
    val declared =
      parents
        .flatMap { it.report.roots?.accessors.orEmpty() }
        .filter { it.declaringType != target.interfaceFqName && it.name != null }
        .groupBy { it.name!! }

    parents.flatMapTo(reserved) { it.otherMemberNames() }

    // A name can be reused only if every parent declaring it agrees on the key and signature.
    reusable =
      declared
        .filterKeys { name -> name !in reserved }
        .values
        .mapNotNull(::sharedAccessor)
        .groupBy { it.key }

    reserved += declared.keys
  }

  fun emit(
    target: ReportContext,
    binding: BindingMetadata,
    owners: Collection<String>,
    scope: String?,
    isDescendant: Boolean,
    note: String? = null,
  ) {
    val identity = target.accessorIdentity(binding) ?: return
    val candidate =
      candidates.getOrPut(identity.encoded) { AccessorCandidate(binding, identity, scope) }
    candidate.owners += owners
    candidate.requiresSuspend = candidate.requiresSuspend || binding.requiresSuspend
    candidate.isForDescendant = candidate.isForDescendant && isDescendant
    if (note != null) {
      candidate.accessorNotes += note
    }
  }

  private fun ReportContext.accessorIdentity(binding: BindingMetadata): TypeKeyIdentity? {
    val data =
      requireNotNull(binding.identity) {
        "Missing type identity for ${binding.renderedKey}. Recompile with --rerun and reports enabled."
      }
    val identity = Json.decodeFromJsonElement<TypeKeyIdentity>(data)
    require(identity.encoded == binding.key) {
      "Mismatched type identity for ${binding.renderedKey}."
    }

    // Multibinding contributions are internal keys. Only their aggregate can be exposed.
    if (identity.qualifier?.classId == MULTIBINDING_ELEMENT_CLASS_ID) {
      return null
    }

    val type =
      if (typeParameters.isEmpty()) {
        identity.type
      } else {
        identity.type.inExtension(this)
      }

    val inexpressible =
      inexpressiblePart(type, report.extensionClassId)
        ?: identity.qualifier?.let { inexpressiblePart(it, binding.qualifierParameters) }
    if (inexpressible != null) {
      notes +=
        "`${binding.renderedKey}` uses $inexpressible, which a generated interface can't " +
          "declare. Expose it from the parent with a concrete type and add an accessor for it."
      return null
    }

    return TypeKeyIdentity(type, identity.qualifier)
  }

  /** Keeps [key] out of the interface and tells the user what to do instead. */
  fun exclude(key: String, note: String) {
    excludedKeys += key
    notes += note
  }

  fun build(): List<DependencyAccessorSpec> =
    candidates.values
      .filter { it.binding.key !in excludedKeys }
      .sortedBy { it.identity }
      .mapNotNull { it.toSpec() }

  /**
   * Names the accessors. A direct parent's unwrapped root accessor for the same key keeps its name
   * and form, so the parent's declaration becomes an override. Other names come from
   * [TypeKeyIdentity.derivedAccessorName] and avoid every member name the parents' reports list.
   */
  private fun AccessorCandidate.toSpec(): DependencyAccessorSpec? {
    val targets = binding.qualifierTargets
    val allowsProperty = targets == null || AnnotationTarget.PROPERTY in targets
    val allowsGetter = targets != null && AnnotationTarget.PROPERTY_GETTER in targets
    val allowsFunction = targets == null || AnnotationTarget.FUNCTION in targets
    val canUseProperty = !requiresSuspend && (allowsProperty || allowsGetter)
    if (!canUseProperty && !allowsFunction) {
      notes +=
        "The qualifier on `${binding.renderedKey}` can't annotate the required accessor. " +
          "Extend its @Target or expose the binding under a different qualifier."
      return null
    }

    val matches =
      reusable[binding.key].orEmpty().filter { accessor ->
        if (accessor.isProperty) {
          canUseProperty
        } else {
          // A suspend function would force synchronous callers in the new graph to suspend.
          allowsFunction && accessor.isSuspend == requiresSuspend
        }
      }
    val match = matches.firstOrNull()
    if (match != null && matches.size > 1) {
      val forms = matches.joinToString { it.describe() }
      notes +=
        "Parents declare ${binding.renderedKey} with different accessors ($forms). The " +
          "interface uses ${match.describe()}."
    }

    val name = match?.name ?: uniqueName(identity.derivedAccessorName(), reserved)
    val isProperty = match?.isProperty ?: canUseProperty
    return DependencyAccessorSpec(
      key = identity,
      renderedKey = binding.renderedKey,
      qualifierParameters = binding.qualifierParameters,
      name = name,
      isProperty = isProperty,
      isSuspend = requiresSuspend,
      qualifierOnGetter = isProperty && !allowsProperty,
      overridesParentAccessor = match != null,
      ownerGraphs = owners.sortedWith(byDistance),
      scope = scope,
      isForDescendant = isForDescendant,
      notes = accessorNotes.toList(),
    )
  }
}

private class AccessorCandidate(
  val binding: BindingMetadata,
  val identity: TypeKeyIdentity,
  val scope: String?,
) {
  val owners = mutableSetOf<String>()
  val accessorNotes = mutableSetOf<String>()
  var requiresSuspend = false
  var isForDescendant = true
}

/** Other root members reserve names but cannot serve as dependency accessors. */
private fun ReportContext.otherMemberNames(): List<String> {
  val roots = report.roots
  val extensions = report.extensions
  return buildList {
    roots?.injectors?.mapNotNullTo(this) { it.name }
    roots?.implicitAssistedFactories?.mapTo(this) { it.name }
    roots?.lifecycleCallbacks?.mapTo(this) { it.declaration.substringAfterLast('.') }
    extensions?.accessors?.mapNotNullTo(this) { it.name }
    extensions?.factoryAccessors?.mapNotNullTo(this) { it.name }
  }
}

/** A `@Multibinds` declaration must stay separate from the new interface's request. */
private fun sharedAccessor(members: List<AccessorMetadata>): AccessorMetadata? {
  for (member in members) {
    if (member.isInherited || member.isMultibinds) {
      return null
    }
    if (member.wrapperType != null) {
      return null
    }
  }

  // The same declaration can be present in reports for several parents.
  return members.distinctBy { Triple(it.key, it.isProperty, it.isSuspend) }.singleOrNull()
}

private fun AccessorMetadata.describe(): String =
  when {
    isProperty -> "val $name"
    isSuspend -> "suspend fun $name()"
    else -> "fun $name()"
  }

/** A parent can pass its parameters to the extension in any order and under different names. */
private fun TypeIdentity.inExtension(target: ReportContext): TypeIdentity {
  return when (this) {
    is TypeIdentity.TypeParameter -> {
      val argument = copy(nullability = Nullability.NotNull)
      val index = target.typeParameters.indexOfFirst { it.argument == argument }
      if (index < 0) {
        return this
      }

      TypeIdentity.TypeParameter(
        requireNotNull(target.report.extensionClassId),
        index,
        target.typeParameters[index].name,
        nullability,
      )
    }

    is TypeIdentity.Class ->
      copy(
        arguments =
          arguments.map {
            when (it) {
              is TypeArgumentIdentity.Star -> it
              is TypeArgumentIdentity.Projection -> it.copy(type = it.type.inExtension(target))
            }
          },
      )

    else -> this
  }
}

private fun inexpressiblePart(
  qualifier: AnnotationIdentity,
  parameterNames: List<String>?,
): String? {

  // Named arguments can skip a default even when a later argument has a value.
  val hasNames = parameterNames?.size == qualifier.arguments.size
  for (argument in qualifier.arguments) {
    if (hasNames && argument is AnnotationValueIdentity.Absent) {
      continue
    }
    inexpressiblePart(argument)?.let {
      return it
    }
  }
  return null
}

private fun inexpressiblePart(type: TypeIdentity, owner: String? = null): String? {
  return when (type) {
    is TypeIdentity.Class -> {
      type.arguments.firstNotNullOfOrNull { argument ->
        when (argument) {
          is TypeArgumentIdentity.Star -> null
          is TypeArgumentIdentity.Projection -> inexpressiblePart(argument.type, owner)
        }
      }
    }
    is TypeIdentity.TypeParameter ->
      if (type.ownerId == owner) {
        null
      } else {
        "a type parameter"
      }
    is TypeIdentity.Flexible -> "a platform type"
    is TypeIdentity.Intersection -> "an intersection type"
    is TypeIdentity.Unresolved -> "an unresolved type"
  }
}

private fun inexpressiblePart(value: AnnotationValueIdentity): String? {
  return when (value) {
    is AnnotationValueIdentity.Absent -> "a qualifier argument with no value"
    is AnnotationValueIdentity.Unresolved -> "an unresolved qualifier argument"
    is AnnotationValueIdentity.ClassLiteral -> inexpressiblePart(value.type)
    is AnnotationValueIdentity.Array ->
      value.elements.firstNotNullOfOrNull { inexpressiblePart(it) }
    is AnnotationValueIdentity.Nested ->
      value.annotation.arguments.firstNotNullOfOrNull { inexpressiblePart(it) }
    is AnnotationValueIdentity.Constant,
    is AnnotationValueIdentity.EnumEntry -> null
  }
}

/** Returns [base], or [base] with the smallest suffix from 2 up that's free. */
private fun uniqueName(base: String, reserved: MutableSet<String>): String {
  var candidate = base
  var suffix = 2
  while (!reserved.add(candidate)) {
    candidate = "$base$suffix"
    suffix++
  }
  return candidate
}
