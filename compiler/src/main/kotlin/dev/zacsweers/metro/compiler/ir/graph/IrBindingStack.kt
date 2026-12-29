// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import com.jakewharton.picnic.TextAlignment
import com.jakewharton.picnic.renderText
import com.jakewharton.picnic.table
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.MetroLogger
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.decapitalizeUS
import dev.zacsweers.metro.compiler.diagnostics.Note
import dev.zacsweers.metro.compiler.expectAs
import dev.zacsweers.metro.compiler.graph.BaseBindingStack
import dev.zacsweers.metro.compiler.ir.ClassFactory
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.graph.IrBindingStack.Entry
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.resolveOverriddenTypeIfAny
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.withoutLineBreaks
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.isPropertyAccessor
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.isFromJava
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.name.FqName

internal interface IrBindingStack :
  BaseBindingStack<IrClass, IrType, IrTypeKey, Entry, IrBindingStack> {

  override fun copy(): IrBindingStack

  class Entry(
    override val contextKey: IrContextualTypeKey,
    override val usage: String?,
    graphContext: String?,
    val declaration: IrDeclarationWithName?,
    override val displayTypeKey: IrTypeKey = contextKey.typeKey,
    override val diagnosticNotes: List<Note> = emptyList(),
    /**
     * Indicates this entry is informational only and not an actual functional binding that should
     * participate in validation.
     */
    override val isSynthetic: Boolean = false,
    /**
     * Optional deferred-evaluation alternative to [graphContext]. When non-null, this takes
     * precedence and [graphContext] is ignored. The expensive formatting that some factories do
     * (parent traversals, fake-override resolution, buildString) only runs when the stack is
     * actually rendered — i.e. error reports or when logging is enabled.
     */
    graphContextProvider: (() -> String?)? = null,
    override val trailingComment: String? = null,
    override val chainRoot: String? = null,
    /**
     * The key of the binding whose dependency this entry requests. It's null for roots and for
     * entries that don't come from a dependency.
     */
    val requestingKey: IrTypeKey? = null,
  ) : BaseBindingStack.BaseEntry<IrType, IrTypeKey, IrContextualTypeKey> {

    private val graphContextLazy: Lazy<String?> =
      graphContextProvider?.let { lazy(LazyThreadSafetyMode.PUBLICATION, it) }
        ?: lazyOf(graphContext)

    override val graphContext: String?
      get() = graphContextLazy.value

    /**
     * Returns a copy of this entry with [annotation] applied. Used by diagnostics that build a
     * trace from existing entry factories and want to mark specific entries.
     */
    fun withAnnotation(annotation: String?): Entry {
      if (annotation == this.trailingComment) return this
      return Entry(
        contextKey = contextKey,
        usage = usage,
        graphContext = null,
        declaration = declaration,
        displayTypeKey = displayTypeKey,
        isSynthetic = isSynthetic,
        graphContextProvider = { graphContextLazy.value },
        trailingComment = annotation,
        chainRoot = chainRoot,
        requestingKey = requestingKey,
      )
    }

    /** Returns a copy of this entry that records [key] as the requesting binding's key. */
    fun withRequestingKey(key: IrTypeKey): Entry {
      return Entry(
        contextKey = contextKey,
        usage = usage,
        graphContext = null,
        declaration = declaration,
        displayTypeKey = displayTypeKey,
        diagnosticNotes = diagnosticNotes,
        isSynthetic = isSynthetic,
        graphContextProvider = { graphContextLazy.value },
        trailingComment = trailingComment,
        chainRoot = chainRoot,
        requestingKey = key,
      )
    }

    override fun toString(): String = render(FqName("..."), short = true)

    companion object {
      /*
      com.slack.circuit.star.Example1 is requested at
             [com.slack.circuit.star.ExampleGraph] com.slack.circuit.star.ExampleGraph.example1()
       */
      fun requestedAt(contextKey: IrContextualTypeKey, accessor: IrFunction): Entry {
        val declaration =
          if (accessor is IrSimpleFunction) {
            val rawDeclaration = accessor.correspondingPropertySymbol?.owner ?: accessor
            // Inherited accessors resolve to the type that declares them.
            rawDeclaration.originalDeclarationIfOverride().expectAs<IrDeclarationWithName>()
          } else {
            accessor
          }
        return Entry(
          contextKey = contextKey,
          usage = "is requested at",
          graphContext = null,
          declaration = declaration,
          isSynthetic = true,
          graphContextProvider = {
            val targetFqName = declaration.parentAsClass.kotlinFqName
            val accessorString =
              when (declaration) {
                is IrProperty -> declaration.name.asString()
                is IrConstructor -> targetFqName.shortName().asString() + "()"
                else -> declaration.name.asString() + "()"
              }
            "$targetFqName.$accessorString"
          },
        )
      }

      /*
      Database is injected at
            [AppGraph] @OnGraphClose AppGraph.closeDatabase(database)
       */
      fun lifecycleParameterAt(callback: LifecycleCallback, parameter: LifecycleParameter): Entry {
        val function = callback.original
        val signature =
          function.parameterSignature(function.regularParameters.indexOf(parameter.source))
        return Entry(
          contextKey = parameter.key,
          usage = "is injected at",
          graphContext = "${callback.annotationLabel} $signature",
          declaration = parameter.source,
          chainRoot = signature,
        )
      }

      /*
      ApiService is injected at
            [AppGraph] LoginScreen(…, api) via AppGraph.createLoginScreen(…)
      */
      /**
       * Names the target constructor [parameter] and the graph [member] that creates the target. A
       * null [parameter] means the request comes from the target's member injection.
       */
      fun implicitAssistedFactoryParameterAt(
        contextKey: IrContextualTypeKey,
        member: ImplicitAssistedFactoryMember,
        parameter: IrDeclarationWithName?,
      ): Entry {
        val function = member.metroFunction.ir
        val memberDeclaration =
          (function.correspondingPropertySymbol?.owner ?: function)
            .originalDeclarationIfOverride()
            .expectAs<IrDeclarationWithName>()
        val memberSignature = buildString {
          append(memberDeclaration.parentAsClass.kotlinFqName.shortName().asString())
          append('.')
          append(memberDeclaration.name.asString())
          if (memberDeclaration !is IrProperty) {
            append("(…)")
          }
        }
        return Entry(
          contextKey = contextKey,
          usage = "is injected at",
          graphContext = null,
          // The member is the request site, and it's in the graph's hierarchy even when the target
          // comes from another module.
          declaration = memberDeclaration,
          graphContextProvider = {
            val targetFqName = member.targetClass.kotlinFqName
            val targetSite =
              if (parameter == null) {
                "$targetFqName members"
              } else {
                "$targetFqName(…, ${parameter.name.asString()})"
              }
            "$targetSite via $memberSignature"
          },
          chainRoot = memberSignature,
        )
      }

      /*
      com.slack.circuit.star.Example1
       */
      fun contributedToMultibinding(
        contextKey: IrContextualTypeKey,
        declaration: IrDeclarationWithName?,
      ): Entry =
        Entry(
          contextKey = contextKey,
          usage = "is a defined multibinding",
          graphContext = null,
          declaration = declaration,
          isSynthetic = false,
        )

      /*
      com.slack.circuit.star.Example1
       */
      fun simpleTypeRef(contextKey: IrContextualTypeKey, usage: String? = null): Entry =
        Entry(
          contextKey = contextKey,
          usage = usage,
          graphContext = null,
          declaration = null,
          isSynthetic = false,
        )

      /*
      java.lang.CharSequence is injected at
            [com.slack.circuit.star.ExampleGraph] com.slack.circuit.star.Example1(…, text2)
      */
      fun injectedAt(
        contextKey: IrContextualTypeKey,
        function: IrFunction?,
        param: IrValueParameter? = null,
        declaration: IrDeclarationWithName? = param,
        displayTypeKey: IrTypeKey = contextKey.typeKey,
        isSynthetic: Boolean = false,
        isSignatureFunction: Boolean = false,
        diagnosticNotes: List<Note> = emptyList(),
      ): Entry {
        return Entry(
          contextKey = contextKey,
          displayTypeKey = displayTypeKey,
          diagnosticNotes = diagnosticNotes,
          usage = "is injected at",
          graphContext = null,
          declaration = declaration,
          isSynthetic = isSynthetic,
          graphContextProvider = {
            val functionToUse =
              if (function is IrSimpleFunction && function.isFakeOverride) {
                function.resolveOverriddenTypeIfAny()
              } else {
                function
              }
            if (functionToUse == null) {
              "<intrinsic>"
            } else {
              // If it's a synthetic signature holder in a ClassFactory, use the parent class
              var treatAsConstructor = functionToUse is IrConstructor
              val parentClassToReport =
                if (functionToUse is IrSimpleFunction && isSignatureFunction) {
                  treatAsConstructor = true
                  val signatureContainer = functionToUse.parentAsClass
                  val factoryClass =
                    if (signatureContainer.isCompanion) {
                      signatureContainer.parentAsClass
                    } else {
                      signatureContainer
                    }
                  factoryClass.parent
                } else {
                  functionToUse.parent
                }
              val targetFqName = parentClassToReport.kotlinFqName
              val middle =
                when {
                  functionToUse is IrConstructor -> ""
                  treatAsConstructor -> ""
                  functionToUse.isPropertyAccessor ->
                    ".${(functionToUse.propertyIfAccessorCompat as IrProperty).name.asString()}"
                  else -> ".${functionToUse.name.asString()}"
                }
              val end =
                if (param == null) {
                  "()"
                } else if (functionToUse.isPropertyAccessor) {
                  ": ${displayTypeKey.renderDiagnostic(short = false)}"
                } else {
                  "(…, ${param.name.asString()})"
                }
              val suspendPrefix =
                if (
                  functionToUse is IrSimpleFunction &&
                    functionToUse.isSuspend &&
                    !functionToUse.isPropertyAccessor
                ) {
                  "suspend "
                } else {
                  ""
                }
              "$suspendPrefix$targetFqName$middle$end"
            }
          },
        )
      }

      /*
      java.lang.CharSequence is injected at
            [com.slack.circuit.star.ExampleGraph] com.slack.circuit.star.Example1.text2
      */
      fun memberInjectedAt(
        contextKey: IrContextualTypeKey,
        member: IrDeclarationWithName?,
        displayTypeKey: IrTypeKey = contextKey.typeKey,
        isSynthetic: Boolean = false,
        context: () -> String?,
      ): Entry {
        return Entry(
          contextKey = contextKey,
          displayTypeKey = displayTypeKey,
          usage = "is injected at",
          graphContext = null,
          declaration = member,
          isSynthetic = isSynthetic,
          graphContextProvider = context,
        )
      }

      /*
      kotlin.Int is provided at
            [com.slack.circuit.star.ExampleGraph] provideInt(...): kotlin.Int
      */
      fun providedAt(
        contextualTypeKey: IrContextualTypeKey,
        function: IrFunction,
        displayTypeKey: IrTypeKey = contextualTypeKey.typeKey,
      ): Entry {
        return Entry(
          contextKey = contextualTypeKey,
          displayTypeKey = displayTypeKey,
          usage = "is provided at",
          graphContext = null,
          declaration = function,
          graphContextProvider = {
            val targetFqName = function.parent.kotlinFqName
            val middle = if (function is IrConstructor) "" else ".${function.name.asString()}"
            val suspendPrefix =
              if (function is IrSimpleFunction && function.isSuspend) "suspend " else ""
            "$suspendPrefix$targetFqName$middle(…)"
          },
        )
      }

      /*
      test.LoggedInGraph extends test.AppGraph
            [test.AppGraph] createLoggedInGraph(...): LoggedInGraph
       */
      fun generatedExtensionAt(
        graphExtensionKey: IrContextualTypeKey,
        parent: String,
        declaration: IrFunction? = null,
      ): Entry {
        return Entry(
          contextKey = graphExtensionKey,
          usage = "extends $parent",
          graphContext = null,
          declaration = declaration,
          isSynthetic = false,
          graphContextProvider = {
            val targetFqName = graphExtensionKey.typeKey.type.rawType().kotlinFqName
            when (val declarationToUse = declaration?.propertyIfAccessorCompat) {
              is IrProperty -> "$targetFqName.${declarationToUse.name}"
              is IrFunction -> "$targetFqName.${declarationToUse.name}(…)"
              else -> null
            }
          },
        )
      }
    }
  }

  companion object {
    private val EMPTY =
      object : IrBindingStack {
        override fun copy() = this

        override val graph
          get() = throw UnsupportedOperationException()

        override val graphFqName: FqName
          get() = FqName.ROOT

        override val entries: List<Entry>
          get() = emptyList()

        override fun push(entry: Entry) {
          // Do nothing
        }

        override fun pop() {
          // Do nothing
        }

        override fun entryFor(key: IrTypeKey): Entry? {
          return null
        }

        override fun entriesSince(key: IrTypeKey): List<Entry> {
          return emptyList()
        }
      }

    operator fun invoke(graph: IrClass, logger: MetroLogger): IrBindingStack =
      IrBindingStackImpl(graph, logger)

    fun empty() = EMPTY
  }
}

/** Appends [entries] as the trace of an error report. */
internal fun Appendable.appendBindingStackEntries(
  graphName: FqName,
  entries: Collection<BaseBindingStack.BaseEntry<*, *, *>>,
  indent: String = "    ",
  ellipse: Boolean = false,
  short: Boolean = true,
) {
  if (graphName == FqName.ROOT || entries.isEmpty()) return
  for (entry in entries) {
    val renderedEntry = entry.render(graphName, short, forDiagnostic = true)
    renderedEntry.prependIndent(indent).lineSequence().forEach { appendLine(it) }
  }
  if (ellipse) {
    append(indent)
    appendLine("...")
  }
}

/**
 * Returns the key of the binding that requested [key]. It reads the top entry, which is the request
 * being resolved. Returns null for roots and when the top entry is for another key.
 */
internal fun IrBindingStack.requestingKeyFor(key: IrTypeKey): IrTypeKey? {
  val top = entries.firstOrNull() ?: return null
  if (top.typeKey != key) {
    return null
  }

  return top.requestingKey
}

/**
 * The original declaration of the most recent entry, or null if it can't be reported in this
 * compilation. Declarations from other modules have no file here. Callers report on the graph in
 * that case.
 */
internal val IrBindingStack.lastEntryOrGraph: IrDeclaration?
  get() {
    val declaration = entries.firstOrNull()?.declaration ?: return null
    // A fake override on the graph has a file even when the declaration it inherits doesn't.
    val original = declaration.originalDeclarationIfOverride()
    if (original.fileOrNull == null) {
      return null
    }
    return original
  }

internal class IrBindingStackImpl(override val graph: IrClass, private val logger: MetroLogger) :
  IrBindingStack {
  override val graphFqName: FqName by irLazy { graph.kotlinFqName }

  // TODO Use one structure for the binding stack and its membership index.
  // An IntIntMap keyed by type-key hash would also need collision handling.
  private val entrySet = mutableSetOf<IrTypeKey>()
  private val stack = ArrayDeque<Entry>()
  override val entries: List<Entry> = stack

  init {
    logger.log { "New stack: ${logger.type}" }
  }

  override fun copy(): IrBindingStack {
    val currentStack = stack
    return IrBindingStackImpl(graph, logger).apply {
      for (entry in currentStack) {
        push(entry)
      }
    }
  }

  override fun push(entry: Entry) {
    logger.log(indent = stack.size) {
      val logPrefix =
        if (stack.size == 1) {
          "\uD83C\uDF32"
        } else {
          "└─"
        }
      val contextHint =
        if (entry.typeKey != entry.displayTypeKey) {
          "(${entry.typeKey.renderDeclaredKey(short = true, omitDefaultedArguments = false)}) "
        } else {
          ""
        }
      "$logPrefix $contextHint${entry.toString().withoutLineBreaks}"
    }
    stack.addFirst(entry)
    entrySet.add(entry.typeKey)
  }

  override fun pop() {
    val removed = stack.removeFirstOrNull() ?: reportCompilerBug("Binding stack is empty!")
    entrySet.remove(removed.typeKey)
  }

  override fun entryFor(key: IrTypeKey): Entry? {
    return if (key in entrySet) {
      stack.first { entry -> entry.typeKey == key }
    } else {
      null
    }
  }

  // TODO optimize this by looking in the entrySet first?
  override fun entriesSince(key: IrTypeKey): List<Entry> {
    // Top entry is always the key currently being processed, so exclude it from analysis with
    // dropLast(1)
    val inFocus = stack.asReversed().dropLast(1)
    if (inFocus.isEmpty()) return emptyList()

    val first = inFocus.indexOfFirst { !it.isSynthetic && it.typeKey == key }
    if (first == -1) return emptyList()

    // path from the earlier duplicate up to the key just below the current one
    return inFocus.subList(first, inFocus.size)
  }

  override fun toString() = renderTable()

  private fun renderTable(): String {
    return table {
        cellStyle {
          border = true
          paddingLeft = 1
          paddingRight = 1
        }

        header {
          cellStyle { alignment = TextAlignment.MiddleCenter }
          row {
            cell("Index")
            cell("Display Key")
            cell("Usage")
            cell("Key")
            cell("Context")
            cell("Deferrable?")
          }
        }

        for ((i = index, entry = value) in stack.withIndex()) {
          body {
            row {
              cellStyle { alignment = TextAlignment.MiddleCenter }
              cell("${stack.lastIndex - i}")
              cell(
                entry.displayTypeKey.renderDeclaredKey(
                  short = true,
                  omitDefaultedArguments = false,
                ),
              )
              cell("${entry.usage}...")
              val key =
                entry.typeKey.renderDeclaredKey(short = true, omitDefaultedArguments = false)
              cell(key)
              val contextKey = entry.contextKey.render(short = true)
              cell(if (contextKey == key) "--" else contextKey)
              cell("${entry.contextKey.isDeferrable}")
            }
          }
        }

        footer {
          cellStyle {
            paddingTop = 1
            paddingBottom = 1
            alignment = TextAlignment.MiddleCenter
          }
          row { cell("[${graphFqName.pathSegments().last()}]") { columnSpan = 6 } }
        }
      }
      .renderText()
      .prependIndent("  ")
  }
}

internal fun bindingStackEntryForDependency(
  callingBinding: IrBinding,
  contextKey: IrContextualTypeKey,
  targetKey: IrTypeKey,
): Entry {
  return when (callingBinding) {
    is ConstructorInjected -> {
      Entry.injectedAt(
        contextKey,
        callingBinding.classFactory.function,
        callingBinding.parameterFor(contextKey),
        displayTypeKey = targetKey,
        isSignatureFunction = callingBinding.classFactory is ClassFactory.MetroFactory,
        diagnosticNotes = callingBinding.diagnosticNotes,
      )
    }
    is CustomWrapper -> {
      Entry.injectedAt(contextKey, callingBinding.declaration, displayTypeKey = targetKey)
    }
    is Alias -> {
      val sourceParameter =
        callingBinding.parameters.extensionOrFirstParameter?.ir?.expectAs<IrValueParameter>()
      Entry.injectedAt(
        contextKey,
        callingBinding.ir,
        sourceParameter,
        declaration = sourceParameter ?: callingBinding.ir,
        displayTypeKey = targetKey,
        diagnosticNotes = callingBinding.diagnosticNotes,
      )
    }
    is Provided -> {
      // For contribution provider bindings, use the origin class constructor for the
      // diagnostic trace instead of the generated provides function
      val originConstructor = callingBinding.originClass?.primaryConstructor
      Entry.injectedAt(
        contextKey,
        originConstructor ?: callingBinding.providerFactory.function,
        callingBinding.parameterFor(contextKey),
        displayTypeKey = targetKey,
        isSignatureFunction = false,
        diagnosticNotes = callingBinding.diagnosticNotes,
      )
    }
    is AssistedFactory -> {
      Entry.injectedAt(contextKey, callingBinding.function, displayTypeKey = targetKey)
    }
    is MembersInjected -> {
      // Try to find the specific member (property/function) that requires this dependency
      val param = callingBinding.parameterFor(targetKey)
      if (param != null && param.isMember && param.ir != null) {
        Entry.memberInjectedAt(contextKey, member = param.ir, displayTypeKey = targetKey) {
          // Create a context string to indicate the TargetClass.injectedMember format
          var context: String? = null
          if (param.ir.isFromJava()) {
            // TODO this is all super ugly
            // Dagger interop, we need to synthesize the actual field or function
            // param -> injector fun
            val injectFunction = param.ir.parent.expectAs<IrSimpleFunction>()
            val realName = injectFunction.name.asString().removePrefix("inject")
            // injector fun -> injector class -> supertype
            context =
              injectFunction.parentAsClass
                // Find the MembersInjector supertype
                .superTypes
                .find { it.rawType().classId == MetroIds.ClassIds.daggerMembersInjector }
                ?.let { membersInjectorSupertype ->
                  // Read the target type from its type args
                  membersInjectorSupertype.type
                    .expectAs<IrSimpleType>()
                    .arguments[0]
                    .typeOrFail
                    .classFqName
                }
                ?.child(realName.asName().decapitalizeUS())
                ?.asString()
          }
          context ?: param.ir.parent.kotlinFqName.child(param.ir.name).asString()
        }
      } else {
        // Fallback to showing the inject() function
        Entry.injectedAt(contextKey, callingBinding.function, displayTypeKey = targetKey)
      }
    }
    is Multibinding -> {
      Entry.contributedToMultibinding(callingBinding.contextualTypeKey, callingBinding.declaration)
    }
    is ObjectClass,
    is BoundInstance -> {
      // Leaf bindings have no dependencies and cannot be the source of a diagnostic edge.
      reportCompilerBug(
        "Dependency trace from leaf binding ${callingBinding.typeKey} to $targetKey",
      )
    }
    is GraphDependency -> {
      Entry.injectedAt(contextKey, callingBinding.getter, displayTypeKey = targetKey)
    }
    is GraphExtension -> {
      Entry.generatedExtensionAt(
        contextKey,
        parent = callingBinding.parent.kotlinFqName.asString(),
        callingBinding.accessor,
      )
    }
    is GraphExtensionFactory -> {
      Entry.generatedExtensionAt(
        contextKey,
        parent = callingBinding.parent.kotlinFqName.asString(),
        callingBinding.accessor,
      )
    }
    is Absent -> reportCompilerBug("Should never happen")
  }
}
