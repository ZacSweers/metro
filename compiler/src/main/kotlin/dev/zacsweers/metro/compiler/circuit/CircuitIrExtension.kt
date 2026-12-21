// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.ClassIds
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.expectAsOrNull
import dev.zacsweers.metro.compiler.ir.IrAnnotationContext
import dev.zacsweers.metro.compiler.ir.abstractFunctions
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.addDefaultConstructor
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.classReferenceArgument
import dev.zacsweers.metro.compiler.ir.createIrBuilder
import dev.zacsweers.metro.compiler.ir.finalizeFakeOverride
import dev.zacsweers.metro.compiler.ir.findInjectableConstructor
import dev.zacsweers.metro.compiler.ir.finderFor
import dev.zacsweers.metro.compiler.ir.generateDefaultConstructorBody
import dev.zacsweers.metro.compiler.ir.hasStarArgument
import dev.zacsweers.metro.compiler.ir.irInvoke
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.regularParameters
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.wasm.ir2wasm.allSuperInterfaces
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addField
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.declarations.buildFun
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irBranch
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irElseBranch
import org.jetbrains.kotlin.ir.builders.irEqeqeq
import org.jetbrains.kotlin.ir.builders.irExprBody
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irGetField
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.builders.irIs
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irTemporary
import org.jetbrains.kotlin.ir.builders.irWhen
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrBody
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.expressions.impl.IrFunctionExpressionImpl
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.SYNTHETIC_OFFSET
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFakeOverrides
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.implicitCastIfNeededTo
import org.jetbrains.kotlin.ir.util.isTopLevelDeclaration
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name

/** Generates Circuit factory declarations before Metro's IR pipeline consumes them. */
public class CircuitIrDeclarationGenerationExtension
private constructor(
  private val wrapperTypes: Set<ClassId>,
  private val assistedFactoryAnnotations: Set<ClassId>,
  private val injectAnnotations: Set<ClassId>,
  private val qualifierAnnotations: Set<ClassId>,
  private val compatContext: CompatContext,
) : IrGenerationExtension {
  public companion object {
    public fun create(
      classIds: ClassIds,
      compatContext: CompatContext,
    ): CircuitIrDeclarationGenerationExtension {
      return CircuitIrDeclarationGenerationExtension(
        wrapperTypes = classIds.circuitWrapperTypes,
        assistedFactoryAnnotations = classIds.assistedFactoryAnnotations,
        injectAnnotations = classIds.circuitInjectAnnotations,
        qualifierAnnotations = classIds.qualifierAnnotations,
        compatContext = compatContext,
      )
    }
  }

  override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
    val targetResolver =
      CircuitIrFactoryTargetResolver(
        pluginContext = pluginContext,
        wrapperTypes = wrapperTypes,
        assistedFactoryAnnotations = assistedFactoryAnnotations,
        injectAnnotations = injectAnnotations,
        qualifierAnnotations = qualifierAnnotations,
        compatContext = compatContext,
      )
    CircuitIrFactoryDeclarationGenerator(
        pluginContext = pluginContext,
        targetResolver = targetResolver,
        compatContext = compatContext,
      )
      .generateDeclarationShells(moduleFragment)
  }
}

/**
 * IR extension for Circuit-generated factories.
 *
 * This fills in factory backing fields and `create()` bodies for declarations generated in FIR or
 * by [CircuitIrDeclarationGenerationExtension].
 *
 * This extension must run before Compose because it creates composable lambdas that Compose then
 * transforms.
 */
public class CircuitIrExtension(
  private val generateClassesInIr: Boolean,
  private val wrapperTypes: Set<ClassId>,
  private val assistedFactoryAnnotations: Set<ClassId>,
  private val injectAnnotations: Set<ClassId>,
  private val qualifierAnnotations: Set<ClassId>,
  private val compatContext: CompatContext,
) : IrGenerationExtension {
  public companion object {
    public fun create(
      generateClassesInIr: Boolean,
      classIds: ClassIds,
      compatContext: CompatContext,
    ): CircuitIrExtension {
      return CircuitIrExtension(
        generateClassesInIr = generateClassesInIr,
        wrapperTypes = classIds.circuitWrapperTypes,
        assistedFactoryAnnotations = classIds.assistedFactoryAnnotations,
        injectAnnotations = classIds.circuitInjectAnnotations,
        qualifierAnnotations = classIds.qualifierAnnotations,
        compatContext = compatContext,
      )
    }
  }

  override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
    // Circuit runs as a separate IR extension before Metro's main IR pipeline, so it cannot use
    // the DI-provided Symbols instance. Keep this local helper Circuit-focused and pass only the
    // Metro configuration bits this extension actually needs.
    val symbols = CircuitSymbols.Ir(with(compatContext) { pluginContext.finderForBuiltinsCompat() })
    val targetResolver =
      CircuitIrFactoryTargetResolver(
        pluginContext = pluginContext,
        wrapperTypes = wrapperTypes,
        assistedFactoryAnnotations = assistedFactoryAnnotations,
        injectAnnotations = injectAnnotations,
        qualifierAnnotations = qualifierAnnotations,
        compatContext = compatContext,
      )
    val transformer =
      CircuitIrFactoryTransformer(
        pluginContext = pluginContext,
        symbols = symbols,
        generateClassesInIr = generateClassesInIr,
        targetResolver = targetResolver,
        compatContext = compatContext,
      )
    moduleFragment.transformChildrenVoid(transformer)
  }
}

private class CircuitIrFactoryTargetResolver(
  private val pluginContext: IrPluginContext,
  private val wrapperTypes: Set<ClassId>,
  private val assistedFactoryAnnotations: Set<ClassId>,
  private val injectAnnotations: Set<ClassId>,
  private val qualifierAnnotations: Set<ClassId>,
  override val compatContext: CompatContext,
) : IrAnnotationContext {
  private val builtinsFinder by lazy {
    with(compatContext) { pluginContext.finderForBuiltinsCompat() }
  }

  fun resolve(
    targetClass: IrClass,
    codegenTarget: CircuitCodegenTarget,
  ): CircuitIrFactoryTarget? {
    val annotation =
      targetClass.annotationsCompat().firstOrNull { annotation ->
        annotation.codegenTarget() == codegenTarget
      } ?: return null
    val (screenType, scopeType) = annotation.extractCircuitInjectArgs() ?: return null
    val factoryClassId =
      targetClass.classIdOrFail.createNestedClassId(codegenTarget.nestedFactoryName)
    val factoryType = determineFactoryTypeForTarget(targetClass, codegenTarget) ?: return null
    val instantiationType =
      InstantiationType.forClass(targetClass.isAnnotatedWithAny(assistedFactoryAnnotations))
    val constructorParams =
      if (instantiationType == InstantiationType.ASSISTED_FACTORY) {
        listOf(CircuitIrConstructorParam(CircuitNames.factoryField, targetClass.defaultType))
      } else {
        injectableConstructor(targetClass)
          ?.regularParameters
          .orEmpty()
          .constructorParams(codegenTarget, factoryType, instantiationType)
      }

    return CircuitIrFactoryTarget(
      originClassId = targetClass.classIdOrFail,
      codegenTarget = codegenTarget,
      factoryClassId = factoryClassId,
      screenType = screenType.owner.classIdOrFail,
      scopeClassId = scopeType.owner.classIdOrFail,
      scopeClass = scopeType,
      factoryType = factoryType,
      instantiationType = instantiationType,
      constructorParams = constructorParams,
      qualifier = targetClass.qualifierAnnotation(),
    )
  }

  fun resolve(
    function: IrSimpleFunction,
    codegenTarget: CircuitCodegenTarget,
  ): CircuitIrFactoryTarget? {
    val annotation =
      function.annotationsCompat().firstOrNull { annotation ->
        annotation.codegenTarget() == codegenTarget
      } ?: return null
    val (screenType, scopeType) = annotation.extractCircuitInjectArgs() ?: return null
    val factoryType =
      codegenTarget.functionFactoryType(function.returnType == pluginContext.irBuiltIns.unitType)
    val factoryClassId =
      ClassId(
        function.file.packageFqName,
        codegenTarget.functionFactoryName(function.name.asString()),
      )
    val constructorParams =
      function.regularParameters.constructorParams(
        codegenTarget,
        factoryType,
        InstantiationType.FUNCTION,
      )

    return CircuitIrFactoryTarget(
      originClassId = null,
      codegenTarget = codegenTarget,
      factoryClassId = factoryClassId,
      screenType = screenType.owner.classIdOrFail,
      scopeClassId = scopeType.owner.classIdOrFail,
      scopeClass = scopeType,
      factoryType = factoryType,
      instantiationType = InstantiationType.FUNCTION,
      originalFunctionSymbol = function.symbol,
      constructorParams = constructorParams,
      qualifier = function.qualifierAnnotation(),
    )
  }

  fun isCircuitInjectAnnotation(annotation: IrConstructorCall): Boolean {
    return annotation.codegenTarget() != null
  }

  private fun List<IrValueParameter>.constructorParams(
    target: CircuitCodegenTarget,
    factoryType: FactoryType,
    instantiationType: InstantiationType,
  ): List<CircuitIrConstructorParam> = mapNotNull { param ->
    val source = parameterSource(param, target, factoryType, instantiationType)
    val type =
      source.factoryParameterType(param.type) {
        builtinsFinder.findClass(MetroIds.ClassIds.metroProvider)!!.typeWith(it)
      } ?: return@mapNotNull null

    CircuitIrConstructorParam(param.name, type, param.qualifierAnnotation())
  }

  fun parameterSource(
    param: IrValueParameter,
    target: CircuitCodegenTarget,
    factoryType: FactoryType,
    instantiationType: InstantiationType,
  ): CircuitParameterSource {
    val type = param.type
    val paramClass = type.classOrNull?.owner ?: return CircuitParameterSource.PROVIDER
    return target.parameterSource(
      factoryType,
      instantiationType,
      paramClass.classId,
      wrapperTypes,
      hasStarArgument = type.hasStarArgument(),
    ) { supertype ->
      paramClass.classId == supertype ||
        paramClass.allSuperInterfaces().any { it.classId == supertype }
    }
  }

  private fun determineFactoryTypeForTarget(
    targetClass: IrClass,
    target: CircuitCodegenTarget,
  ): FactoryType? {
    bfsForFactoryType(targetClass, target)?.let {
      return it
    }
    return (targetClass.parent as? IrClass)?.let { bfsForFactoryType(it, target) }
  }

  private fun bfsForFactoryType(
    root: IrClass,
    target: CircuitCodegenTarget,
  ): FactoryType? {
    val queue = ArrayDeque<IrClass>()
    val seen = mutableSetOf<ClassId>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val clazz = queue.removeFirst()
      val classId = clazz.classId ?: continue
      if (!seen.add(classId)) continue
      for (supertype in clazz.superTypes) {
        val superClass = supertype.classOrNull?.owner ?: continue
        when (superClass.classId) {
          target.presenterClassId -> return FactoryType.PRESENTER
          target.uiClassId -> return FactoryType.UI
          else -> queue.add(superClass)
        }
      }
    }
    return null
  }

  private fun IrConstructorCall.extractCircuitInjectArgs(): Pair<IrClassSymbol, IrClassSymbol>? {
    val screenSymbol =
      classReferenceArgument(CircuitNames.screen, fallbackIndex = 0)?.symbol as? IrClassSymbol
        ?: return null
    val scopeSymbol =
      classReferenceArgument(CircuitNames.scope, fallbackIndex = 1)?.symbol as? IrClassSymbol
        ?: return null
    return screenSymbol to scopeSymbol
  }

  private fun IrConstructorCall.codegenTarget(): CircuitCodegenTarget? =
    CircuitCodegenTarget.forInjectAnnotation(symbol.owner.parentAsClass.classId)

  fun injectableConstructor(targetClass: IrClass): IrConstructor? =
    targetClass.findInjectableConstructor(
      onlyUsePrimaryConstructor = false,
      injectAnnotations = injectAnnotations,
    )

  private fun IrAnnotationContainer.qualifierAnnotation(): IrConstructorCall? {
    return annotationsCompat().firstOrNull { annotation ->
      annotation.symbol.owner.parentAsClass.isAnnotatedWithAny(qualifierAnnotations)
    }
  }
}

private class CircuitIrFactoryDeclarationGenerator(
  private val pluginContext: IrPluginContext,
  private val targetResolver: CircuitIrFactoryTargetResolver,
  override val compatContext: CompatContext,
) : IrAnnotationContext {
  private val generationSupport = CircuitIrGenerationSupport(pluginContext, compatContext)

  fun generateDeclarationShells(moduleFragment: IrModuleFragment) {
    for (file in moduleFragment.files) {
      for (declaration in file.declarations.toList()) {
        when (declaration) {
          is IrClass -> generateNestedFactoryShells(declaration)
          is IrSimpleFunction -> generateTopLevelFunctionFactoryShell(declaration)
        }
      }
    }
  }

  private fun generateNestedFactoryShells(targetClass: IrClass) {
    val nestedClasses = targetClass.declarations.filterIsInstance<IrClass>().toList()
    if (!targetClass.isExpect) {
      for (codegenTarget in CircuitCodegenTarget.entries) {
        if (targetClass.hasFactoryClass(codegenTarget.nestedFactoryName)) continue
        targetResolver.resolve(targetClass, codegenTarget)?.let { target ->
          createFactoryClass(
            parent = targetClass,
            name = codegenTarget.nestedFactoryName,
            target = target,
            origin =
              IrDeclarationOrigin.GeneratedByPlugin(
                CircuitOrigins.FactoryClass(codegenTarget, target.factoryType),
              ),
          )
        }
      }
    }

    for (nestedClass in nestedClasses) {
      generateNestedFactoryShells(nestedClass)
    }
  }

  private fun IrClass.hasFactoryClass(name: Name): Boolean {
    return declarations.filterIsInstance<IrClass>().any { it.name == name }
  }

  private fun generateTopLevelFunctionFactoryShell(function: IrSimpleFunction) {
    if (!function.isTopLevelDeclaration || function.isExpect) return
    if (function.annotationsCompat().none(targetResolver::isCircuitInjectAnnotation)) return

    for (codegenTarget in CircuitCodegenTarget.entries) {
      val target = targetResolver.resolve(function, codegenTarget) ?: continue
      val file = function.file
      if (file.hasTopLevelFactoryClass(target.factoryClassId)) continue

      createFactoryClass(
        parent = file,
        name = target.factoryClassId.shortClassName,
        target = target,
        origin =
          IrDeclarationOrigin.GeneratedByPlugin(
            CircuitOrigins.FactoryClass(codegenTarget, target.factoryType),
          ),
      )
    }
  }

  private fun IrFile.hasTopLevelFactoryClass(classId: ClassId): Boolean {
    return declarations.filterIsInstance<IrClass>().any { it.classIdOrFail == classId }
  }

  private fun createFactoryClass(
    parent: IrDeclarationParent,
    name: Name,
    target: CircuitIrFactoryTarget,
    origin: IrDeclarationOrigin,
  ) {
    val factoryClass =
      pluginContext.irFactory
        .buildClass {
          this.name = name
          this.origin = origin
          kind = ClassKind.CLASS
          visibility = DescriptorVisibilities.PUBLIC
          modality = Modality.FINAL
        }
        .apply {
          this.parent = parent
          createThisReceiverParameter()
        }

    when (parent) {
      is IrClass -> parent.addChild(factoryClass)
      is IrFile -> parent.addChild(factoryClass)
      else -> error("Unsupported Circuit factory parent: $parent")
    }

    val factoryType = requireNotNull(target.factoryType)
    factoryClass.apply {
      superTypes += target.codegenTarget.factoryClassId(factoryType).type()
      addFactoryAnnotations(target)
      generationSupport.markAsDeprecatedHidden(this)
      addFakeOverrides(generationSupport.irTypeSystemContext)
    }

    // Kotlin 2.4 requires the class shell to be registered without a constructor. The constructor
    // is then added and registered separately so both declarations receive valid FIR metadata.
    generationSupport.metadataDeclarationRegistrarCompat.registerClassAsMetadataVisible(
      factoryClass,
    )
    factoryClass
      .addConstructor {
        this.origin = CircuitOrigins.IrFactoryConstructor
        isPrimary = true
        visibility = DescriptorVisibilities.PUBLIC
      }
      .apply constructor@{
        for (param in target.constructorParams) {
          addValueParameter(param.name, param.type).apply {
            param.qualifier?.let { addAnnotationCompat(it) }
          }
        }
        body = context(pluginContext) { this@constructor.generateDefaultConstructorBody() }
        generationSupport.metadataDeclarationRegistrarCompat.registerConstructorAsMetadataVisible(
          this,
        )
      }
  }

  private fun IrClass.addFactoryAnnotations(target: CircuitIrFactoryTarget) {
    val scopeClass = requireNotNull(target.scopeClass)
    val originClass =
      target.originClassId?.let { originClassId ->
        with(compatContext) {
          pluginContext.finderFor(this@addFactoryAnnotations).findClass(originClassId)
        } ?: error("Could not find Circuit origin class $originClassId")
      }
    generationSupport.addGeneratedClassAnnotations(
      generatedClass = this,
      scopeClass = scopeClass,
      originClass = originClass,
      qualifier = target.qualifier,
    )
  }

  private fun ClassId.type(): IrType {
    return generationSupport.findBuiltinsClass(this)?.defaultType ?: error("Could not find $this")
  }
}

private class CircuitIrFactoryTransformer(
  private val pluginContext: IrPluginContext,
  private val symbols: CircuitSymbols.Ir,
  private val generateClassesInIr: Boolean,
  private val targetResolver: CircuitIrFactoryTargetResolver,
  override val compatContext: CompatContext,
) : IrElementTransformerVoid(), IrAnnotationContext {
  private val builtinsFinder by lazy {
    with(compatContext) { pluginContext.finderForBuiltinsCompat() }
  }
  private val generationSupport = CircuitIrGenerationSupport(pluginContext, compatContext)

  private val composableAnnotationCtor by lazy {
    builtinsFinder.findClass(MetroIds.ClassIds.Composable)!!.constructors.first()
  }

  /** Cached invoke() symbol for metro's Provider type. */
  private val providerInvokeFunction: IrSimpleFunctionSymbol by lazy {
    builtinsFinder.findClass(MetroIds.ClassIds.metroProvider)!!.functions.first {
      it.owner.name.asString() == "invoke"
    }
  }

  override fun visitClass(declaration: IrClass): IrStatement {
    val generatedOrigin =
      declaration.origin.expectAsOrNull<IrDeclarationOrigin.GeneratedByPlugin>()?.pluginKey
    if (generatedOrigin is CircuitOrigins.FactoryClass) {
      // Find the target info from the factory class annotations
      val circuitTargetInfo = declaration.circuitFactoryTargetData()
      val screenClass =
        with(compatContext) {
          pluginContext.finderFor(declaration).findClass(circuitTargetInfo.screenType)
        }!!

      if (declaration.circuitFactoryTargetData != null) {
        // FIR-generated Circuit factories cannot safely receive @Origin in FIR, so keep adding it
        // here. IR-generated factories already get it as part of shell creation.
        circuitTargetInfo.originClassId?.let { originClassId ->
          val originClass =
            with(compatContext) {
              pluginContext.finderFor(declaration).findClass(originClassId)
            }!!
          generationSupport.addMetadataVisibleOrigin(declaration, originClass)
        }
      }

      val fieldsByName = addBackingFieldsForConstructorParams(declaration)

      val createFunction = declaration.abstractFunctions().first { it.name.asString() == "create" }

      // Properly finalize the fake override with a dispatch receiver scoped to this function
      createFunction.finalizeFakeOverride(declaration.thisReceiver!!)
      createFunction.modality = Modality.FINAL
      createFunction.body =
        generateCreateFunctionBody(createFunction, circuitTargetInfo, screenClass, fieldsByName)
    }
    return super.visitClass(declaration)
  }

  /** Produces the unified target model for the body generator without cross-extension state. */
  private fun IrClass.circuitFactoryTargetData(): CircuitIrFactoryTarget {
    circuitFactoryTargetData?.let {
      return it.toCircuitIrFactoryTarget()
    }

    if (generateClassesInIr) {
      val origin =
        origin.expectAsOrNull<IrDeclarationOrigin.GeneratedByPlugin>()?.pluginKey
          as? CircuitOrigins.FactoryClass
          ?: error("Circuit factory class $classId is missing its generated origin.")
      val target =
        when (val factoryParent = parent) {
          is IrClass -> targetResolver.resolve(factoryParent, origin.target)
          is IrFile ->
            factoryParent.declarations
              .asSequence()
              .filterIsInstance<IrSimpleFunction>()
              .mapNotNull { targetResolver.resolve(it, origin.target) }
              .singleOrNull { it.factoryClassId == classIdOrFail }
          else -> null
        }
      return target ?: error("Circuit factory class ${classId} is missing target data.")
    }

    error("Circuit factory class ${classId} is missing target data.")
  }

  /** Adapts the legacy FIR target object to the smaller IR-only data needed after FIR2IR. */
  private fun CircuitFactoryTarget.toCircuitIrFactoryTarget(): CircuitIrFactoryTarget {
    return CircuitIrFactoryTarget(
      originClassId = originClassId,
      codegenTarget = codegenTarget,
      factoryClassId = factoryClassId,
      screenType = screenType,
      scopeClassId = scopeClassId,
      scopeClass = null,
      factoryType = factoryType,
      instantiationType = instantiationType,
      originalFunctionFirSymbol = originalFunctionSymbol,
      constructorParams = emptyList(),
      qualifier = null,
    )
  }

  /**
   * Resolves the function a top-level generated factory should invoke. IR-generated factories keep
   * the symbol directly; legacy factories keep a FIR symbol in declaration data, so this maps that
   * symbol back to the corresponding IR function.
   */
  private fun originalFunctionSymbol(
    createFunction: IrSimpleFunction,
    circuitTargetInfo: CircuitIrFactoryTarget,
  ): IrSimpleFunctionSymbol {
    circuitTargetInfo.originalFunctionSymbol?.let {
      return it
    }
    val firFunctionSymbol =
      circuitTargetInfo.originalFunctionFirSymbol
        ?: error("Function-based factory missing original function symbol")
    return with(compatContext) {
        pluginContext.finderFor(createFunction).findFunctions(firFunctionSymbol.callableId)
      }
      .first { irSymbol ->
        (irSymbol.owner.metadata as? FirMetadataSource.Function)?.fir?.symbol == firFunctionSymbol
      }
  }

  private fun generateCreateFunctionBody(
    function: IrSimpleFunction,
    circuitTarget: CircuitIrFactoryTarget,
    screenClass: IrClassSymbol,
    fieldsByName: Map<Name, IrField>,
  ): IrBody {
    val screenParam = function.regularParameters.first { it.name == CircuitNames.screen }
    val targetInfo = TargetInfo(screenClass)

    return pluginContext.createIrBuilder(function.symbol).irBlockBody {
      +irReturn(
        irWhen(
          function.returnType,
          branches =
            listOf(
              irBranch(
                generateScreenMatchCondition(screenParam, targetInfo),
                generateInstantiationExpression(function, circuitTarget, targetInfo, fieldsByName),
              ),
              irElseBranch(irNull()),
            ),
        ),
      )
    }
  }

  private fun IrBuilderWithScope.generateScreenMatchCondition(
    screenParam: IrValueParameter,
    targetInfo: TargetInfo,
  ): IrExpression {
    val screenClassSymbol = targetInfo.screenClassSymbol

    return if (screenClassSymbol.owner.kind == ClassKind.OBJECT) {
      // For object screens, use equality check: screen == ScreenObject
      irEqeqeq(irGet(screenParam), irGetObject(screenClassSymbol))
    } else {
      // For class screens, use is check: screen is ScreenClass
      irIs(irGet(screenParam), screenClassSymbol.starProjectedType)
    }
  }

  private fun IrBuilderWithScope.generateInstantiationExpression(
    function: IrSimpleFunction,
    target: CircuitIrFactoryTarget,
    targetInfo: TargetInfo,
    fieldsByName: Map<Name, IrField>,
  ): IrExpression {
    return when (target.instantiationType) {
      InstantiationType.ASSISTED_FACTORY ->
        generateAssistedFactoryCall(
          function,
          fieldsByName.getValue(CircuitNames.factoryField),
          targetInfo,
          target.codegenTarget,
        )

      InstantiationType.FUNCTION ->
        generateFunctionFactoryCall(
          function,
          target.codegenTarget,
          checkNotNull(target.factoryType),
          originalFunctionSymbol(function, target),
          fieldsByName,
        )

      InstantiationType.CLASS -> generateClassInstantiation(function, target, fieldsByName)
    }
  }

  /**
   * Generates instantiation for class-based factories. Constructor params are wired from two
   * sources:
   * - Circuit-provided params (Screen, Navigator, etc.) are matched by type from `create()` params
   * - Injectable params come from factory backing fields. Plain values use `Provider<T>.invoke()`.
   */
  private fun IrBuilderWithScope.generateClassInstantiation(
    createFunction: IrSimpleFunction,
    circuitTargetInfo: CircuitIrFactoryTarget,
    fieldsByName: Map<Name, IrField>,
  ): IrExpression {
    val targetClassId =
      circuitTargetInfo.originClassId ?: error("Class-based factory missing origin class ID")
    val targetClass =
      with(compatContext) {
        pluginContext.finderFor(createFunction.parentAsClass).findClass(targetClassId)
      } ?: error("Could not find target class: $targetClassId")
    if (targetClass.owner.kind == ClassKind.OBJECT) {
      return irGetObject(targetClass)
    }

    val constructor =
      targetResolver.injectableConstructor(targetClass.owner)?.symbol
        ?: error("Could not find injectable constructor for Circuit target: $targetClassId")
    val ctorParams = constructor.owner.regularParameters
    if (ctorParams.isEmpty()) {
      return irCall(constructor)
    }

    val factoryType = checkNotNull(circuitTargetInfo.factoryType)
    val createParamsByName = createFunction.regularParameters.associateBy { it.name }
    return irCall(constructor).apply {
      for (param in ctorParams) {
        val source =
          targetResolver.parameterSource(
            param,
            circuitTargetInfo.codegenTarget,
            factoryType,
            InstantiationType.CLASS,
          )
        val runtimeName = source.runtimeName
        arguments[param.indexInParameters] =
          if (runtimeName != null) {
            val argument = createParamsByName[runtimeName] ?: continue
            irGet(argument).implicitCastIfNeededTo(param.type)
          } else {
            val field = fieldsByName[param.name] ?: continue
            injectedArgument(createFunction, param, field, source)
          }
      }
    }
  }

  /** Both class and function targets read injected arguments from the factory's fields. */
  private fun IrBuilderWithScope.injectedArgument(
    createFunction: IrSimpleFunction,
    param: IrValueParameter,
    field: IrField,
    source: CircuitParameterSource,
  ): IrExpression {
    val fieldGet = irGetField(irGet(createFunction.dispatchReceiverParameter!!), field)
    if (source == CircuitParameterSource.DIRECT) {
      return fieldGet
    }

    // Wasm requires the substituted return type of Provider<T>.invoke().
    // https://github.com/ZacSweers/metro/issues/2227
    return irInvoke(
      dispatchReceiver = fieldGet,
      callee = providerInvokeFunction,
      typeHint = param.type,
    )
  }

  private fun IrBuilderWithScope.generateAssistedFactoryCall(
    function: IrSimpleFunction,
    factoryField: IrField,
    targetInfo: TargetInfo,
    target: CircuitCodegenTarget,
  ): IrExpression {
    val thisReceiver = function.dispatchReceiverParameter ?: return irNull()

    // Get the factory field
    val factoryGet = irGetField(irGet(thisReceiver), factoryField)

    // Find the assisted factory's single abstract function. Its name is user-defined.
    val factoryClass = factoryField.type.classOrNull?.owner ?: return irNull()
    val createFunction = factoryClass.abstractFunctions().singleOrNull() ?: return irNull()
    val outerParamsByName = function.regularParameters.associateBy { it.name }

    // Build the call with assisted parameters
    return irCall(createFunction).apply {
      dispatchReceiver = factoryGet

      // Match the annotated screen by type so the assisted parameter can use any name. Keep
      // Circuit's existing name matching for Navigator and CircuitContext parameters.
      for (param in createFunction.regularParameters) {
        val paramClassId = param.type.classOrNull?.owner?.classId
        val isTargetScreen = paramClassId == targetInfo.screenClassSymbol.owner.classId
        val matchingParam =
          when {
            isTargetScreen -> outerParamsByName[CircuitNames.screen]
            target == CircuitCodegenTarget.CIRCUIT -> outerParamsByName[param.name]
            else -> null
          }
        if (matchingParam != null) {
          // Wasm requires precise reference types; cast when the outer create() supplies a wider
          // type (e.g. Screen) than the assisted factory expects (e.g. CounterScreen).
          // https://github.com/ZacSweers/metro/issues/2227
          arguments[param.indexInParameters] =
            irGet(matchingParam).implicitCastIfNeededTo(param.type)
        }
      }
    }
  }

  /**
   * For function-based factories, the FIR extension generates constructor params (Provider<T>) for
   * injected dependencies but doesn't create backing fields. We add them here so the lambda body in
   * `create()` can read the values via `irGetField`.
   */
  private fun addBackingFieldsForConstructorParams(factoryClass: IrClass): Map<Name, IrField> {
    val constructor = factoryClass.constructors.firstOrNull() ?: return emptyMap()
    val constructorParams = constructor.regularParameters
    if (constructorParams.isEmpty()) return emptyMap()

    val result = mutableMapOf<Name, IrField>()
    for (param in constructorParams) {
      val field = factoryClass.addField(param.name, param.type)
      field.initializer =
        pluginContext.createIrBuilder(field.symbol).run { irExprBody(irGet(param)) }
      result[param.name] = field
    }
    return result
  }

  /**
   * Generates the instantiation expression for function-based factories by calling `presenterOf {
   * originalFunction(...) }` or `ui<State> { state, modifier -> originalFunction(...) }`.
   *
   * The lambda is annotated with `@Composable` so the Compose compiler transforms it.
   */
  private fun IrBuilderWithScope.generateFunctionFactoryCall(
    createFunction: IrSimpleFunction,
    target: CircuitCodegenTarget,
    factoryType: FactoryType,
    originalFunctionSymbol: IrSimpleFunctionSymbol,
    fieldsByName: Map<Name, IrField>,
  ): IrExpression {
    val originalFunction = originalFunctionSymbol.owner
    val createParamsByName = createFunction.regularParameters.associateBy { it.name }

    return irBlock {
      val capturedParams = mutableMapOf<Name, IrValueDeclaration>()
      val lambdaParamBindings = mutableMapOf<Name, Name>()
      var stateParam: IrValueParameter? = null

      for (param in originalFunction.regularParameters) {
        val source =
          targetResolver.parameterSource(param, target, factoryType, InstantiationType.FUNCTION)
        val runtimeName = source.runtimeName
        if (runtimeName == null) {
          // Resolve each dependency once outside the composable lambda to avoid recomputation.
          val field = fieldsByName[param.name] ?: continue
          val value = injectedArgument(createFunction, param, field, source)
          capturedParams[param.name] = irTemporary(value, nameHint = param.name.asString())
        } else if (runtimeName in createParamsByName) {
          // The source function can name its screen and navigator parameters freely.
          capturedParams[param.name] = createParamsByName.getValue(runtimeName)
        } else {
          lambdaParamBindings[param.name] = runtimeName
          if (source == CircuitParameterSource.UI_STATE) {
            stateParam = param
          }
        }
      }

      val factoryCall =
        when (factoryType) {
          FactoryType.PRESENTER -> {
            check(target == CircuitCodegenTarget.CIRCUIT) {
              "SubCircuit does not support function-based presenters."
            }
            val stateType = originalFunction.returnType
            irInvoke(
              callee = symbols.presenterOfFun,
              typeArgs = listOf(stateType),
              args =
                listOf(
                  buildComposableLambda(
                    createFunction = createFunction,
                    originalFunction = originalFunction,
                    originalFunctionSymbol = originalFunctionSymbol,
                    returnType = stateType,
                    lambdaParamTypes = emptyList(),
                    capturedParams = capturedParams,
                  ),
                ),
            )
          }
          FactoryType.UI -> {
            val defaultStateType =
              if (target == CircuitCodegenTarget.SUBCIRCUIT) {
                symbols.uiState(target).defaultType
              } else {
                pluginContext.irBuiltIns.anyNType
              }
            val stateType = stateParam?.type ?: defaultStateType

            if (target == CircuitCodegenTarget.SUBCIRCUIT) {
              //  Kotlin 2.5.0-Beta1 stopped transforming the SAM method in
              // overriddenFunctionSymbol.
              // A concrete override makes Compose transform SubUi.Content through
              // overriddenSymbols.
              // https://github.com/JetBrains/kotlin/commit/3286b986762de1ee616fb239d5e1f1fdefeb82e8
              generateSubUiInstance(
                createFunction = createFunction,
                originalFunction = originalFunction,
                originalFunctionSymbol = originalFunctionSymbol,
                stateType = stateType,
                capturedParams = capturedParams,
                parameterBindings = lambdaParamBindings,
              )
            } else {
              val lambda =
                buildComposableLambda(
                  createFunction = createFunction,
                  originalFunction = originalFunction,
                  originalFunctionSymbol = originalFunctionSymbol,
                  returnType = pluginContext.irBuiltIns.unitType,
                  lambdaParamTypes =
                    listOf(
                      CircuitNames.state to stateType,
                      CircuitNames.modifier to symbols.modifier.defaultType,
                    ),
                  capturedParams = capturedParams,
                  lambdaParamBindings = lambdaParamBindings,
                )
              irInvoke(
                callee = symbols.uiFun,
                typeArgs = listOf(stateType),
                args = listOf(lambda),
              )
            }
          }
        }
      +factoryCall
    }
  }

  private fun IrBuilderWithScope.generateSubUiInstance(
    createFunction: IrSimpleFunction,
    originalFunction: IrSimpleFunction,
    originalFunctionSymbol: IrSimpleFunctionSymbol,
    stateType: IrType,
    capturedParams: Map<Name, IrValueDeclaration>,
    parameterBindings: Map<Name, Name>,
  ): IrExpression {
    val implementation =
      pluginContext.irFactory
        .buildClass {
          startOffset = SYNTHETIC_OFFSET
          endOffset = SYNTHETIC_OFFSET
          name = Name.identifier("SubUiImpl")
          kind = ClassKind.CLASS
          visibility = DescriptorVisibilities.LOCAL
          modality = Modality.FINAL
          origin = Origins.Default
        }
        .apply {
          parent = createFunction
          superTypes = listOf(symbols.ui(CircuitCodegenTarget.SUBCIRCUIT).typeWith(stateType))
          createThisReceiverParameter()
          addFakeOverrides(generationSupport.irTypeSystemContext)
        }
    val constructor = context(pluginContext) { implementation.addDefaultConstructor() }
    val content = implementation.abstractFunctions().single()
    content.finalizeFakeOverride(implementation.thisReceiver!!)
    if (!content.isAnnotatedWithAny(setOf(MetroIds.ClassIds.Composable))) {
      content.addAnnotationCompat(
        pluginContext.createIrBuilder(content.symbol).run {
          with(compatContext) {
            irAnnotationCompat(composableAnnotationCtor, typeArguments = emptyList())
          }
        },
      )
    }
    content.body =
      buildComposableBody(
        content,
        originalFunction,
        originalFunctionSymbol,
        capturedParams,
        parameterBindings,
      )
    return irBlock {
      +implementation
      +irCall(constructor)
    }
  }

  /**
   * Builds a `@Composable` lambda that calls [originalFunction] with params matched by name from:
   * 1. The lambda's own params (e.g., state, modifier for UI)
   * 2. [capturedParams] — pre-resolved values from the `create()` scope (create() params + provider
   *    locals extracted before the lambda)
   */
  private fun buildComposableLambda(
    createFunction: IrSimpleFunction,
    originalFunction: IrSimpleFunction,
    originalFunctionSymbol: IrSimpleFunctionSymbol,
    returnType: IrType,
    lambdaParamTypes: List<Pair<Name, IrType>>,
    capturedParams: Map<Name, IrValueDeclaration>,
    lambdaParamBindings: Map<Name, Name> = emptyMap(),
  ): IrFunctionExpression {
    // TODO irLambda
    val lambda =
      pluginContext.irFactory
        .buildFun {
          startOffset = SYNTHETIC_OFFSET
          endOffset = SYNTHETIC_OFFSET
          origin = Origins.FirstParty.LOCAL_FUNCTION_FOR_LAMBDA
          name = Name.special("<anonymous>")
          visibility = DescriptorVisibilities.LOCAL
          this.returnType = returnType
        }
        .apply {
          parent = createFunction

          // @Composable annotation so Compose compiler transforms this lambda
          addAnnotationCompat(
            pluginContext.createIrBuilder(symbol).run {
              with(compatContext) {
                irAnnotationCompat(composableAnnotationCtor, typeArguments = emptyList())
              }
            },
          )

          for ((paramName, paramType) in lambdaParamTypes) {
            addValueParameter(paramName.asString(), paramType)
          }

          body =
            buildComposableBody(
              this,
              originalFunction,
              originalFunctionSymbol,
              capturedParams,
              lambdaParamBindings,
            )
        }

    return IrFunctionExpressionImpl(
      startOffset = SYNTHETIC_OFFSET,
      endOffset = SYNTHETIC_OFFSET,
      type =
        pluginContext.irBuiltIns
          .functionN(lambdaParamTypes.size)
          .typeWith(*(lambdaParamTypes.map { it.second } + returnType).toTypedArray()),
      origin = IrStatementOrigin.LAMBDA,
      function = lambda,
    )
  }

  private fun buildComposableBody(
    function: IrSimpleFunction,
    originalFunction: IrSimpleFunction,
    originalFunctionSymbol: IrSimpleFunctionSymbol,
    capturedParams: Map<Name, IrValueDeclaration>,
    parameterBindings: Map<Name, Name>,
  ): IrBody {
    val allParams = buildMap {
      putAll(capturedParams)
      val parametersByName = function.regularParameters.associateBy { it.name }
      for ((sourceName, parameterName) in parameterBindings) {
        put(sourceName, parametersByName.getValue(parameterName))
      }
    }
    return pluginContext.createIrBuilder(function.symbol).irBlockBody {
      val call =
        irCall(originalFunctionSymbol).apply {
          for ((index, param) in originalFunction.regularParameters.withIndex()) {
            // Wasm requires the captured value to have the source parameter's precise type.
            arguments[index] =
              allParams[param.name]?.let { irGet(it).implicitCastIfNeededTo(param.type) }
          }
        }
      if (function.returnType == pluginContext.irBuiltIns.unitType) {
        +call
      } else {
        +irReturn(call)
      }
    }
  }

  @JvmInline
  private value class TargetInfo(val screenClassSymbol: IrClassSymbol) {
    val screenIsObject: Boolean
      get() = screenClassSymbol.owner.kind == ClassKind.OBJECT
  }
}

private data class CircuitIrConstructorParam(
  val name: Name,
  val type: IrType,
  val qualifier: IrConstructorCall? = null,
)

private data class CircuitIrFactoryTarget(
  val originClassId: ClassId?,
  val codegenTarget: CircuitCodegenTarget,
  val factoryClassId: ClassId,
  val screenType: ClassId,
  val scopeClassId: ClassId,
  val scopeClass: IrClassSymbol?,
  val factoryType: FactoryType?,
  val instantiationType: InstantiationType,
  val originalFunctionSymbol: IrSimpleFunctionSymbol? = null,
  val originalFunctionFirSymbol: FirFunctionSymbol<*>? = null,
  val constructorParams: List<CircuitIrConstructorParam>,
  val qualifier: IrConstructorCall?,
)
