import {
  ArrayListSerializer7k5wnrulb3y6 as ArrayListSerializer,
  StringSerializer$getInstance1p9zda6r6kb23 as StringSerializer$getInstance,
  PluginGeneratedSerialDescriptorqdzeg5asqhfg as PluginGeneratedSerialDescriptor,
  UnknownFieldException$UnknownFieldException_init_$Create$3n7tjepqfwwvc as UnknownFieldException$UnknownFieldException_init_$Create$,
  get_nullable197rfua9r7fsz as get_nullable,
  typeParametersSerializers2likxjr48tr7y as typeParametersSerializers,
  GeneratedSerializer1f7t7hssdd2ws as GeneratedSerializer,
  throwMissingFieldException2cmke0v3ynf14 as throwMissingFieldException,
  createAnnotatedEnumSerializer20ay4pme9p2h9 as createAnnotatedEnumSerializer,
  SerializerFactory1qv9hivitncuv as SerializerFactory,
  BooleanSerializer$getInstance22aja3hu17sxf as BooleanSerializer$getInstance,
  IntSerializer$getInstance3jyhns9ue706g as IntSerializer$getInstance,
  SerializableWithd2dap36updxd as SerializableWith,
  DoubleSerializer$getInstance1tuvibnyg07o1 as DoubleSerializer$getInstance,
  LinkedHashMapSerializermaoj2nyji7op as LinkedHashMapSerializer,
  createSimpleEnumSerializer2guioz11kk1m0 as createSimpleEnumSerializer,
} from './kotlinx-serialization-kotlinx-serialization-core.mjs';
import {
  Unit$instance3kz1zqli6gr1r as Unit$instance,
  staticInitializationFailureWithClassName361v7ih158jx0 as staticInitializationFailureWithClassName,
  staticInitializationFailure3bt9sgdbkogwk as staticInitializationFailure,
  LazyThreadSafetyMode$PUBLICATION$getInstance23f213579at67 as LazyThreadSafetyMode$PUBLICATION$getInstance,
  lazy1261dae0bgscp as lazy,
  protoOf180f3jzyo7rfj as protoOf,
  initMetadataForCompanion1wyw17z38v6ac as initMetadataForCompanion,
  emptyList1g2z5xcrvp2zy as emptyList,
  equals2au1ep9vhcato as equals,
  ensureNotNull1e947j3ixpazm as ensureNotNull,
  THROW_CCE2g6jy02ryeudk as THROW_CCE,
  initMetadataForObject1cxne3s9w65el as initMetadataForObject,
  VOID3gxj6tk5isa35 as VOID,
  objectCreate1ve4bgxiu4x98 as objectCreate,
  toString1pkumu07cwy4m as toString,
  toString30pk9tzaqopn as toString_0,
  hashCodeq5arwsb9dgti as hashCode,
  initMetadataForClassbxx6q50dy2s7 as initMetadataForClass,
  getStringHashCode26igk1bx568vk as getStringHashCode,
  Enum3alwj03lh1n41 as Enum,
  getBooleanHashCode1bbj3u6b3v0a7 as getBooleanHashCode,
  ArrayList$ArrayList_init_$Create$2xrifdqz5xirg as ArrayList$ArrayList_init_$Create$,
  LinkedHashSet$LinkedHashSet_init_$Create$vv7nkva6wxy5 as LinkedHashSet$LinkedHashSet_init_$Create$,
  emptyMapr06gerzljqtm as emptyMap,
  getNumberHashCode2l4nbdcihl25f as getNumberHashCode,
} from './kotlin-kotlin-stdlib.mjs';
import { JsonObjectSerializer$getInstance15ehqyi55oo4q as JsonObjectSerializer$getInstance } from './kotlinx-serialization-kotlinx-serialization-json.mjs';
//region block: imports
var imul = Math.imul;
//endregion
//region block: pre-declaration
initMetadataForCompanion(BindingExplanation$Companion);
initMetadataForObject(BindingExplanation$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingExplanation, 'BindingExplanation', VOID, VOID, VOID, VOID, VOID, {0: BindingExplanation$$serializer$getInstance});
initMetadataForCompanion(BindingExplanationCandidate$Companion);
initMetadataForObject(BindingExplanationCandidate$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingExplanationCandidate, 'BindingExplanationCandidate', VOID, VOID, VOID, VOID, VOID, {0: BindingExplanationCandidate$$serializer$getInstance});
initMetadataForCompanion(BindingExplanationOutcome$Companion, VOID, [SerializerFactory]);
initMetadataForClass(BindingExplanationOutcome, 'BindingExplanationOutcome', VOID, Enum, VOID, VOID, VOID, {0: BindingExplanationOutcome$Companion$getInstance});
initMetadataForObject(BindingExplanationRequest$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingExplanationRequest, 'BindingExplanationRequest', VOID, VOID, VOID, VOID, VOID, {0: BindingExplanationRequest$$serializer$getInstance});
initMetadataForCompanion(BindingCandidateStatus$Companion, VOID, [SerializerFactory]);
initMetadataForClass(BindingCandidateStatus, 'BindingCandidateStatus', VOID, Enum, VOID, VOID, VOID, {0: BindingCandidateStatus$Companion$getInstance});
initMetadataForObject(BindingExplanationContext$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingExplanationContext, 'BindingExplanationContext', VOID, VOID, VOID, VOID, VOID, {0: BindingExplanationContext$$serializer$getInstance});
initMetadataForCompanion(BindingExplanationPhase$Companion, VOID, [SerializerFactory]);
initMetadataForClass(BindingExplanationPhase, 'BindingExplanationPhase', VOID, Enum, VOID, VOID, VOID, {0: BindingExplanationPhase$Companion$getInstance});
initMetadataForObject(BindingDeclaration$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingDeclaration, 'BindingDeclaration', VOID, VOID, VOID, VOID, VOID, {0: BindingDeclaration$$serializer$getInstance});
initMetadataForObject(BindingSourceLocation$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingSourceLocation, 'BindingSourceLocation', VOID, VOID, VOID, VOID, VOID, {0: BindingSourceLocation$$serializer$getInstance});
initMetadataForCompanion(BindingReason$Companion, VOID, [SerializerFactory]);
initMetadataForClass(BindingReason, 'BindingReason', VOID, Enum, VOID, VOID, VOID, {0: BindingReason$Companion$getInstance});
initMetadataForClass(AnalysisEdge, 'AnalysisEdge');
initMetadataForCompanion(FullAnalysisReport$Companion);
initMetadataForObject(FullAnalysisReport$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(FullAnalysisReport, 'FullAnalysisReport', VOID, VOID, VOID, VOID, VOID, {0: FullAnalysisReport$$serializer$getInstance});
initMetadataForCompanion(GraphAnalysis$Companion);
initMetadataForObject(GraphAnalysis$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(GraphAnalysis, 'GraphAnalysis', VOID, VOID, VOID, VOID, VOID, {0: GraphAnalysis$$serializer$getInstance});
initMetadataForCompanion(FanScore$Companion);
initMetadataForObject(FanScore$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(FanScore, 'FanScore', VOID, VOID, VOID, VOID, VOID, {0: FanScore$$serializer$getInstance});
initMetadataForCompanion(FanAnalysisResult$Companion);
initMetadataForObject(FanAnalysisResult$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(FanAnalysisResult, 'FanAnalysisResult', VOID, VOID, VOID, VOID, VOID, {0: FanAnalysisResult$$serializer$getInstance});
initMetadataForObject(CentralityScore$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(CentralityScore, 'CentralityScore', VOID, VOID, VOID, VOID, VOID, {0: CentralityScore$$serializer$getInstance});
initMetadataForCompanion(CentralityResult$Companion);
initMetadataForObject(CentralityResult$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(CentralityResult, 'CentralityResult', VOID, VOID, VOID, VOID, VOID, {0: CentralityResult$$serializer$getInstance});
initMetadataForCompanion(DominatorNode$Companion);
initMetadataForObject(DominatorNode$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(DominatorNode, 'DominatorNode', VOID, VOID, VOID, VOID, VOID, {0: DominatorNode$$serializer$getInstance});
initMetadataForCompanion(DominatorResult$Companion);
initMetadataForObject(DominatorResult$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(DominatorResult, 'DominatorResult', VOID, VOID, VOID, VOID, VOID, {0: DominatorResult$$serializer$getInstance});
initMetadataForCompanion(PathsToRootResult$Companion);
initMetadataForObject(PathsToRootResult$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(PathsToRootResult, 'PathsToRootResult', VOID, VOID, VOID, VOID, VOID, {0: PathsToRootResult$$serializer$getInstance});
initMetadataForCompanion(LongestPathResult$Companion);
initMetadataForObject(LongestPathResult$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(LongestPathResult, 'LongestPathResult', VOID, VOID, VOID, VOID, VOID, {0: LongestPathResult$$serializer$getInstance});
initMetadataForCompanion(GraphStatistics$Companion);
initMetadataForObject(GraphStatistics$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(GraphStatistics, 'GraphStatistics', VOID, VOID, VOID, VOID, VOID, {0: GraphStatistics$$serializer$getInstance});
initMetadataForCompanion(GraphMetadata$Companion);
initMetadataForObject(GraphMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(GraphMetadata, 'GraphMetadata', VOID, VOID, VOID, VOID, VOID, {0: GraphMetadata$$serializer$getInstance});
initMetadataForCompanion(GraphStatsMetadata$Companion);
initMetadataForObject(GraphStatsMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(GraphStatsMetadata, 'GraphStatsMetadata', GraphStatsMetadata, VOID, VOID, VOID, VOID, {0: GraphStatsMetadata$$serializer$getInstance});
initMetadataForCompanion(BindingMetadata$Companion);
initMetadataForObject(BindingMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(BindingMetadata, 'BindingMetadata', VOID, VOID, VOID, VOID, VOID, {0: BindingMetadata$$serializer$getInstance});
initMetadataForObject(IncludedGraphMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(IncludedGraphMetadata, 'IncludedGraphMetadata', VOID, VOID, VOID, VOID, VOID, {0: IncludedGraphMetadata$$serializer$getInstance});
initMetadataForCompanion(GraphDependencyMetadata$Companion);
initMetadataForObject(GraphDependencyMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(GraphDependencyMetadata, 'GraphDependencyMetadata', VOID, VOID, VOID, VOID, VOID, {0: GraphDependencyMetadata$$serializer$getInstance});
initMetadataForCompanion(DependencyMetadata$Companion);
initMetadataForObject(DependencyMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(DependencyMetadata, 'DependencyMetadata', VOID, VOID, VOID, VOID, VOID, {0: DependencyMetadata$$serializer$getInstance});
initMetadataForCompanion(AccessorMetadata$Companion);
initMetadataForObject(AccessorMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(AccessorMetadata, 'AccessorMetadata', VOID, VOID, VOID, VOID, VOID, {0: AccessorMetadata$$serializer$getInstance});
initMetadataForCompanion(RootsMetadata$Companion);
initMetadataForObject(RootsMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(RootsMetadata, 'RootsMetadata', RootsMetadata, VOID, VOID, VOID, VOID, {0: RootsMetadata$$serializer$getInstance});
initMetadataForCompanion(DerivedFromMetadata$Companion);
initMetadataForObject(DerivedFromMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(DerivedFromMetadata, 'DerivedFromMetadata', VOID, VOID, VOID, VOID, VOID, {0: DerivedFromMetadata$$serializer$getInstance});
initMetadataForCompanion(MultibindingMetadata$Companion);
initMetadataForObject(MultibindingMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(MultibindingMetadata, 'MultibindingMetadata', VOID, VOID, VOID, VOID, VOID, {0: MultibindingMetadata$$serializer$getInstance});
initMetadataForCompanion(OptionalWrapperMetadata$Companion);
initMetadataForObject(OptionalWrapperMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(OptionalWrapperMetadata, 'OptionalWrapperMetadata', VOID, VOID, VOID, VOID, VOID, {0: OptionalWrapperMetadata$$serializer$getInstance});
initMetadataForCompanion(LifecycleCallbackMetadata$Companion);
initMetadataForObject(LifecycleCallbackMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(LifecycleCallbackMetadata, 'LifecycleCallbackMetadata', VOID, VOID, VOID, VOID, VOID, {0: LifecycleCallbackMetadata$$serializer$getInstance});
initMetadataForCompanion(AssistedTargetMetadata$Companion);
initMetadataForObject(AssistedTargetMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(AssistedTargetMetadata, 'AssistedTargetMetadata', VOID, VOID, VOID, VOID, VOID, {0: AssistedTargetMetadata$$serializer$getInstance});
initMetadataForObject(InjectorMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(InjectorMetadata, 'InjectorMetadata', VOID, VOID, VOID, VOID, VOID, {0: InjectorMetadata$$serializer$getInstance});
initMetadataForObject(ExtensionAccessorMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(ExtensionAccessorMetadata, 'ExtensionAccessorMetadata', VOID, VOID, VOID, VOID, VOID, {0: ExtensionAccessorMetadata$$serializer$getInstance});
initMetadataForCompanion(ExtensionsMetadata$Companion);
initMetadataForObject(ExtensionsMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(ExtensionsMetadata, 'ExtensionsMetadata', ExtensionsMetadata, VOID, VOID, VOID, VOID, {0: ExtensionsMetadata$$serializer$getInstance});
initMetadataForObject(ExtensionFactoryAccessorMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(ExtensionFactoryAccessorMetadata, 'ExtensionFactoryAccessorMetadata', VOID, VOID, VOID, VOID, VOID, {0: ExtensionFactoryAccessorMetadata$$serializer$getInstance});
initMetadataForCompanion(LifecyclePhase$Companion, VOID, [SerializerFactory]);
initMetadataForClass(LifecyclePhase, 'LifecyclePhase', VOID, Enum, VOID, VOID, VOID, {0: LifecyclePhase$Companion$getInstance});
initMetadataForCompanion(LifecycleParameterMetadata$Companion);
initMetadataForObject(LifecycleParameterMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(LifecycleParameterMetadata, 'LifecycleParameterMetadata', VOID, VOID, VOID, VOID, VOID, {0: LifecycleParameterMetadata$$serializer$getInstance});
initMetadataForObject(AssistedParameterMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(AssistedParameterMetadata, 'AssistedParameterMetadata', VOID, VOID, VOID, VOID, VOID, {0: AssistedParameterMetadata$$serializer$getInstance});
initMetadataForCompanion(GraphOptimizationStatsMetadata$Companion);
initMetadataForObject(GraphOptimizationStatsMetadata$$serializer, '$serializer', VOID, VOID, [GeneratedSerializer]);
initMetadataForClass(GraphOptimizationStatsMetadata, 'GraphOptimizationStatsMetadata', GraphOptimizationStatsMetadata, VOID, VOID, VOID, VOID, {0: GraphOptimizationStatsMetadata$$serializer$getInstance});
//endregion
var BindingExplanation$Companion$instance;
function BindingExplanation$Companion$getInstance() {
  BindingExplanation$static_init();
  return BindingExplanation$Companion$instance;
}
function BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi() {
  return BindingExplanationPhase$Companion$getInstance().y15();
}
function BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_0() {
  return BindingExplanationOutcome$Companion$getInstance().y15();
}
function BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_1() {
  return new ArrayListSerializer(BindingExplanationCandidate$$serializer$getInstance());
}
function BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_2() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
var BindingExplanation$$serializer$instance;
function BindingExplanation$$serializer$getInstance() {
  if (BindingExplanation$$serializer$instance == null)
    new BindingExplanation$$serializer();
  return BindingExplanation$$serializer$instance;
}
var BindingExplanation$static_init_state;
function BindingExplanation$static_init() {
  var state = BindingExplanation$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingExplanation);
  }
  BindingExplanation$static_init_state = 0;
  try {
    if (BindingExplanation$Companion$instance == null)
      new BindingExplanation$Companion();
  } catch ($p) {
    var reason = $p;
    BindingExplanation$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function BindingExplanation$Companion() {
  BindingExplanation$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_2 = lazy(tmp_1, BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_0);
  var tmp_3 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_4 = lazy(tmp_3, BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_1);
  var tmp_5 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.s1h_1 = [null, tmp_0, tmp_2, tmp_4, null, lazy(tmp_5, BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_2)];
}
function BindingExplanation$$serializer() {
  BindingExplanation$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanation', this, 6);
  tmp0_serialDesc.bt('context', false);
  tmp0_serialDesc.bt('phase', false);
  tmp0_serialDesc.bt('outcome', false);
  tmp0_serialDesc.bt('candidates', false);
  tmp0_serialDesc.bt('request', true);
  tmp0_serialDesc.bt('details', true);
  this.t1h_1 = tmp0_serialDesc;
}
protoOf(BindingExplanation$$serializer).u1h = function (encoder, value) {
  var tmp0_desc = this.t1h_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = BindingExplanation$Companion$getInstance().s1h_1;
  tmp1_output.an(tmp0_desc, 0, BindingExplanationContext$$serializer$getInstance(), value.v1h_1);
  tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.w1h_1);
  tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.x1h_1);
  tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.y1h_1);
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.z1h_1 == null)) {
    tmp1_output.cn(tmp0_desc, 4, BindingExplanationRequest$$serializer$getInstance(), value.z1h_1);
  }
  if (tmp1_output.gn(tmp0_desc, 5) ? true : !equals(value.a1i_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 5, tmp2_cached[5].d2(), value.a1i_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingExplanation$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.u1h(encoder, tmp instanceof BindingExplanation ? tmp : THROW_CCE());
};
protoOf(BindingExplanation$$serializer).ji = function (decoder) {
  var tmp0_desc = this.t1h_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_input = decoder.jl(tmp0_desc);
  var tmp11_cached = BindingExplanation$Companion$getInstance().s1h_1;
  if (tmp10_input.zl()) {
    tmp4_local0 = tmp10_input.vl(tmp0_desc, 0, BindingExplanationContext$$serializer$getInstance(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp10_input.vl(tmp0_desc, 1, tmp11_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp10_input.vl(tmp0_desc, 2, tmp11_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp10_input.vl(tmp0_desc, 3, tmp11_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp10_input.xl(tmp0_desc, 4, BindingExplanationRequest$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp10_input.vl(tmp0_desc, 5, tmp11_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp10_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp10_input.vl(tmp0_desc, 0, BindingExplanationContext$$serializer$getInstance(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp10_input.vl(tmp0_desc, 1, tmp11_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp10_input.vl(tmp0_desc, 2, tmp11_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp10_input.vl(tmp0_desc, 3, tmp11_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp10_input.xl(tmp0_desc, 4, BindingExplanationRequest$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp10_input.vl(tmp0_desc, 5, tmp11_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp10_input.kl(tmp0_desc);
  return BindingExplanation$BindingExplanation_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, null);
};
protoOf(BindingExplanation$$serializer).hi = function () {
  return this.t1h_1;
};
protoOf(BindingExplanation$$serializer).qt = function () {
  var tmp0_cached = BindingExplanation$Companion$getInstance().s1h_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [BindingExplanationContext$$serializer$getInstance(), tmp0_cached[1].d2(), tmp0_cached[2].d2(), tmp0_cached[3].d2(), get_nullable(BindingExplanationRequest$$serializer$getInstance()), tmp0_cached[5].d2()];
};
function BindingExplanation$BindingExplanation_init_$Init$(seen0, context, phase, outcome, candidates, request, details, serializationConstructorMarker, $this) {
  BindingExplanation$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, BindingExplanation$$serializer$getInstance().t1h_1);
  }
  $this.v1h_1 = context;
  $this.w1h_1 = phase;
  $this.x1h_1 = outcome;
  $this.y1h_1 = candidates;
  if (0 === (seen0 & 16))
    $this.z1h_1 = null;
  else
    $this.z1h_1 = request;
  if (0 === (seen0 & 32))
    $this.a1i_1 = emptyList();
  else
    $this.a1i_1 = details;
  return $this;
}
function BindingExplanation$BindingExplanation_init_$Create$(seen0, context, phase, outcome, candidates, request, details, serializationConstructorMarker) {
  return BindingExplanation$BindingExplanation_init_$Init$(seen0, context, phase, outcome, candidates, request, details, serializationConstructorMarker, objectCreate(protoOf(BindingExplanation)));
}
function BindingExplanation(context, phase, outcome, candidates, request, details) {
  BindingExplanation$Companion$getInstance();
  request = request === VOID ? null : request;
  details = details === VOID ? emptyList() : details;
  BindingExplanation$static_init();
  this.v1h_1 = context;
  this.w1h_1 = phase;
  this.x1h_1 = outcome;
  this.y1h_1 = candidates;
  this.z1h_1 = request;
  this.a1i_1 = details;
}
protoOf(BindingExplanation).toString = function () {
  return 'BindingExplanation(' + 'context=' + this.v1h_1.toString() + ', ' + 'phase=' + this.w1h_1.toString() + ', ' + 'outcome=' + this.x1h_1.toString() + ', ' + 'candidates=' + toString(this.y1h_1) + ', ' + 'request=' + toString_0(this.z1h_1) + ', ' + 'details=' + toString(this.a1i_1) + ')';
};
protoOf(BindingExplanation).hashCode = function () {
  var result = this.v1h_1.hashCode();
  result = imul(result, 31) + this.w1h_1.hashCode() | 0;
  result = imul(result, 31) + this.x1h_1.hashCode() | 0;
  result = imul(result, 31) + hashCode(this.y1h_1) | 0;
  result = imul(result, 31) + (this.z1h_1 == null ? 0 : this.z1h_1.hashCode()) | 0;
  result = imul(result, 31) + hashCode(this.a1i_1) | 0;
  return result;
};
protoOf(BindingExplanation).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanation))
    return false;
  if (!this.v1h_1.equals(other.v1h_1))
    return false;
  if (!this.w1h_1.equals(other.w1h_1))
    return false;
  if (!this.x1h_1.equals(other.x1h_1))
    return false;
  if (!equals(this.y1h_1, other.y1h_1))
    return false;
  if (!equals(this.z1h_1, other.z1h_1))
    return false;
  if (!equals(this.a1i_1, other.a1i_1))
    return false;
  return true;
};
var BindingExplanationCandidate$Companion$instance;
function BindingExplanationCandidate$Companion$getInstance() {
  BindingExplanationCandidate$static_init();
  return BindingExplanationCandidate$Companion$instance;
}
function BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0() {
  return BindingCandidateStatus$Companion$getInstance().y15();
}
function BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_0() {
  return BindingReason$Companion$getInstance().y15();
}
function BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_1() {
  return new ArrayListSerializer(BindingDeclaration$$serializer$getInstance());
}
function BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_2() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
var BindingExplanationCandidate$$serializer$instance;
function BindingExplanationCandidate$$serializer$getInstance() {
  if (BindingExplanationCandidate$$serializer$instance == null)
    new BindingExplanationCandidate$$serializer();
  return BindingExplanationCandidate$$serializer$instance;
}
var BindingExplanationCandidate$static_init_state;
function BindingExplanationCandidate$static_init() {
  var state = BindingExplanationCandidate$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingExplanationCandidate);
  }
  BindingExplanationCandidate$static_init_state = 0;
  try {
    if (BindingExplanationCandidate$Companion$instance == null)
      new BindingExplanationCandidate$Companion();
  } catch ($p) {
    var reason = $p;
    BindingExplanationCandidate$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function BindingExplanationCandidate$Companion() {
  BindingExplanationCandidate$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_2 = lazy(tmp_1, BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_0);
  var tmp_3 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_4 = lazy(tmp_3, BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_1);
  var tmp_5 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.d1i_1 = [null, null, tmp_0, tmp_2, null, null, tmp_4, lazy(tmp_5, BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_2), null];
}
function BindingExplanationCandidate$$serializer() {
  BindingExplanationCandidate$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationCandidate', this, 9);
  tmp0_serialDesc.bt('id', false);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('status', false);
  tmp0_serialDesc.bt('reason', false);
  tmp0_serialDesc.bt('declaration', true);
  tmp0_serialDesc.bt('ownerGraphId', true);
  tmp0_serialDesc.bt('relatedDeclarations', true);
  tmp0_serialDesc.bt('details', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.e1i_1 = tmp0_serialDesc;
}
protoOf(BindingExplanationCandidate$$serializer).f1i = function (encoder, value) {
  var tmp0_desc = this.e1i_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = BindingExplanationCandidate$Companion$getInstance().d1i_1;
  tmp1_output.ym(tmp0_desc, 0, value.g1i_1);
  tmp1_output.ym(tmp0_desc, 1, value.h1i_1);
  tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.i1i_1);
  tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.j1i_1);
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.k1i_1 == null)) {
    tmp1_output.cn(tmp0_desc, 4, BindingDeclaration$$serializer$getInstance(), value.k1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 5) ? true : !(value.l1i_1 == null)) {
    tmp1_output.cn(tmp0_desc, 5, StringSerializer$getInstance(), value.l1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !equals(value.m1i_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 6, tmp2_cached[6].d2(), value.m1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !equals(value.n1i_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 7, tmp2_cached[7].d2(), value.n1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 8) ? true : !(value.o1i_1 === value.h1i_1)) {
    tmp1_output.ym(tmp0_desc, 8, value.o1i_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingExplanationCandidate$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.f1i(encoder, tmp instanceof BindingExplanationCandidate ? tmp : THROW_CCE());
};
protoOf(BindingExplanationCandidate$$serializer).ji = function (decoder) {
  var tmp0_desc = this.e1i_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_local6 = null;
  var tmp11_local7 = null;
  var tmp12_local8 = null;
  var tmp13_input = decoder.jl(tmp0_desc);
  var tmp14_cached = BindingExplanationCandidate$Companion$getInstance().d1i_1;
  if (tmp13_input.zl()) {
    tmp4_local0 = tmp13_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp13_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp13_input.vl(tmp0_desc, 2, tmp14_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp13_input.vl(tmp0_desc, 3, tmp14_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp13_input.xl(tmp0_desc, 4, BindingDeclaration$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp13_input.xl(tmp0_desc, 5, StringSerializer$getInstance(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp13_input.vl(tmp0_desc, 6, tmp14_cached[6].d2(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp13_input.vl(tmp0_desc, 7, tmp14_cached[7].d2(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp13_input.tl(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp13_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp13_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp13_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp13_input.vl(tmp0_desc, 2, tmp14_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp13_input.vl(tmp0_desc, 3, tmp14_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp13_input.xl(tmp0_desc, 4, BindingDeclaration$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp13_input.xl(tmp0_desc, 5, StringSerializer$getInstance(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp13_input.vl(tmp0_desc, 6, tmp14_cached[6].d2(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp13_input.vl(tmp0_desc, 7, tmp14_cached[7].d2(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp13_input.tl(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp13_input.kl(tmp0_desc);
  return BindingExplanationCandidate$BindingExplanationCandidate_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, null);
};
protoOf(BindingExplanationCandidate$$serializer).hi = function () {
  return this.e1i_1;
};
protoOf(BindingExplanationCandidate$$serializer).qt = function () {
  var tmp0_cached = BindingExplanationCandidate$Companion$getInstance().d1i_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[2].d2(), tmp0_cached[3].d2(), get_nullable(BindingDeclaration$$serializer$getInstance()), get_nullable(StringSerializer$getInstance()), tmp0_cached[6].d2(), tmp0_cached[7].d2(), StringSerializer$getInstance()];
};
function BindingExplanationCandidate$BindingExplanationCandidate_init_$Init$(seen0, id, key, status, reason, declaration, ownerGraphId, relatedDeclarations, details, renderedKey, serializationConstructorMarker, $this) {
  BindingExplanationCandidate$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, BindingExplanationCandidate$$serializer$getInstance().e1i_1);
  }
  $this.g1i_1 = id;
  $this.h1i_1 = key;
  $this.i1i_1 = status;
  $this.j1i_1 = reason;
  if (0 === (seen0 & 16))
    $this.k1i_1 = null;
  else
    $this.k1i_1 = declaration;
  if (0 === (seen0 & 32))
    $this.l1i_1 = null;
  else
    $this.l1i_1 = ownerGraphId;
  if (0 === (seen0 & 64))
    $this.m1i_1 = emptyList();
  else
    $this.m1i_1 = relatedDeclarations;
  if (0 === (seen0 & 128))
    $this.n1i_1 = emptyList();
  else
    $this.n1i_1 = details;
  if (0 === (seen0 & 256))
    $this.o1i_1 = $this.h1i_1;
  else
    $this.o1i_1 = renderedKey;
  return $this;
}
function BindingExplanationCandidate$BindingExplanationCandidate_init_$Create$(seen0, id, key, status, reason, declaration, ownerGraphId, relatedDeclarations, details, renderedKey, serializationConstructorMarker) {
  return BindingExplanationCandidate$BindingExplanationCandidate_init_$Init$(seen0, id, key, status, reason, declaration, ownerGraphId, relatedDeclarations, details, renderedKey, serializationConstructorMarker, objectCreate(protoOf(BindingExplanationCandidate)));
}
function BindingExplanationCandidate(id, key, status, reason, declaration, ownerGraphId, relatedDeclarations, details, renderedKey) {
  BindingExplanationCandidate$Companion$getInstance();
  declaration = declaration === VOID ? null : declaration;
  ownerGraphId = ownerGraphId === VOID ? null : ownerGraphId;
  relatedDeclarations = relatedDeclarations === VOID ? emptyList() : relatedDeclarations;
  details = details === VOID ? emptyList() : details;
  renderedKey = renderedKey === VOID ? key : renderedKey;
  BindingExplanationCandidate$static_init();
  this.g1i_1 = id;
  this.h1i_1 = key;
  this.i1i_1 = status;
  this.j1i_1 = reason;
  this.k1i_1 = declaration;
  this.l1i_1 = ownerGraphId;
  this.m1i_1 = relatedDeclarations;
  this.n1i_1 = details;
  this.o1i_1 = renderedKey;
}
protoOf(BindingExplanationCandidate).toString = function () {
  return 'BindingExplanationCandidate(' + 'id=' + this.g1i_1 + ', ' + 'key=' + this.h1i_1 + ', ' + 'status=' + this.i1i_1.toString() + ', ' + 'reason=' + this.j1i_1.toString() + ', ' + 'declaration=' + toString_0(this.k1i_1) + ', ' + 'ownerGraphId=' + this.l1i_1 + ', ' + 'relatedDeclarations=' + toString(this.m1i_1) + ', ' + 'details=' + toString(this.n1i_1) + ', ' + 'renderedKey=' + this.o1i_1 + ')';
};
protoOf(BindingExplanationCandidate).hashCode = function () {
  var result = getStringHashCode(this.g1i_1);
  result = imul(result, 31) + getStringHashCode(this.h1i_1) | 0;
  result = imul(result, 31) + this.i1i_1.hashCode() | 0;
  result = imul(result, 31) + this.j1i_1.hashCode() | 0;
  result = imul(result, 31) + (this.k1i_1 == null ? 0 : this.k1i_1.hashCode()) | 0;
  result = imul(result, 31) + (this.l1i_1 == null ? 0 : getStringHashCode(this.l1i_1)) | 0;
  result = imul(result, 31) + hashCode(this.m1i_1) | 0;
  result = imul(result, 31) + hashCode(this.n1i_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.o1i_1) | 0;
  return result;
};
protoOf(BindingExplanationCandidate).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanationCandidate))
    return false;
  if (!(this.g1i_1 === other.g1i_1))
    return false;
  if (!(this.h1i_1 === other.h1i_1))
    return false;
  if (!this.i1i_1.equals(other.i1i_1))
    return false;
  if (!this.j1i_1.equals(other.j1i_1))
    return false;
  if (!equals(this.k1i_1, other.k1i_1))
    return false;
  if (!(this.l1i_1 == other.l1i_1))
    return false;
  if (!equals(this.m1i_1, other.m1i_1))
    return false;
  if (!equals(this.n1i_1, other.n1i_1))
    return false;
  if (!(this.o1i_1 === other.o1i_1))
    return false;
  return true;
};
var BindingExplanationOutcome$Companion$instance;
function BindingExplanationOutcome$Companion$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$Companion$instance;
}
function BindingExplanationOutcome$Companion$_get_$cachedSerializer__62ffp7($this) {
  return $this.r1h_1.d2();
}
function BindingExplanationOutcome$Companion$BindingExplanationOutcome$Companion$_anonymous__vfjlgx() {
  var tmp = BindingExplanationOutcome$values();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp_0 = ['selected', 'missing', 'conflict', 'invalid_request', 'filtered'];
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp$ret$3 = [null, null, null, null, null];
  return createAnnotatedEnumSerializer('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationOutcome', tmp, tmp_0, tmp$ret$3, null);
}
var BindingExplanationOutcome$static_init_state;
function BindingExplanationOutcome$static_init() {
  var state = BindingExplanationOutcome$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingExplanationOutcome);
  }
  BindingExplanationOutcome$static_init_state = 0;
  try {
    BindingExplanationOutcome$SELECTED$instance = new BindingExplanationOutcome('SELECTED', 0);
    BindingExplanationOutcome$MISSING$instance = new BindingExplanationOutcome('MISSING', 1);
    BindingExplanationOutcome$CONFLICT$instance = new BindingExplanationOutcome('CONFLICT', 2);
    BindingExplanationOutcome$INVALID_REQUEST$instance = new BindingExplanationOutcome('INVALID_REQUEST', 3);
    BindingExplanationOutcome$FILTERED$instance = new BindingExplanationOutcome('FILTERED', 4);
    if (BindingExplanationOutcome$Companion$instance == null)
      new BindingExplanationOutcome$Companion();
  } catch ($p) {
    var reason = $p;
    BindingExplanationOutcome$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
var BindingExplanationOutcome$SELECTED$instance;
var BindingExplanationOutcome$MISSING$instance;
var BindingExplanationOutcome$CONFLICT$instance;
var BindingExplanationOutcome$INVALID_REQUEST$instance;
var BindingExplanationOutcome$FILTERED$instance;
function BindingExplanationOutcome$values() {
  BindingExplanationOutcome$static_init();
  return [BindingExplanationOutcome$SELECTED$getInstance(), BindingExplanationOutcome$MISSING$getInstance(), BindingExplanationOutcome$CONFLICT$getInstance(), BindingExplanationOutcome$INVALID_REQUEST$getInstance(), BindingExplanationOutcome$FILTERED$getInstance()];
}
function BindingExplanationOutcome$Companion() {
  BindingExplanationOutcome$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  this.r1h_1 = lazy(tmp, BindingExplanationOutcome$Companion$BindingExplanationOutcome$Companion$_anonymous__vfjlgx);
}
protoOf(BindingExplanationOutcome$Companion).y15 = function () {
  return BindingExplanationOutcome$Companion$_get_$cachedSerializer__62ffp7(this);
};
protoOf(BindingExplanationOutcome$Companion).bu = function (typeParamsSerializers) {
  return this.y15();
};
function BindingExplanationOutcome$SELECTED$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$SELECTED$instance;
}
function BindingExplanationOutcome$MISSING$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$MISSING$instance;
}
function BindingExplanationOutcome$CONFLICT$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$CONFLICT$instance;
}
function BindingExplanationOutcome$INVALID_REQUEST$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$INVALID_REQUEST$instance;
}
function BindingExplanationOutcome$FILTERED$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$FILTERED$instance;
}
function BindingExplanationOutcome(name, ordinal) {
  Enum.call(this, name, ordinal);
}
var BindingExplanationRequest$$serializer$instance;
function BindingExplanationRequest$$serializer$getInstance() {
  if (BindingExplanationRequest$$serializer$instance == null)
    new BindingExplanationRequest$$serializer();
  return BindingExplanationRequest$$serializer$instance;
}
function BindingExplanationRequest$$serializer() {
  BindingExplanationRequest$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationRequest', this, 5);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('declaration', true);
  tmp0_serialDesc.bt('hasDefault', true);
  tmp0_serialDesc.bt('isOptional', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.p1i_1 = tmp0_serialDesc;
}
protoOf(BindingExplanationRequest$$serializer).q1i = function (encoder, value) {
  var tmp0_desc = this.p1i_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.r1i_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.s1i_1 == null)) {
    tmp1_output.cn(tmp0_desc, 1, BindingDeclaration$$serializer$getInstance(), value.s1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.t1i_1 === false)) {
    tmp1_output.qm(tmp0_desc, 2, value.t1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.u1i_1 === false)) {
    tmp1_output.qm(tmp0_desc, 3, value.u1i_1);
  }
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.v1i_1 === value.r1i_1)) {
    tmp1_output.ym(tmp0_desc, 4, value.v1i_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingExplanationRequest$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.q1i(encoder, tmp instanceof BindingExplanationRequest ? tmp : THROW_CCE());
};
protoOf(BindingExplanationRequest$$serializer).ji = function (decoder) {
  var tmp0_desc = this.p1i_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_local3 = false;
  var tmp8_local4 = null;
  var tmp9_input = decoder.jl(tmp0_desc);
  if (tmp9_input.zl()) {
    tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.xl(tmp0_desc, 1, BindingDeclaration$$serializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.ll(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.ll(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.xl(tmp0_desc, 1, BindingDeclaration$$serializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.ll(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.ll(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.kl(tmp0_desc);
  return BindingExplanationRequest$BindingExplanationRequest_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(BindingExplanationRequest$$serializer).hi = function () {
  return this.p1i_1;
};
protoOf(BindingExplanationRequest$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(BindingDeclaration$$serializer$getInstance()), BooleanSerializer$getInstance(), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function BindingExplanationRequest$BindingExplanationRequest_init_$Init$(seen0, key, declaration, hasDefault, isOptional, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, BindingExplanationRequest$$serializer$getInstance().p1i_1);
  }
  $this.r1i_1 = key;
  if (0 === (seen0 & 2))
    $this.s1i_1 = null;
  else
    $this.s1i_1 = declaration;
  if (0 === (seen0 & 4))
    $this.t1i_1 = false;
  else
    $this.t1i_1 = hasDefault;
  if (0 === (seen0 & 8))
    $this.u1i_1 = false;
  else
    $this.u1i_1 = isOptional;
  if (0 === (seen0 & 16))
    $this.v1i_1 = $this.r1i_1;
  else
    $this.v1i_1 = renderedKey;
  return $this;
}
function BindingExplanationRequest$BindingExplanationRequest_init_$Create$(seen0, key, declaration, hasDefault, isOptional, renderedKey, serializationConstructorMarker) {
  return BindingExplanationRequest$BindingExplanationRequest_init_$Init$(seen0, key, declaration, hasDefault, isOptional, renderedKey, serializationConstructorMarker, objectCreate(protoOf(BindingExplanationRequest)));
}
function BindingExplanationRequest() {
}
protoOf(BindingExplanationRequest).toString = function () {
  return 'BindingExplanationRequest(' + 'key=' + this.r1i_1 + ', ' + 'declaration=' + toString_0(this.s1i_1) + ', ' + 'hasDefault=' + this.t1i_1 + ', ' + 'isOptional=' + this.u1i_1 + ', ' + 'renderedKey=' + this.v1i_1 + ')';
};
protoOf(BindingExplanationRequest).hashCode = function () {
  var result = getStringHashCode(this.r1i_1);
  result = imul(result, 31) + (this.s1i_1 == null ? 0 : this.s1i_1.hashCode()) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.t1i_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.u1i_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.v1i_1) | 0;
  return result;
};
protoOf(BindingExplanationRequest).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanationRequest))
    return false;
  if (!(this.r1i_1 === other.r1i_1))
    return false;
  if (!equals(this.s1i_1, other.s1i_1))
    return false;
  if (!(this.t1i_1 === other.t1i_1))
    return false;
  if (!(this.u1i_1 === other.u1i_1))
    return false;
  if (!(this.v1i_1 === other.v1i_1))
    return false;
  return true;
};
var BindingCandidateStatus$Companion$instance;
function BindingCandidateStatus$Companion$getInstance() {
  BindingCandidateStatus$static_init();
  return BindingCandidateStatus$Companion$instance;
}
function BindingCandidateStatus$Companion$_get_$cachedSerializer__avegml($this) {
  return $this.b1i_1.d2();
}
function BindingCandidateStatus$Companion$BindingCandidateStatus$Companion$_anonymous__ptz8ib() {
  var tmp = BindingCandidateStatus$values();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp_0 = ['selected', 'rejected', 'conflict'];
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp$ret$3 = [null, null, null];
  return createAnnotatedEnumSerializer('dev.zacsweers.metro.compiler.graph.explanation.BindingCandidateStatus', tmp, tmp_0, tmp$ret$3, null);
}
var BindingCandidateStatus$static_init_state;
function BindingCandidateStatus$static_init() {
  var state = BindingCandidateStatus$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingCandidateStatus);
  }
  BindingCandidateStatus$static_init_state = 0;
  try {
    BindingCandidateStatus$SELECTED$instance = new BindingCandidateStatus('SELECTED', 0);
    BindingCandidateStatus$REJECTED$instance = new BindingCandidateStatus('REJECTED', 1);
    BindingCandidateStatus$CONFLICT$instance = new BindingCandidateStatus('CONFLICT', 2);
    if (BindingCandidateStatus$Companion$instance == null)
      new BindingCandidateStatus$Companion();
  } catch ($p) {
    var reason = $p;
    BindingCandidateStatus$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
var BindingCandidateStatus$SELECTED$instance;
var BindingCandidateStatus$REJECTED$instance;
var BindingCandidateStatus$CONFLICT$instance;
function BindingCandidateStatus$values() {
  BindingCandidateStatus$static_init();
  return [BindingCandidateStatus$SELECTED$getInstance(), BindingCandidateStatus$REJECTED$getInstance(), BindingCandidateStatus$CONFLICT$getInstance()];
}
function BindingCandidateStatus$Companion() {
  BindingCandidateStatus$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  this.b1i_1 = lazy(tmp, BindingCandidateStatus$Companion$BindingCandidateStatus$Companion$_anonymous__ptz8ib);
}
protoOf(BindingCandidateStatus$Companion).y15 = function () {
  return BindingCandidateStatus$Companion$_get_$cachedSerializer__avegml(this);
};
protoOf(BindingCandidateStatus$Companion).bu = function (typeParamsSerializers) {
  return this.y15();
};
function BindingCandidateStatus$SELECTED$getInstance() {
  BindingCandidateStatus$static_init();
  return BindingCandidateStatus$SELECTED$instance;
}
function BindingCandidateStatus$REJECTED$getInstance() {
  BindingCandidateStatus$static_init();
  return BindingCandidateStatus$REJECTED$instance;
}
function BindingCandidateStatus$CONFLICT$getInstance() {
  BindingCandidateStatus$static_init();
  return BindingCandidateStatus$CONFLICT$instance;
}
function BindingCandidateStatus(name, ordinal) {
  Enum.call(this, name, ordinal);
}
var BindingExplanationContext$$serializer$instance;
function BindingExplanationContext$$serializer$getInstance() {
  if (BindingExplanationContext$$serializer$instance == null)
    new BindingExplanationContext$$serializer();
  return BindingExplanationContext$$serializer$instance;
}
function BindingExplanationContext$$serializer() {
  BindingExplanationContext$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationContext', this, 2);
  tmp0_serialDesc.bt('id', false);
  tmp0_serialDesc.bt('label', false);
  this.w1i_1 = tmp0_serialDesc;
}
protoOf(BindingExplanationContext$$serializer).x1i = function (encoder, value) {
  var tmp0_desc = this.w1i_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.y1i_1);
  tmp1_output.ym(tmp0_desc, 1, value.z1i_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingExplanationContext$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.x1i(encoder, tmp instanceof BindingExplanationContext ? tmp : THROW_CCE());
};
protoOf(BindingExplanationContext$$serializer).ji = function (decoder) {
  var tmp0_desc = this.w1i_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return BindingExplanationContext$BindingExplanationContext_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(BindingExplanationContext$$serializer).hi = function () {
  return this.w1i_1;
};
protoOf(BindingExplanationContext$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance()];
};
function BindingExplanationContext$BindingExplanationContext_init_$Init$(seen0, id, label, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, BindingExplanationContext$$serializer$getInstance().w1i_1);
  }
  $this.y1i_1 = id;
  $this.z1i_1 = label;
  return $this;
}
function BindingExplanationContext$BindingExplanationContext_init_$Create$(seen0, id, label, serializationConstructorMarker) {
  return BindingExplanationContext$BindingExplanationContext_init_$Init$(seen0, id, label, serializationConstructorMarker, objectCreate(protoOf(BindingExplanationContext)));
}
function BindingExplanationContext() {
}
protoOf(BindingExplanationContext).toString = function () {
  return 'BindingExplanationContext(' + 'id=' + this.y1i_1 + ', ' + 'label=' + this.z1i_1 + ')';
};
protoOf(BindingExplanationContext).hashCode = function () {
  var result = getStringHashCode(this.y1i_1);
  result = imul(result, 31) + getStringHashCode(this.z1i_1) | 0;
  return result;
};
protoOf(BindingExplanationContext).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanationContext))
    return false;
  if (!(this.y1i_1 === other.y1i_1))
    return false;
  if (!(this.z1i_1 === other.z1i_1))
    return false;
  return true;
};
var BindingExplanationPhase$Companion$instance;
function BindingExplanationPhase$Companion$getInstance() {
  BindingExplanationPhase$static_init();
  return BindingExplanationPhase$Companion$instance;
}
function BindingExplanationPhase$Companion$_get_$cachedSerializer__h5vcis($this) {
  return $this.q1h_1.d2();
}
function BindingExplanationPhase$Companion$BindingExplanationPhase$Companion$_anonymous__2szxx9() {
  var tmp = BindingExplanationPhase$values();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp_0 = ['lookup', 'registration', 'candidate_filtering'];
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp$ret$3 = [null, null, null];
  return createAnnotatedEnumSerializer('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationPhase', tmp, tmp_0, tmp$ret$3, null);
}
var BindingExplanationPhase$static_init_state;
function BindingExplanationPhase$static_init() {
  var state = BindingExplanationPhase$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingExplanationPhase);
  }
  BindingExplanationPhase$static_init_state = 0;
  try {
    BindingExplanationPhase$LOOKUP$instance = new BindingExplanationPhase('LOOKUP', 0);
    BindingExplanationPhase$REGISTRATION$instance = new BindingExplanationPhase('REGISTRATION', 1);
    BindingExplanationPhase$CANDIDATE_FILTERING$instance = new BindingExplanationPhase('CANDIDATE_FILTERING', 2);
    if (BindingExplanationPhase$Companion$instance == null)
      new BindingExplanationPhase$Companion();
  } catch ($p) {
    var reason = $p;
    BindingExplanationPhase$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
var BindingExplanationPhase$LOOKUP$instance;
var BindingExplanationPhase$REGISTRATION$instance;
var BindingExplanationPhase$CANDIDATE_FILTERING$instance;
function BindingExplanationPhase$values() {
  BindingExplanationPhase$static_init();
  return [BindingExplanationPhase$LOOKUP$getInstance(), BindingExplanationPhase$REGISTRATION$getInstance(), BindingExplanationPhase$CANDIDATE_FILTERING$getInstance()];
}
function BindingExplanationPhase$Companion() {
  BindingExplanationPhase$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  this.q1h_1 = lazy(tmp, BindingExplanationPhase$Companion$BindingExplanationPhase$Companion$_anonymous__2szxx9);
}
protoOf(BindingExplanationPhase$Companion).y15 = function () {
  return BindingExplanationPhase$Companion$_get_$cachedSerializer__h5vcis(this);
};
protoOf(BindingExplanationPhase$Companion).bu = function (typeParamsSerializers) {
  return this.y15();
};
function BindingExplanationPhase$LOOKUP$getInstance() {
  BindingExplanationPhase$static_init();
  return BindingExplanationPhase$LOOKUP$instance;
}
function BindingExplanationPhase$REGISTRATION$getInstance() {
  BindingExplanationPhase$static_init();
  return BindingExplanationPhase$REGISTRATION$instance;
}
function BindingExplanationPhase$CANDIDATE_FILTERING$getInstance() {
  BindingExplanationPhase$static_init();
  return BindingExplanationPhase$CANDIDATE_FILTERING$instance;
}
function BindingExplanationPhase(name, ordinal) {
  Enum.call(this, name, ordinal);
}
var BindingDeclaration$$serializer$instance;
function BindingDeclaration$$serializer$getInstance() {
  if (BindingDeclaration$$serializer$instance == null)
    new BindingDeclaration$$serializer();
  return BindingDeclaration$$serializer$instance;
}
function BindingDeclaration$$serializer() {
  BindingDeclaration$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingDeclaration', this, 3);
  tmp0_serialDesc.bt('id', false);
  tmp0_serialDesc.bt('label', false);
  tmp0_serialDesc.bt('source', true);
  this.a1j_1 = tmp0_serialDesc;
}
protoOf(BindingDeclaration$$serializer).b1j = function (encoder, value) {
  var tmp0_desc = this.a1j_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.c1j_1);
  tmp1_output.ym(tmp0_desc, 1, value.d1j_1);
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.e1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, BindingSourceLocation$$serializer$getInstance(), value.e1j_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingDeclaration$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.b1j(encoder, tmp instanceof BindingDeclaration ? tmp : THROW_CCE());
};
protoOf(BindingDeclaration$$serializer).ji = function (decoder) {
  var tmp0_desc = this.a1j_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.xl(tmp0_desc, 2, BindingSourceLocation$$serializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.xl(tmp0_desc, 2, BindingSourceLocation$$serializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return BindingDeclaration$BindingDeclaration_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(BindingDeclaration$$serializer).hi = function () {
  return this.a1j_1;
};
protoOf(BindingDeclaration$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), get_nullable(BindingSourceLocation$$serializer$getInstance())];
};
function BindingDeclaration$BindingDeclaration_init_$Init$(seen0, id, label, source, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, BindingDeclaration$$serializer$getInstance().a1j_1);
  }
  $this.c1j_1 = id;
  $this.d1j_1 = label;
  if (0 === (seen0 & 4))
    $this.e1j_1 = null;
  else
    $this.e1j_1 = source;
  return $this;
}
function BindingDeclaration$BindingDeclaration_init_$Create$(seen0, id, label, source, serializationConstructorMarker) {
  return BindingDeclaration$BindingDeclaration_init_$Init$(seen0, id, label, source, serializationConstructorMarker, objectCreate(protoOf(BindingDeclaration)));
}
function BindingDeclaration() {
}
protoOf(BindingDeclaration).toString = function () {
  return 'BindingDeclaration(' + 'id=' + this.c1j_1 + ', ' + 'label=' + this.d1j_1 + ', ' + 'source=' + toString_0(this.e1j_1) + ')';
};
protoOf(BindingDeclaration).hashCode = function () {
  var result = getStringHashCode(this.c1j_1);
  result = imul(result, 31) + getStringHashCode(this.d1j_1) | 0;
  result = imul(result, 31) + (this.e1j_1 == null ? 0 : this.e1j_1.hashCode()) | 0;
  return result;
};
protoOf(BindingDeclaration).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingDeclaration))
    return false;
  if (!(this.c1j_1 === other.c1j_1))
    return false;
  if (!(this.d1j_1 === other.d1j_1))
    return false;
  if (!equals(this.e1j_1, other.e1j_1))
    return false;
  return true;
};
var BindingSourceLocation$$serializer$instance;
function BindingSourceLocation$$serializer$getInstance() {
  if (BindingSourceLocation$$serializer$instance == null)
    new BindingSourceLocation$$serializer();
  return BindingSourceLocation$$serializer$instance;
}
function BindingSourceLocation$$serializer() {
  BindingSourceLocation$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingSourceLocation', this, 3);
  tmp0_serialDesc.bt('path', false);
  tmp0_serialDesc.bt('line', true);
  tmp0_serialDesc.bt('column', true);
  this.f1j_1 = tmp0_serialDesc;
}
protoOf(BindingSourceLocation$$serializer).g1j = function (encoder, value) {
  var tmp0_desc = this.f1j_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.h1j_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.i1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 1, IntSerializer$getInstance(), value.i1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.j1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, IntSerializer$getInstance(), value.j1j_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingSourceLocation$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.g1j(encoder, tmp instanceof BindingSourceLocation ? tmp : THROW_CCE());
};
protoOf(BindingSourceLocation$$serializer).ji = function (decoder) {
  var tmp0_desc = this.f1j_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.xl(tmp0_desc, 1, IntSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.xl(tmp0_desc, 2, IntSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.xl(tmp0_desc, 1, IntSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.xl(tmp0_desc, 2, IntSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return BindingSourceLocation$BindingSourceLocation_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(BindingSourceLocation$$serializer).hi = function () {
  return this.f1j_1;
};
protoOf(BindingSourceLocation$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(IntSerializer$getInstance()), get_nullable(IntSerializer$getInstance())];
};
function BindingSourceLocation$BindingSourceLocation_init_$Init$(seen0, path, line, column, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, BindingSourceLocation$$serializer$getInstance().f1j_1);
  }
  $this.h1j_1 = path;
  if (0 === (seen0 & 2))
    $this.i1j_1 = null;
  else
    $this.i1j_1 = line;
  if (0 === (seen0 & 4))
    $this.j1j_1 = null;
  else
    $this.j1j_1 = column;
  return $this;
}
function BindingSourceLocation$BindingSourceLocation_init_$Create$(seen0, path, line, column, serializationConstructorMarker) {
  return BindingSourceLocation$BindingSourceLocation_init_$Init$(seen0, path, line, column, serializationConstructorMarker, objectCreate(protoOf(BindingSourceLocation)));
}
function BindingSourceLocation() {
}
protoOf(BindingSourceLocation).toString = function () {
  return 'BindingSourceLocation(' + 'path=' + this.h1j_1 + ', ' + 'line=' + this.i1j_1 + ', ' + 'column=' + this.j1j_1 + ')';
};
protoOf(BindingSourceLocation).hashCode = function () {
  var result = getStringHashCode(this.h1j_1);
  result = imul(result, 31) + (this.i1j_1 == null ? 0 : this.i1j_1) | 0;
  result = imul(result, 31) + (this.j1j_1 == null ? 0 : this.j1j_1) | 0;
  return result;
};
protoOf(BindingSourceLocation).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingSourceLocation))
    return false;
  if (!(this.h1j_1 === other.h1j_1))
    return false;
  if (!(this.i1j_1 == other.i1j_1))
    return false;
  if (!(this.j1j_1 == other.j1j_1))
    return false;
  return true;
};
var BindingReason$Companion$instance;
function BindingReason$Companion$getInstance() {
  BindingReason$static_init();
  return BindingReason$Companion$instance;
}
function BindingReason$Companion$_get_$cachedSerializer__jzlvt2($this) {
  return $this.c1i_1.d2();
}
function BindingReason$Companion$BindingReason$Companion$_anonymous__cj0arr() {
  var tmp = BindingReason$values();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp_0 = ['selected_explicit', 'selected_generated', 'selected_multibinding', 'selected_optional', 'selected_derived', 'selected_implicit', 'selected_parent', 'assisted_target', 'conflict', 'qualifier_mismatch', 'earlier_optional', 'higher_precedence', 'less_specific', 'not_visible', 'contribution_unavailable', 'overridden', 'private_to_graph', 'dynamic_replacement', 'other_graph', 'nearer_input', 'excluded', 'incompatible_scope', 'contribution_scope', 'container_unavailable', 'replaced', 'lower_priority', 'incompatible_map_value'];
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  var tmp$ret$3 = [null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null];
  return createAnnotatedEnumSerializer('dev.zacsweers.metro.compiler.graph.explanation.BindingReason', tmp, tmp_0, tmp$ret$3, null);
}
var BindingReason$static_init_state;
function BindingReason$static_init() {
  var state = BindingReason$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingReason);
  }
  BindingReason$static_init_state = 0;
  try {
    BindingReason$SELECTED_EXPLICIT$instance = new BindingReason('SELECTED_EXPLICIT', 0);
    BindingReason$SELECTED_GENERATED$instance = new BindingReason('SELECTED_GENERATED', 1);
    BindingReason$SELECTED_MULTIBINDING$instance = new BindingReason('SELECTED_MULTIBINDING', 2);
    BindingReason$SELECTED_OPTIONAL$instance = new BindingReason('SELECTED_OPTIONAL', 3);
    BindingReason$SELECTED_DERIVED$instance = new BindingReason('SELECTED_DERIVED', 4);
    BindingReason$SELECTED_IMPLICIT$instance = new BindingReason('SELECTED_IMPLICIT', 5);
    BindingReason$SELECTED_PARENT$instance = new BindingReason('SELECTED_PARENT', 6);
    BindingReason$ASSISTED_TARGET$instance = new BindingReason('ASSISTED_TARGET', 7);
    BindingReason$CONFLICT$instance = new BindingReason('CONFLICT', 8);
    BindingReason$QUALIFIER_MISMATCH$instance = new BindingReason('QUALIFIER_MISMATCH', 9);
    BindingReason$EARLIER_OPTIONAL$instance = new BindingReason('EARLIER_OPTIONAL', 10);
    BindingReason$HIGHER_PRECEDENCE$instance = new BindingReason('HIGHER_PRECEDENCE', 11);
    BindingReason$LESS_SPECIFIC$instance = new BindingReason('LESS_SPECIFIC', 12);
    BindingReason$NOT_VISIBLE$instance = new BindingReason('NOT_VISIBLE', 13);
    BindingReason$CONTRIBUTION_UNAVAILABLE$instance = new BindingReason('CONTRIBUTION_UNAVAILABLE', 14);
    BindingReason$OVERRIDDEN$instance = new BindingReason('OVERRIDDEN', 15);
    BindingReason$PRIVATE_TO_GRAPH$instance = new BindingReason('PRIVATE_TO_GRAPH', 16);
    BindingReason$DYNAMIC_REPLACEMENT$instance = new BindingReason('DYNAMIC_REPLACEMENT', 17);
    BindingReason$OTHER_GRAPH$instance = new BindingReason('OTHER_GRAPH', 18);
    BindingReason$NEARER_INPUT$instance = new BindingReason('NEARER_INPUT', 19);
    BindingReason$EXCLUDED$instance = new BindingReason('EXCLUDED', 20);
    BindingReason$INCOMPATIBLE_SCOPE$instance = new BindingReason('INCOMPATIBLE_SCOPE', 21);
    BindingReason$CONTRIBUTION_SCOPE$instance = new BindingReason('CONTRIBUTION_SCOPE', 22);
    BindingReason$CONTAINER_UNAVAILABLE$instance = new BindingReason('CONTAINER_UNAVAILABLE', 23);
    BindingReason$REPLACED$instance = new BindingReason('REPLACED', 24);
    BindingReason$LOWER_PRIORITY$instance = new BindingReason('LOWER_PRIORITY', 25);
    BindingReason$INCOMPATIBLE_MAP_VALUE$instance = new BindingReason('INCOMPATIBLE_MAP_VALUE', 26);
    if (BindingReason$Companion$instance == null)
      new BindingReason$Companion();
  } catch ($p) {
    var reason = $p;
    BindingReason$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
var BindingReason$SELECTED_EXPLICIT$instance;
var BindingReason$SELECTED_GENERATED$instance;
var BindingReason$SELECTED_MULTIBINDING$instance;
var BindingReason$SELECTED_OPTIONAL$instance;
var BindingReason$SELECTED_DERIVED$instance;
var BindingReason$SELECTED_IMPLICIT$instance;
var BindingReason$SELECTED_PARENT$instance;
var BindingReason$ASSISTED_TARGET$instance;
var BindingReason$CONFLICT$instance;
var BindingReason$QUALIFIER_MISMATCH$instance;
var BindingReason$EARLIER_OPTIONAL$instance;
var BindingReason$HIGHER_PRECEDENCE$instance;
var BindingReason$LESS_SPECIFIC$instance;
var BindingReason$NOT_VISIBLE$instance;
var BindingReason$CONTRIBUTION_UNAVAILABLE$instance;
var BindingReason$OVERRIDDEN$instance;
var BindingReason$PRIVATE_TO_GRAPH$instance;
var BindingReason$DYNAMIC_REPLACEMENT$instance;
var BindingReason$OTHER_GRAPH$instance;
var BindingReason$NEARER_INPUT$instance;
var BindingReason$EXCLUDED$instance;
var BindingReason$INCOMPATIBLE_SCOPE$instance;
var BindingReason$CONTRIBUTION_SCOPE$instance;
var BindingReason$CONTAINER_UNAVAILABLE$instance;
var BindingReason$REPLACED$instance;
var BindingReason$LOWER_PRIORITY$instance;
var BindingReason$INCOMPATIBLE_MAP_VALUE$instance;
function BindingReason$values() {
  BindingReason$static_init();
  return [BindingReason$SELECTED_EXPLICIT$getInstance(), BindingReason$SELECTED_GENERATED$getInstance(), BindingReason$SELECTED_MULTIBINDING$getInstance(), BindingReason$SELECTED_OPTIONAL$getInstance(), BindingReason$SELECTED_DERIVED$getInstance(), BindingReason$SELECTED_IMPLICIT$getInstance(), BindingReason$SELECTED_PARENT$getInstance(), BindingReason$ASSISTED_TARGET$getInstance(), BindingReason$CONFLICT$getInstance(), BindingReason$QUALIFIER_MISMATCH$getInstance(), BindingReason$EARLIER_OPTIONAL$getInstance(), BindingReason$HIGHER_PRECEDENCE$getInstance(), BindingReason$LESS_SPECIFIC$getInstance(), BindingReason$NOT_VISIBLE$getInstance(), BindingReason$CONTRIBUTION_UNAVAILABLE$getInstance(), BindingReason$OVERRIDDEN$getInstance(), BindingReason$PRIVATE_TO_GRAPH$getInstance(), BindingReason$DYNAMIC_REPLACEMENT$getInstance(), BindingReason$OTHER_GRAPH$getInstance(), BindingReason$NEARER_INPUT$getInstance(), BindingReason$EXCLUDED$getInstance(), BindingReason$INCOMPATIBLE_SCOPE$getInstance(), BindingReason$CONTRIBUTION_SCOPE$getInstance(), BindingReason$CONTAINER_UNAVAILABLE$getInstance(), BindingReason$REPLACED$getInstance(), BindingReason$LOWER_PRIORITY$getInstance(), BindingReason$INCOMPATIBLE_MAP_VALUE$getInstance()];
}
function BindingReason$Companion() {
  BindingReason$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  this.c1i_1 = lazy(tmp, BindingReason$Companion$BindingReason$Companion$_anonymous__cj0arr);
}
protoOf(BindingReason$Companion).y15 = function () {
  return BindingReason$Companion$_get_$cachedSerializer__jzlvt2(this);
};
protoOf(BindingReason$Companion).bu = function (typeParamsSerializers) {
  return this.y15();
};
function BindingReason$SELECTED_EXPLICIT$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_EXPLICIT$instance;
}
function BindingReason$SELECTED_GENERATED$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_GENERATED$instance;
}
function BindingReason$SELECTED_MULTIBINDING$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_MULTIBINDING$instance;
}
function BindingReason$SELECTED_OPTIONAL$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_OPTIONAL$instance;
}
function BindingReason$SELECTED_DERIVED$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_DERIVED$instance;
}
function BindingReason$SELECTED_IMPLICIT$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_IMPLICIT$instance;
}
function BindingReason$SELECTED_PARENT$getInstance() {
  BindingReason$static_init();
  return BindingReason$SELECTED_PARENT$instance;
}
function BindingReason$ASSISTED_TARGET$getInstance() {
  BindingReason$static_init();
  return BindingReason$ASSISTED_TARGET$instance;
}
function BindingReason$CONFLICT$getInstance() {
  BindingReason$static_init();
  return BindingReason$CONFLICT$instance;
}
function BindingReason$QUALIFIER_MISMATCH$getInstance() {
  BindingReason$static_init();
  return BindingReason$QUALIFIER_MISMATCH$instance;
}
function BindingReason$EARLIER_OPTIONAL$getInstance() {
  BindingReason$static_init();
  return BindingReason$EARLIER_OPTIONAL$instance;
}
function BindingReason$HIGHER_PRECEDENCE$getInstance() {
  BindingReason$static_init();
  return BindingReason$HIGHER_PRECEDENCE$instance;
}
function BindingReason$LESS_SPECIFIC$getInstance() {
  BindingReason$static_init();
  return BindingReason$LESS_SPECIFIC$instance;
}
function BindingReason$NOT_VISIBLE$getInstance() {
  BindingReason$static_init();
  return BindingReason$NOT_VISIBLE$instance;
}
function BindingReason$CONTRIBUTION_UNAVAILABLE$getInstance() {
  BindingReason$static_init();
  return BindingReason$CONTRIBUTION_UNAVAILABLE$instance;
}
function BindingReason$OVERRIDDEN$getInstance() {
  BindingReason$static_init();
  return BindingReason$OVERRIDDEN$instance;
}
function BindingReason$PRIVATE_TO_GRAPH$getInstance() {
  BindingReason$static_init();
  return BindingReason$PRIVATE_TO_GRAPH$instance;
}
function BindingReason$DYNAMIC_REPLACEMENT$getInstance() {
  BindingReason$static_init();
  return BindingReason$DYNAMIC_REPLACEMENT$instance;
}
function BindingReason$OTHER_GRAPH$getInstance() {
  BindingReason$static_init();
  return BindingReason$OTHER_GRAPH$instance;
}
function BindingReason$NEARER_INPUT$getInstance() {
  BindingReason$static_init();
  return BindingReason$NEARER_INPUT$instance;
}
function BindingReason$EXCLUDED$getInstance() {
  BindingReason$static_init();
  return BindingReason$EXCLUDED$instance;
}
function BindingReason$INCOMPATIBLE_SCOPE$getInstance() {
  BindingReason$static_init();
  return BindingReason$INCOMPATIBLE_SCOPE$instance;
}
function BindingReason$CONTRIBUTION_SCOPE$getInstance() {
  BindingReason$static_init();
  return BindingReason$CONTRIBUTION_SCOPE$instance;
}
function BindingReason$CONTAINER_UNAVAILABLE$getInstance() {
  BindingReason$static_init();
  return BindingReason$CONTAINER_UNAVAILABLE$instance;
}
function BindingReason$REPLACED$getInstance() {
  BindingReason$static_init();
  return BindingReason$REPLACED$instance;
}
function BindingReason$LOWER_PRIORITY$getInstance() {
  BindingReason$static_init();
  return BindingReason$LOWER_PRIORITY$instance;
}
function BindingReason$INCOMPATIBLE_MAP_VALUE$getInstance() {
  BindingReason$static_init();
  return BindingReason$INCOMPATIBLE_MAP_VALUE$instance;
}
function BindingReason(name, ordinal) {
  Enum.call(this, name, ordinal);
}
function AnalysisEdge(source, target, eager) {
  this.k1j_1 = source;
  this.l1j_1 = target;
  this.m1j_1 = eager;
}
protoOf(AnalysisEdge).toString = function () {
  return 'AnalysisEdge(' + 'source=' + this.k1j_1 + ', ' + 'target=' + this.l1j_1 + ', ' + 'eager=' + this.m1j_1 + ')';
};
protoOf(AnalysisEdge).hashCode = function () {
  var result = getStringHashCode(this.k1j_1);
  result = imul(result, 31) + getStringHashCode(this.l1j_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.m1j_1) | 0;
  return result;
};
protoOf(AnalysisEdge).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AnalysisEdge))
    return false;
  if (!(this.k1j_1 === other.k1j_1))
    return false;
  if (!(this.l1j_1 === other.l1j_1))
    return false;
  if (!(this.m1j_1 === other.m1j_1))
    return false;
  return true;
};
function analysisEdges(_this__u8e3s4) {
  // Inline function 'kotlin.collections.buildList' call
  // Inline function 'kotlin.collections.buildListInternal' call
  // Inline function 'kotlin.apply' call
  var this_0 = ArrayList$ArrayList_init_$Create$();
  var tmp0 = _this__u8e3s4.v1j_1;
  // Inline function 'kotlin.collections.mutableSetOf' call
  // Inline function 'kotlin.collections.mapTo' call
  var destination = LinkedHashSet$LinkedHashSet_init_$Create$();
  var _iterator__ex2g4s = tmp0.t();
  while (_iterator__ex2g4s.u()) {
    var item = _iterator__ex2g4s.v();
    var tmp$ret$6 = item.a1k_1;
    destination.y(tmp$ret$6);
  }
  var bindingKeys = destination;
  var _iterator__ex2g4s_0 = _this__u8e3s4.v1j_1.t();
  while (_iterator__ex2g4s_0.u()) {
    var binding = _iterator__ex2g4s_0.v();
    var _iterator__ex2g4s_1 = binding.f1k_1.t();
    while (_iterator__ex2g4s_1.u()) {
      var dependency = _iterator__ex2g4s_1.v();
      if (bindingKeys.n1(dependency.s1k_1)) {
        this_0.y(new AnalysisEdge(binding.a1k_1, dependency.s1k_1, !dependency.w1k()));
      }
    }
  }
  var tmp0_safe_receiver = _this__u8e3s4.r1j_1;
  // Inline function 'kotlin.collections.orEmpty' call
  var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.z1k_1;
  var _iterator__ex2g4s_2 = (tmp0_elvis_lhs == null ? emptyList() : tmp0_elvis_lhs).t();
  while (_iterator__ex2g4s_2.u()) {
    var callback = _iterator__ex2g4s_2.v();
    var _iterator__ex2g4s_3 = callback.d1l_1.t();
    while (_iterator__ex2g4s_3.u()) {
      var parameter = _iterator__ex2g4s_3.v();
      var request = parameter.f1l_1;
      if (bindingKeys.n1(request.s1k_1)) {
        var eager = callback.a1l_1.equals(LifecyclePhase$INIT$getInstance()) && !request.w1k();
        this_0.y(new AnalysisEdge(_this__u8e3s4.o1j_1, request.s1k_1, eager));
      }
    }
  }
  var tmp1_safe_receiver = _this__u8e3s4.r1j_1;
  // Inline function 'kotlin.collections.orEmpty' call
  var tmp0_elvis_lhs_0 = tmp1_safe_receiver == null ? null : tmp1_safe_receiver.x1k_1;
  var _iterator__ex2g4s_4 = (tmp0_elvis_lhs_0 == null ? emptyList() : tmp0_elvis_lhs_0).t();
  while (_iterator__ex2g4s_4.u()) {
    var accessor = _iterator__ex2g4s_4.v();
    if (bindingKeys.n1(accessor.g1l_1)) {
      this_0.y(new AnalysisEdge(_this__u8e3s4.o1j_1, accessor.g1l_1, false));
    }
  }
  return this_0.t4();
}
var FullAnalysisReport$Companion$instance;
function FullAnalysisReport$Companion$getInstance() {
  FullAnalysisReport$static_init();
  return FullAnalysisReport$Companion$instance;
}
function FullAnalysisReport$Companion$FullAnalysisReport$Companion$$childSerializers$_anonymous__2h5ype() {
  return new ArrayListSerializer(GraphAnalysis$$serializer$getInstance());
}
var FullAnalysisReport$$serializer$instance;
function FullAnalysisReport$$serializer$getInstance() {
  if (FullAnalysisReport$$serializer$instance == null)
    new FullAnalysisReport$$serializer();
  return FullAnalysisReport$$serializer$instance;
}
var FullAnalysisReport$static_init_state;
function FullAnalysisReport$static_init() {
  var state = FullAnalysisReport$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(FullAnalysisReport);
  }
  FullAnalysisReport$static_init_state = 0;
  try {
    if (FullAnalysisReport$Companion$instance == null)
      new FullAnalysisReport$Companion();
  } catch ($p) {
    var reason = $p;
    FullAnalysisReport$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function FullAnalysisReport$Companion() {
  FullAnalysisReport$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.q1l_1 = [null, lazy(tmp, FullAnalysisReport$Companion$FullAnalysisReport$Companion$$childSerializers$_anonymous__2h5ype)];
}
function FullAnalysisReport$$serializer() {
  FullAnalysisReport$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.FullAnalysisReport', this, 2);
  tmp0_serialDesc.bt('projectPath', false);
  tmp0_serialDesc.bt('graphs', false);
  this.r1l_1 = tmp0_serialDesc;
}
protoOf(FullAnalysisReport$$serializer).s1l = function (encoder, value) {
  var tmp0_desc = this.r1l_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = FullAnalysisReport$Companion$getInstance().q1l_1;
  tmp1_output.ym(tmp0_desc, 0, value.t1l_1);
  tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.u1l_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(FullAnalysisReport$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.s1l(encoder, tmp instanceof FullAnalysisReport ? tmp : THROW_CCE());
};
protoOf(FullAnalysisReport$$serializer).ji = function (decoder) {
  var tmp0_desc = this.r1l_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  var tmp7_cached = FullAnalysisReport$Companion$getInstance().q1l_1;
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return FullAnalysisReport$FullAnalysisReport_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(FullAnalysisReport$$serializer).hi = function () {
  return this.r1l_1;
};
protoOf(FullAnalysisReport$$serializer).qt = function () {
  var tmp0_cached = FullAnalysisReport$Companion$getInstance().q1l_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), tmp0_cached[1].d2()];
};
function FullAnalysisReport$FullAnalysisReport_init_$Init$(seen0, projectPath, graphs, serializationConstructorMarker, $this) {
  FullAnalysisReport$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, FullAnalysisReport$$serializer$getInstance().r1l_1);
  }
  $this.t1l_1 = projectPath;
  $this.u1l_1 = graphs;
  return $this;
}
function FullAnalysisReport$FullAnalysisReport_init_$Create$(seen0, projectPath, graphs, serializationConstructorMarker) {
  return FullAnalysisReport$FullAnalysisReport_init_$Init$(seen0, projectPath, graphs, serializationConstructorMarker, objectCreate(protoOf(FullAnalysisReport)));
}
function FullAnalysisReport(projectPath, graphs) {
  FullAnalysisReport$Companion$getInstance();
  FullAnalysisReport$static_init();
  this.t1l_1 = projectPath;
  this.u1l_1 = graphs;
}
protoOf(FullAnalysisReport).toString = function () {
  return 'FullAnalysisReport(' + 'projectPath=' + this.t1l_1 + ', ' + 'graphs=' + toString(this.u1l_1) + ')';
};
protoOf(FullAnalysisReport).hashCode = function () {
  var result = getStringHashCode(this.t1l_1);
  result = imul(result, 31) + hashCode(this.u1l_1) | 0;
  return result;
};
protoOf(FullAnalysisReport).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof FullAnalysisReport))
    return false;
  if (!(this.t1l_1 === other.t1l_1))
    return false;
  if (!equals(this.u1l_1, other.u1l_1))
    return false;
  return true;
};
var GraphAnalysis$Companion$instance;
function GraphAnalysis$Companion$getInstance() {
  GraphAnalysis$static_init();
  return GraphAnalysis$Companion$instance;
}
function GraphAnalysis$Companion$GraphAnalysis$Companion$$childSerializers$_anonymous__k61sxa() {
  return new ArrayListSerializer(BindingExplanation$$serializer$getInstance());
}
var GraphAnalysis$$serializer$instance;
function GraphAnalysis$$serializer$getInstance() {
  if (GraphAnalysis$$serializer$instance == null)
    new GraphAnalysis$$serializer();
  return GraphAnalysis$$serializer$instance;
}
var GraphAnalysis$static_init_state;
function GraphAnalysis$static_init() {
  var state = GraphAnalysis$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(GraphAnalysis);
  }
  GraphAnalysis$static_init_state = 0;
  try {
    if (GraphAnalysis$Companion$instance == null)
      new GraphAnalysis$Companion();
  } catch ($p) {
    var reason = $p;
    GraphAnalysis$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function GraphAnalysis$Companion() {
  GraphAnalysis$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.v1l_1 = [null, null, null, null, null, null, null, lazy(tmp, GraphAnalysis$Companion$GraphAnalysis$Companion$$childSerializers$_anonymous__k61sxa)];
}
function GraphAnalysis$$serializer() {
  GraphAnalysis$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphAnalysis', this, 8);
  tmp0_serialDesc.bt('graphName', false);
  tmp0_serialDesc.bt('statistics', false);
  tmp0_serialDesc.bt('longestPath', false);
  tmp0_serialDesc.bt('dominator', false);
  tmp0_serialDesc.bt('centrality', false);
  tmp0_serialDesc.bt('fanAnalysis', false);
  tmp0_serialDesc.bt('pathsToRoot', true);
  tmp0_serialDesc.bt('bindingExplanations', true);
  this.w1l_1 = tmp0_serialDesc;
}
protoOf(GraphAnalysis$$serializer).x1l = function (encoder, value) {
  var tmp0_desc = this.w1l_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = GraphAnalysis$Companion$getInstance().v1l_1;
  tmp1_output.ym(tmp0_desc, 0, value.y1l_1);
  tmp1_output.an(tmp0_desc, 1, GraphStatistics$$serializer$getInstance(), value.z1l_1);
  tmp1_output.an(tmp0_desc, 2, LongestPathResult$$serializer$getInstance(), value.a1m_1);
  tmp1_output.an(tmp0_desc, 3, DominatorResult$$serializer$getInstance(), value.b1m_1);
  tmp1_output.an(tmp0_desc, 4, CentralityResult$$serializer$getInstance(), value.c1m_1);
  tmp1_output.an(tmp0_desc, 5, FanAnalysisResult$$serializer$getInstance(), value.d1m_1);
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !value.e1m_1.equals(new PathsToRootResult('', emptyMap()))) {
    tmp1_output.an(tmp0_desc, 6, PathsToRootResult$$serializer$getInstance(), value.e1m_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !equals(value.f1m_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 7, tmp2_cached[7].d2(), value.f1m_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(GraphAnalysis$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.x1l(encoder, tmp instanceof GraphAnalysis ? tmp : THROW_CCE());
};
protoOf(GraphAnalysis$$serializer).ji = function (decoder) {
  var tmp0_desc = this.w1l_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_local6 = null;
  var tmp11_local7 = null;
  var tmp12_input = decoder.jl(tmp0_desc);
  var tmp13_cached = GraphAnalysis$Companion$getInstance().v1l_1;
  if (tmp12_input.zl()) {
    tmp4_local0 = tmp12_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp12_input.vl(tmp0_desc, 1, GraphStatistics$$serializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp12_input.vl(tmp0_desc, 2, LongestPathResult$$serializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp12_input.vl(tmp0_desc, 3, DominatorResult$$serializer$getInstance(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp12_input.vl(tmp0_desc, 4, CentralityResult$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp12_input.vl(tmp0_desc, 5, FanAnalysisResult$$serializer$getInstance(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp12_input.vl(tmp0_desc, 6, PathsToRootResult$$serializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp12_input.vl(tmp0_desc, 7, tmp13_cached[7].d2(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp12_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp12_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp12_input.vl(tmp0_desc, 1, GraphStatistics$$serializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp12_input.vl(tmp0_desc, 2, LongestPathResult$$serializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp12_input.vl(tmp0_desc, 3, DominatorResult$$serializer$getInstance(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp12_input.vl(tmp0_desc, 4, CentralityResult$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp12_input.vl(tmp0_desc, 5, FanAnalysisResult$$serializer$getInstance(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp12_input.vl(tmp0_desc, 6, PathsToRootResult$$serializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp12_input.vl(tmp0_desc, 7, tmp13_cached[7].d2(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp12_input.kl(tmp0_desc);
  return GraphAnalysis$GraphAnalysis_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, null);
};
protoOf(GraphAnalysis$$serializer).hi = function () {
  return this.w1l_1;
};
protoOf(GraphAnalysis$$serializer).qt = function () {
  var tmp0_cached = GraphAnalysis$Companion$getInstance().v1l_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), GraphStatistics$$serializer$getInstance(), LongestPathResult$$serializer$getInstance(), DominatorResult$$serializer$getInstance(), CentralityResult$$serializer$getInstance(), FanAnalysisResult$$serializer$getInstance(), PathsToRootResult$$serializer$getInstance(), tmp0_cached[7].d2()];
};
function GraphAnalysis$GraphAnalysis_init_$Init$(seen0, graphName, statistics, longestPath, dominator, centrality, fanAnalysis, pathsToRoot, bindingExplanations, serializationConstructorMarker, $this) {
  GraphAnalysis$static_init();
  if (!(63 === (63 & seen0))) {
    throwMissingFieldException(seen0, 63, GraphAnalysis$$serializer$getInstance().w1l_1);
  }
  $this.y1l_1 = graphName;
  $this.z1l_1 = statistics;
  $this.a1m_1 = longestPath;
  $this.b1m_1 = dominator;
  $this.c1m_1 = centrality;
  $this.d1m_1 = fanAnalysis;
  if (0 === (seen0 & 64))
    $this.e1m_1 = new PathsToRootResult('', emptyMap());
  else
    $this.e1m_1 = pathsToRoot;
  if (0 === (seen0 & 128))
    $this.f1m_1 = emptyList();
  else
    $this.f1m_1 = bindingExplanations;
  return $this;
}
function GraphAnalysis$GraphAnalysis_init_$Create$(seen0, graphName, statistics, longestPath, dominator, centrality, fanAnalysis, pathsToRoot, bindingExplanations, serializationConstructorMarker) {
  return GraphAnalysis$GraphAnalysis_init_$Init$(seen0, graphName, statistics, longestPath, dominator, centrality, fanAnalysis, pathsToRoot, bindingExplanations, serializationConstructorMarker, objectCreate(protoOf(GraphAnalysis)));
}
function GraphAnalysis(graphName, statistics, longestPath, dominator, centrality, fanAnalysis, pathsToRoot, bindingExplanations) {
  GraphAnalysis$Companion$getInstance();
  pathsToRoot = pathsToRoot === VOID ? new PathsToRootResult('', emptyMap()) : pathsToRoot;
  bindingExplanations = bindingExplanations === VOID ? emptyList() : bindingExplanations;
  GraphAnalysis$static_init();
  this.y1l_1 = graphName;
  this.z1l_1 = statistics;
  this.a1m_1 = longestPath;
  this.b1m_1 = dominator;
  this.c1m_1 = centrality;
  this.d1m_1 = fanAnalysis;
  this.e1m_1 = pathsToRoot;
  this.f1m_1 = bindingExplanations;
}
protoOf(GraphAnalysis).toString = function () {
  return 'GraphAnalysis(' + 'graphName=' + this.y1l_1 + ', ' + 'statistics=' + this.z1l_1.toString() + ', ' + 'longestPath=' + this.a1m_1.toString() + ', ' + 'dominator=' + this.b1m_1.toString() + ', ' + 'centrality=' + this.c1m_1.toString() + ', ' + 'fanAnalysis=' + this.d1m_1.toString() + ', ' + 'pathsToRoot=' + this.e1m_1.toString() + ', ' + 'bindingExplanations=' + toString(this.f1m_1) + ')';
};
protoOf(GraphAnalysis).hashCode = function () {
  var result = getStringHashCode(this.y1l_1);
  result = imul(result, 31) + this.z1l_1.hashCode() | 0;
  result = imul(result, 31) + this.a1m_1.hashCode() | 0;
  result = imul(result, 31) + this.b1m_1.hashCode() | 0;
  result = imul(result, 31) + this.c1m_1.hashCode() | 0;
  result = imul(result, 31) + this.d1m_1.hashCode() | 0;
  result = imul(result, 31) + this.e1m_1.hashCode() | 0;
  result = imul(result, 31) + hashCode(this.f1m_1) | 0;
  return result;
};
protoOf(GraphAnalysis).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphAnalysis))
    return false;
  if (!(this.y1l_1 === other.y1l_1))
    return false;
  if (!this.z1l_1.equals(other.z1l_1))
    return false;
  if (!this.a1m_1.equals(other.a1m_1))
    return false;
  if (!this.b1m_1.equals(other.b1m_1))
    return false;
  if (!this.c1m_1.equals(other.c1m_1))
    return false;
  if (!this.d1m_1.equals(other.d1m_1))
    return false;
  if (!this.e1m_1.equals(other.e1m_1))
    return false;
  if (!equals(this.f1m_1, other.f1m_1))
    return false;
  return true;
};
var FanScore$Companion$instance;
function FanScore$Companion$getInstance() {
  FanScore$static_init();
  return FanScore$Companion$instance;
}
function FanScore$Companion$FanScore$Companion$$childSerializers$_anonymous__z7nmby() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
function FanScore$Companion$FanScore$Companion$$childSerializers$_anonymous__z7nmby_0() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
var FanScore$$serializer$instance;
function FanScore$$serializer$getInstance() {
  if (FanScore$$serializer$instance == null)
    new FanScore$$serializer();
  return FanScore$$serializer$instance;
}
var FanScore$static_init_state;
function FanScore$static_init() {
  var state = FanScore$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(FanScore);
  }
  FanScore$static_init_state = 0;
  try {
    if (FanScore$Companion$instance == null)
      new FanScore$Companion();
  } catch ($p) {
    var reason = $p;
    FanScore$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function FanScore$Companion() {
  FanScore$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, FanScore$Companion$FanScore$Companion$$childSerializers$_anonymous__z7nmby);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.g1m_1 = [null, null, null, null, tmp_0, lazy(tmp_1, FanScore$Companion$FanScore$Companion$$childSerializers$_anonymous__z7nmby_0), null];
}
function FanScore$$serializer() {
  FanScore$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.FanScore', this, 7);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('bindingKind', false);
  tmp0_serialDesc.bt('fanIn', false);
  tmp0_serialDesc.bt('fanOut', false);
  tmp0_serialDesc.bt('dependents', false);
  tmp0_serialDesc.bt('dependencies', false);
  tmp0_serialDesc.bt('renderedKey', true);
  this.h1m_1 = tmp0_serialDesc;
}
protoOf(FanScore$$serializer).i1m = function (encoder, value) {
  var tmp0_desc = this.h1m_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = FanScore$Companion$getInstance().g1m_1;
  tmp1_output.ym(tmp0_desc, 0, value.j1m_1);
  tmp1_output.ym(tmp0_desc, 1, value.k1m_1);
  tmp1_output.tm(tmp0_desc, 2, value.l1m_1);
  tmp1_output.tm(tmp0_desc, 3, value.m1m_1);
  tmp1_output.an(tmp0_desc, 4, tmp2_cached[4].d2(), value.n1m_1);
  tmp1_output.an(tmp0_desc, 5, tmp2_cached[5].d2(), value.o1m_1);
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.p1m_1 === value.j1m_1)) {
    tmp1_output.ym(tmp0_desc, 6, value.p1m_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(FanScore$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.i1m(encoder, tmp instanceof FanScore ? tmp : THROW_CCE());
};
protoOf(FanScore$$serializer).ji = function (decoder) {
  var tmp0_desc = this.h1m_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = 0;
  var tmp7_local3 = 0;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_local6 = null;
  var tmp11_input = decoder.jl(tmp0_desc);
  var tmp12_cached = FanScore$Companion$getInstance().g1m_1;
  if (tmp11_input.zl()) {
    tmp4_local0 = tmp11_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp11_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp11_input.ol(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp11_input.ol(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp11_input.vl(tmp0_desc, 4, tmp12_cached[4].d2(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp11_input.vl(tmp0_desc, 5, tmp12_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp11_input.tl(tmp0_desc, 6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp11_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp11_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp11_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp11_input.ol(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp11_input.ol(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp11_input.vl(tmp0_desc, 4, tmp12_cached[4].d2(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp11_input.vl(tmp0_desc, 5, tmp12_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp11_input.tl(tmp0_desc, 6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp11_input.kl(tmp0_desc);
  return FanScore$FanScore_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, null);
};
protoOf(FanScore$$serializer).hi = function () {
  return this.h1m_1;
};
protoOf(FanScore$$serializer).qt = function () {
  var tmp0_cached = FanScore$Companion$getInstance().g1m_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[4].d2(), tmp0_cached[5].d2(), StringSerializer$getInstance()];
};
function FanScore$FanScore_init_$Init$(seen0, key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey, serializationConstructorMarker, $this) {
  FanScore$static_init();
  if (!(63 === (63 & seen0))) {
    throwMissingFieldException(seen0, 63, FanScore$$serializer$getInstance().h1m_1);
  }
  $this.j1m_1 = key;
  $this.k1m_1 = bindingKind;
  $this.l1m_1 = fanIn;
  $this.m1m_1 = fanOut;
  $this.n1m_1 = dependents;
  $this.o1m_1 = dependencies;
  if (0 === (seen0 & 64))
    $this.p1m_1 = $this.j1m_1;
  else
    $this.p1m_1 = renderedKey;
  return $this;
}
function FanScore$FanScore_init_$Create$(seen0, key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey, serializationConstructorMarker) {
  return FanScore$FanScore_init_$Init$(seen0, key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey, serializationConstructorMarker, objectCreate(protoOf(FanScore)));
}
function FanScore(key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey) {
  FanScore$Companion$getInstance();
  renderedKey = renderedKey === VOID ? key : renderedKey;
  FanScore$static_init();
  this.j1m_1 = key;
  this.k1m_1 = bindingKind;
  this.l1m_1 = fanIn;
  this.m1m_1 = fanOut;
  this.n1m_1 = dependents;
  this.o1m_1 = dependencies;
  this.p1m_1 = renderedKey;
}
protoOf(FanScore).toString = function () {
  return 'FanScore(' + 'key=' + this.j1m_1 + ', ' + 'bindingKind=' + this.k1m_1 + ', ' + 'fanIn=' + this.l1m_1 + ', ' + 'fanOut=' + this.m1m_1 + ', ' + 'dependents=' + toString(this.n1m_1) + ', ' + 'dependencies=' + toString(this.o1m_1) + ', ' + 'renderedKey=' + this.p1m_1 + ')';
};
protoOf(FanScore).hashCode = function () {
  var result = getStringHashCode(this.j1m_1);
  result = imul(result, 31) + getStringHashCode(this.k1m_1) | 0;
  result = imul(result, 31) + this.l1m_1 | 0;
  result = imul(result, 31) + this.m1m_1 | 0;
  result = imul(result, 31) + hashCode(this.n1m_1) | 0;
  result = imul(result, 31) + hashCode(this.o1m_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.p1m_1) | 0;
  return result;
};
protoOf(FanScore).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof FanScore))
    return false;
  if (!(this.j1m_1 === other.j1m_1))
    return false;
  if (!(this.k1m_1 === other.k1m_1))
    return false;
  if (!(this.l1m_1 === other.l1m_1))
    return false;
  if (!(this.m1m_1 === other.m1m_1))
    return false;
  if (!equals(this.n1m_1, other.n1m_1))
    return false;
  if (!equals(this.o1m_1, other.o1m_1))
    return false;
  if (!(this.p1m_1 === other.p1m_1))
    return false;
  return true;
};
var FanAnalysisResult$Companion$instance;
function FanAnalysisResult$Companion$getInstance() {
  FanAnalysisResult$static_init();
  return FanAnalysisResult$Companion$instance;
}
function FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce() {
  return new ArrayListSerializer(FanScore$$serializer$getInstance());
}
function FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce_0() {
  return new ArrayListSerializer(FanScore$$serializer$getInstance());
}
function FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce_1() {
  return new ArrayListSerializer(FanScore$$serializer$getInstance());
}
var FanAnalysisResult$$serializer$instance;
function FanAnalysisResult$$serializer$getInstance() {
  if (FanAnalysisResult$$serializer$instance == null)
    new FanAnalysisResult$$serializer();
  return FanAnalysisResult$$serializer$instance;
}
var FanAnalysisResult$static_init_state;
function FanAnalysisResult$static_init() {
  var state = FanAnalysisResult$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(FanAnalysisResult);
  }
  FanAnalysisResult$static_init_state = 0;
  try {
    if (FanAnalysisResult$Companion$instance == null)
      new FanAnalysisResult$Companion();
  } catch ($p) {
    var reason = $p;
    FanAnalysisResult$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function FanAnalysisResult$Companion() {
  FanAnalysisResult$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_2 = lazy(tmp_1, FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce_0);
  var tmp_3 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.q1m_1 = [tmp_0, tmp_2, lazy(tmp_3, FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce_1), null, null];
}
function FanAnalysisResult$$serializer() {
  FanAnalysisResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.FanAnalysisResult', this, 5);
  tmp0_serialDesc.bt('bindings', false);
  tmp0_serialDesc.bt('highFanIn', false);
  tmp0_serialDesc.bt('highFanOut', false);
  tmp0_serialDesc.bt('averageFanIn', false);
  tmp0_serialDesc.bt('averageFanOut', false);
  this.r1m_1 = tmp0_serialDesc;
}
protoOf(FanAnalysisResult$$serializer).s1m = function (encoder, value) {
  var tmp0_desc = this.r1m_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = FanAnalysisResult$Companion$getInstance().q1m_1;
  tmp1_output.an(tmp0_desc, 0, tmp2_cached[0].d2(), value.t1m_1);
  tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.u1m_1);
  tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.v1m_1);
  tmp1_output.wm(tmp0_desc, 3, value.w1m_1);
  tmp1_output.wm(tmp0_desc, 4, value.x1m_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(FanAnalysisResult$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.s1m(encoder, tmp instanceof FanAnalysisResult ? tmp : THROW_CCE());
};
protoOf(FanAnalysisResult$$serializer).ji = function (decoder) {
  var tmp0_desc = this.r1m_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = 0.0;
  var tmp8_local4 = 0.0;
  var tmp9_input = decoder.jl(tmp0_desc);
  var tmp10_cached = FanAnalysisResult$Companion$getInstance().q1m_1;
  if (tmp9_input.zl()) {
    tmp4_local0 = tmp9_input.vl(tmp0_desc, 0, tmp10_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.vl(tmp0_desc, 1, tmp10_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.vl(tmp0_desc, 2, tmp10_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.rl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.rl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.vl(tmp0_desc, 0, tmp10_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.vl(tmp0_desc, 1, tmp10_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.vl(tmp0_desc, 2, tmp10_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.rl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.rl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.kl(tmp0_desc);
  return FanAnalysisResult$FanAnalysisResult_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(FanAnalysisResult$$serializer).hi = function () {
  return this.r1m_1;
};
protoOf(FanAnalysisResult$$serializer).qt = function () {
  var tmp0_cached = FanAnalysisResult$Companion$getInstance().q1m_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), tmp0_cached[1].d2(), tmp0_cached[2].d2(), DoubleSerializer$getInstance(), DoubleSerializer$getInstance()];
};
function FanAnalysisResult$FanAnalysisResult_init_$Init$(seen0, bindings, highFanIn, highFanOut, averageFanIn, averageFanOut, serializationConstructorMarker, $this) {
  FanAnalysisResult$static_init();
  if (!(31 === (31 & seen0))) {
    throwMissingFieldException(seen0, 31, FanAnalysisResult$$serializer$getInstance().r1m_1);
  }
  $this.t1m_1 = bindings;
  $this.u1m_1 = highFanIn;
  $this.v1m_1 = highFanOut;
  $this.w1m_1 = averageFanIn;
  $this.x1m_1 = averageFanOut;
  return $this;
}
function FanAnalysisResult$FanAnalysisResult_init_$Create$(seen0, bindings, highFanIn, highFanOut, averageFanIn, averageFanOut, serializationConstructorMarker) {
  return FanAnalysisResult$FanAnalysisResult_init_$Init$(seen0, bindings, highFanIn, highFanOut, averageFanIn, averageFanOut, serializationConstructorMarker, objectCreate(protoOf(FanAnalysisResult)));
}
function FanAnalysisResult(bindings, highFanIn, highFanOut, averageFanIn, averageFanOut) {
  FanAnalysisResult$Companion$getInstance();
  FanAnalysisResult$static_init();
  this.t1m_1 = bindings;
  this.u1m_1 = highFanIn;
  this.v1m_1 = highFanOut;
  this.w1m_1 = averageFanIn;
  this.x1m_1 = averageFanOut;
}
protoOf(FanAnalysisResult).toString = function () {
  return 'FanAnalysisResult(' + 'bindings=' + toString(this.t1m_1) + ', ' + 'highFanIn=' + toString(this.u1m_1) + ', ' + 'highFanOut=' + toString(this.v1m_1) + ', ' + 'averageFanIn=' + this.w1m_1 + ', ' + 'averageFanOut=' + this.x1m_1 + ')';
};
protoOf(FanAnalysisResult).hashCode = function () {
  var result = hashCode(this.t1m_1);
  result = imul(result, 31) + hashCode(this.u1m_1) | 0;
  result = imul(result, 31) + hashCode(this.v1m_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.w1m_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.x1m_1) | 0;
  return result;
};
protoOf(FanAnalysisResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof FanAnalysisResult))
    return false;
  if (!equals(this.t1m_1, other.t1m_1))
    return false;
  if (!equals(this.u1m_1, other.u1m_1))
    return false;
  if (!equals(this.v1m_1, other.v1m_1))
    return false;
  if (!equals(this.w1m_1, other.w1m_1))
    return false;
  if (!equals(this.x1m_1, other.x1m_1))
    return false;
  return true;
};
var CentralityScore$$serializer$instance;
function CentralityScore$$serializer$getInstance() {
  if (CentralityScore$$serializer$instance == null)
    new CentralityScore$$serializer();
  return CentralityScore$$serializer$instance;
}
function CentralityScore$$serializer() {
  CentralityScore$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.CentralityScore', this, 5);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('bindingKind', false);
  tmp0_serialDesc.bt('betweennessCentrality', false);
  tmp0_serialDesc.bt('normalizedCentrality', false);
  tmp0_serialDesc.bt('renderedKey', true);
  this.y1m_1 = tmp0_serialDesc;
}
protoOf(CentralityScore$$serializer).z1m = function (encoder, value) {
  var tmp0_desc = this.y1m_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.a1n_1);
  tmp1_output.ym(tmp0_desc, 1, value.b1n_1);
  tmp1_output.wm(tmp0_desc, 2, value.c1n_1);
  tmp1_output.wm(tmp0_desc, 3, value.d1n_1);
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.e1n_1 === value.a1n_1)) {
    tmp1_output.ym(tmp0_desc, 4, value.e1n_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(CentralityScore$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.z1m(encoder, tmp instanceof CentralityScore ? tmp : THROW_CCE());
};
protoOf(CentralityScore$$serializer).ji = function (decoder) {
  var tmp0_desc = this.y1m_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = 0.0;
  var tmp7_local3 = 0.0;
  var tmp8_local4 = null;
  var tmp9_input = decoder.jl(tmp0_desc);
  if (tmp9_input.zl()) {
    tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.rl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.rl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.rl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.rl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.kl(tmp0_desc);
  return CentralityScore$CentralityScore_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(CentralityScore$$serializer).hi = function () {
  return this.y1m_1;
};
protoOf(CentralityScore$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), DoubleSerializer$getInstance(), DoubleSerializer$getInstance(), StringSerializer$getInstance()];
};
function CentralityScore$CentralityScore_init_$Init$(seen0, key, bindingKind, betweennessCentrality, normalizedCentrality, renderedKey, serializationConstructorMarker, $this) {
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, CentralityScore$$serializer$getInstance().y1m_1);
  }
  $this.a1n_1 = key;
  $this.b1n_1 = bindingKind;
  $this.c1n_1 = betweennessCentrality;
  $this.d1n_1 = normalizedCentrality;
  if (0 === (seen0 & 16))
    $this.e1n_1 = $this.a1n_1;
  else
    $this.e1n_1 = renderedKey;
  return $this;
}
function CentralityScore$CentralityScore_init_$Create$(seen0, key, bindingKind, betweennessCentrality, normalizedCentrality, renderedKey, serializationConstructorMarker) {
  return CentralityScore$CentralityScore_init_$Init$(seen0, key, bindingKind, betweennessCentrality, normalizedCentrality, renderedKey, serializationConstructorMarker, objectCreate(protoOf(CentralityScore)));
}
function CentralityScore() {
}
protoOf(CentralityScore).toString = function () {
  return 'CentralityScore(' + 'key=' + this.a1n_1 + ', ' + 'bindingKind=' + this.b1n_1 + ', ' + 'betweennessCentrality=' + this.c1n_1 + ', ' + 'normalizedCentrality=' + this.d1n_1 + ', ' + 'renderedKey=' + this.e1n_1 + ')';
};
protoOf(CentralityScore).hashCode = function () {
  var result = getStringHashCode(this.a1n_1);
  result = imul(result, 31) + getStringHashCode(this.b1n_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.c1n_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.d1n_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.e1n_1) | 0;
  return result;
};
protoOf(CentralityScore).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof CentralityScore))
    return false;
  if (!(this.a1n_1 === other.a1n_1))
    return false;
  if (!(this.b1n_1 === other.b1n_1))
    return false;
  if (!equals(this.c1n_1, other.c1n_1))
    return false;
  if (!equals(this.d1n_1, other.d1n_1))
    return false;
  if (!(this.e1n_1 === other.e1n_1))
    return false;
  return true;
};
var CentralityResult$Companion$instance;
function CentralityResult$Companion$getInstance() {
  CentralityResult$static_init();
  return CentralityResult$Companion$instance;
}
function CentralityResult$Companion$CentralityResult$Companion$$childSerializers$_anonymous__rfb6j6() {
  return new ArrayListSerializer(CentralityScore$$serializer$getInstance());
}
var CentralityResult$$serializer$instance;
function CentralityResult$$serializer$getInstance() {
  if (CentralityResult$$serializer$instance == null)
    new CentralityResult$$serializer();
  return CentralityResult$$serializer$instance;
}
var CentralityResult$static_init_state;
function CentralityResult$static_init() {
  var state = CentralityResult$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(CentralityResult);
  }
  CentralityResult$static_init_state = 0;
  try {
    if (CentralityResult$Companion$instance == null)
      new CentralityResult$Companion();
  } catch ($p) {
    var reason = $p;
    CentralityResult$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function CentralityResult$Companion() {
  CentralityResult$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.f1n_1 = [lazy(tmp, CentralityResult$Companion$CentralityResult$Companion$$childSerializers$_anonymous__rfb6j6)];
}
function CentralityResult$$serializer() {
  CentralityResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.CentralityResult', this, 1);
  tmp0_serialDesc.bt('centralityScores', false);
  this.g1n_1 = tmp0_serialDesc;
}
protoOf(CentralityResult$$serializer).h1n = function (encoder, value) {
  var tmp0_desc = this.g1n_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = CentralityResult$Companion$getInstance().f1n_1;
  tmp1_output.an(tmp0_desc, 0, tmp2_cached[0].d2(), value.i1n_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(CentralityResult$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.h1n(encoder, tmp instanceof CentralityResult ? tmp : THROW_CCE());
};
protoOf(CentralityResult$$serializer).ji = function (decoder) {
  var tmp0_desc = this.g1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_input = decoder.jl(tmp0_desc);
  var tmp6_cached = CentralityResult$Companion$getInstance().f1n_1;
  if (tmp5_input.zl()) {
    tmp4_local0 = tmp5_input.vl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp5_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp5_input.vl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp5_input.kl(tmp0_desc);
  return CentralityResult$CentralityResult_init_$Create$(tmp3_bitMask0, tmp4_local0, null);
};
protoOf(CentralityResult$$serializer).hi = function () {
  return this.g1n_1;
};
protoOf(CentralityResult$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [CentralityResult$Companion$getInstance().f1n_1[0].d2()];
};
function CentralityResult$CentralityResult_init_$Init$(seen0, centralityScores, serializationConstructorMarker, $this) {
  CentralityResult$static_init();
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, CentralityResult$$serializer$getInstance().g1n_1);
  }
  $this.i1n_1 = centralityScores;
  return $this;
}
function CentralityResult$CentralityResult_init_$Create$(seen0, centralityScores, serializationConstructorMarker) {
  return CentralityResult$CentralityResult_init_$Init$(seen0, centralityScores, serializationConstructorMarker, objectCreate(protoOf(CentralityResult)));
}
function CentralityResult(centralityScores) {
  CentralityResult$Companion$getInstance();
  CentralityResult$static_init();
  this.i1n_1 = centralityScores;
}
protoOf(CentralityResult).toString = function () {
  return 'CentralityResult(' + 'centralityScores=' + toString(this.i1n_1) + ')';
};
protoOf(CentralityResult).hashCode = function () {
  return hashCode(this.i1n_1);
};
protoOf(CentralityResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof CentralityResult))
    return false;
  if (!equals(this.i1n_1, other.i1n_1))
    return false;
  return true;
};
var DominatorNode$Companion$instance;
function DominatorNode$Companion$getInstance() {
  DominatorNode$static_init();
  return DominatorNode$Companion$instance;
}
function DominatorNode$Companion$DominatorNode$Companion$$childSerializers$_anonymous__ainnbs() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
var DominatorNode$$serializer$instance;
function DominatorNode$$serializer$getInstance() {
  if (DominatorNode$$serializer$instance == null)
    new DominatorNode$$serializer();
  return DominatorNode$$serializer$instance;
}
var DominatorNode$static_init_state;
function DominatorNode$static_init() {
  var state = DominatorNode$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(DominatorNode);
  }
  DominatorNode$static_init_state = 0;
  try {
    if (DominatorNode$Companion$instance == null)
      new DominatorNode$Companion();
  } catch ($p) {
    var reason = $p;
    DominatorNode$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function DominatorNode$Companion() {
  DominatorNode$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.j1n_1 = [null, null, null, lazy(tmp, DominatorNode$Companion$DominatorNode$Companion$$childSerializers$_anonymous__ainnbs), null];
}
function DominatorNode$$serializer() {
  DominatorNode$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DominatorNode', this, 5);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('bindingKind', false);
  tmp0_serialDesc.bt('dominatedCount', false);
  tmp0_serialDesc.bt('dominatedKeys', false);
  tmp0_serialDesc.bt('renderedKey', true);
  this.k1n_1 = tmp0_serialDesc;
}
protoOf(DominatorNode$$serializer).l1n = function (encoder, value) {
  var tmp0_desc = this.k1n_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = DominatorNode$Companion$getInstance().j1n_1;
  tmp1_output.ym(tmp0_desc, 0, value.m1n_1);
  tmp1_output.ym(tmp0_desc, 1, value.n1n_1);
  tmp1_output.tm(tmp0_desc, 2, value.o1n_1);
  tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.p1n_1);
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.q1n_1 === value.m1n_1)) {
    tmp1_output.ym(tmp0_desc, 4, value.q1n_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(DominatorNode$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.l1n(encoder, tmp instanceof DominatorNode ? tmp : THROW_CCE());
};
protoOf(DominatorNode$$serializer).ji = function (decoder) {
  var tmp0_desc = this.k1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = 0;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_input = decoder.jl(tmp0_desc);
  var tmp10_cached = DominatorNode$Companion$getInstance().j1n_1;
  if (tmp9_input.zl()) {
    tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.ol(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.vl(tmp0_desc, 3, tmp10_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.ol(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.vl(tmp0_desc, 3, tmp10_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.kl(tmp0_desc);
  return DominatorNode$DominatorNode_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(DominatorNode$$serializer).hi = function () {
  return this.k1n_1;
};
protoOf(DominatorNode$$serializer).qt = function () {
  var tmp0_cached = DominatorNode$Companion$getInstance().j1n_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[3].d2(), StringSerializer$getInstance()];
};
function DominatorNode$DominatorNode_init_$Init$(seen0, key, bindingKind, dominatedCount, dominatedKeys, renderedKey, serializationConstructorMarker, $this) {
  DominatorNode$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, DominatorNode$$serializer$getInstance().k1n_1);
  }
  $this.m1n_1 = key;
  $this.n1n_1 = bindingKind;
  $this.o1n_1 = dominatedCount;
  $this.p1n_1 = dominatedKeys;
  if (0 === (seen0 & 16))
    $this.q1n_1 = $this.m1n_1;
  else
    $this.q1n_1 = renderedKey;
  return $this;
}
function DominatorNode$DominatorNode_init_$Create$(seen0, key, bindingKind, dominatedCount, dominatedKeys, renderedKey, serializationConstructorMarker) {
  return DominatorNode$DominatorNode_init_$Init$(seen0, key, bindingKind, dominatedCount, dominatedKeys, renderedKey, serializationConstructorMarker, objectCreate(protoOf(DominatorNode)));
}
function DominatorNode(key, bindingKind, dominatedCount, dominatedKeys, renderedKey) {
  DominatorNode$Companion$getInstance();
  renderedKey = renderedKey === VOID ? key : renderedKey;
  DominatorNode$static_init();
  this.m1n_1 = key;
  this.n1n_1 = bindingKind;
  this.o1n_1 = dominatedCount;
  this.p1n_1 = dominatedKeys;
  this.q1n_1 = renderedKey;
}
protoOf(DominatorNode).toString = function () {
  return 'DominatorNode(' + 'key=' + this.m1n_1 + ', ' + 'bindingKind=' + this.n1n_1 + ', ' + 'dominatedCount=' + this.o1n_1 + ', ' + 'dominatedKeys=' + toString(this.p1n_1) + ', ' + 'renderedKey=' + this.q1n_1 + ')';
};
protoOf(DominatorNode).hashCode = function () {
  var result = getStringHashCode(this.m1n_1);
  result = imul(result, 31) + getStringHashCode(this.n1n_1) | 0;
  result = imul(result, 31) + this.o1n_1 | 0;
  result = imul(result, 31) + hashCode(this.p1n_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.q1n_1) | 0;
  return result;
};
protoOf(DominatorNode).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DominatorNode))
    return false;
  if (!(this.m1n_1 === other.m1n_1))
    return false;
  if (!(this.n1n_1 === other.n1n_1))
    return false;
  if (!(this.o1n_1 === other.o1n_1))
    return false;
  if (!equals(this.p1n_1, other.p1n_1))
    return false;
  if (!(this.q1n_1 === other.q1n_1))
    return false;
  return true;
};
var DominatorResult$Companion$instance;
function DominatorResult$Companion$getInstance() {
  DominatorResult$static_init();
  return DominatorResult$Companion$instance;
}
function DominatorResult$Companion$DominatorResult$Companion$$childSerializers$_anonymous__gtq1hq() {
  return new ArrayListSerializer(DominatorNode$$serializer$getInstance());
}
var DominatorResult$$serializer$instance;
function DominatorResult$$serializer$getInstance() {
  if (DominatorResult$$serializer$instance == null)
    new DominatorResult$$serializer();
  return DominatorResult$$serializer$instance;
}
var DominatorResult$static_init_state;
function DominatorResult$static_init() {
  var state = DominatorResult$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(DominatorResult);
  }
  DominatorResult$static_init_state = 0;
  try {
    if (DominatorResult$Companion$instance == null)
      new DominatorResult$Companion();
  } catch ($p) {
    var reason = $p;
    DominatorResult$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function DominatorResult$Companion() {
  DominatorResult$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.r1n_1 = [lazy(tmp, DominatorResult$Companion$DominatorResult$Companion$$childSerializers$_anonymous__gtq1hq)];
}
function DominatorResult$$serializer() {
  DominatorResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DominatorResult', this, 1);
  tmp0_serialDesc.bt('dominators', false);
  this.s1n_1 = tmp0_serialDesc;
}
protoOf(DominatorResult$$serializer).t1n = function (encoder, value) {
  var tmp0_desc = this.s1n_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = DominatorResult$Companion$getInstance().r1n_1;
  tmp1_output.an(tmp0_desc, 0, tmp2_cached[0].d2(), value.u1n_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(DominatorResult$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.t1n(encoder, tmp instanceof DominatorResult ? tmp : THROW_CCE());
};
protoOf(DominatorResult$$serializer).ji = function (decoder) {
  var tmp0_desc = this.s1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_input = decoder.jl(tmp0_desc);
  var tmp6_cached = DominatorResult$Companion$getInstance().r1n_1;
  if (tmp5_input.zl()) {
    tmp4_local0 = tmp5_input.vl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp5_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp5_input.vl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp5_input.kl(tmp0_desc);
  return DominatorResult$DominatorResult_init_$Create$(tmp3_bitMask0, tmp4_local0, null);
};
protoOf(DominatorResult$$serializer).hi = function () {
  return this.s1n_1;
};
protoOf(DominatorResult$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [DominatorResult$Companion$getInstance().r1n_1[0].d2()];
};
function DominatorResult$DominatorResult_init_$Init$(seen0, dominators, serializationConstructorMarker, $this) {
  DominatorResult$static_init();
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, DominatorResult$$serializer$getInstance().s1n_1);
  }
  $this.u1n_1 = dominators;
  return $this;
}
function DominatorResult$DominatorResult_init_$Create$(seen0, dominators, serializationConstructorMarker) {
  return DominatorResult$DominatorResult_init_$Init$(seen0, dominators, serializationConstructorMarker, objectCreate(protoOf(DominatorResult)));
}
function DominatorResult(dominators) {
  DominatorResult$Companion$getInstance();
  DominatorResult$static_init();
  this.u1n_1 = dominators;
}
protoOf(DominatorResult).toString = function () {
  return 'DominatorResult(' + 'dominators=' + toString(this.u1n_1) + ')';
};
protoOf(DominatorResult).hashCode = function () {
  return hashCode(this.u1n_1);
};
protoOf(DominatorResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DominatorResult))
    return false;
  if (!equals(this.u1n_1, other.u1n_1))
    return false;
  return true;
};
var PathsToRootResult$Companion$instance;
function PathsToRootResult$Companion$getInstance() {
  PathsToRootResult$static_init();
  return PathsToRootResult$Companion$instance;
}
function PathsToRootResult$Companion$PathsToRootResult$Companion$$childSerializers$_anonymous__t1nro6() {
  return new LinkedHashMapSerializer(StringSerializer$getInstance(), new ArrayListSerializer(StringSerializer$getInstance()));
}
var PathsToRootResult$$serializer$instance;
function PathsToRootResult$$serializer$getInstance() {
  if (PathsToRootResult$$serializer$instance == null)
    new PathsToRootResult$$serializer();
  return PathsToRootResult$$serializer$instance;
}
var PathsToRootResult$static_init_state;
function PathsToRootResult$static_init() {
  var state = PathsToRootResult$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(PathsToRootResult);
  }
  PathsToRootResult$static_init_state = 0;
  try {
    if (PathsToRootResult$Companion$instance == null)
      new PathsToRootResult$Companion();
  } catch ($p) {
    var reason = $p;
    PathsToRootResult$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function PathsToRootResult$Companion() {
  PathsToRootResult$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.v1n_1 = [null, lazy(tmp, PathsToRootResult$Companion$PathsToRootResult$Companion$$childSerializers$_anonymous__t1nro6)];
}
function PathsToRootResult$$serializer() {
  PathsToRootResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.PathsToRootResult', this, 2);
  tmp0_serialDesc.bt('rootKey', false);
  tmp0_serialDesc.bt('paths', false);
  this.w1n_1 = tmp0_serialDesc;
}
protoOf(PathsToRootResult$$serializer).x1n = function (encoder, value) {
  var tmp0_desc = this.w1n_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = PathsToRootResult$Companion$getInstance().v1n_1;
  tmp1_output.ym(tmp0_desc, 0, value.y1n_1);
  tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.z1n_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(PathsToRootResult$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.x1n(encoder, tmp instanceof PathsToRootResult ? tmp : THROW_CCE());
};
protoOf(PathsToRootResult$$serializer).ji = function (decoder) {
  var tmp0_desc = this.w1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  var tmp7_cached = PathsToRootResult$Companion$getInstance().v1n_1;
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return PathsToRootResult$PathsToRootResult_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(PathsToRootResult$$serializer).hi = function () {
  return this.w1n_1;
};
protoOf(PathsToRootResult$$serializer).qt = function () {
  var tmp0_cached = PathsToRootResult$Companion$getInstance().v1n_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), tmp0_cached[1].d2()];
};
function PathsToRootResult$PathsToRootResult_init_$Init$(seen0, rootKey, paths, serializationConstructorMarker, $this) {
  PathsToRootResult$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, PathsToRootResult$$serializer$getInstance().w1n_1);
  }
  $this.y1n_1 = rootKey;
  $this.z1n_1 = paths;
  return $this;
}
function PathsToRootResult$PathsToRootResult_init_$Create$(seen0, rootKey, paths, serializationConstructorMarker) {
  return PathsToRootResult$PathsToRootResult_init_$Init$(seen0, rootKey, paths, serializationConstructorMarker, objectCreate(protoOf(PathsToRootResult)));
}
function PathsToRootResult(rootKey, paths) {
  PathsToRootResult$Companion$getInstance();
  PathsToRootResult$static_init();
  this.y1n_1 = rootKey;
  this.z1n_1 = paths;
}
protoOf(PathsToRootResult).toString = function () {
  return 'PathsToRootResult(' + 'rootKey=' + this.y1n_1 + ', ' + 'paths=' + toString(this.z1n_1) + ')';
};
protoOf(PathsToRootResult).hashCode = function () {
  var result = getStringHashCode(this.y1n_1);
  result = imul(result, 31) + hashCode(this.z1n_1) | 0;
  return result;
};
protoOf(PathsToRootResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof PathsToRootResult))
    return false;
  if (!(this.y1n_1 === other.y1n_1))
    return false;
  if (!equals(this.z1n_1, other.z1n_1))
    return false;
  return true;
};
var LongestPathResult$Companion$instance;
function LongestPathResult$Companion$getInstance() {
  LongestPathResult$static_init();
  return LongestPathResult$Companion$instance;
}
function LongestPathResult$Companion$LongestPathResult$Companion$$childSerializers$_anonymous__gge0tu() {
  return new ArrayListSerializer(new ArrayListSerializer(StringSerializer$getInstance()));
}
function LongestPathResult$Companion$LongestPathResult$Companion$$childSerializers$_anonymous__gge0tu_0() {
  return new LinkedHashMapSerializer(IntSerializer$getInstance(), IntSerializer$getInstance());
}
var LongestPathResult$$serializer$instance;
function LongestPathResult$$serializer$getInstance() {
  if (LongestPathResult$$serializer$instance == null)
    new LongestPathResult$$serializer();
  return LongestPathResult$$serializer$instance;
}
var LongestPathResult$static_init_state;
function LongestPathResult$static_init() {
  var state = LongestPathResult$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(LongestPathResult);
  }
  LongestPathResult$static_init_state = 0;
  try {
    if (LongestPathResult$Companion$instance == null)
      new LongestPathResult$Companion();
  } catch ($p) {
    var reason = $p;
    LongestPathResult$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function LongestPathResult$Companion() {
  LongestPathResult$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, LongestPathResult$Companion$LongestPathResult$Companion$$childSerializers$_anonymous__gge0tu);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.a1o_1 = [null, tmp_0, null, lazy(tmp_1, LongestPathResult$Companion$LongestPathResult$Companion$$childSerializers$_anonymous__gge0tu_0)];
}
function LongestPathResult$$serializer() {
  LongestPathResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.LongestPathResult', this, 4);
  tmp0_serialDesc.bt('longestPathLength', false);
  tmp0_serialDesc.bt('longestPaths', false);
  tmp0_serialDesc.bt('averagePathLength', false);
  tmp0_serialDesc.bt('pathLengthDistribution', false);
  this.b1o_1 = tmp0_serialDesc;
}
protoOf(LongestPathResult$$serializer).c1o = function (encoder, value) {
  var tmp0_desc = this.b1o_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = LongestPathResult$Companion$getInstance().a1o_1;
  tmp1_output.tm(tmp0_desc, 0, value.d1o_1);
  tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.e1o_1);
  tmp1_output.wm(tmp0_desc, 2, value.f1o_1);
  tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.g1o_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(LongestPathResult$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.c1o(encoder, tmp instanceof LongestPathResult ? tmp : THROW_CCE());
};
protoOf(LongestPathResult$$serializer).ji = function (decoder) {
  var tmp0_desc = this.b1o_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = 0;
  var tmp5_local1 = null;
  var tmp6_local2 = 0.0;
  var tmp7_local3 = null;
  var tmp8_input = decoder.jl(tmp0_desc);
  var tmp9_cached = LongestPathResult$Companion$getInstance().a1o_1;
  if (tmp8_input.zl()) {
    tmp4_local0 = tmp8_input.ol(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.vl(tmp0_desc, 1, tmp9_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.rl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.vl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.ol(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.vl(tmp0_desc, 1, tmp9_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.rl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.vl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.kl(tmp0_desc);
  return LongestPathResult$LongestPathResult_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(LongestPathResult$$serializer).hi = function () {
  return this.b1o_1;
};
protoOf(LongestPathResult$$serializer).qt = function () {
  var tmp0_cached = LongestPathResult$Companion$getInstance().a1o_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), tmp0_cached[1].d2(), DoubleSerializer$getInstance(), tmp0_cached[3].d2()];
};
function LongestPathResult$LongestPathResult_init_$Init$(seen0, longestPathLength, longestPaths, averagePathLength, pathLengthDistribution, serializationConstructorMarker, $this) {
  LongestPathResult$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, LongestPathResult$$serializer$getInstance().b1o_1);
  }
  $this.d1o_1 = longestPathLength;
  $this.e1o_1 = longestPaths;
  $this.f1o_1 = averagePathLength;
  $this.g1o_1 = pathLengthDistribution;
  return $this;
}
function LongestPathResult$LongestPathResult_init_$Create$(seen0, longestPathLength, longestPaths, averagePathLength, pathLengthDistribution, serializationConstructorMarker) {
  return LongestPathResult$LongestPathResult_init_$Init$(seen0, longestPathLength, longestPaths, averagePathLength, pathLengthDistribution, serializationConstructorMarker, objectCreate(protoOf(LongestPathResult)));
}
function LongestPathResult(longestPathLength, longestPaths, averagePathLength, pathLengthDistribution) {
  LongestPathResult$Companion$getInstance();
  LongestPathResult$static_init();
  this.d1o_1 = longestPathLength;
  this.e1o_1 = longestPaths;
  this.f1o_1 = averagePathLength;
  this.g1o_1 = pathLengthDistribution;
}
protoOf(LongestPathResult).toString = function () {
  return 'LongestPathResult(' + 'longestPathLength=' + this.d1o_1 + ', ' + 'longestPaths=' + toString(this.e1o_1) + ', ' + 'averagePathLength=' + this.f1o_1 + ', ' + 'pathLengthDistribution=' + toString(this.g1o_1) + ')';
};
protoOf(LongestPathResult).hashCode = function () {
  var result = this.d1o_1;
  result = imul(result, 31) + hashCode(this.e1o_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.f1o_1) | 0;
  result = imul(result, 31) + hashCode(this.g1o_1) | 0;
  return result;
};
protoOf(LongestPathResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof LongestPathResult))
    return false;
  if (!(this.d1o_1 === other.d1o_1))
    return false;
  if (!equals(this.e1o_1, other.e1o_1))
    return false;
  if (!equals(this.f1o_1, other.f1o_1))
    return false;
  if (!equals(this.g1o_1, other.g1o_1))
    return false;
  return true;
};
var GraphStatistics$Companion$instance;
function GraphStatistics$Companion$getInstance() {
  GraphStatistics$static_init();
  return GraphStatistics$Companion$instance;
}
function GraphStatistics$Companion$GraphStatistics$Companion$$childSerializers$_anonymous__mn435w() {
  return new LinkedHashMapSerializer(StringSerializer$getInstance(), IntSerializer$getInstance());
}
var GraphStatistics$$serializer$instance;
function GraphStatistics$$serializer$getInstance() {
  if (GraphStatistics$$serializer$instance == null)
    new GraphStatistics$$serializer();
  return GraphStatistics$$serializer$instance;
}
var GraphStatistics$static_init_state;
function GraphStatistics$static_init() {
  var state = GraphStatistics$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(GraphStatistics);
  }
  GraphStatistics$static_init_state = 0;
  try {
    if (GraphStatistics$Companion$instance == null)
      new GraphStatistics$Companion();
  } catch ($p) {
    var reason = $p;
    GraphStatistics$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function GraphStatistics$Companion() {
  GraphStatistics$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.h1o_1 = [null, null, null, lazy(tmp, GraphStatistics$Companion$GraphStatistics$Companion$$childSerializers$_anonymous__mn435w), null, null, null, null, null, null, null];
}
function GraphStatistics$$serializer() {
  GraphStatistics$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphStatistics', this, 11);
  tmp0_serialDesc.bt('totalBindings', false);
  tmp0_serialDesc.bt('scopedBindings', false);
  tmp0_serialDesc.bt('unscopedBindings', false);
  tmp0_serialDesc.bt('bindingsByKind', false);
  tmp0_serialDesc.bt('averageDependencies', false);
  tmp0_serialDesc.bt('maxDependencies', false);
  tmp0_serialDesc.bt('maxDependenciesBinding', false);
  tmp0_serialDesc.bt('rootBindings', false);
  tmp0_serialDesc.bt('leafBindings', false);
  tmp0_serialDesc.bt('multibindingCount', false);
  tmp0_serialDesc.bt('aliasCount', false);
  this.i1o_1 = tmp0_serialDesc;
}
protoOf(GraphStatistics$$serializer).j1o = function (encoder, value) {
  var tmp0_desc = this.i1o_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = GraphStatistics$Companion$getInstance().h1o_1;
  tmp1_output.tm(tmp0_desc, 0, value.k1o_1);
  tmp1_output.tm(tmp0_desc, 1, value.l1o_1);
  tmp1_output.tm(tmp0_desc, 2, value.m1o_1);
  tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.n1o_1);
  tmp1_output.wm(tmp0_desc, 4, value.o1o_1);
  tmp1_output.tm(tmp0_desc, 5, value.p1o_1);
  tmp1_output.cn(tmp0_desc, 6, StringSerializer$getInstance(), value.q1o_1);
  tmp1_output.tm(tmp0_desc, 7, value.r1o_1);
  tmp1_output.tm(tmp0_desc, 8, value.s1o_1);
  tmp1_output.tm(tmp0_desc, 9, value.t1o_1);
  tmp1_output.tm(tmp0_desc, 10, value.u1o_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(GraphStatistics$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.j1o(encoder, tmp instanceof GraphStatistics ? tmp : THROW_CCE());
};
protoOf(GraphStatistics$$serializer).ji = function (decoder) {
  var tmp0_desc = this.i1o_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = 0;
  var tmp5_local1 = 0;
  var tmp6_local2 = 0;
  var tmp7_local3 = null;
  var tmp8_local4 = 0.0;
  var tmp9_local5 = 0;
  var tmp10_local6 = null;
  var tmp11_local7 = 0;
  var tmp12_local8 = 0;
  var tmp13_local9 = 0;
  var tmp14_local10 = 0;
  var tmp15_input = decoder.jl(tmp0_desc);
  var tmp16_cached = GraphStatistics$Companion$getInstance().h1o_1;
  if (tmp15_input.zl()) {
    tmp4_local0 = tmp15_input.ol(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp15_input.ol(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp15_input.ol(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp15_input.vl(tmp0_desc, 3, tmp16_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp15_input.rl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp15_input.ol(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp15_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp15_input.ol(tmp0_desc, 7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp15_input.ol(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp15_input.ol(tmp0_desc, 9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp15_input.ol(tmp0_desc, 10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp15_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp15_input.ol(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp15_input.ol(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp15_input.ol(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp15_input.vl(tmp0_desc, 3, tmp16_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp15_input.rl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp15_input.ol(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp15_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp15_input.ol(tmp0_desc, 7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp15_input.ol(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp15_input.ol(tmp0_desc, 9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp15_input.ol(tmp0_desc, 10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp15_input.kl(tmp0_desc);
  return GraphStatistics$GraphStatistics_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, null);
};
protoOf(GraphStatistics$$serializer).hi = function () {
  return this.i1o_1;
};
protoOf(GraphStatistics$$serializer).qt = function () {
  var tmp0_cached = GraphStatistics$Companion$getInstance().h1o_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[3].d2(), DoubleSerializer$getInstance(), IntSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance()];
};
function GraphStatistics$GraphStatistics_init_$Init$(seen0, totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount, serializationConstructorMarker, $this) {
  GraphStatistics$static_init();
  if (!(2047 === (2047 & seen0))) {
    throwMissingFieldException(seen0, 2047, GraphStatistics$$serializer$getInstance().i1o_1);
  }
  $this.k1o_1 = totalBindings;
  $this.l1o_1 = scopedBindings;
  $this.m1o_1 = unscopedBindings;
  $this.n1o_1 = bindingsByKind;
  $this.o1o_1 = averageDependencies;
  $this.p1o_1 = maxDependencies;
  $this.q1o_1 = maxDependenciesBinding;
  $this.r1o_1 = rootBindings;
  $this.s1o_1 = leafBindings;
  $this.t1o_1 = multibindingCount;
  $this.u1o_1 = aliasCount;
  return $this;
}
function GraphStatistics$GraphStatistics_init_$Create$(seen0, totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount, serializationConstructorMarker) {
  return GraphStatistics$GraphStatistics_init_$Init$(seen0, totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount, serializationConstructorMarker, objectCreate(protoOf(GraphStatistics)));
}
function GraphStatistics(totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount) {
  GraphStatistics$Companion$getInstance();
  GraphStatistics$static_init();
  this.k1o_1 = totalBindings;
  this.l1o_1 = scopedBindings;
  this.m1o_1 = unscopedBindings;
  this.n1o_1 = bindingsByKind;
  this.o1o_1 = averageDependencies;
  this.p1o_1 = maxDependencies;
  this.q1o_1 = maxDependenciesBinding;
  this.r1o_1 = rootBindings;
  this.s1o_1 = leafBindings;
  this.t1o_1 = multibindingCount;
  this.u1o_1 = aliasCount;
}
protoOf(GraphStatistics).toString = function () {
  return 'GraphStatistics(' + 'totalBindings=' + this.k1o_1 + ', ' + 'scopedBindings=' + this.l1o_1 + ', ' + 'unscopedBindings=' + this.m1o_1 + ', ' + 'bindingsByKind=' + toString(this.n1o_1) + ', ' + 'averageDependencies=' + this.o1o_1 + ', ' + 'maxDependencies=' + this.p1o_1 + ', ' + 'maxDependenciesBinding=' + this.q1o_1 + ', ' + 'rootBindings=' + this.r1o_1 + ', ' + 'leafBindings=' + this.s1o_1 + ', ' + 'multibindingCount=' + this.t1o_1 + ', ' + 'aliasCount=' + this.u1o_1 + ')';
};
protoOf(GraphStatistics).hashCode = function () {
  var result = this.k1o_1;
  result = imul(result, 31) + this.l1o_1 | 0;
  result = imul(result, 31) + this.m1o_1 | 0;
  result = imul(result, 31) + hashCode(this.n1o_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.o1o_1) | 0;
  result = imul(result, 31) + this.p1o_1 | 0;
  result = imul(result, 31) + (this.q1o_1 == null ? 0 : getStringHashCode(this.q1o_1)) | 0;
  result = imul(result, 31) + this.r1o_1 | 0;
  result = imul(result, 31) + this.s1o_1 | 0;
  result = imul(result, 31) + this.t1o_1 | 0;
  result = imul(result, 31) + this.u1o_1 | 0;
  return result;
};
protoOf(GraphStatistics).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphStatistics))
    return false;
  if (!(this.k1o_1 === other.k1o_1))
    return false;
  if (!(this.l1o_1 === other.l1o_1))
    return false;
  if (!(this.m1o_1 === other.m1o_1))
    return false;
  if (!equals(this.n1o_1, other.n1o_1))
    return false;
  if (!equals(this.o1o_1, other.o1o_1))
    return false;
  if (!(this.p1o_1 === other.p1o_1))
    return false;
  if (!(this.q1o_1 == other.q1o_1))
    return false;
  if (!(this.r1o_1 === other.r1o_1))
    return false;
  if (!(this.s1o_1 === other.s1o_1))
    return false;
  if (!(this.t1o_1 === other.t1o_1))
    return false;
  if (!(this.u1o_1 === other.u1o_1))
    return false;
  return true;
};
var GraphMetadata$Companion$instance;
function GraphMetadata$Companion$getInstance() {
  GraphMetadata$static_init();
  return GraphMetadata$Companion$instance;
}
function GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
function GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_0() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
function GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_1() {
  return new ArrayListSerializer(BindingMetadata$$serializer$getInstance());
}
function GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_2() {
  return new ArrayListSerializer(BindingExplanation$$serializer$getInstance());
}
function GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_3() {
  return new ArrayListSerializer(IncludedGraphMetadata$$serializer$getInstance());
}
var GraphMetadata$$serializer$instance;
function GraphMetadata$$serializer$getInstance() {
  if (GraphMetadata$$serializer$instance == null)
    new GraphMetadata$$serializer();
  return GraphMetadata$$serializer$instance;
}
var GraphMetadata$static_init_state;
function GraphMetadata$static_init() {
  var state = GraphMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(GraphMetadata);
  }
  GraphMetadata$static_init_state = 0;
  try {
    if (GraphMetadata$Companion$instance == null)
      new GraphMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    GraphMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function GraphMetadata$Companion() {
  GraphMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_2 = lazy(tmp_1, GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_0);
  var tmp_3 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_4 = lazy(tmp_3, GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_1);
  var tmp_5 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_6 = lazy(tmp_5, GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_2);
  var tmp_7 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.v1o_1 = [null, null, tmp_0, tmp_2, null, null, null, null, tmp_4, tmp_6, null, null, lazy(tmp_7, GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_3)];
}
function GraphMetadata$$serializer() {
  GraphMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphMetadata', this, 13);
  tmp0_serialDesc.bt('graph', false);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('scopes', false);
  tmp0_serialDesc.bt('aggregationScopes', false);
  tmp0_serialDesc.bt('roots', true);
  tmp0_serialDesc.bt('extensions', true);
  tmp0_serialDesc.bt('config', true);
  tmp0_serialDesc.bt('stats', true);
  tmp0_serialDesc.bt('bindings', false);
  tmp0_serialDesc.bt('bindingExplanations', true);
  tmp0_serialDesc.bt('graphType', true);
  tmp0_serialDesc.bt('parentGraph', true);
  tmp0_serialDesc.bt('includedGraphs', true);
  this.w1o_1 = tmp0_serialDesc;
}
protoOf(GraphMetadata$$serializer).x1o = function (encoder, value) {
  var tmp0_desc = this.w1o_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = GraphMetadata$Companion$getInstance().v1o_1;
  tmp1_output.ym(tmp0_desc, 0, value.n1j_1);
  tmp1_output.ym(tmp0_desc, 1, value.o1j_1);
  tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.p1j_1);
  tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.q1j_1);
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.r1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 4, RootsMetadata$$serializer$getInstance(), value.r1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 5) ? true : !(value.s1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 5, ExtensionsMetadata$$serializer$getInstance(), value.s1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.t1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 6, JsonObjectSerializer$getInstance(), value.t1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !(value.u1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 7, GraphStatsMetadata$$serializer$getInstance(), value.u1j_1);
  }
  tmp1_output.an(tmp0_desc, 8, tmp2_cached[8].d2(), value.v1j_1);
  if (tmp1_output.gn(tmp0_desc, 9) ? true : !equals(value.w1j_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 9, tmp2_cached[9].d2(), value.w1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 10) ? true : !(value.x1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 10, StringSerializer$getInstance(), value.x1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 11) ? true : !(value.y1j_1 == null)) {
    tmp1_output.cn(tmp0_desc, 11, StringSerializer$getInstance(), value.y1j_1);
  }
  if (tmp1_output.gn(tmp0_desc, 12) ? true : !equals(value.z1j_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 12, tmp2_cached[12].d2(), value.z1j_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(GraphMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.x1o(encoder, tmp instanceof GraphMetadata ? tmp : THROW_CCE());
};
protoOf(GraphMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.w1o_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_local6 = null;
  var tmp11_local7 = null;
  var tmp12_local8 = null;
  var tmp13_local9 = null;
  var tmp14_local10 = null;
  var tmp15_local11 = null;
  var tmp16_local12 = null;
  var tmp17_input = decoder.jl(tmp0_desc);
  var tmp18_cached = GraphMetadata$Companion$getInstance().v1o_1;
  if (tmp17_input.zl()) {
    tmp4_local0 = tmp17_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp17_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp17_input.vl(tmp0_desc, 2, tmp18_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp17_input.vl(tmp0_desc, 3, tmp18_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp17_input.xl(tmp0_desc, 4, RootsMetadata$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp17_input.xl(tmp0_desc, 5, ExtensionsMetadata$$serializer$getInstance(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp17_input.xl(tmp0_desc, 6, JsonObjectSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp17_input.xl(tmp0_desc, 7, GraphStatsMetadata$$serializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp17_input.vl(tmp0_desc, 8, tmp18_cached[8].d2(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp17_input.vl(tmp0_desc, 9, tmp18_cached[9].d2(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp17_input.xl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp17_input.xl(tmp0_desc, 11, StringSerializer$getInstance(), tmp15_local11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp17_input.vl(tmp0_desc, 12, tmp18_cached[12].d2(), tmp16_local12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp17_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp17_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp17_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp17_input.vl(tmp0_desc, 2, tmp18_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp17_input.vl(tmp0_desc, 3, tmp18_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp17_input.xl(tmp0_desc, 4, RootsMetadata$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp17_input.xl(tmp0_desc, 5, ExtensionsMetadata$$serializer$getInstance(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp17_input.xl(tmp0_desc, 6, JsonObjectSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp17_input.xl(tmp0_desc, 7, GraphStatsMetadata$$serializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp17_input.vl(tmp0_desc, 8, tmp18_cached[8].d2(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp17_input.vl(tmp0_desc, 9, tmp18_cached[9].d2(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp17_input.xl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp17_input.xl(tmp0_desc, 11, StringSerializer$getInstance(), tmp15_local11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp17_input.vl(tmp0_desc, 12, tmp18_cached[12].d2(), tmp16_local12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp17_input.kl(tmp0_desc);
  return GraphMetadata$GraphMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, null);
};
protoOf(GraphMetadata$$serializer).hi = function () {
  return this.w1o_1;
};
protoOf(GraphMetadata$$serializer).qt = function () {
  var tmp0_cached = GraphMetadata$Companion$getInstance().v1o_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[2].d2(), tmp0_cached[3].d2(), get_nullable(RootsMetadata$$serializer$getInstance()), get_nullable(ExtensionsMetadata$$serializer$getInstance()), get_nullable(JsonObjectSerializer$getInstance()), get_nullable(GraphStatsMetadata$$serializer$getInstance()), tmp0_cached[8].d2(), tmp0_cached[9].d2(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), tmp0_cached[12].d2()];
};
function GraphMetadata$GraphMetadata_init_$Init$(seen0, graph, key, scopes, aggregationScopes, roots, extensions, config, stats, bindings, bindingExplanations, graphType, parentGraph, includedGraphs, serializationConstructorMarker, $this) {
  GraphMetadata$static_init();
  if (!(271 === (271 & seen0))) {
    throwMissingFieldException(seen0, 271, GraphMetadata$$serializer$getInstance().w1o_1);
  }
  $this.n1j_1 = graph;
  $this.o1j_1 = key;
  $this.p1j_1 = scopes;
  $this.q1j_1 = aggregationScopes;
  if (0 === (seen0 & 16))
    $this.r1j_1 = null;
  else
    $this.r1j_1 = roots;
  if (0 === (seen0 & 32))
    $this.s1j_1 = null;
  else
    $this.s1j_1 = extensions;
  if (0 === (seen0 & 64))
    $this.t1j_1 = null;
  else
    $this.t1j_1 = config;
  if (0 === (seen0 & 128))
    $this.u1j_1 = null;
  else
    $this.u1j_1 = stats;
  $this.v1j_1 = bindings;
  if (0 === (seen0 & 512))
    $this.w1j_1 = emptyList();
  else
    $this.w1j_1 = bindingExplanations;
  if (0 === (seen0 & 1024))
    $this.x1j_1 = null;
  else
    $this.x1j_1 = graphType;
  if (0 === (seen0 & 2048))
    $this.y1j_1 = null;
  else
    $this.y1j_1 = parentGraph;
  if (0 === (seen0 & 4096))
    $this.z1j_1 = emptyList();
  else
    $this.z1j_1 = includedGraphs;
  return $this;
}
function GraphMetadata$GraphMetadata_init_$Create$(seen0, graph, key, scopes, aggregationScopes, roots, extensions, config, stats, bindings, bindingExplanations, graphType, parentGraph, includedGraphs, serializationConstructorMarker) {
  return GraphMetadata$GraphMetadata_init_$Init$(seen0, graph, key, scopes, aggregationScopes, roots, extensions, config, stats, bindings, bindingExplanations, graphType, parentGraph, includedGraphs, serializationConstructorMarker, objectCreate(protoOf(GraphMetadata)));
}
function GraphMetadata(graph, key, scopes, aggregationScopes, roots, extensions, config, stats, bindings, bindingExplanations, graphType, parentGraph, includedGraphs) {
  GraphMetadata$Companion$getInstance();
  roots = roots === VOID ? null : roots;
  extensions = extensions === VOID ? null : extensions;
  config = config === VOID ? null : config;
  stats = stats === VOID ? null : stats;
  bindingExplanations = bindingExplanations === VOID ? emptyList() : bindingExplanations;
  graphType = graphType === VOID ? null : graphType;
  parentGraph = parentGraph === VOID ? null : parentGraph;
  includedGraphs = includedGraphs === VOID ? emptyList() : includedGraphs;
  GraphMetadata$static_init();
  this.n1j_1 = graph;
  this.o1j_1 = key;
  this.p1j_1 = scopes;
  this.q1j_1 = aggregationScopes;
  this.r1j_1 = roots;
  this.s1j_1 = extensions;
  this.t1j_1 = config;
  this.u1j_1 = stats;
  this.v1j_1 = bindings;
  this.w1j_1 = bindingExplanations;
  this.x1j_1 = graphType;
  this.y1j_1 = parentGraph;
  this.z1j_1 = includedGraphs;
}
protoOf(GraphMetadata).toString = function () {
  return 'GraphMetadata(' + 'graph=' + this.n1j_1 + ', ' + 'key=' + this.o1j_1 + ', ' + 'scopes=' + toString(this.p1j_1) + ', ' + 'aggregationScopes=' + toString(this.q1j_1) + ', ' + 'roots=' + toString_0(this.r1j_1) + ', ' + 'extensions=' + toString_0(this.s1j_1) + ', ' + 'config=' + toString_0(this.t1j_1) + ', ' + 'stats=' + toString_0(this.u1j_1) + ', ' + 'bindings=' + toString(this.v1j_1) + ', ' + 'bindingExplanations=' + toString(this.w1j_1) + ', ' + 'graphType=' + this.x1j_1 + ', ' + 'parentGraph=' + this.y1j_1 + ', ' + 'includedGraphs=' + toString(this.z1j_1) + ')';
};
protoOf(GraphMetadata).hashCode = function () {
  var result = getStringHashCode(this.n1j_1);
  result = imul(result, 31) + getStringHashCode(this.o1j_1) | 0;
  result = imul(result, 31) + hashCode(this.p1j_1) | 0;
  result = imul(result, 31) + hashCode(this.q1j_1) | 0;
  result = imul(result, 31) + (this.r1j_1 == null ? 0 : this.r1j_1.hashCode()) | 0;
  result = imul(result, 31) + (this.s1j_1 == null ? 0 : this.s1j_1.hashCode()) | 0;
  result = imul(result, 31) + (this.t1j_1 == null ? 0 : this.t1j_1.hashCode()) | 0;
  result = imul(result, 31) + (this.u1j_1 == null ? 0 : this.u1j_1.hashCode()) | 0;
  result = imul(result, 31) + hashCode(this.v1j_1) | 0;
  result = imul(result, 31) + hashCode(this.w1j_1) | 0;
  result = imul(result, 31) + (this.x1j_1 == null ? 0 : getStringHashCode(this.x1j_1)) | 0;
  result = imul(result, 31) + (this.y1j_1 == null ? 0 : getStringHashCode(this.y1j_1)) | 0;
  result = imul(result, 31) + hashCode(this.z1j_1) | 0;
  return result;
};
protoOf(GraphMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphMetadata))
    return false;
  if (!(this.n1j_1 === other.n1j_1))
    return false;
  if (!(this.o1j_1 === other.o1j_1))
    return false;
  if (!equals(this.p1j_1, other.p1j_1))
    return false;
  if (!equals(this.q1j_1, other.q1j_1))
    return false;
  if (!equals(this.r1j_1, other.r1j_1))
    return false;
  if (!equals(this.s1j_1, other.s1j_1))
    return false;
  if (!equals(this.t1j_1, other.t1j_1))
    return false;
  if (!equals(this.u1j_1, other.u1j_1))
    return false;
  if (!equals(this.v1j_1, other.v1j_1))
    return false;
  if (!equals(this.w1j_1, other.w1j_1))
    return false;
  if (!(this.x1j_1 == other.x1j_1))
    return false;
  if (!(this.y1j_1 == other.y1j_1))
    return false;
  if (!equals(this.z1j_1, other.z1j_1))
    return false;
  return true;
};
var GraphStatsMetadata$Companion$instance;
var GraphStatsMetadata$$serializer$instance;
function GraphStatsMetadata$$serializer$getInstance() {
  if (GraphStatsMetadata$$serializer$instance == null)
    new GraphStatsMetadata$$serializer();
  return GraphStatsMetadata$$serializer$instance;
}
function GraphStatsMetadata$Companion() {
}
function GraphStatsMetadata$$serializer() {
  GraphStatsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphStatsMetadata', this, 22);
  tmp0_serialDesc.bt('providerFactories', true);
  tmp0_serialDesc.bt('bindsCallables', true);
  tmp0_serialDesc.bt('multibindsCallables', true);
  tmp0_serialDesc.bt('optionalBindings', true);
  tmp0_serialDesc.bt('accessors', true);
  tmp0_serialDesc.bt('injectors', true);
  tmp0_serialDesc.bt('graphExtensionAccessors', true);
  tmp0_serialDesc.bt('graphExtensionFactories', true);
  tmp0_serialDesc.bt('includedGraphs', true);
  tmp0_serialDesc.bt('bindingContainers', true);
  tmp0_serialDesc.bt('dynamicBindings', true);
  tmp0_serialDesc.bt('graphPrivateKeys', true);
  tmp0_serialDesc.bt('publishedBindsKeys', true);
  tmp0_serialDesc.bt('populatedKeys', true);
  tmp0_serialDesc.bt('validatedKeys', true);
  tmp0_serialDesc.bt('reachableKeys', true);
  tmp0_serialDesc.bt('deferredKeys', true);
  tmp0_serialDesc.bt('unusedInputs', true);
  tmp0_serialDesc.bt('providerProperties', true);
  tmp0_serialDesc.bt('scopedProviderProperties', true);
  tmp0_serialDesc.bt('shards', true);
  tmp0_serialDesc.bt('optimizations', true);
  this.y1o_1 = tmp0_serialDesc;
}
protoOf(GraphStatsMetadata$$serializer).z1o = function (encoder, value) {
  var tmp0_desc = this.y1o_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  if (tmp1_output.gn(tmp0_desc, 0) ? true : !(value.a1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 0, value.a1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.b1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 1, value.b1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.c1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 2, value.c1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.d1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 3, value.d1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.e1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 4, value.e1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 5) ? true : !(value.f1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 5, value.f1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.g1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 6, value.g1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !(value.h1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 7, value.h1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 8) ? true : !(value.i1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 8, value.i1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 9) ? true : !(value.j1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 9, value.j1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 10) ? true : !(value.k1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 10, value.k1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 11) ? true : !(value.l1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 11, value.l1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 12) ? true : !(value.m1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 12, value.m1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 13) ? true : !(value.n1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 13, value.n1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 14) ? true : !(value.o1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 14, value.o1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 15) ? true : !(value.p1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 15, value.p1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 16) ? true : !(value.q1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 16, value.q1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 17) ? true : !(value.r1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 17, value.r1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 18) ? true : !(value.s1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 18, value.s1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 19) ? true : !(value.t1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 19, value.t1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 20) ? true : !(value.u1p_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 20, value.u1p_1);
  }
  if (tmp1_output.gn(tmp0_desc, 21) ? true : !value.v1p_1.equals(new GraphOptimizationStatsMetadata())) {
    tmp1_output.an(tmp0_desc, 21, GraphOptimizationStatsMetadata$$serializer$getInstance(), value.v1p_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(GraphStatsMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.z1o(encoder, tmp instanceof GraphStatsMetadata ? tmp : THROW_CCE());
};
protoOf(GraphStatsMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.y1o_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = 0;
  var tmp5_local1 = 0;
  var tmp6_local2 = 0;
  var tmp7_local3 = 0;
  var tmp8_local4 = 0;
  var tmp9_local5 = 0;
  var tmp10_local6 = 0;
  var tmp11_local7 = 0;
  var tmp12_local8 = 0;
  var tmp13_local9 = 0;
  var tmp14_local10 = 0;
  var tmp15_local11 = 0;
  var tmp16_local12 = 0;
  var tmp17_local13 = 0;
  var tmp18_local14 = 0;
  var tmp19_local15 = 0;
  var tmp20_local16 = 0;
  var tmp21_local17 = 0;
  var tmp22_local18 = 0;
  var tmp23_local19 = 0;
  var tmp24_local20 = 0;
  var tmp25_local21 = null;
  var tmp26_input = decoder.jl(tmp0_desc);
  if (tmp26_input.zl()) {
    tmp4_local0 = tmp26_input.ol(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp26_input.ol(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp26_input.ol(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp26_input.ol(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp26_input.ol(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp26_input.ol(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp26_input.ol(tmp0_desc, 6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp26_input.ol(tmp0_desc, 7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp26_input.ol(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp26_input.ol(tmp0_desc, 9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp26_input.ol(tmp0_desc, 10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp26_input.ol(tmp0_desc, 11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp26_input.ol(tmp0_desc, 12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
    tmp17_local13 = tmp26_input.ol(tmp0_desc, 13);
    tmp3_bitMask0 = tmp3_bitMask0 | 8192;
    tmp18_local14 = tmp26_input.ol(tmp0_desc, 14);
    tmp3_bitMask0 = tmp3_bitMask0 | 16384;
    tmp19_local15 = tmp26_input.ol(tmp0_desc, 15);
    tmp3_bitMask0 = tmp3_bitMask0 | 32768;
    tmp20_local16 = tmp26_input.ol(tmp0_desc, 16);
    tmp3_bitMask0 = tmp3_bitMask0 | 65536;
    tmp21_local17 = tmp26_input.ol(tmp0_desc, 17);
    tmp3_bitMask0 = tmp3_bitMask0 | 131072;
    tmp22_local18 = tmp26_input.ol(tmp0_desc, 18);
    tmp3_bitMask0 = tmp3_bitMask0 | 262144;
    tmp23_local19 = tmp26_input.ol(tmp0_desc, 19);
    tmp3_bitMask0 = tmp3_bitMask0 | 524288;
    tmp24_local20 = tmp26_input.ol(tmp0_desc, 20);
    tmp3_bitMask0 = tmp3_bitMask0 | 1048576;
    tmp25_local21 = tmp26_input.vl(tmp0_desc, 21, GraphOptimizationStatsMetadata$$serializer$getInstance(), tmp25_local21);
    tmp3_bitMask0 = tmp3_bitMask0 | 2097152;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp26_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp26_input.ol(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp26_input.ol(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp26_input.ol(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp26_input.ol(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp26_input.ol(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp26_input.ol(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp26_input.ol(tmp0_desc, 6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp26_input.ol(tmp0_desc, 7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp26_input.ol(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp26_input.ol(tmp0_desc, 9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp26_input.ol(tmp0_desc, 10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp26_input.ol(tmp0_desc, 11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp26_input.ol(tmp0_desc, 12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        case 13:
          tmp17_local13 = tmp26_input.ol(tmp0_desc, 13);
          tmp3_bitMask0 = tmp3_bitMask0 | 8192;
          break;
        case 14:
          tmp18_local14 = tmp26_input.ol(tmp0_desc, 14);
          tmp3_bitMask0 = tmp3_bitMask0 | 16384;
          break;
        case 15:
          tmp19_local15 = tmp26_input.ol(tmp0_desc, 15);
          tmp3_bitMask0 = tmp3_bitMask0 | 32768;
          break;
        case 16:
          tmp20_local16 = tmp26_input.ol(tmp0_desc, 16);
          tmp3_bitMask0 = tmp3_bitMask0 | 65536;
          break;
        case 17:
          tmp21_local17 = tmp26_input.ol(tmp0_desc, 17);
          tmp3_bitMask0 = tmp3_bitMask0 | 131072;
          break;
        case 18:
          tmp22_local18 = tmp26_input.ol(tmp0_desc, 18);
          tmp3_bitMask0 = tmp3_bitMask0 | 262144;
          break;
        case 19:
          tmp23_local19 = tmp26_input.ol(tmp0_desc, 19);
          tmp3_bitMask0 = tmp3_bitMask0 | 524288;
          break;
        case 20:
          tmp24_local20 = tmp26_input.ol(tmp0_desc, 20);
          tmp3_bitMask0 = tmp3_bitMask0 | 1048576;
          break;
        case 21:
          tmp25_local21 = tmp26_input.vl(tmp0_desc, 21, GraphOptimizationStatsMetadata$$serializer$getInstance(), tmp25_local21);
          tmp3_bitMask0 = tmp3_bitMask0 | 2097152;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp26_input.kl(tmp0_desc);
  return GraphStatsMetadata$GraphStatsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, tmp17_local13, tmp18_local14, tmp19_local15, tmp20_local16, tmp21_local17, tmp22_local18, tmp23_local19, tmp24_local20, tmp25_local21, null);
};
protoOf(GraphStatsMetadata$$serializer).hi = function () {
  return this.y1o_1;
};
protoOf(GraphStatsMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), GraphOptimizationStatsMetadata$$serializer$getInstance()];
};
function GraphStatsMetadata$GraphStatsMetadata_init_$Init$(seen0, providerFactories, bindsCallables, multibindsCallables, optionalBindings, accessors, injectors, graphExtensionAccessors, graphExtensionFactories, includedGraphs, bindingContainers, dynamicBindings, graphPrivateKeys, publishedBindsKeys, populatedKeys, validatedKeys, reachableKeys, deferredKeys, unusedInputs, providerProperties, scopedProviderProperties, shards, optimizations, serializationConstructorMarker, $this) {
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, GraphStatsMetadata$$serializer$getInstance().y1o_1);
  }
  if (0 === (seen0 & 1))
    $this.a1p_1 = 0;
  else
    $this.a1p_1 = providerFactories;
  if (0 === (seen0 & 2))
    $this.b1p_1 = 0;
  else
    $this.b1p_1 = bindsCallables;
  if (0 === (seen0 & 4))
    $this.c1p_1 = 0;
  else
    $this.c1p_1 = multibindsCallables;
  if (0 === (seen0 & 8))
    $this.d1p_1 = 0;
  else
    $this.d1p_1 = optionalBindings;
  if (0 === (seen0 & 16))
    $this.e1p_1 = 0;
  else
    $this.e1p_1 = accessors;
  if (0 === (seen0 & 32))
    $this.f1p_1 = 0;
  else
    $this.f1p_1 = injectors;
  if (0 === (seen0 & 64))
    $this.g1p_1 = 0;
  else
    $this.g1p_1 = graphExtensionAccessors;
  if (0 === (seen0 & 128))
    $this.h1p_1 = 0;
  else
    $this.h1p_1 = graphExtensionFactories;
  if (0 === (seen0 & 256))
    $this.i1p_1 = 0;
  else
    $this.i1p_1 = includedGraphs;
  if (0 === (seen0 & 512))
    $this.j1p_1 = 0;
  else
    $this.j1p_1 = bindingContainers;
  if (0 === (seen0 & 1024))
    $this.k1p_1 = 0;
  else
    $this.k1p_1 = dynamicBindings;
  if (0 === (seen0 & 2048))
    $this.l1p_1 = 0;
  else
    $this.l1p_1 = graphPrivateKeys;
  if (0 === (seen0 & 4096))
    $this.m1p_1 = 0;
  else
    $this.m1p_1 = publishedBindsKeys;
  if (0 === (seen0 & 8192))
    $this.n1p_1 = 0;
  else
    $this.n1p_1 = populatedKeys;
  if (0 === (seen0 & 16384))
    $this.o1p_1 = 0;
  else
    $this.o1p_1 = validatedKeys;
  if (0 === (seen0 & 32768))
    $this.p1p_1 = 0;
  else
    $this.p1p_1 = reachableKeys;
  if (0 === (seen0 & 65536))
    $this.q1p_1 = 0;
  else
    $this.q1p_1 = deferredKeys;
  if (0 === (seen0 & 131072))
    $this.r1p_1 = 0;
  else
    $this.r1p_1 = unusedInputs;
  if (0 === (seen0 & 262144))
    $this.s1p_1 = 0;
  else
    $this.s1p_1 = providerProperties;
  if (0 === (seen0 & 524288))
    $this.t1p_1 = 0;
  else
    $this.t1p_1 = scopedProviderProperties;
  if (0 === (seen0 & 1048576))
    $this.u1p_1 = 0;
  else
    $this.u1p_1 = shards;
  if (0 === (seen0 & 2097152))
    $this.v1p_1 = new GraphOptimizationStatsMetadata();
  else
    $this.v1p_1 = optimizations;
  return $this;
}
function GraphStatsMetadata$GraphStatsMetadata_init_$Create$(seen0, providerFactories, bindsCallables, multibindsCallables, optionalBindings, accessors, injectors, graphExtensionAccessors, graphExtensionFactories, includedGraphs, bindingContainers, dynamicBindings, graphPrivateKeys, publishedBindsKeys, populatedKeys, validatedKeys, reachableKeys, deferredKeys, unusedInputs, providerProperties, scopedProviderProperties, shards, optimizations, serializationConstructorMarker) {
  return GraphStatsMetadata$GraphStatsMetadata_init_$Init$(seen0, providerFactories, bindsCallables, multibindsCallables, optionalBindings, accessors, injectors, graphExtensionAccessors, graphExtensionFactories, includedGraphs, bindingContainers, dynamicBindings, graphPrivateKeys, publishedBindsKeys, populatedKeys, validatedKeys, reachableKeys, deferredKeys, unusedInputs, providerProperties, scopedProviderProperties, shards, optimizations, serializationConstructorMarker, objectCreate(protoOf(GraphStatsMetadata)));
}
function GraphStatsMetadata(providerFactories, bindsCallables, multibindsCallables, optionalBindings, accessors, injectors, graphExtensionAccessors, graphExtensionFactories, includedGraphs, bindingContainers, dynamicBindings, graphPrivateKeys, publishedBindsKeys, populatedKeys, validatedKeys, reachableKeys, deferredKeys, unusedInputs, providerProperties, scopedProviderProperties, shards, optimizations) {
  providerFactories = providerFactories === VOID ? 0 : providerFactories;
  bindsCallables = bindsCallables === VOID ? 0 : bindsCallables;
  multibindsCallables = multibindsCallables === VOID ? 0 : multibindsCallables;
  optionalBindings = optionalBindings === VOID ? 0 : optionalBindings;
  accessors = accessors === VOID ? 0 : accessors;
  injectors = injectors === VOID ? 0 : injectors;
  graphExtensionAccessors = graphExtensionAccessors === VOID ? 0 : graphExtensionAccessors;
  graphExtensionFactories = graphExtensionFactories === VOID ? 0 : graphExtensionFactories;
  includedGraphs = includedGraphs === VOID ? 0 : includedGraphs;
  bindingContainers = bindingContainers === VOID ? 0 : bindingContainers;
  dynamicBindings = dynamicBindings === VOID ? 0 : dynamicBindings;
  graphPrivateKeys = graphPrivateKeys === VOID ? 0 : graphPrivateKeys;
  publishedBindsKeys = publishedBindsKeys === VOID ? 0 : publishedBindsKeys;
  populatedKeys = populatedKeys === VOID ? 0 : populatedKeys;
  validatedKeys = validatedKeys === VOID ? 0 : validatedKeys;
  reachableKeys = reachableKeys === VOID ? 0 : reachableKeys;
  deferredKeys = deferredKeys === VOID ? 0 : deferredKeys;
  unusedInputs = unusedInputs === VOID ? 0 : unusedInputs;
  providerProperties = providerProperties === VOID ? 0 : providerProperties;
  scopedProviderProperties = scopedProviderProperties === VOID ? 0 : scopedProviderProperties;
  shards = shards === VOID ? 0 : shards;
  optimizations = optimizations === VOID ? new GraphOptimizationStatsMetadata() : optimizations;
  this.a1p_1 = providerFactories;
  this.b1p_1 = bindsCallables;
  this.c1p_1 = multibindsCallables;
  this.d1p_1 = optionalBindings;
  this.e1p_1 = accessors;
  this.f1p_1 = injectors;
  this.g1p_1 = graphExtensionAccessors;
  this.h1p_1 = graphExtensionFactories;
  this.i1p_1 = includedGraphs;
  this.j1p_1 = bindingContainers;
  this.k1p_1 = dynamicBindings;
  this.l1p_1 = graphPrivateKeys;
  this.m1p_1 = publishedBindsKeys;
  this.n1p_1 = populatedKeys;
  this.o1p_1 = validatedKeys;
  this.p1p_1 = reachableKeys;
  this.q1p_1 = deferredKeys;
  this.r1p_1 = unusedInputs;
  this.s1p_1 = providerProperties;
  this.t1p_1 = scopedProviderProperties;
  this.u1p_1 = shards;
  this.v1p_1 = optimizations;
}
protoOf(GraphStatsMetadata).toString = function () {
  return 'GraphStatsMetadata(' + 'providerFactories=' + this.a1p_1 + ', ' + 'bindsCallables=' + this.b1p_1 + ', ' + 'multibindsCallables=' + this.c1p_1 + ', ' + 'optionalBindings=' + this.d1p_1 + ', ' + 'accessors=' + this.e1p_1 + ', ' + 'injectors=' + this.f1p_1 + ', ' + 'graphExtensionAccessors=' + this.g1p_1 + ', ' + 'graphExtensionFactories=' + this.h1p_1 + ', ' + 'includedGraphs=' + this.i1p_1 + ', ' + 'bindingContainers=' + this.j1p_1 + ', ' + 'dynamicBindings=' + this.k1p_1 + ', ' + 'graphPrivateKeys=' + this.l1p_1 + ', ' + 'publishedBindsKeys=' + this.m1p_1 + ', ' + 'populatedKeys=' + this.n1p_1 + ', ' + 'validatedKeys=' + this.o1p_1 + ', ' + 'reachableKeys=' + this.p1p_1 + ', ' + 'deferredKeys=' + this.q1p_1 + ', ' + 'unusedInputs=' + this.r1p_1 + ', ' + 'providerProperties=' + this.s1p_1 + ', ' + 'scopedProviderProperties=' + this.t1p_1 + ', ' + 'shards=' + this.u1p_1 + ', ' + 'optimizations=' + this.v1p_1.toString() + ')';
};
protoOf(GraphStatsMetadata).hashCode = function () {
  var result = this.a1p_1;
  result = imul(result, 31) + this.b1p_1 | 0;
  result = imul(result, 31) + this.c1p_1 | 0;
  result = imul(result, 31) + this.d1p_1 | 0;
  result = imul(result, 31) + this.e1p_1 | 0;
  result = imul(result, 31) + this.f1p_1 | 0;
  result = imul(result, 31) + this.g1p_1 | 0;
  result = imul(result, 31) + this.h1p_1 | 0;
  result = imul(result, 31) + this.i1p_1 | 0;
  result = imul(result, 31) + this.j1p_1 | 0;
  result = imul(result, 31) + this.k1p_1 | 0;
  result = imul(result, 31) + this.l1p_1 | 0;
  result = imul(result, 31) + this.m1p_1 | 0;
  result = imul(result, 31) + this.n1p_1 | 0;
  result = imul(result, 31) + this.o1p_1 | 0;
  result = imul(result, 31) + this.p1p_1 | 0;
  result = imul(result, 31) + this.q1p_1 | 0;
  result = imul(result, 31) + this.r1p_1 | 0;
  result = imul(result, 31) + this.s1p_1 | 0;
  result = imul(result, 31) + this.t1p_1 | 0;
  result = imul(result, 31) + this.u1p_1 | 0;
  result = imul(result, 31) + this.v1p_1.hashCode() | 0;
  return result;
};
protoOf(GraphStatsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphStatsMetadata))
    return false;
  if (!(this.a1p_1 === other.a1p_1))
    return false;
  if (!(this.b1p_1 === other.b1p_1))
    return false;
  if (!(this.c1p_1 === other.c1p_1))
    return false;
  if (!(this.d1p_1 === other.d1p_1))
    return false;
  if (!(this.e1p_1 === other.e1p_1))
    return false;
  if (!(this.f1p_1 === other.f1p_1))
    return false;
  if (!(this.g1p_1 === other.g1p_1))
    return false;
  if (!(this.h1p_1 === other.h1p_1))
    return false;
  if (!(this.i1p_1 === other.i1p_1))
    return false;
  if (!(this.j1p_1 === other.j1p_1))
    return false;
  if (!(this.k1p_1 === other.k1p_1))
    return false;
  if (!(this.l1p_1 === other.l1p_1))
    return false;
  if (!(this.m1p_1 === other.m1p_1))
    return false;
  if (!(this.n1p_1 === other.n1p_1))
    return false;
  if (!(this.o1p_1 === other.o1p_1))
    return false;
  if (!(this.p1p_1 === other.p1p_1))
    return false;
  if (!(this.q1p_1 === other.q1p_1))
    return false;
  if (!(this.r1p_1 === other.r1p_1))
    return false;
  if (!(this.s1p_1 === other.s1p_1))
    return false;
  if (!(this.t1p_1 === other.t1p_1))
    return false;
  if (!(this.u1p_1 === other.u1p_1))
    return false;
  if (!this.v1p_1.equals(other.v1p_1))
    return false;
  return true;
};
var BindingMetadata$Companion$instance;
function BindingMetadata$Companion$getInstance() {
  BindingMetadata$static_init();
  return BindingMetadata$Companion$instance;
}
function BindingMetadata$Companion$BindingMetadata$Companion$$childSerializers$_anonymous__e7n2ny() {
  return new ArrayListSerializer(DependencyMetadata$$serializer$getInstance());
}
var BindingMetadata$$serializer$instance;
function BindingMetadata$$serializer$getInstance() {
  if (BindingMetadata$$serializer$instance == null)
    new BindingMetadata$$serializer();
  return BindingMetadata$$serializer$instance;
}
var BindingMetadata$static_init_state;
function BindingMetadata$static_init() {
  var state = BindingMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(BindingMetadata);
  }
  BindingMetadata$static_init_state = 0;
  try {
    if (BindingMetadata$Companion$instance == null)
      new BindingMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    BindingMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function BindingMetadata$Companion() {
  BindingMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.w1p_1 = [null, null, null, null, null, lazy(tmp, BindingMetadata$Companion$BindingMetadata$Companion$$childSerializers$_anonymous__e7n2ny), null, null, null, null, null, null, null, null, null, null, null, null];
}
function BindingMetadata$$serializer() {
  BindingMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.BindingMetadata', this, 18);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('bindingKind', false);
  tmp0_serialDesc.bt('scope', true);
  tmp0_serialDesc.bt('isScoped', false);
  tmp0_serialDesc.bt('nameHint', false);
  tmp0_serialDesc.bt('dependencies', false);
  tmp0_serialDesc.bt('origin', true);
  tmp0_serialDesc.bt('declaration', true);
  tmp0_serialDesc.bt('multibinding', true);
  tmp0_serialDesc.bt('optionalWrapper', true);
  tmp0_serialDesc.bt('aliasTarget', true);
  tmp0_serialDesc.bt('isSynthetic', true);
  tmp0_serialDesc.bt('assistedTarget', true);
  tmp0_serialDesc.bt('isGraphInput', true);
  tmp0_serialDesc.bt('extensionType', true);
  tmp0_serialDesc.bt('graphDependency', true);
  tmp0_serialDesc.bt('renderedKey', true);
  tmp0_serialDesc.bt('derivedFrom', true);
  this.x1p_1 = tmp0_serialDesc;
}
protoOf(BindingMetadata$$serializer).y1p = function (encoder, value) {
  var tmp0_desc = this.x1p_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = BindingMetadata$Companion$getInstance().w1p_1;
  tmp1_output.ym(tmp0_desc, 0, value.a1k_1);
  tmp1_output.ym(tmp0_desc, 1, value.b1k_1);
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.c1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, StringSerializer$getInstance(), value.c1k_1);
  }
  tmp1_output.qm(tmp0_desc, 3, value.d1k_1);
  tmp1_output.ym(tmp0_desc, 4, value.e1k_1);
  tmp1_output.an(tmp0_desc, 5, tmp2_cached[5].d2(), value.f1k_1);
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.g1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 6, StringSerializer$getInstance(), value.g1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !(value.h1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 7, StringSerializer$getInstance(), value.h1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 8) ? true : !(value.i1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), value.i1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 9) ? true : !(value.j1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), value.j1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 10) ? true : !(value.k1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 10, StringSerializer$getInstance(), value.k1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 11) ? true : !(value.l1k_1 === false)) {
    tmp1_output.qm(tmp0_desc, 11, value.l1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 12) ? true : !(value.m1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 12, AssistedTargetMetadata$$serializer$getInstance(), value.m1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 13) ? true : !(value.n1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 13, BooleanSerializer$getInstance(), value.n1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 14) ? true : !(value.o1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 14, StringSerializer$getInstance(), value.o1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 15) ? true : !(value.p1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 15, GraphDependencyMetadata$$serializer$getInstance(), value.p1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 16) ? true : !(value.q1k_1 === value.a1k_1)) {
    tmp1_output.ym(tmp0_desc, 16, value.q1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 17) ? true : !(value.r1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 17, DerivedFromMetadata$$serializer$getInstance(), value.r1k_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(BindingMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.y1p(encoder, tmp instanceof BindingMetadata ? tmp : THROW_CCE());
};
protoOf(BindingMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.x1p_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = false;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_local6 = null;
  var tmp11_local7 = null;
  var tmp12_local8 = null;
  var tmp13_local9 = null;
  var tmp14_local10 = null;
  var tmp15_local11 = false;
  var tmp16_local12 = null;
  var tmp17_local13 = null;
  var tmp18_local14 = null;
  var tmp19_local15 = null;
  var tmp20_local16 = null;
  var tmp21_local17 = null;
  var tmp22_input = decoder.jl(tmp0_desc);
  var tmp23_cached = BindingMetadata$Companion$getInstance().w1p_1;
  if (tmp22_input.zl()) {
    tmp4_local0 = tmp22_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp22_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp22_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp22_input.ll(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp22_input.tl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp22_input.vl(tmp0_desc, 5, tmp23_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp22_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp22_input.xl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp22_input.xl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp22_input.xl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp22_input.xl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp22_input.ll(tmp0_desc, 11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp22_input.xl(tmp0_desc, 12, AssistedTargetMetadata$$serializer$getInstance(), tmp16_local12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
    tmp17_local13 = tmp22_input.xl(tmp0_desc, 13, BooleanSerializer$getInstance(), tmp17_local13);
    tmp3_bitMask0 = tmp3_bitMask0 | 8192;
    tmp18_local14 = tmp22_input.xl(tmp0_desc, 14, StringSerializer$getInstance(), tmp18_local14);
    tmp3_bitMask0 = tmp3_bitMask0 | 16384;
    tmp19_local15 = tmp22_input.xl(tmp0_desc, 15, GraphDependencyMetadata$$serializer$getInstance(), tmp19_local15);
    tmp3_bitMask0 = tmp3_bitMask0 | 32768;
    tmp20_local16 = tmp22_input.tl(tmp0_desc, 16);
    tmp3_bitMask0 = tmp3_bitMask0 | 65536;
    tmp21_local17 = tmp22_input.xl(tmp0_desc, 17, DerivedFromMetadata$$serializer$getInstance(), tmp21_local17);
    tmp3_bitMask0 = tmp3_bitMask0 | 131072;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp22_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp22_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp22_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp22_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp22_input.ll(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp22_input.tl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp22_input.vl(tmp0_desc, 5, tmp23_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp22_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp22_input.xl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp22_input.xl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp22_input.xl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp22_input.xl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp22_input.ll(tmp0_desc, 11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp22_input.xl(tmp0_desc, 12, AssistedTargetMetadata$$serializer$getInstance(), tmp16_local12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        case 13:
          tmp17_local13 = tmp22_input.xl(tmp0_desc, 13, BooleanSerializer$getInstance(), tmp17_local13);
          tmp3_bitMask0 = tmp3_bitMask0 | 8192;
          break;
        case 14:
          tmp18_local14 = tmp22_input.xl(tmp0_desc, 14, StringSerializer$getInstance(), tmp18_local14);
          tmp3_bitMask0 = tmp3_bitMask0 | 16384;
          break;
        case 15:
          tmp19_local15 = tmp22_input.xl(tmp0_desc, 15, GraphDependencyMetadata$$serializer$getInstance(), tmp19_local15);
          tmp3_bitMask0 = tmp3_bitMask0 | 32768;
          break;
        case 16:
          tmp20_local16 = tmp22_input.tl(tmp0_desc, 16);
          tmp3_bitMask0 = tmp3_bitMask0 | 65536;
          break;
        case 17:
          tmp21_local17 = tmp22_input.xl(tmp0_desc, 17, DerivedFromMetadata$$serializer$getInstance(), tmp21_local17);
          tmp3_bitMask0 = tmp3_bitMask0 | 131072;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp22_input.kl(tmp0_desc);
  return BindingMetadata$BindingMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, tmp17_local13, tmp18_local14, tmp19_local15, tmp20_local16, tmp21_local17, null);
};
protoOf(BindingMetadata$$serializer).hi = function () {
  return this.x1p_1;
};
protoOf(BindingMetadata$$serializer).qt = function () {
  var tmp0_cached = BindingMetadata$Companion$getInstance().w1p_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[5].d2(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(MultibindingMetadata$$serializer$getInstance()), get_nullable(OptionalWrapperMetadata$$serializer$getInstance()), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), get_nullable(AssistedTargetMetadata$$serializer$getInstance()), get_nullable(BooleanSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(GraphDependencyMetadata$$serializer$getInstance()), StringSerializer$getInstance(), get_nullable(DerivedFromMetadata$$serializer$getInstance())];
};
function BindingMetadata$BindingMetadata_init_$Init$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, aliasTarget, isSynthetic, assistedTarget, isGraphInput, extensionType, graphDependency, renderedKey, derivedFrom, serializationConstructorMarker, $this) {
  BindingMetadata$static_init();
  if (!(59 === (59 & seen0))) {
    throwMissingFieldException(seen0, 59, BindingMetadata$$serializer$getInstance().x1p_1);
  }
  $this.a1k_1 = key;
  $this.b1k_1 = bindingKind;
  if (0 === (seen0 & 4))
    $this.c1k_1 = null;
  else
    $this.c1k_1 = scope;
  $this.d1k_1 = isScoped;
  $this.e1k_1 = nameHint;
  $this.f1k_1 = dependencies;
  if (0 === (seen0 & 64))
    $this.g1k_1 = null;
  else
    $this.g1k_1 = origin;
  if (0 === (seen0 & 128))
    $this.h1k_1 = null;
  else
    $this.h1k_1 = declaration;
  if (0 === (seen0 & 256))
    $this.i1k_1 = null;
  else
    $this.i1k_1 = multibinding;
  if (0 === (seen0 & 512))
    $this.j1k_1 = null;
  else
    $this.j1k_1 = optionalWrapper;
  if (0 === (seen0 & 1024))
    $this.k1k_1 = null;
  else
    $this.k1k_1 = aliasTarget;
  if (0 === (seen0 & 2048))
    $this.l1k_1 = false;
  else
    $this.l1k_1 = isSynthetic;
  if (0 === (seen0 & 4096))
    $this.m1k_1 = null;
  else
    $this.m1k_1 = assistedTarget;
  if (0 === (seen0 & 8192))
    $this.n1k_1 = null;
  else
    $this.n1k_1 = isGraphInput;
  if (0 === (seen0 & 16384))
    $this.o1k_1 = null;
  else
    $this.o1k_1 = extensionType;
  if (0 === (seen0 & 32768))
    $this.p1k_1 = null;
  else
    $this.p1k_1 = graphDependency;
  if (0 === (seen0 & 65536))
    $this.q1k_1 = $this.a1k_1;
  else
    $this.q1k_1 = renderedKey;
  if (0 === (seen0 & 131072))
    $this.r1k_1 = null;
  else
    $this.r1k_1 = derivedFrom;
  return $this;
}
function BindingMetadata$BindingMetadata_init_$Create$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, aliasTarget, isSynthetic, assistedTarget, isGraphInput, extensionType, graphDependency, renderedKey, derivedFrom, serializationConstructorMarker) {
  return BindingMetadata$BindingMetadata_init_$Init$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, aliasTarget, isSynthetic, assistedTarget, isGraphInput, extensionType, graphDependency, renderedKey, derivedFrom, serializationConstructorMarker, objectCreate(protoOf(BindingMetadata)));
}
function BindingMetadata(key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, aliasTarget, isSynthetic, assistedTarget, isGraphInput, extensionType, graphDependency, renderedKey, derivedFrom) {
  BindingMetadata$Companion$getInstance();
  scope = scope === VOID ? null : scope;
  origin = origin === VOID ? null : origin;
  declaration = declaration === VOID ? null : declaration;
  multibinding = multibinding === VOID ? null : multibinding;
  optionalWrapper = optionalWrapper === VOID ? null : optionalWrapper;
  aliasTarget = aliasTarget === VOID ? null : aliasTarget;
  isSynthetic = isSynthetic === VOID ? false : isSynthetic;
  assistedTarget = assistedTarget === VOID ? null : assistedTarget;
  isGraphInput = isGraphInput === VOID ? null : isGraphInput;
  extensionType = extensionType === VOID ? null : extensionType;
  graphDependency = graphDependency === VOID ? null : graphDependency;
  renderedKey = renderedKey === VOID ? key : renderedKey;
  derivedFrom = derivedFrom === VOID ? null : derivedFrom;
  BindingMetadata$static_init();
  this.a1k_1 = key;
  this.b1k_1 = bindingKind;
  this.c1k_1 = scope;
  this.d1k_1 = isScoped;
  this.e1k_1 = nameHint;
  this.f1k_1 = dependencies;
  this.g1k_1 = origin;
  this.h1k_1 = declaration;
  this.i1k_1 = multibinding;
  this.j1k_1 = optionalWrapper;
  this.k1k_1 = aliasTarget;
  this.l1k_1 = isSynthetic;
  this.m1k_1 = assistedTarget;
  this.n1k_1 = isGraphInput;
  this.o1k_1 = extensionType;
  this.p1k_1 = graphDependency;
  this.q1k_1 = renderedKey;
  this.r1k_1 = derivedFrom;
}
protoOf(BindingMetadata).toString = function () {
  return 'BindingMetadata(' + 'key=' + this.a1k_1 + ', ' + 'bindingKind=' + this.b1k_1 + ', ' + 'scope=' + this.c1k_1 + ', ' + 'isScoped=' + this.d1k_1 + ', ' + 'nameHint=' + this.e1k_1 + ', ' + 'dependencies=' + toString(this.f1k_1) + ', ' + 'origin=' + this.g1k_1 + ', ' + 'declaration=' + this.h1k_1 + ', ' + 'multibinding=' + toString_0(this.i1k_1) + ', ' + 'optionalWrapper=' + toString_0(this.j1k_1) + ', ' + 'aliasTarget=' + this.k1k_1 + ', ' + 'isSynthetic=' + this.l1k_1 + ', ' + 'assistedTarget=' + toString_0(this.m1k_1) + ', ' + 'isGraphInput=' + this.n1k_1 + ', ' + 'extensionType=' + this.o1k_1 + ', ' + 'graphDependency=' + toString_0(this.p1k_1) + ', ' + 'renderedKey=' + this.q1k_1 + ', ' + 'derivedFrom=' + toString_0(this.r1k_1) + ')';
};
protoOf(BindingMetadata).hashCode = function () {
  var result = getStringHashCode(this.a1k_1);
  result = imul(result, 31) + getStringHashCode(this.b1k_1) | 0;
  result = imul(result, 31) + (this.c1k_1 == null ? 0 : getStringHashCode(this.c1k_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.d1k_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.e1k_1) | 0;
  result = imul(result, 31) + hashCode(this.f1k_1) | 0;
  result = imul(result, 31) + (this.g1k_1 == null ? 0 : getStringHashCode(this.g1k_1)) | 0;
  result = imul(result, 31) + (this.h1k_1 == null ? 0 : getStringHashCode(this.h1k_1)) | 0;
  result = imul(result, 31) + (this.i1k_1 == null ? 0 : this.i1k_1.hashCode()) | 0;
  result = imul(result, 31) + (this.j1k_1 == null ? 0 : this.j1k_1.hashCode()) | 0;
  result = imul(result, 31) + (this.k1k_1 == null ? 0 : getStringHashCode(this.k1k_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.l1k_1) | 0;
  result = imul(result, 31) + (this.m1k_1 == null ? 0 : this.m1k_1.hashCode()) | 0;
  result = imul(result, 31) + (this.n1k_1 == null ? 0 : getBooleanHashCode(this.n1k_1)) | 0;
  result = imul(result, 31) + (this.o1k_1 == null ? 0 : getStringHashCode(this.o1k_1)) | 0;
  result = imul(result, 31) + (this.p1k_1 == null ? 0 : this.p1k_1.hashCode()) | 0;
  result = imul(result, 31) + getStringHashCode(this.q1k_1) | 0;
  result = imul(result, 31) + (this.r1k_1 == null ? 0 : this.r1k_1.hashCode()) | 0;
  return result;
};
protoOf(BindingMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingMetadata))
    return false;
  if (!(this.a1k_1 === other.a1k_1))
    return false;
  if (!(this.b1k_1 === other.b1k_1))
    return false;
  if (!(this.c1k_1 == other.c1k_1))
    return false;
  if (!(this.d1k_1 === other.d1k_1))
    return false;
  if (!(this.e1k_1 === other.e1k_1))
    return false;
  if (!equals(this.f1k_1, other.f1k_1))
    return false;
  if (!(this.g1k_1 == other.g1k_1))
    return false;
  if (!(this.h1k_1 == other.h1k_1))
    return false;
  if (!equals(this.i1k_1, other.i1k_1))
    return false;
  if (!equals(this.j1k_1, other.j1k_1))
    return false;
  if (!(this.k1k_1 == other.k1k_1))
    return false;
  if (!(this.l1k_1 === other.l1k_1))
    return false;
  if (!equals(this.m1k_1, other.m1k_1))
    return false;
  if (!(this.n1k_1 == other.n1k_1))
    return false;
  if (!(this.o1k_1 == other.o1k_1))
    return false;
  if (!equals(this.p1k_1, other.p1k_1))
    return false;
  if (!(this.q1k_1 === other.q1k_1))
    return false;
  if (!equals(this.r1k_1, other.r1k_1))
    return false;
  return true;
};
var IncludedGraphMetadata$$serializer$instance;
function IncludedGraphMetadata$$serializer$getInstance() {
  if (IncludedGraphMetadata$$serializer$instance == null)
    new IncludedGraphMetadata$$serializer();
  return IncludedGraphMetadata$$serializer$instance;
}
function IncludedGraphMetadata$$serializer() {
  IncludedGraphMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.IncludedGraphMetadata', this, 2);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('graph', false);
  this.z1p_1 = tmp0_serialDesc;
}
protoOf(IncludedGraphMetadata$$serializer).a1q = function (encoder, value) {
  var tmp0_desc = this.z1p_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.b1q_1);
  tmp1_output.ym(tmp0_desc, 1, value.c1q_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(IncludedGraphMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.a1q(encoder, tmp instanceof IncludedGraphMetadata ? tmp : THROW_CCE());
};
protoOf(IncludedGraphMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.z1p_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return IncludedGraphMetadata$IncludedGraphMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(IncludedGraphMetadata$$serializer).hi = function () {
  return this.z1p_1;
};
protoOf(IncludedGraphMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance()];
};
function IncludedGraphMetadata$IncludedGraphMetadata_init_$Init$(seen0, key, graph, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, IncludedGraphMetadata$$serializer$getInstance().z1p_1);
  }
  $this.b1q_1 = key;
  $this.c1q_1 = graph;
  return $this;
}
function IncludedGraphMetadata$IncludedGraphMetadata_init_$Create$(seen0, key, graph, serializationConstructorMarker) {
  return IncludedGraphMetadata$IncludedGraphMetadata_init_$Init$(seen0, key, graph, serializationConstructorMarker, objectCreate(protoOf(IncludedGraphMetadata)));
}
function IncludedGraphMetadata() {
}
protoOf(IncludedGraphMetadata).toString = function () {
  return 'IncludedGraphMetadata(' + 'key=' + this.b1q_1 + ', ' + 'graph=' + this.c1q_1 + ')';
};
protoOf(IncludedGraphMetadata).hashCode = function () {
  var result = getStringHashCode(this.b1q_1);
  result = imul(result, 31) + getStringHashCode(this.c1q_1) | 0;
  return result;
};
protoOf(IncludedGraphMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof IncludedGraphMetadata))
    return false;
  if (!(this.b1q_1 === other.b1q_1))
    return false;
  if (!(this.c1q_1 === other.c1q_1))
    return false;
  return true;
};
var GraphDependencyMetadata$Companion$instance;
var GraphDependencyMetadata$$serializer$instance;
function GraphDependencyMetadata$$serializer$getInstance() {
  if (GraphDependencyMetadata$$serializer$instance == null)
    new GraphDependencyMetadata$$serializer();
  return GraphDependencyMetadata$$serializer$instance;
}
function GraphDependencyMetadata$Companion() {
}
function GraphDependencyMetadata$$serializer() {
  GraphDependencyMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphDependencyMetadata', this, 3);
  tmp0_serialDesc.bt('ownerKey', false);
  tmp0_serialDesc.bt('ownerGraph', true);
  tmp0_serialDesc.bt('fromParent', true);
  this.d1q_1 = tmp0_serialDesc;
}
protoOf(GraphDependencyMetadata$$serializer).e1q = function (encoder, value) {
  var tmp0_desc = this.d1q_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.f1q_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.g1q_1 == null)) {
    tmp1_output.cn(tmp0_desc, 1, StringSerializer$getInstance(), value.g1q_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.h1q_1 === false)) {
    tmp1_output.qm(tmp0_desc, 2, value.h1q_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(GraphDependencyMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.e1q(encoder, tmp instanceof GraphDependencyMetadata ? tmp : THROW_CCE());
};
protoOf(GraphDependencyMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.d1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_input = decoder.jl(tmp0_desc);
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.xl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.ll(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.xl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.ll(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return GraphDependencyMetadata$GraphDependencyMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(GraphDependencyMetadata$$serializer).hi = function () {
  return this.d1q_1;
};
protoOf(GraphDependencyMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance()];
};
function GraphDependencyMetadata$GraphDependencyMetadata_init_$Init$(seen0, ownerKey, ownerGraph, fromParent, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, GraphDependencyMetadata$$serializer$getInstance().d1q_1);
  }
  $this.f1q_1 = ownerKey;
  if (0 === (seen0 & 2))
    $this.g1q_1 = null;
  else
    $this.g1q_1 = ownerGraph;
  if (0 === (seen0 & 4))
    $this.h1q_1 = false;
  else
    $this.h1q_1 = fromParent;
  return $this;
}
function GraphDependencyMetadata$GraphDependencyMetadata_init_$Create$(seen0, ownerKey, ownerGraph, fromParent, serializationConstructorMarker) {
  return GraphDependencyMetadata$GraphDependencyMetadata_init_$Init$(seen0, ownerKey, ownerGraph, fromParent, serializationConstructorMarker, objectCreate(protoOf(GraphDependencyMetadata)));
}
function GraphDependencyMetadata(ownerKey, ownerGraph, fromParent) {
  ownerGraph = ownerGraph === VOID ? null : ownerGraph;
  fromParent = fromParent === VOID ? false : fromParent;
  this.f1q_1 = ownerKey;
  this.g1q_1 = ownerGraph;
  this.h1q_1 = fromParent;
}
protoOf(GraphDependencyMetadata).toString = function () {
  return 'GraphDependencyMetadata(' + 'ownerKey=' + this.f1q_1 + ', ' + 'ownerGraph=' + this.g1q_1 + ', ' + 'fromParent=' + this.h1q_1 + ')';
};
protoOf(GraphDependencyMetadata).hashCode = function () {
  var result = getStringHashCode(this.f1q_1);
  result = imul(result, 31) + (this.g1q_1 == null ? 0 : getStringHashCode(this.g1q_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.h1q_1) | 0;
  return result;
};
protoOf(GraphDependencyMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphDependencyMetadata))
    return false;
  if (!(this.f1q_1 === other.f1q_1))
    return false;
  if (!(this.g1q_1 == other.g1q_1))
    return false;
  if (!(this.h1q_1 === other.h1q_1))
    return false;
  return true;
};
var DependencyMetadata$Companion$instance;
var DependencyMetadata$$serializer$instance;
function DependencyMetadata$$serializer$getInstance() {
  if (DependencyMetadata$$serializer$instance == null)
    new DependencyMetadata$$serializer();
  return DependencyMetadata$$serializer$instance;
}
function DependencyMetadata$Companion() {
}
function DependencyMetadata$$serializer() {
  DependencyMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DependencyMetadata', this, 4);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('hasDefault', false);
  tmp0_serialDesc.bt('wrapperType', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.i1q_1 = tmp0_serialDesc;
}
protoOf(DependencyMetadata$$serializer).j1q = function (encoder, value) {
  var tmp0_desc = this.i1q_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.s1k_1);
  tmp1_output.qm(tmp0_desc, 1, value.t1k_1);
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.u1k_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, StringSerializer$getInstance(), value.u1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.v1k_1 === value.s1k_1)) {
    tmp1_output.ym(tmp0_desc, 3, value.v1k_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(DependencyMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.j1q(encoder, tmp instanceof DependencyMetadata ? tmp : THROW_CCE());
};
protoOf(DependencyMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.i1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_input = decoder.jl(tmp0_desc);
  if (tmp8_input.zl()) {
    tmp4_local0 = tmp8_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.ll(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.tl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.ll(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.tl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.kl(tmp0_desc);
  return DependencyMetadata$DependencyMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(DependencyMetadata$$serializer).hi = function () {
  return this.i1q_1;
};
protoOf(DependencyMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), StringSerializer$getInstance()];
};
function DependencyMetadata$DependencyMetadata_init_$Init$(seen0, key, hasDefault, wrapperType, renderedKey, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, DependencyMetadata$$serializer$getInstance().i1q_1);
  }
  $this.s1k_1 = key;
  $this.t1k_1 = hasDefault;
  if (0 === (seen0 & 4))
    $this.u1k_1 = null;
  else
    $this.u1k_1 = wrapperType;
  if (0 === (seen0 & 8))
    $this.v1k_1 = $this.s1k_1;
  else
    $this.v1k_1 = renderedKey;
  return $this;
}
function DependencyMetadata$DependencyMetadata_init_$Create$(seen0, key, hasDefault, wrapperType, renderedKey, serializationConstructorMarker) {
  return DependencyMetadata$DependencyMetadata_init_$Init$(seen0, key, hasDefault, wrapperType, renderedKey, serializationConstructorMarker, objectCreate(protoOf(DependencyMetadata)));
}
function DependencyMetadata(key, hasDefault, wrapperType, renderedKey) {
  wrapperType = wrapperType === VOID ? null : wrapperType;
  renderedKey = renderedKey === VOID ? key : renderedKey;
  this.s1k_1 = key;
  this.t1k_1 = hasDefault;
  this.u1k_1 = wrapperType;
  this.v1k_1 = renderedKey;
}
protoOf(DependencyMetadata).w1k = function () {
  return !(this.u1k_1 == null);
};
protoOf(DependencyMetadata).toString = function () {
  return 'DependencyMetadata(' + 'key=' + this.s1k_1 + ', ' + 'hasDefault=' + this.t1k_1 + ', ' + 'wrapperType=' + this.u1k_1 + ', ' + 'renderedKey=' + this.v1k_1 + ')';
};
protoOf(DependencyMetadata).hashCode = function () {
  var result = getStringHashCode(this.s1k_1);
  result = imul(result, 31) + getBooleanHashCode(this.t1k_1) | 0;
  result = imul(result, 31) + (this.u1k_1 == null ? 0 : getStringHashCode(this.u1k_1)) | 0;
  result = imul(result, 31) + getStringHashCode(this.v1k_1) | 0;
  return result;
};
protoOf(DependencyMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DependencyMetadata))
    return false;
  if (!(this.s1k_1 === other.s1k_1))
    return false;
  if (!(this.t1k_1 === other.t1k_1))
    return false;
  if (!(this.u1k_1 == other.u1k_1))
    return false;
  if (!(this.v1k_1 === other.v1k_1))
    return false;
  return true;
};
var AccessorMetadata$Companion$instance;
var AccessorMetadata$$serializer$instance;
function AccessorMetadata$$serializer$getInstance() {
  if (AccessorMetadata$$serializer$instance == null)
    new AccessorMetadata$$serializer();
  return AccessorMetadata$$serializer$instance;
}
function AccessorMetadata$Companion() {
}
function AccessorMetadata$$serializer() {
  AccessorMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.AccessorMetadata', this, 10);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('isDeferrable', true);
  tmp0_serialDesc.bt('wrapperType', true);
  tmp0_serialDesc.bt('name', true);
  tmp0_serialDesc.bt('isProperty', true);
  tmp0_serialDesc.bt('isInherited', true);
  tmp0_serialDesc.bt('declaringGraph', true);
  tmp0_serialDesc.bt('declaringType', true);
  tmp0_serialDesc.bt('origin', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.k1q_1 = tmp0_serialDesc;
}
protoOf(AccessorMetadata$$serializer).l1q = function (encoder, value) {
  var tmp0_desc = this.k1q_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.g1l_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.h1l_1 === false)) {
    tmp1_output.qm(tmp0_desc, 1, value.h1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.i1l_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, StringSerializer$getInstance(), value.i1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.j1l_1 == null)) {
    tmp1_output.cn(tmp0_desc, 3, StringSerializer$getInstance(), value.j1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.k1l_1 === false)) {
    tmp1_output.qm(tmp0_desc, 4, value.k1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 5) ? true : !(value.l1l_1 === false)) {
    tmp1_output.qm(tmp0_desc, 5, value.l1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.m1l_1 == null)) {
    tmp1_output.cn(tmp0_desc, 6, StringSerializer$getInstance(), value.m1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !(value.n1l_1 == null)) {
    tmp1_output.cn(tmp0_desc, 7, StringSerializer$getInstance(), value.n1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 8) ? true : !(value.o1l_1 == null)) {
    tmp1_output.cn(tmp0_desc, 8, StringSerializer$getInstance(), value.o1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 9) ? true : !(value.p1l_1 === value.g1l_1)) {
    tmp1_output.ym(tmp0_desc, 9, value.p1l_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(AccessorMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.l1q(encoder, tmp instanceof AccessorMetadata ? tmp : THROW_CCE());
};
protoOf(AccessorMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.k1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_local4 = false;
  var tmp9_local5 = false;
  var tmp10_local6 = null;
  var tmp11_local7 = null;
  var tmp12_local8 = null;
  var tmp13_local9 = null;
  var tmp14_input = decoder.jl(tmp0_desc);
  if (tmp14_input.zl()) {
    tmp4_local0 = tmp14_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp14_input.ll(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp14_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp14_input.xl(tmp0_desc, 3, StringSerializer$getInstance(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp14_input.ll(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp14_input.ll(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp14_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp14_input.xl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp14_input.xl(tmp0_desc, 8, StringSerializer$getInstance(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp14_input.tl(tmp0_desc, 9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp14_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp14_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp14_input.ll(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp14_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp14_input.xl(tmp0_desc, 3, StringSerializer$getInstance(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp14_input.ll(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp14_input.ll(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp14_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp14_input.xl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp14_input.xl(tmp0_desc, 8, StringSerializer$getInstance(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp14_input.tl(tmp0_desc, 9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp14_input.kl(tmp0_desc);
  return AccessorMetadata$AccessorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, null);
};
protoOf(AccessorMetadata$$serializer).hi = function () {
  return this.k1q_1;
};
protoOf(AccessorMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), StringSerializer$getInstance()];
};
function AccessorMetadata$AccessorMetadata_init_$Init$(seen0, key, isDeferrable, wrapperType, name, isProperty, isInherited, declaringGraph, declaringType, origin, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, AccessorMetadata$$serializer$getInstance().k1q_1);
  }
  $this.g1l_1 = key;
  if (0 === (seen0 & 2))
    $this.h1l_1 = false;
  else
    $this.h1l_1 = isDeferrable;
  if (0 === (seen0 & 4))
    $this.i1l_1 = null;
  else
    $this.i1l_1 = wrapperType;
  if (0 === (seen0 & 8))
    $this.j1l_1 = null;
  else
    $this.j1l_1 = name;
  if (0 === (seen0 & 16))
    $this.k1l_1 = false;
  else
    $this.k1l_1 = isProperty;
  if (0 === (seen0 & 32))
    $this.l1l_1 = false;
  else
    $this.l1l_1 = isInherited;
  if (0 === (seen0 & 64))
    $this.m1l_1 = null;
  else
    $this.m1l_1 = declaringGraph;
  if (0 === (seen0 & 128))
    $this.n1l_1 = null;
  else
    $this.n1l_1 = declaringType;
  if (0 === (seen0 & 256))
    $this.o1l_1 = null;
  else
    $this.o1l_1 = origin;
  if (0 === (seen0 & 512))
    $this.p1l_1 = $this.g1l_1;
  else
    $this.p1l_1 = renderedKey;
  return $this;
}
function AccessorMetadata$AccessorMetadata_init_$Create$(seen0, key, isDeferrable, wrapperType, name, isProperty, isInherited, declaringGraph, declaringType, origin, renderedKey, serializationConstructorMarker) {
  return AccessorMetadata$AccessorMetadata_init_$Init$(seen0, key, isDeferrable, wrapperType, name, isProperty, isInherited, declaringGraph, declaringType, origin, renderedKey, serializationConstructorMarker, objectCreate(protoOf(AccessorMetadata)));
}
function AccessorMetadata(key, isDeferrable, wrapperType, name, isProperty, isInherited, declaringGraph, declaringType, origin, renderedKey) {
  isDeferrable = isDeferrable === VOID ? false : isDeferrable;
  wrapperType = wrapperType === VOID ? null : wrapperType;
  name = name === VOID ? null : name;
  isProperty = isProperty === VOID ? false : isProperty;
  isInherited = isInherited === VOID ? false : isInherited;
  declaringGraph = declaringGraph === VOID ? null : declaringGraph;
  declaringType = declaringType === VOID ? null : declaringType;
  origin = origin === VOID ? null : origin;
  renderedKey = renderedKey === VOID ? key : renderedKey;
  this.g1l_1 = key;
  this.h1l_1 = isDeferrable;
  this.i1l_1 = wrapperType;
  this.j1l_1 = name;
  this.k1l_1 = isProperty;
  this.l1l_1 = isInherited;
  this.m1l_1 = declaringGraph;
  this.n1l_1 = declaringType;
  this.o1l_1 = origin;
  this.p1l_1 = renderedKey;
}
protoOf(AccessorMetadata).toString = function () {
  return 'AccessorMetadata(' + 'key=' + this.g1l_1 + ', ' + 'isDeferrable=' + this.h1l_1 + ', ' + 'wrapperType=' + this.i1l_1 + ', ' + 'name=' + this.j1l_1 + ', ' + 'isProperty=' + this.k1l_1 + ', ' + 'isInherited=' + this.l1l_1 + ', ' + 'declaringGraph=' + this.m1l_1 + ', ' + 'declaringType=' + this.n1l_1 + ', ' + 'origin=' + this.o1l_1 + ', ' + 'renderedKey=' + this.p1l_1 + ')';
};
protoOf(AccessorMetadata).hashCode = function () {
  var result = getStringHashCode(this.g1l_1);
  result = imul(result, 31) + getBooleanHashCode(this.h1l_1) | 0;
  result = imul(result, 31) + (this.i1l_1 == null ? 0 : getStringHashCode(this.i1l_1)) | 0;
  result = imul(result, 31) + (this.j1l_1 == null ? 0 : getStringHashCode(this.j1l_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.k1l_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.l1l_1) | 0;
  result = imul(result, 31) + (this.m1l_1 == null ? 0 : getStringHashCode(this.m1l_1)) | 0;
  result = imul(result, 31) + (this.n1l_1 == null ? 0 : getStringHashCode(this.n1l_1)) | 0;
  result = imul(result, 31) + (this.o1l_1 == null ? 0 : getStringHashCode(this.o1l_1)) | 0;
  result = imul(result, 31) + getStringHashCode(this.p1l_1) | 0;
  return result;
};
protoOf(AccessorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AccessorMetadata))
    return false;
  if (!(this.g1l_1 === other.g1l_1))
    return false;
  if (!(this.h1l_1 === other.h1l_1))
    return false;
  if (!(this.i1l_1 == other.i1l_1))
    return false;
  if (!(this.j1l_1 == other.j1l_1))
    return false;
  if (!(this.k1l_1 === other.k1l_1))
    return false;
  if (!(this.l1l_1 === other.l1l_1))
    return false;
  if (!(this.m1l_1 == other.m1l_1))
    return false;
  if (!(this.n1l_1 == other.n1l_1))
    return false;
  if (!(this.o1l_1 == other.o1l_1))
    return false;
  if (!(this.p1l_1 === other.p1l_1))
    return false;
  return true;
};
var RootsMetadata$Companion$instance;
function RootsMetadata$Companion$getInstance() {
  RootsMetadata$static_init();
  return RootsMetadata$Companion$instance;
}
function RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey() {
  return new ArrayListSerializer(AccessorMetadata$$serializer$getInstance());
}
function RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey_0() {
  return new ArrayListSerializer(InjectorMetadata$$serializer$getInstance());
}
function RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey_1() {
  return new ArrayListSerializer(LifecycleCallbackMetadata$$serializer$getInstance());
}
var RootsMetadata$$serializer$instance;
function RootsMetadata$$serializer$getInstance() {
  if (RootsMetadata$$serializer$instance == null)
    new RootsMetadata$$serializer();
  return RootsMetadata$$serializer$instance;
}
var RootsMetadata$static_init_state;
function RootsMetadata$static_init() {
  var state = RootsMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(RootsMetadata);
  }
  RootsMetadata$static_init_state = 0;
  try {
    if (RootsMetadata$Companion$instance == null)
      new RootsMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    RootsMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function RootsMetadata$Companion() {
  RootsMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_2 = lazy(tmp_1, RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey_0);
  var tmp_3 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.m1q_1 = [tmp_0, tmp_2, lazy(tmp_3, RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey_1)];
}
function RootsMetadata$$serializer() {
  RootsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.RootsMetadata', this, 3);
  tmp0_serialDesc.bt('accessors', true);
  tmp0_serialDesc.bt('injectors', true);
  tmp0_serialDesc.bt('lifecycleCallbacks', true);
  this.n1q_1 = tmp0_serialDesc;
}
protoOf(RootsMetadata$$serializer).o1q = function (encoder, value) {
  var tmp0_desc = this.n1q_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = RootsMetadata$Companion$getInstance().m1q_1;
  if (tmp1_output.gn(tmp0_desc, 0) ? true : !equals(value.x1k_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 0, tmp2_cached[0].d2(), value.x1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !equals(value.y1k_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.y1k_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !equals(value.z1k_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.z1k_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(RootsMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.o1q(encoder, tmp instanceof RootsMetadata ? tmp : THROW_CCE());
};
protoOf(RootsMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.n1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  var tmp8_cached = RootsMetadata$Companion$getInstance().m1q_1;
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.vl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.vl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.vl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.vl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.vl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.vl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return RootsMetadata$RootsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(RootsMetadata$$serializer).hi = function () {
  return this.n1q_1;
};
protoOf(RootsMetadata$$serializer).qt = function () {
  var tmp0_cached = RootsMetadata$Companion$getInstance().m1q_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), tmp0_cached[1].d2(), tmp0_cached[2].d2()];
};
function RootsMetadata$RootsMetadata_init_$Init$(seen0, accessors, injectors, lifecycleCallbacks, serializationConstructorMarker, $this) {
  RootsMetadata$static_init();
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, RootsMetadata$$serializer$getInstance().n1q_1);
  }
  if (0 === (seen0 & 1))
    $this.x1k_1 = emptyList();
  else
    $this.x1k_1 = accessors;
  if (0 === (seen0 & 2))
    $this.y1k_1 = emptyList();
  else
    $this.y1k_1 = injectors;
  if (0 === (seen0 & 4))
    $this.z1k_1 = emptyList();
  else
    $this.z1k_1 = lifecycleCallbacks;
  return $this;
}
function RootsMetadata$RootsMetadata_init_$Create$(seen0, accessors, injectors, lifecycleCallbacks, serializationConstructorMarker) {
  return RootsMetadata$RootsMetadata_init_$Init$(seen0, accessors, injectors, lifecycleCallbacks, serializationConstructorMarker, objectCreate(protoOf(RootsMetadata)));
}
function RootsMetadata(accessors, injectors, lifecycleCallbacks) {
  RootsMetadata$Companion$getInstance();
  accessors = accessors === VOID ? emptyList() : accessors;
  injectors = injectors === VOID ? emptyList() : injectors;
  lifecycleCallbacks = lifecycleCallbacks === VOID ? emptyList() : lifecycleCallbacks;
  RootsMetadata$static_init();
  this.x1k_1 = accessors;
  this.y1k_1 = injectors;
  this.z1k_1 = lifecycleCallbacks;
}
protoOf(RootsMetadata).toString = function () {
  return 'RootsMetadata(' + 'accessors=' + toString(this.x1k_1) + ', ' + 'injectors=' + toString(this.y1k_1) + ', ' + 'lifecycleCallbacks=' + toString(this.z1k_1) + ')';
};
protoOf(RootsMetadata).hashCode = function () {
  var result = hashCode(this.x1k_1);
  result = imul(result, 31) + hashCode(this.y1k_1) | 0;
  result = imul(result, 31) + hashCode(this.z1k_1) | 0;
  return result;
};
protoOf(RootsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof RootsMetadata))
    return false;
  if (!equals(this.x1k_1, other.x1k_1))
    return false;
  if (!equals(this.y1k_1, other.y1k_1))
    return false;
  if (!equals(this.z1k_1, other.z1k_1))
    return false;
  return true;
};
var DerivedFromMetadata$Companion$instance;
function DerivedFromMetadata$Companion$getInstance() {
  DerivedFromMetadata$static_init();
  return DerivedFromMetadata$Companion$instance;
}
function DerivedFromMetadata$Companion$DerivedFromMetadata$Companion$$childSerializers$_anonymous__7gjunu() {
  return new LinkedHashMapSerializer(StringSerializer$getInstance(), StringSerializer$getInstance());
}
var DerivedFromMetadata$$serializer$instance;
function DerivedFromMetadata$$serializer$getInstance() {
  if (DerivedFromMetadata$$serializer$instance == null)
    new DerivedFromMetadata$$serializer();
  return DerivedFromMetadata$$serializer$instance;
}
var DerivedFromMetadata$static_init_state;
function DerivedFromMetadata$static_init() {
  var state = DerivedFromMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(DerivedFromMetadata);
  }
  DerivedFromMetadata$static_init_state = 0;
  try {
    if (DerivedFromMetadata$Companion$instance == null)
      new DerivedFromMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    DerivedFromMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function DerivedFromMetadata$Companion() {
  DerivedFromMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.p1q_1 = [null, lazy(tmp, DerivedFromMetadata$Companion$DerivedFromMetadata$Companion$$childSerializers$_anonymous__7gjunu)];
}
function DerivedFromMetadata$$serializer() {
  DerivedFromMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DerivedFromMetadata', this, 2);
  tmp0_serialDesc.bt('provider', false);
  tmp0_serialDesc.bt('typeArguments', false);
  this.q1q_1 = tmp0_serialDesc;
}
protoOf(DerivedFromMetadata$$serializer).r1q = function (encoder, value) {
  var tmp0_desc = this.q1q_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = DerivedFromMetadata$Companion$getInstance().p1q_1;
  tmp1_output.ym(tmp0_desc, 0, value.s1q_1);
  tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.t1q_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(DerivedFromMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.r1q(encoder, tmp instanceof DerivedFromMetadata ? tmp : THROW_CCE());
};
protoOf(DerivedFromMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.q1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  var tmp7_cached = DerivedFromMetadata$Companion$getInstance().p1q_1;
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return DerivedFromMetadata$DerivedFromMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(DerivedFromMetadata$$serializer).hi = function () {
  return this.q1q_1;
};
protoOf(DerivedFromMetadata$$serializer).qt = function () {
  var tmp0_cached = DerivedFromMetadata$Companion$getInstance().p1q_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), tmp0_cached[1].d2()];
};
function DerivedFromMetadata$DerivedFromMetadata_init_$Init$(seen0, provider, typeArguments, serializationConstructorMarker, $this) {
  DerivedFromMetadata$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, DerivedFromMetadata$$serializer$getInstance().q1q_1);
  }
  $this.s1q_1 = provider;
  $this.t1q_1 = typeArguments;
  return $this;
}
function DerivedFromMetadata$DerivedFromMetadata_init_$Create$(seen0, provider, typeArguments, serializationConstructorMarker) {
  return DerivedFromMetadata$DerivedFromMetadata_init_$Init$(seen0, provider, typeArguments, serializationConstructorMarker, objectCreate(protoOf(DerivedFromMetadata)));
}
function DerivedFromMetadata(provider, typeArguments) {
  DerivedFromMetadata$Companion$getInstance();
  DerivedFromMetadata$static_init();
  this.s1q_1 = provider;
  this.t1q_1 = typeArguments;
}
protoOf(DerivedFromMetadata).toString = function () {
  return 'DerivedFromMetadata(' + 'provider=' + this.s1q_1 + ', ' + 'typeArguments=' + toString(this.t1q_1) + ')';
};
protoOf(DerivedFromMetadata).hashCode = function () {
  var result = getStringHashCode(this.s1q_1);
  result = imul(result, 31) + hashCode(this.t1q_1) | 0;
  return result;
};
protoOf(DerivedFromMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DerivedFromMetadata))
    return false;
  if (!(this.s1q_1 === other.s1q_1))
    return false;
  if (!equals(this.t1q_1, other.t1q_1))
    return false;
  return true;
};
var MultibindingMetadata$Companion$instance;
function MultibindingMetadata$Companion$getInstance() {
  MultibindingMetadata$static_init();
  return MultibindingMetadata$Companion$instance;
}
function MultibindingMetadata$Companion$MultibindingMetadata$Companion$$childSerializers$_anonymous__k2cz4e() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
var MultibindingMetadata$$serializer$instance;
function MultibindingMetadata$$serializer$getInstance() {
  if (MultibindingMetadata$$serializer$instance == null)
    new MultibindingMetadata$$serializer();
  return MultibindingMetadata$$serializer$instance;
}
var MultibindingMetadata$static_init_state;
function MultibindingMetadata$static_init() {
  var state = MultibindingMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(MultibindingMetadata);
  }
  MultibindingMetadata$static_init_state = 0;
  try {
    if (MultibindingMetadata$Companion$instance == null)
      new MultibindingMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    MultibindingMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function MultibindingMetadata$Companion() {
  MultibindingMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.u1q_1 = [null, null, lazy(tmp, MultibindingMetadata$Companion$MultibindingMetadata$Companion$$childSerializers$_anonymous__k2cz4e)];
}
function MultibindingMetadata$$serializer() {
  MultibindingMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.MultibindingMetadata', this, 3);
  tmp0_serialDesc.bt('type', false);
  tmp0_serialDesc.bt('allowEmpty', false);
  tmp0_serialDesc.bt('sources', false);
  this.v1q_1 = tmp0_serialDesc;
}
protoOf(MultibindingMetadata$$serializer).w1q = function (encoder, value) {
  var tmp0_desc = this.v1q_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = MultibindingMetadata$Companion$getInstance().u1q_1;
  tmp1_output.ym(tmp0_desc, 0, value.x1q_1);
  tmp1_output.qm(tmp0_desc, 1, value.y1q_1);
  tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.z1q_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(MultibindingMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.w1q(encoder, tmp instanceof MultibindingMetadata ? tmp : THROW_CCE());
};
protoOf(MultibindingMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.v1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  var tmp8_cached = MultibindingMetadata$Companion$getInstance().u1q_1;
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.ll(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.vl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.ll(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.vl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return MultibindingMetadata$MultibindingMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(MultibindingMetadata$$serializer).hi = function () {
  return this.v1q_1;
};
protoOf(MultibindingMetadata$$serializer).qt = function () {
  var tmp0_cached = MultibindingMetadata$Companion$getInstance().u1q_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), tmp0_cached[2].d2()];
};
function MultibindingMetadata$MultibindingMetadata_init_$Init$(seen0, type, allowEmpty, sources, serializationConstructorMarker, $this) {
  MultibindingMetadata$static_init();
  if (!(7 === (7 & seen0))) {
    throwMissingFieldException(seen0, 7, MultibindingMetadata$$serializer$getInstance().v1q_1);
  }
  $this.x1q_1 = type;
  $this.y1q_1 = allowEmpty;
  $this.z1q_1 = sources;
  return $this;
}
function MultibindingMetadata$MultibindingMetadata_init_$Create$(seen0, type, allowEmpty, sources, serializationConstructorMarker) {
  return MultibindingMetadata$MultibindingMetadata_init_$Init$(seen0, type, allowEmpty, sources, serializationConstructorMarker, objectCreate(protoOf(MultibindingMetadata)));
}
function MultibindingMetadata(type, allowEmpty, sources) {
  MultibindingMetadata$Companion$getInstance();
  MultibindingMetadata$static_init();
  this.x1q_1 = type;
  this.y1q_1 = allowEmpty;
  this.z1q_1 = sources;
}
protoOf(MultibindingMetadata).toString = function () {
  return 'MultibindingMetadata(' + 'type=' + this.x1q_1 + ', ' + 'allowEmpty=' + this.y1q_1 + ', ' + 'sources=' + toString(this.z1q_1) + ')';
};
protoOf(MultibindingMetadata).hashCode = function () {
  var result = getStringHashCode(this.x1q_1);
  result = imul(result, 31) + getBooleanHashCode(this.y1q_1) | 0;
  result = imul(result, 31) + hashCode(this.z1q_1) | 0;
  return result;
};
protoOf(MultibindingMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof MultibindingMetadata))
    return false;
  if (!(this.x1q_1 === other.x1q_1))
    return false;
  if (!(this.y1q_1 === other.y1q_1))
    return false;
  if (!equals(this.z1q_1, other.z1q_1))
    return false;
  return true;
};
var OptionalWrapperMetadata$Companion$instance;
var OptionalWrapperMetadata$$serializer$instance;
function OptionalWrapperMetadata$$serializer$getInstance() {
  if (OptionalWrapperMetadata$$serializer$instance == null)
    new OptionalWrapperMetadata$$serializer();
  return OptionalWrapperMetadata$$serializer$instance;
}
function OptionalWrapperMetadata$Companion() {
}
function OptionalWrapperMetadata$$serializer() {
  OptionalWrapperMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.OptionalWrapperMetadata', this, 3);
  tmp0_serialDesc.bt('wrappedType', false);
  tmp0_serialDesc.bt('allowsAbsent', false);
  tmp0_serialDesc.bt('wrapperKey', false);
  this.a1r_1 = tmp0_serialDesc;
}
protoOf(OptionalWrapperMetadata$$serializer).b1r = function (encoder, value) {
  var tmp0_desc = this.a1r_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.c1r_1);
  tmp1_output.qm(tmp0_desc, 1, value.d1r_1);
  tmp1_output.ym(tmp0_desc, 2, value.e1r_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(OptionalWrapperMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.b1r(encoder, tmp instanceof OptionalWrapperMetadata ? tmp : THROW_CCE());
};
protoOf(OptionalWrapperMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.a1r_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.ll(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.tl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.ll(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.tl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(OptionalWrapperMetadata$$serializer).hi = function () {
  return this.a1r_1;
};
protoOf(OptionalWrapperMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Init$(seen0, wrappedType, allowsAbsent, wrapperKey, serializationConstructorMarker, $this) {
  if (!(7 === (7 & seen0))) {
    throwMissingFieldException(seen0, 7, OptionalWrapperMetadata$$serializer$getInstance().a1r_1);
  }
  $this.c1r_1 = wrappedType;
  $this.d1r_1 = allowsAbsent;
  $this.e1r_1 = wrapperKey;
  return $this;
}
function OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Create$(seen0, wrappedType, allowsAbsent, wrapperKey, serializationConstructorMarker) {
  return OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Init$(seen0, wrappedType, allowsAbsent, wrapperKey, serializationConstructorMarker, objectCreate(protoOf(OptionalWrapperMetadata)));
}
function OptionalWrapperMetadata(wrappedType, allowsAbsent, wrapperKey) {
  this.c1r_1 = wrappedType;
  this.d1r_1 = allowsAbsent;
  this.e1r_1 = wrapperKey;
}
protoOf(OptionalWrapperMetadata).toString = function () {
  return 'OptionalWrapperMetadata(' + 'wrappedType=' + this.c1r_1 + ', ' + 'allowsAbsent=' + this.d1r_1 + ', ' + 'wrapperKey=' + this.e1r_1 + ')';
};
protoOf(OptionalWrapperMetadata).hashCode = function () {
  var result = getStringHashCode(this.c1r_1);
  result = imul(result, 31) + getBooleanHashCode(this.d1r_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.e1r_1) | 0;
  return result;
};
protoOf(OptionalWrapperMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof OptionalWrapperMetadata))
    return false;
  if (!(this.c1r_1 === other.c1r_1))
    return false;
  if (!(this.d1r_1 === other.d1r_1))
    return false;
  if (!(this.e1r_1 === other.e1r_1))
    return false;
  return true;
};
var LifecycleCallbackMetadata$Companion$instance;
function LifecycleCallbackMetadata$Companion$getInstance() {
  LifecycleCallbackMetadata$static_init();
  return LifecycleCallbackMetadata$Companion$instance;
}
function LifecycleCallbackMetadata$Companion$LifecycleCallbackMetadata$Companion$$childSerializers$_anonymous__3dmzze() {
  return LifecyclePhase$Companion$getInstance().y15();
}
function LifecycleCallbackMetadata$Companion$LifecycleCallbackMetadata$Companion$$childSerializers$_anonymous__3dmzze_0() {
  return new ArrayListSerializer(LifecycleParameterMetadata$$serializer$getInstance());
}
var LifecycleCallbackMetadata$$serializer$instance;
function LifecycleCallbackMetadata$$serializer$getInstance() {
  if (LifecycleCallbackMetadata$$serializer$instance == null)
    new LifecycleCallbackMetadata$$serializer();
  return LifecycleCallbackMetadata$$serializer$instance;
}
var LifecycleCallbackMetadata$static_init_state;
function LifecycleCallbackMetadata$static_init() {
  var state = LifecycleCallbackMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(LifecycleCallbackMetadata);
  }
  LifecycleCallbackMetadata$static_init_state = 0;
  try {
    if (LifecycleCallbackMetadata$Companion$instance == null)
      new LifecycleCallbackMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    LifecycleCallbackMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function LifecycleCallbackMetadata$Companion() {
  LifecycleCallbackMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, LifecycleCallbackMetadata$Companion$LifecycleCallbackMetadata$Companion$$childSerializers$_anonymous__3dmzze);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.g1r_1 = [tmp_0, null, null, lazy(tmp_1, LifecycleCallbackMetadata$Companion$LifecycleCallbackMetadata$Companion$$childSerializers$_anonymous__3dmzze_0)];
}
function LifecycleCallbackMetadata$$serializer() {
  LifecycleCallbackMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.LifecycleCallbackMetadata', this, 4);
  tmp0_serialDesc.bt('phase', false);
  tmp0_serialDesc.bt('declaration', false);
  tmp0_serialDesc.bt('isSuspend', true);
  tmp0_serialDesc.bt('parameters', true);
  this.h1r_1 = tmp0_serialDesc;
}
protoOf(LifecycleCallbackMetadata$$serializer).i1r = function (encoder, value) {
  var tmp0_desc = this.h1r_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = LifecycleCallbackMetadata$Companion$getInstance().g1r_1;
  tmp1_output.an(tmp0_desc, 0, tmp2_cached[0].d2(), value.a1l_1);
  tmp1_output.ym(tmp0_desc, 1, value.b1l_1);
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.c1l_1 === false)) {
    tmp1_output.qm(tmp0_desc, 2, value.c1l_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !equals(value.d1l_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 3, tmp2_cached[3].d2(), value.d1l_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(LifecycleCallbackMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.i1r(encoder, tmp instanceof LifecycleCallbackMetadata ? tmp : THROW_CCE());
};
protoOf(LifecycleCallbackMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.h1r_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_local3 = null;
  var tmp8_input = decoder.jl(tmp0_desc);
  var tmp9_cached = LifecycleCallbackMetadata$Companion$getInstance().g1r_1;
  if (tmp8_input.zl()) {
    tmp4_local0 = tmp8_input.vl(tmp0_desc, 0, tmp9_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.ll(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.vl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.vl(tmp0_desc, 0, tmp9_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.ll(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.vl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.kl(tmp0_desc);
  return LifecycleCallbackMetadata$LifecycleCallbackMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(LifecycleCallbackMetadata$$serializer).hi = function () {
  return this.h1r_1;
};
protoOf(LifecycleCallbackMetadata$$serializer).qt = function () {
  var tmp0_cached = LifecycleCallbackMetadata$Companion$getInstance().g1r_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), StringSerializer$getInstance(), BooleanSerializer$getInstance(), tmp0_cached[3].d2()];
};
function LifecycleCallbackMetadata$LifecycleCallbackMetadata_init_$Init$(seen0, phase, declaration, isSuspend, parameters, serializationConstructorMarker, $this) {
  LifecycleCallbackMetadata$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, LifecycleCallbackMetadata$$serializer$getInstance().h1r_1);
  }
  $this.a1l_1 = phase;
  $this.b1l_1 = declaration;
  if (0 === (seen0 & 4))
    $this.c1l_1 = false;
  else
    $this.c1l_1 = isSuspend;
  if (0 === (seen0 & 8))
    $this.d1l_1 = emptyList();
  else
    $this.d1l_1 = parameters;
  return $this;
}
function LifecycleCallbackMetadata$LifecycleCallbackMetadata_init_$Create$(seen0, phase, declaration, isSuspend, parameters, serializationConstructorMarker) {
  return LifecycleCallbackMetadata$LifecycleCallbackMetadata_init_$Init$(seen0, phase, declaration, isSuspend, parameters, serializationConstructorMarker, objectCreate(protoOf(LifecycleCallbackMetadata)));
}
function LifecycleCallbackMetadata(phase, declaration, isSuspend, parameters) {
  LifecycleCallbackMetadata$Companion$getInstance();
  isSuspend = isSuspend === VOID ? false : isSuspend;
  parameters = parameters === VOID ? emptyList() : parameters;
  LifecycleCallbackMetadata$static_init();
  this.a1l_1 = phase;
  this.b1l_1 = declaration;
  this.c1l_1 = isSuspend;
  this.d1l_1 = parameters;
}
protoOf(LifecycleCallbackMetadata).toString = function () {
  return 'LifecycleCallbackMetadata(' + 'phase=' + this.a1l_1.toString() + ', ' + 'declaration=' + this.b1l_1 + ', ' + 'isSuspend=' + this.c1l_1 + ', ' + 'parameters=' + toString(this.d1l_1) + ')';
};
protoOf(LifecycleCallbackMetadata).hashCode = function () {
  var result = this.a1l_1.hashCode();
  result = imul(result, 31) + getStringHashCode(this.b1l_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.c1l_1) | 0;
  result = imul(result, 31) + hashCode(this.d1l_1) | 0;
  return result;
};
protoOf(LifecycleCallbackMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof LifecycleCallbackMetadata))
    return false;
  if (!this.a1l_1.equals(other.a1l_1))
    return false;
  if (!(this.b1l_1 === other.b1l_1))
    return false;
  if (!(this.c1l_1 === other.c1l_1))
    return false;
  if (!equals(this.d1l_1, other.d1l_1))
    return false;
  return true;
};
var AssistedTargetMetadata$Companion$instance;
function AssistedTargetMetadata$Companion$getInstance() {
  AssistedTargetMetadata$static_init();
  return AssistedTargetMetadata$Companion$instance;
}
function AssistedTargetMetadata$Companion$AssistedTargetMetadata$Companion$$childSerializers$_anonymous__ipit7y() {
  return new ArrayListSerializer(DependencyMetadata$$serializer$getInstance());
}
function AssistedTargetMetadata$Companion$AssistedTargetMetadata$Companion$$childSerializers$_anonymous__ipit7y_0() {
  return new ArrayListSerializer(AssistedParameterMetadata$$serializer$getInstance());
}
var AssistedTargetMetadata$$serializer$instance;
function AssistedTargetMetadata$$serializer$getInstance() {
  if (AssistedTargetMetadata$$serializer$instance == null)
    new AssistedTargetMetadata$$serializer();
  return AssistedTargetMetadata$$serializer$instance;
}
var AssistedTargetMetadata$static_init_state;
function AssistedTargetMetadata$static_init() {
  var state = AssistedTargetMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(AssistedTargetMetadata);
  }
  AssistedTargetMetadata$static_init_state = 0;
  try {
    if (AssistedTargetMetadata$Companion$instance == null)
      new AssistedTargetMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    AssistedTargetMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function AssistedTargetMetadata$Companion() {
  AssistedTargetMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, AssistedTargetMetadata$Companion$AssistedTargetMetadata$Companion$$childSerializers$_anonymous__ipit7y);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.j1r_1 = [null, null, null, null, null, tmp_0, null, null, null, null, null, lazy(tmp_1, AssistedTargetMetadata$Companion$AssistedTargetMetadata$Companion$$childSerializers$_anonymous__ipit7y_0), null];
}
function AssistedTargetMetadata$$serializer() {
  AssistedTargetMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.AssistedTargetMetadata', this, 13);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('bindingKind', false);
  tmp0_serialDesc.bt('scope', true);
  tmp0_serialDesc.bt('isScoped', true);
  tmp0_serialDesc.bt('nameHint', false);
  tmp0_serialDesc.bt('dependencies', false);
  tmp0_serialDesc.bt('origin', true);
  tmp0_serialDesc.bt('declaration', true);
  tmp0_serialDesc.bt('multibinding', true);
  tmp0_serialDesc.bt('optionalWrapper', true);
  tmp0_serialDesc.bt('isSynthetic', true);
  tmp0_serialDesc.bt('assistedParameters', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.k1r_1 = tmp0_serialDesc;
}
protoOf(AssistedTargetMetadata$$serializer).l1r = function (encoder, value) {
  var tmp0_desc = this.k1r_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = AssistedTargetMetadata$Companion$getInstance().j1r_1;
  tmp1_output.ym(tmp0_desc, 0, value.m1r_1);
  tmp1_output.ym(tmp0_desc, 1, value.n1r_1);
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.o1r_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, StringSerializer$getInstance(), value.o1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.p1r_1 === false)) {
    tmp1_output.qm(tmp0_desc, 3, value.p1r_1);
  }
  tmp1_output.ym(tmp0_desc, 4, value.q1r_1);
  tmp1_output.an(tmp0_desc, 5, tmp2_cached[5].d2(), value.r1r_1);
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.s1r_1 == null)) {
    tmp1_output.cn(tmp0_desc, 6, StringSerializer$getInstance(), value.s1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !(value.t1r_1 == null)) {
    tmp1_output.cn(tmp0_desc, 7, StringSerializer$getInstance(), value.t1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 8) ? true : !(value.u1r_1 == null)) {
    tmp1_output.cn(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), value.u1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 9) ? true : !(value.v1r_1 == null)) {
    tmp1_output.cn(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), value.v1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 10) ? true : !(value.w1r_1 === false)) {
    tmp1_output.qm(tmp0_desc, 10, value.w1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 11) ? true : !equals(value.x1r_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 11, tmp2_cached[11].d2(), value.x1r_1);
  }
  if (tmp1_output.gn(tmp0_desc, 12) ? true : !(value.y1r_1 === value.m1r_1)) {
    tmp1_output.ym(tmp0_desc, 12, value.y1r_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(AssistedTargetMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.l1r(encoder, tmp instanceof AssistedTargetMetadata ? tmp : THROW_CCE());
};
protoOf(AssistedTargetMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.k1r_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = false;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_local6 = null;
  var tmp11_local7 = null;
  var tmp12_local8 = null;
  var tmp13_local9 = null;
  var tmp14_local10 = false;
  var tmp15_local11 = null;
  var tmp16_local12 = null;
  var tmp17_input = decoder.jl(tmp0_desc);
  var tmp18_cached = AssistedTargetMetadata$Companion$getInstance().j1r_1;
  if (tmp17_input.zl()) {
    tmp4_local0 = tmp17_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp17_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp17_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp17_input.ll(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp17_input.tl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp17_input.vl(tmp0_desc, 5, tmp18_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp17_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp17_input.xl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp17_input.xl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp17_input.xl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp17_input.ll(tmp0_desc, 10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp17_input.vl(tmp0_desc, 11, tmp18_cached[11].d2(), tmp15_local11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp17_input.tl(tmp0_desc, 12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp17_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp17_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp17_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp17_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp17_input.ll(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp17_input.tl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp17_input.vl(tmp0_desc, 5, tmp18_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp17_input.xl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp17_input.xl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp17_input.xl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp17_input.xl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp17_input.ll(tmp0_desc, 10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp17_input.vl(tmp0_desc, 11, tmp18_cached[11].d2(), tmp15_local11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp17_input.tl(tmp0_desc, 12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp17_input.kl(tmp0_desc);
  return AssistedTargetMetadata$AssistedTargetMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, null);
};
protoOf(AssistedTargetMetadata$$serializer).hi = function () {
  return this.k1r_1;
};
protoOf(AssistedTargetMetadata$$serializer).qt = function () {
  var tmp0_cached = AssistedTargetMetadata$Companion$getInstance().j1r_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[5].d2(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(MultibindingMetadata$$serializer$getInstance()), get_nullable(OptionalWrapperMetadata$$serializer$getInstance()), BooleanSerializer$getInstance(), tmp0_cached[11].d2(), StringSerializer$getInstance()];
};
function AssistedTargetMetadata$AssistedTargetMetadata_init_$Init$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, isSynthetic, assistedParameters, renderedKey, serializationConstructorMarker, $this) {
  AssistedTargetMetadata$static_init();
  if (!(51 === (51 & seen0))) {
    throwMissingFieldException(seen0, 51, AssistedTargetMetadata$$serializer$getInstance().k1r_1);
  }
  $this.m1r_1 = key;
  $this.n1r_1 = bindingKind;
  if (0 === (seen0 & 4))
    $this.o1r_1 = null;
  else
    $this.o1r_1 = scope;
  if (0 === (seen0 & 8))
    $this.p1r_1 = false;
  else
    $this.p1r_1 = isScoped;
  $this.q1r_1 = nameHint;
  $this.r1r_1 = dependencies;
  if (0 === (seen0 & 64))
    $this.s1r_1 = null;
  else
    $this.s1r_1 = origin;
  if (0 === (seen0 & 128))
    $this.t1r_1 = null;
  else
    $this.t1r_1 = declaration;
  if (0 === (seen0 & 256))
    $this.u1r_1 = null;
  else
    $this.u1r_1 = multibinding;
  if (0 === (seen0 & 512))
    $this.v1r_1 = null;
  else
    $this.v1r_1 = optionalWrapper;
  if (0 === (seen0 & 1024))
    $this.w1r_1 = false;
  else
    $this.w1r_1 = isSynthetic;
  if (0 === (seen0 & 2048))
    $this.x1r_1 = emptyList();
  else
    $this.x1r_1 = assistedParameters;
  if (0 === (seen0 & 4096))
    $this.y1r_1 = $this.m1r_1;
  else
    $this.y1r_1 = renderedKey;
  return $this;
}
function AssistedTargetMetadata$AssistedTargetMetadata_init_$Create$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, isSynthetic, assistedParameters, renderedKey, serializationConstructorMarker) {
  return AssistedTargetMetadata$AssistedTargetMetadata_init_$Init$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, isSynthetic, assistedParameters, renderedKey, serializationConstructorMarker, objectCreate(protoOf(AssistedTargetMetadata)));
}
function AssistedTargetMetadata(key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, isSynthetic, assistedParameters, renderedKey) {
  AssistedTargetMetadata$Companion$getInstance();
  scope = scope === VOID ? null : scope;
  isScoped = isScoped === VOID ? false : isScoped;
  origin = origin === VOID ? null : origin;
  declaration = declaration === VOID ? null : declaration;
  multibinding = multibinding === VOID ? null : multibinding;
  optionalWrapper = optionalWrapper === VOID ? null : optionalWrapper;
  isSynthetic = isSynthetic === VOID ? false : isSynthetic;
  assistedParameters = assistedParameters === VOID ? emptyList() : assistedParameters;
  renderedKey = renderedKey === VOID ? key : renderedKey;
  AssistedTargetMetadata$static_init();
  this.m1r_1 = key;
  this.n1r_1 = bindingKind;
  this.o1r_1 = scope;
  this.p1r_1 = isScoped;
  this.q1r_1 = nameHint;
  this.r1r_1 = dependencies;
  this.s1r_1 = origin;
  this.t1r_1 = declaration;
  this.u1r_1 = multibinding;
  this.v1r_1 = optionalWrapper;
  this.w1r_1 = isSynthetic;
  this.x1r_1 = assistedParameters;
  this.y1r_1 = renderedKey;
}
protoOf(AssistedTargetMetadata).toString = function () {
  return 'AssistedTargetMetadata(' + 'key=' + this.m1r_1 + ', ' + 'bindingKind=' + this.n1r_1 + ', ' + 'scope=' + this.o1r_1 + ', ' + 'isScoped=' + this.p1r_1 + ', ' + 'nameHint=' + this.q1r_1 + ', ' + 'dependencies=' + toString(this.r1r_1) + ', ' + 'origin=' + this.s1r_1 + ', ' + 'declaration=' + this.t1r_1 + ', ' + 'multibinding=' + toString_0(this.u1r_1) + ', ' + 'optionalWrapper=' + toString_0(this.v1r_1) + ', ' + 'isSynthetic=' + this.w1r_1 + ', ' + 'assistedParameters=' + toString(this.x1r_1) + ', ' + 'renderedKey=' + this.y1r_1 + ')';
};
protoOf(AssistedTargetMetadata).hashCode = function () {
  var result = getStringHashCode(this.m1r_1);
  result = imul(result, 31) + getStringHashCode(this.n1r_1) | 0;
  result = imul(result, 31) + (this.o1r_1 == null ? 0 : getStringHashCode(this.o1r_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.p1r_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.q1r_1) | 0;
  result = imul(result, 31) + hashCode(this.r1r_1) | 0;
  result = imul(result, 31) + (this.s1r_1 == null ? 0 : getStringHashCode(this.s1r_1)) | 0;
  result = imul(result, 31) + (this.t1r_1 == null ? 0 : getStringHashCode(this.t1r_1)) | 0;
  result = imul(result, 31) + (this.u1r_1 == null ? 0 : this.u1r_1.hashCode()) | 0;
  result = imul(result, 31) + (this.v1r_1 == null ? 0 : this.v1r_1.hashCode()) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.w1r_1) | 0;
  result = imul(result, 31) + hashCode(this.x1r_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.y1r_1) | 0;
  return result;
};
protoOf(AssistedTargetMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AssistedTargetMetadata))
    return false;
  if (!(this.m1r_1 === other.m1r_1))
    return false;
  if (!(this.n1r_1 === other.n1r_1))
    return false;
  if (!(this.o1r_1 == other.o1r_1))
    return false;
  if (!(this.p1r_1 === other.p1r_1))
    return false;
  if (!(this.q1r_1 === other.q1r_1))
    return false;
  if (!equals(this.r1r_1, other.r1r_1))
    return false;
  if (!(this.s1r_1 == other.s1r_1))
    return false;
  if (!(this.t1r_1 == other.t1r_1))
    return false;
  if (!equals(this.u1r_1, other.u1r_1))
    return false;
  if (!equals(this.v1r_1, other.v1r_1))
    return false;
  if (!(this.w1r_1 === other.w1r_1))
    return false;
  if (!equals(this.x1r_1, other.x1r_1))
    return false;
  if (!(this.y1r_1 === other.y1r_1))
    return false;
  return true;
};
var InjectorMetadata$$serializer$instance;
function InjectorMetadata$$serializer$getInstance() {
  if (InjectorMetadata$$serializer$instance == null)
    new InjectorMetadata$$serializer();
  return InjectorMetadata$$serializer$instance;
}
function InjectorMetadata$$serializer() {
  InjectorMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.InjectorMetadata', this, 3);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('name', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.z1r_1 = tmp0_serialDesc;
}
protoOf(InjectorMetadata$$serializer).a1s = function (encoder, value) {
  var tmp0_desc = this.z1r_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.b1s_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.c1s_1 == null)) {
    tmp1_output.cn(tmp0_desc, 1, StringSerializer$getInstance(), value.c1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.d1s_1 === value.b1s_1)) {
    tmp1_output.ym(tmp0_desc, 2, value.d1s_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(InjectorMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.a1s(encoder, tmp instanceof InjectorMetadata ? tmp : THROW_CCE());
};
protoOf(InjectorMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.z1r_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.xl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.tl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.xl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.tl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return InjectorMetadata$InjectorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(InjectorMetadata$$serializer).hi = function () {
  return this.z1r_1;
};
protoOf(InjectorMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), StringSerializer$getInstance()];
};
function InjectorMetadata$InjectorMetadata_init_$Init$(seen0, key, name, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, InjectorMetadata$$serializer$getInstance().z1r_1);
  }
  $this.b1s_1 = key;
  if (0 === (seen0 & 2))
    $this.c1s_1 = null;
  else
    $this.c1s_1 = name;
  if (0 === (seen0 & 4))
    $this.d1s_1 = $this.b1s_1;
  else
    $this.d1s_1 = renderedKey;
  return $this;
}
function InjectorMetadata$InjectorMetadata_init_$Create$(seen0, key, name, renderedKey, serializationConstructorMarker) {
  return InjectorMetadata$InjectorMetadata_init_$Init$(seen0, key, name, renderedKey, serializationConstructorMarker, objectCreate(protoOf(InjectorMetadata)));
}
function InjectorMetadata() {
}
protoOf(InjectorMetadata).toString = function () {
  return 'InjectorMetadata(' + 'key=' + this.b1s_1 + ', ' + 'name=' + this.c1s_1 + ', ' + 'renderedKey=' + this.d1s_1 + ')';
};
protoOf(InjectorMetadata).hashCode = function () {
  var result = getStringHashCode(this.b1s_1);
  result = imul(result, 31) + (this.c1s_1 == null ? 0 : getStringHashCode(this.c1s_1)) | 0;
  result = imul(result, 31) + getStringHashCode(this.d1s_1) | 0;
  return result;
};
protoOf(InjectorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof InjectorMetadata))
    return false;
  if (!(this.b1s_1 === other.b1s_1))
    return false;
  if (!(this.c1s_1 == other.c1s_1))
    return false;
  if (!(this.d1s_1 === other.d1s_1))
    return false;
  return true;
};
var ExtensionAccessorMetadata$$serializer$instance;
function ExtensionAccessorMetadata$$serializer$getInstance() {
  if (ExtensionAccessorMetadata$$serializer$instance == null)
    new ExtensionAccessorMetadata$$serializer();
  return ExtensionAccessorMetadata$$serializer$instance;
}
function ExtensionAccessorMetadata$$serializer() {
  ExtensionAccessorMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.ExtensionAccessorMetadata', this, 4);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('name', true);
  tmp0_serialDesc.bt('isProperty', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.e1s_1 = tmp0_serialDesc;
}
protoOf(ExtensionAccessorMetadata$$serializer).f1s = function (encoder, value) {
  var tmp0_desc = this.e1s_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.g1s_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.h1s_1 == null)) {
    tmp1_output.cn(tmp0_desc, 1, StringSerializer$getInstance(), value.h1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.i1s_1 === false)) {
    tmp1_output.qm(tmp0_desc, 2, value.i1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.j1s_1 === value.g1s_1)) {
    tmp1_output.ym(tmp0_desc, 3, value.j1s_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(ExtensionAccessorMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.f1s(encoder, tmp instanceof ExtensionAccessorMetadata ? tmp : THROW_CCE());
};
protoOf(ExtensionAccessorMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.e1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_local3 = null;
  var tmp8_input = decoder.jl(tmp0_desc);
  if (tmp8_input.zl()) {
    tmp4_local0 = tmp8_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.xl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.ll(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.tl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.xl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.ll(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.tl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.kl(tmp0_desc);
  return ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(ExtensionAccessorMetadata$$serializer).hi = function () {
  return this.e1s_1;
};
protoOf(ExtensionAccessorMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Init$(seen0, key, name, isProperty, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, ExtensionAccessorMetadata$$serializer$getInstance().e1s_1);
  }
  $this.g1s_1 = key;
  if (0 === (seen0 & 2))
    $this.h1s_1 = null;
  else
    $this.h1s_1 = name;
  if (0 === (seen0 & 4))
    $this.i1s_1 = false;
  else
    $this.i1s_1 = isProperty;
  if (0 === (seen0 & 8))
    $this.j1s_1 = $this.g1s_1;
  else
    $this.j1s_1 = renderedKey;
  return $this;
}
function ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Create$(seen0, key, name, isProperty, renderedKey, serializationConstructorMarker) {
  return ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Init$(seen0, key, name, isProperty, renderedKey, serializationConstructorMarker, objectCreate(protoOf(ExtensionAccessorMetadata)));
}
function ExtensionAccessorMetadata() {
}
protoOf(ExtensionAccessorMetadata).toString = function () {
  return 'ExtensionAccessorMetadata(' + 'key=' + this.g1s_1 + ', ' + 'name=' + this.h1s_1 + ', ' + 'isProperty=' + this.i1s_1 + ', ' + 'renderedKey=' + this.j1s_1 + ')';
};
protoOf(ExtensionAccessorMetadata).hashCode = function () {
  var result = getStringHashCode(this.g1s_1);
  result = imul(result, 31) + (this.h1s_1 == null ? 0 : getStringHashCode(this.h1s_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.i1s_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.j1s_1) | 0;
  return result;
};
protoOf(ExtensionAccessorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof ExtensionAccessorMetadata))
    return false;
  if (!(this.g1s_1 === other.g1s_1))
    return false;
  if (!(this.h1s_1 == other.h1s_1))
    return false;
  if (!(this.i1s_1 === other.i1s_1))
    return false;
  if (!(this.j1s_1 === other.j1s_1))
    return false;
  return true;
};
var ExtensionsMetadata$Companion$instance;
function ExtensionsMetadata$Companion$getInstance() {
  ExtensionsMetadata$static_init();
  return ExtensionsMetadata$Companion$instance;
}
function ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2() {
  return new ArrayListSerializer(ExtensionAccessorMetadata$$serializer$getInstance());
}
function ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2_0() {
  return new ArrayListSerializer(ExtensionFactoryAccessorMetadata$$serializer$getInstance());
}
function ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2_1() {
  return new ArrayListSerializer(StringSerializer$getInstance());
}
var ExtensionsMetadata$$serializer$instance;
function ExtensionsMetadata$$serializer$getInstance() {
  if (ExtensionsMetadata$$serializer$instance == null)
    new ExtensionsMetadata$$serializer();
  return ExtensionsMetadata$$serializer$instance;
}
var ExtensionsMetadata$static_init_state;
function ExtensionsMetadata$static_init() {
  var state = ExtensionsMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(ExtensionsMetadata);
  }
  ExtensionsMetadata$static_init_state = 0;
  try {
    if (ExtensionsMetadata$Companion$instance == null)
      new ExtensionsMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    ExtensionsMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function ExtensionsMetadata$Companion() {
  ExtensionsMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_0 = lazy(tmp, ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2);
  var tmp_1 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  var tmp_2 = lazy(tmp_1, ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2_0);
  var tmp_3 = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.k1s_1 = [tmp_0, tmp_2, lazy(tmp_3, ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2_1)];
}
function ExtensionsMetadata$$serializer() {
  ExtensionsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.ExtensionsMetadata', this, 3);
  tmp0_serialDesc.bt('accessors', true);
  tmp0_serialDesc.bt('factoryAccessors', true);
  tmp0_serialDesc.bt('factoriesImplemented', true);
  this.l1s_1 = tmp0_serialDesc;
}
protoOf(ExtensionsMetadata$$serializer).m1s = function (encoder, value) {
  var tmp0_desc = this.l1s_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = ExtensionsMetadata$Companion$getInstance().k1s_1;
  if (tmp1_output.gn(tmp0_desc, 0) ? true : !equals(value.n1s_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 0, tmp2_cached[0].d2(), value.n1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !equals(value.o1s_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 1, tmp2_cached[1].d2(), value.o1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !equals(value.p1s_1, emptyList())) {
    tmp1_output.an(tmp0_desc, 2, tmp2_cached[2].d2(), value.p1s_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(ExtensionsMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.m1s(encoder, tmp instanceof ExtensionsMetadata ? tmp : THROW_CCE());
};
protoOf(ExtensionsMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.l1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.jl(tmp0_desc);
  var tmp8_cached = ExtensionsMetadata$Companion$getInstance().k1s_1;
  if (tmp7_input.zl()) {
    tmp4_local0 = tmp7_input.vl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.vl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.vl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.vl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.vl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.vl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.kl(tmp0_desc);
  return ExtensionsMetadata$ExtensionsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(ExtensionsMetadata$$serializer).hi = function () {
  return this.l1s_1;
};
protoOf(ExtensionsMetadata$$serializer).qt = function () {
  var tmp0_cached = ExtensionsMetadata$Companion$getInstance().k1s_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), tmp0_cached[1].d2(), tmp0_cached[2].d2()];
};
function ExtensionsMetadata$ExtensionsMetadata_init_$Init$(seen0, accessors, factoryAccessors, factoriesImplemented, serializationConstructorMarker, $this) {
  ExtensionsMetadata$static_init();
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, ExtensionsMetadata$$serializer$getInstance().l1s_1);
  }
  if (0 === (seen0 & 1))
    $this.n1s_1 = emptyList();
  else
    $this.n1s_1 = accessors;
  if (0 === (seen0 & 2))
    $this.o1s_1 = emptyList();
  else
    $this.o1s_1 = factoryAccessors;
  if (0 === (seen0 & 4))
    $this.p1s_1 = emptyList();
  else
    $this.p1s_1 = factoriesImplemented;
  return $this;
}
function ExtensionsMetadata$ExtensionsMetadata_init_$Create$(seen0, accessors, factoryAccessors, factoriesImplemented, serializationConstructorMarker) {
  return ExtensionsMetadata$ExtensionsMetadata_init_$Init$(seen0, accessors, factoryAccessors, factoriesImplemented, serializationConstructorMarker, objectCreate(protoOf(ExtensionsMetadata)));
}
function ExtensionsMetadata(accessors, factoryAccessors, factoriesImplemented) {
  ExtensionsMetadata$Companion$getInstance();
  accessors = accessors === VOID ? emptyList() : accessors;
  factoryAccessors = factoryAccessors === VOID ? emptyList() : factoryAccessors;
  factoriesImplemented = factoriesImplemented === VOID ? emptyList() : factoriesImplemented;
  ExtensionsMetadata$static_init();
  this.n1s_1 = accessors;
  this.o1s_1 = factoryAccessors;
  this.p1s_1 = factoriesImplemented;
}
protoOf(ExtensionsMetadata).toString = function () {
  return 'ExtensionsMetadata(' + 'accessors=' + toString(this.n1s_1) + ', ' + 'factoryAccessors=' + toString(this.o1s_1) + ', ' + 'factoriesImplemented=' + toString(this.p1s_1) + ')';
};
protoOf(ExtensionsMetadata).hashCode = function () {
  var result = hashCode(this.n1s_1);
  result = imul(result, 31) + hashCode(this.o1s_1) | 0;
  result = imul(result, 31) + hashCode(this.p1s_1) | 0;
  return result;
};
protoOf(ExtensionsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof ExtensionsMetadata))
    return false;
  if (!equals(this.n1s_1, other.n1s_1))
    return false;
  if (!equals(this.o1s_1, other.o1s_1))
    return false;
  if (!equals(this.p1s_1, other.p1s_1))
    return false;
  return true;
};
var ExtensionFactoryAccessorMetadata$$serializer$instance;
function ExtensionFactoryAccessorMetadata$$serializer$getInstance() {
  if (ExtensionFactoryAccessorMetadata$$serializer$instance == null)
    new ExtensionFactoryAccessorMetadata$$serializer();
  return ExtensionFactoryAccessorMetadata$$serializer$instance;
}
function ExtensionFactoryAccessorMetadata$$serializer() {
  ExtensionFactoryAccessorMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.ExtensionFactoryAccessorMetadata', this, 5);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('isSAM', true);
  tmp0_serialDesc.bt('name', true);
  tmp0_serialDesc.bt('isProperty', true);
  tmp0_serialDesc.bt('renderedKey', true);
  this.q1s_1 = tmp0_serialDesc;
}
protoOf(ExtensionFactoryAccessorMetadata$$serializer).r1s = function (encoder, value) {
  var tmp0_desc = this.q1s_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.s1s_1);
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.t1s_1 === false)) {
    tmp1_output.qm(tmp0_desc, 1, value.t1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.u1s_1 == null)) {
    tmp1_output.cn(tmp0_desc, 2, StringSerializer$getInstance(), value.u1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.v1s_1 === false)) {
    tmp1_output.qm(tmp0_desc, 3, value.v1s_1);
  }
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.w1s_1 === value.s1s_1)) {
    tmp1_output.ym(tmp0_desc, 4, value.w1s_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.r1s(encoder, tmp instanceof ExtensionFactoryAccessorMetadata ? tmp : THROW_CCE());
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.q1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_local3 = false;
  var tmp8_local4 = null;
  var tmp9_input = decoder.jl(tmp0_desc);
  if (tmp9_input.zl()) {
    tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.ll(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.ll(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.ll(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.xl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.ll(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.tl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.kl(tmp0_desc);
  return ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).hi = function () {
  return this.q1s_1;
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Init$(seen0, key, isSAM, name, isProperty, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, ExtensionFactoryAccessorMetadata$$serializer$getInstance().q1s_1);
  }
  $this.s1s_1 = key;
  if (0 === (seen0 & 2))
    $this.t1s_1 = false;
  else
    $this.t1s_1 = isSAM;
  if (0 === (seen0 & 4))
    $this.u1s_1 = null;
  else
    $this.u1s_1 = name;
  if (0 === (seen0 & 8))
    $this.v1s_1 = false;
  else
    $this.v1s_1 = isProperty;
  if (0 === (seen0 & 16))
    $this.w1s_1 = $this.s1s_1;
  else
    $this.w1s_1 = renderedKey;
  return $this;
}
function ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Create$(seen0, key, isSAM, name, isProperty, renderedKey, serializationConstructorMarker) {
  return ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Init$(seen0, key, isSAM, name, isProperty, renderedKey, serializationConstructorMarker, objectCreate(protoOf(ExtensionFactoryAccessorMetadata)));
}
function ExtensionFactoryAccessorMetadata() {
}
protoOf(ExtensionFactoryAccessorMetadata).toString = function () {
  return 'ExtensionFactoryAccessorMetadata(' + 'key=' + this.s1s_1 + ', ' + 'isSAM=' + this.t1s_1 + ', ' + 'name=' + this.u1s_1 + ', ' + 'isProperty=' + this.v1s_1 + ', ' + 'renderedKey=' + this.w1s_1 + ')';
};
protoOf(ExtensionFactoryAccessorMetadata).hashCode = function () {
  var result = getStringHashCode(this.s1s_1);
  result = imul(result, 31) + getBooleanHashCode(this.t1s_1) | 0;
  result = imul(result, 31) + (this.u1s_1 == null ? 0 : getStringHashCode(this.u1s_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.v1s_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.w1s_1) | 0;
  return result;
};
protoOf(ExtensionFactoryAccessorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof ExtensionFactoryAccessorMetadata))
    return false;
  if (!(this.s1s_1 === other.s1s_1))
    return false;
  if (!(this.t1s_1 === other.t1s_1))
    return false;
  if (!(this.u1s_1 == other.u1s_1))
    return false;
  if (!(this.v1s_1 === other.v1s_1))
    return false;
  if (!(this.w1s_1 === other.w1s_1))
    return false;
  return true;
};
var LifecyclePhase$Companion$instance;
function LifecyclePhase$Companion$getInstance() {
  LifecyclePhase$static_init();
  return LifecyclePhase$Companion$instance;
}
function LifecyclePhase$Companion$_get_$cachedSerializer__co6fm6($this) {
  return $this.f1r_1.d2();
}
function LifecyclePhase$Companion$LifecyclePhase$Companion$_anonymous__53meur() {
  return createSimpleEnumSerializer('dev.zacsweers.metro.gradle.analysis.LifecyclePhase', LifecyclePhase$values());
}
var LifecyclePhase$static_init_state;
function LifecyclePhase$static_init() {
  var state = LifecyclePhase$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(LifecyclePhase);
  }
  LifecyclePhase$static_init_state = 0;
  try {
    LifecyclePhase$INIT$instance = new LifecyclePhase('INIT', 0);
    LifecyclePhase$CLOSE$instance = new LifecyclePhase('CLOSE', 1);
    if (LifecyclePhase$Companion$instance == null)
      new LifecyclePhase$Companion();
  } catch ($p) {
    var reason = $p;
    LifecyclePhase$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
var LifecyclePhase$INIT$instance;
var LifecyclePhase$CLOSE$instance;
function LifecyclePhase$values() {
  LifecyclePhase$static_init();
  return [LifecyclePhase$INIT$getInstance(), LifecyclePhase$CLOSE$getInstance()];
}
function LifecyclePhase$Companion() {
  LifecyclePhase$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  this.f1r_1 = lazy(tmp, LifecyclePhase$Companion$LifecyclePhase$Companion$_anonymous__53meur);
}
protoOf(LifecyclePhase$Companion).y15 = function () {
  return LifecyclePhase$Companion$_get_$cachedSerializer__co6fm6(this);
};
protoOf(LifecyclePhase$Companion).bu = function (typeParamsSerializers) {
  return this.y15();
};
function LifecyclePhase$INIT$getInstance() {
  LifecyclePhase$static_init();
  return LifecyclePhase$INIT$instance;
}
function LifecyclePhase$CLOSE$getInstance() {
  LifecyclePhase$static_init();
  return LifecyclePhase$CLOSE$instance;
}
function LifecyclePhase(name, ordinal) {
  Enum.call(this, name, ordinal);
}
var LifecycleParameterMetadata$Companion$instance;
var LifecycleParameterMetadata$$serializer$instance;
function LifecycleParameterMetadata$$serializer$getInstance() {
  if (LifecycleParameterMetadata$$serializer$instance == null)
    new LifecycleParameterMetadata$$serializer();
  return LifecycleParameterMetadata$$serializer$instance;
}
function LifecycleParameterMetadata$Companion() {
}
function LifecycleParameterMetadata$$serializer() {
  LifecycleParameterMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.LifecycleParameterMetadata', this, 2);
  tmp0_serialDesc.bt('name', false);
  tmp0_serialDesc.bt('request', false);
  this.x1s_1 = tmp0_serialDesc;
}
protoOf(LifecycleParameterMetadata$$serializer).y1s = function (encoder, value) {
  var tmp0_desc = this.x1s_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.e1l_1);
  tmp1_output.an(tmp0_desc, 1, DependencyMetadata$$serializer$getInstance(), value.f1l_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(LifecycleParameterMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.y1s(encoder, tmp instanceof LifecycleParameterMetadata ? tmp : THROW_CCE());
};
protoOf(LifecycleParameterMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.x1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, DependencyMetadata$$serializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.vl(tmp0_desc, 1, DependencyMetadata$$serializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(LifecycleParameterMetadata$$serializer).hi = function () {
  return this.x1s_1;
};
protoOf(LifecycleParameterMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), DependencyMetadata$$serializer$getInstance()];
};
function LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Init$(seen0, name, request, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, LifecycleParameterMetadata$$serializer$getInstance().x1s_1);
  }
  $this.e1l_1 = name;
  $this.f1l_1 = request;
  return $this;
}
function LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Create$(seen0, name, request, serializationConstructorMarker) {
  return LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Init$(seen0, name, request, serializationConstructorMarker, objectCreate(protoOf(LifecycleParameterMetadata)));
}
function LifecycleParameterMetadata(name, request) {
  this.e1l_1 = name;
  this.f1l_1 = request;
}
protoOf(LifecycleParameterMetadata).toString = function () {
  return 'LifecycleParameterMetadata(' + 'name=' + this.e1l_1 + ', ' + 'request=' + this.f1l_1.toString() + ')';
};
protoOf(LifecycleParameterMetadata).hashCode = function () {
  var result = getStringHashCode(this.e1l_1);
  result = imul(result, 31) + this.f1l_1.hashCode() | 0;
  return result;
};
protoOf(LifecycleParameterMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof LifecycleParameterMetadata))
    return false;
  if (!(this.e1l_1 === other.e1l_1))
    return false;
  if (!this.f1l_1.equals(other.f1l_1))
    return false;
  return true;
};
var AssistedParameterMetadata$$serializer$instance;
function AssistedParameterMetadata$$serializer$getInstance() {
  if (AssistedParameterMetadata$$serializer$instance == null)
    new AssistedParameterMetadata$$serializer();
  return AssistedParameterMetadata$$serializer$instance;
}
function AssistedParameterMetadata$$serializer() {
  AssistedParameterMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.AssistedParameterMetadata', this, 2);
  tmp0_serialDesc.bt('key', false);
  tmp0_serialDesc.bt('name', false);
  this.z1s_1 = tmp0_serialDesc;
}
protoOf(AssistedParameterMetadata$$serializer).a1t = function (encoder, value) {
  var tmp0_desc = this.z1s_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  tmp1_output.ym(tmp0_desc, 0, value.b1t_1);
  tmp1_output.ym(tmp0_desc, 1, value.c1t_1);
  tmp1_output.kl(tmp0_desc);
};
protoOf(AssistedParameterMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.a1t(encoder, tmp instanceof AssistedParameterMetadata ? tmp : THROW_CCE());
};
protoOf(AssistedParameterMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.z1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.jl(tmp0_desc);
  if (tmp6_input.zl()) {
    tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.tl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.tl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.tl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.kl(tmp0_desc);
  return AssistedParameterMetadata$AssistedParameterMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(AssistedParameterMetadata$$serializer).hi = function () {
  return this.z1s_1;
};
protoOf(AssistedParameterMetadata$$serializer).qt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance()];
};
function AssistedParameterMetadata$AssistedParameterMetadata_init_$Init$(seen0, key, name, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, AssistedParameterMetadata$$serializer$getInstance().z1s_1);
  }
  $this.b1t_1 = key;
  $this.c1t_1 = name;
  return $this;
}
function AssistedParameterMetadata$AssistedParameterMetadata_init_$Create$(seen0, key, name, serializationConstructorMarker) {
  return AssistedParameterMetadata$AssistedParameterMetadata_init_$Init$(seen0, key, name, serializationConstructorMarker, objectCreate(protoOf(AssistedParameterMetadata)));
}
function AssistedParameterMetadata() {
}
protoOf(AssistedParameterMetadata).toString = function () {
  return 'AssistedParameterMetadata(' + 'key=' + this.b1t_1 + ', ' + 'name=' + this.c1t_1 + ')';
};
protoOf(AssistedParameterMetadata).hashCode = function () {
  var result = getStringHashCode(this.b1t_1);
  result = imul(result, 31) + getStringHashCode(this.c1t_1) | 0;
  return result;
};
protoOf(AssistedParameterMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AssistedParameterMetadata))
    return false;
  if (!(this.b1t_1 === other.b1t_1))
    return false;
  if (!(this.c1t_1 === other.c1t_1))
    return false;
  return true;
};
var GraphOptimizationStatsMetadata$Companion$instance;
function GraphOptimizationStatsMetadata$Companion$getInstance() {
  GraphOptimizationStatsMetadata$static_init();
  return GraphOptimizationStatsMetadata$Companion$instance;
}
function GraphOptimizationStatsMetadata$Companion$GraphOptimizationStatsMetadata$Companion$$childSerializers$_anonymous__hbnd3i() {
  return new LinkedHashMapSerializer(StringSerializer$getInstance(), IntSerializer$getInstance());
}
var GraphOptimizationStatsMetadata$$serializer$instance;
function GraphOptimizationStatsMetadata$$serializer$getInstance() {
  if (GraphOptimizationStatsMetadata$$serializer$instance == null)
    new GraphOptimizationStatsMetadata$$serializer();
  return GraphOptimizationStatsMetadata$$serializer$instance;
}
var GraphOptimizationStatsMetadata$static_init_state;
function GraphOptimizationStatsMetadata$static_init() {
  var state = GraphOptimizationStatsMetadata$static_init_state;
  if (!state)
    return Unit$instance;
  if (state === 2) {
    staticInitializationFailureWithClassName(GraphOptimizationStatsMetadata);
  }
  GraphOptimizationStatsMetadata$static_init_state = 0;
  try {
    if (GraphOptimizationStatsMetadata$Companion$instance == null)
      new GraphOptimizationStatsMetadata$Companion();
  } catch ($p) {
    var reason = $p;
    GraphOptimizationStatsMetadata$static_init_state = 2;
    staticInitializationFailure(reason);
  }
}
function GraphOptimizationStatsMetadata$Companion() {
  GraphOptimizationStatsMetadata$Companion$instance = this;
  var tmp = LazyThreadSafetyMode$PUBLICATION$getInstance();
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  this.d1t_1 = [null, null, null, null, null, null, null, null, null, lazy(tmp, GraphOptimizationStatsMetadata$Companion$GraphOptimizationStatsMetadata$Companion$$childSerializers$_anonymous__hbnd3i)];
}
function GraphOptimizationStatsMetadata$$serializer() {
  GraphOptimizationStatsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphOptimizationStatsMetadata', this, 10);
  tmp0_serialDesc.bt('bindingsPrunedByShrinking', true);
  tmp0_serialDesc.bt('classConstructorDirectInvocations', true);
  tmp0_serialDesc.bt('classConstructorNewInstanceCalls', true);
  tmp0_serialDesc.bt('providerDirectInvocations', true);
  tmp0_serialDesc.bt('providerNewInstanceCalls', true);
  tmp0_serialDesc.bt('shardsGenerated', true);
  tmp0_serialDesc.bt('shardedSupertypes', true);
  tmp0_serialDesc.bt('shardedInitFunctions', true);
  tmp0_serialDesc.bt('providerInlines', true);
  tmp0_serialDesc.bt('providerInlineFallbacks', true);
  this.e1t_1 = tmp0_serialDesc;
}
protoOf(GraphOptimizationStatsMetadata$$serializer).f1t = function (encoder, value) {
  var tmp0_desc = this.e1t_1;
  var tmp1_output = encoder.jl(tmp0_desc);
  var tmp2_cached = GraphOptimizationStatsMetadata$Companion$getInstance().d1t_1;
  if (tmp1_output.gn(tmp0_desc, 0) ? true : !(value.g1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 0, value.g1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 1) ? true : !(value.h1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 1, value.h1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 2) ? true : !(value.i1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 2, value.i1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 3) ? true : !(value.j1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 3, value.j1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 4) ? true : !(value.k1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 4, value.k1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 5) ? true : !(value.l1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 5, value.l1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 6) ? true : !(value.m1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 6, value.m1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 7) ? true : !(value.n1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 7, value.n1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 8) ? true : !(value.o1t_1 === 0)) {
    tmp1_output.tm(tmp0_desc, 8, value.o1t_1);
  }
  if (tmp1_output.gn(tmp0_desc, 9) ? true : !equals(value.p1t_1, emptyMap())) {
    tmp1_output.an(tmp0_desc, 9, tmp2_cached[9].d2(), value.p1t_1);
  }
  tmp1_output.kl(tmp0_desc);
};
protoOf(GraphOptimizationStatsMetadata$$serializer).ii = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.f1t(encoder, tmp instanceof GraphOptimizationStatsMetadata ? tmp : THROW_CCE());
};
protoOf(GraphOptimizationStatsMetadata$$serializer).ji = function (decoder) {
  var tmp0_desc = this.e1t_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = 0;
  var tmp5_local1 = 0;
  var tmp6_local2 = 0;
  var tmp7_local3 = 0;
  var tmp8_local4 = 0;
  var tmp9_local5 = 0;
  var tmp10_local6 = 0;
  var tmp11_local7 = 0;
  var tmp12_local8 = 0;
  var tmp13_local9 = null;
  var tmp14_input = decoder.jl(tmp0_desc);
  var tmp15_cached = GraphOptimizationStatsMetadata$Companion$getInstance().d1t_1;
  if (tmp14_input.zl()) {
    tmp4_local0 = tmp14_input.ol(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp14_input.ol(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp14_input.ol(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp14_input.ol(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp14_input.ol(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp14_input.ol(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp14_input.ol(tmp0_desc, 6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp14_input.ol(tmp0_desc, 7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp14_input.ol(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp14_input.vl(tmp0_desc, 9, tmp15_cached[9].d2(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp14_input.am(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp14_input.ol(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp14_input.ol(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp14_input.ol(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp14_input.ol(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp14_input.ol(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp14_input.ol(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp14_input.ol(tmp0_desc, 6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp14_input.ol(tmp0_desc, 7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp14_input.ol(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp14_input.vl(tmp0_desc, 9, tmp15_cached[9].d2(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp14_input.kl(tmp0_desc);
  return GraphOptimizationStatsMetadata$GraphOptimizationStatsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, null);
};
protoOf(GraphOptimizationStatsMetadata$$serializer).hi = function () {
  return this.e1t_1;
};
protoOf(GraphOptimizationStatsMetadata$$serializer).qt = function () {
  var tmp0_cached = GraphOptimizationStatsMetadata$Companion$getInstance().d1t_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[9].d2()];
};
function GraphOptimizationStatsMetadata$GraphOptimizationStatsMetadata_init_$Init$(seen0, bindingsPrunedByShrinking, classConstructorDirectInvocations, classConstructorNewInstanceCalls, providerDirectInvocations, providerNewInstanceCalls, shardsGenerated, shardedSupertypes, shardedInitFunctions, providerInlines, providerInlineFallbacks, serializationConstructorMarker, $this) {
  GraphOptimizationStatsMetadata$static_init();
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, GraphOptimizationStatsMetadata$$serializer$getInstance().e1t_1);
  }
  if (0 === (seen0 & 1))
    $this.g1t_1 = 0;
  else
    $this.g1t_1 = bindingsPrunedByShrinking;
  if (0 === (seen0 & 2))
    $this.h1t_1 = 0;
  else
    $this.h1t_1 = classConstructorDirectInvocations;
  if (0 === (seen0 & 4))
    $this.i1t_1 = 0;
  else
    $this.i1t_1 = classConstructorNewInstanceCalls;
  if (0 === (seen0 & 8))
    $this.j1t_1 = 0;
  else
    $this.j1t_1 = providerDirectInvocations;
  if (0 === (seen0 & 16))
    $this.k1t_1 = 0;
  else
    $this.k1t_1 = providerNewInstanceCalls;
  if (0 === (seen0 & 32))
    $this.l1t_1 = 0;
  else
    $this.l1t_1 = shardsGenerated;
  if (0 === (seen0 & 64))
    $this.m1t_1 = 0;
  else
    $this.m1t_1 = shardedSupertypes;
  if (0 === (seen0 & 128))
    $this.n1t_1 = 0;
  else
    $this.n1t_1 = shardedInitFunctions;
  if (0 === (seen0 & 256))
    $this.o1t_1 = 0;
  else
    $this.o1t_1 = providerInlines;
  if (0 === (seen0 & 512))
    $this.p1t_1 = emptyMap();
  else
    $this.p1t_1 = providerInlineFallbacks;
  return $this;
}
function GraphOptimizationStatsMetadata$GraphOptimizationStatsMetadata_init_$Create$(seen0, bindingsPrunedByShrinking, classConstructorDirectInvocations, classConstructorNewInstanceCalls, providerDirectInvocations, providerNewInstanceCalls, shardsGenerated, shardedSupertypes, shardedInitFunctions, providerInlines, providerInlineFallbacks, serializationConstructorMarker) {
  return GraphOptimizationStatsMetadata$GraphOptimizationStatsMetadata_init_$Init$(seen0, bindingsPrunedByShrinking, classConstructorDirectInvocations, classConstructorNewInstanceCalls, providerDirectInvocations, providerNewInstanceCalls, shardsGenerated, shardedSupertypes, shardedInitFunctions, providerInlines, providerInlineFallbacks, serializationConstructorMarker, objectCreate(protoOf(GraphOptimizationStatsMetadata)));
}
function GraphOptimizationStatsMetadata(bindingsPrunedByShrinking, classConstructorDirectInvocations, classConstructorNewInstanceCalls, providerDirectInvocations, providerNewInstanceCalls, shardsGenerated, shardedSupertypes, shardedInitFunctions, providerInlines, providerInlineFallbacks) {
  GraphOptimizationStatsMetadata$Companion$getInstance();
  bindingsPrunedByShrinking = bindingsPrunedByShrinking === VOID ? 0 : bindingsPrunedByShrinking;
  classConstructorDirectInvocations = classConstructorDirectInvocations === VOID ? 0 : classConstructorDirectInvocations;
  classConstructorNewInstanceCalls = classConstructorNewInstanceCalls === VOID ? 0 : classConstructorNewInstanceCalls;
  providerDirectInvocations = providerDirectInvocations === VOID ? 0 : providerDirectInvocations;
  providerNewInstanceCalls = providerNewInstanceCalls === VOID ? 0 : providerNewInstanceCalls;
  shardsGenerated = shardsGenerated === VOID ? 0 : shardsGenerated;
  shardedSupertypes = shardedSupertypes === VOID ? 0 : shardedSupertypes;
  shardedInitFunctions = shardedInitFunctions === VOID ? 0 : shardedInitFunctions;
  providerInlines = providerInlines === VOID ? 0 : providerInlines;
  providerInlineFallbacks = providerInlineFallbacks === VOID ? emptyMap() : providerInlineFallbacks;
  GraphOptimizationStatsMetadata$static_init();
  this.g1t_1 = bindingsPrunedByShrinking;
  this.h1t_1 = classConstructorDirectInvocations;
  this.i1t_1 = classConstructorNewInstanceCalls;
  this.j1t_1 = providerDirectInvocations;
  this.k1t_1 = providerNewInstanceCalls;
  this.l1t_1 = shardsGenerated;
  this.m1t_1 = shardedSupertypes;
  this.n1t_1 = shardedInitFunctions;
  this.o1t_1 = providerInlines;
  this.p1t_1 = providerInlineFallbacks;
}
protoOf(GraphOptimizationStatsMetadata).toString = function () {
  return 'GraphOptimizationStatsMetadata(' + 'bindingsPrunedByShrinking=' + this.g1t_1 + ', ' + 'classConstructorDirectInvocations=' + this.h1t_1 + ', ' + 'classConstructorNewInstanceCalls=' + this.i1t_1 + ', ' + 'providerDirectInvocations=' + this.j1t_1 + ', ' + 'providerNewInstanceCalls=' + this.k1t_1 + ', ' + 'shardsGenerated=' + this.l1t_1 + ', ' + 'shardedSupertypes=' + this.m1t_1 + ', ' + 'shardedInitFunctions=' + this.n1t_1 + ', ' + 'providerInlines=' + this.o1t_1 + ', ' + 'providerInlineFallbacks=' + toString(this.p1t_1) + ')';
};
protoOf(GraphOptimizationStatsMetadata).hashCode = function () {
  var result = this.g1t_1;
  result = imul(result, 31) + this.h1t_1 | 0;
  result = imul(result, 31) + this.i1t_1 | 0;
  result = imul(result, 31) + this.j1t_1 | 0;
  result = imul(result, 31) + this.k1t_1 | 0;
  result = imul(result, 31) + this.l1t_1 | 0;
  result = imul(result, 31) + this.m1t_1 | 0;
  result = imul(result, 31) + this.n1t_1 | 0;
  result = imul(result, 31) + this.o1t_1 | 0;
  result = imul(result, 31) + hashCode(this.p1t_1) | 0;
  return result;
};
protoOf(GraphOptimizationStatsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphOptimizationStatsMetadata))
    return false;
  if (!(this.g1t_1 === other.g1t_1))
    return false;
  if (!(this.h1t_1 === other.h1t_1))
    return false;
  if (!(this.i1t_1 === other.i1t_1))
    return false;
  if (!(this.j1t_1 === other.j1t_1))
    return false;
  if (!(this.k1t_1 === other.k1t_1))
    return false;
  if (!(this.l1t_1 === other.l1t_1))
    return false;
  if (!(this.m1t_1 === other.m1t_1))
    return false;
  if (!(this.n1t_1 === other.n1t_1))
    return false;
  if (!(this.o1t_1 === other.o1t_1))
    return false;
  if (!equals(this.p1t_1, other.p1t_1))
    return false;
  return true;
};
//region block: post-declaration
protoOf(BindingExplanation$$serializer).rt = typeParametersSerializers;
protoOf(BindingExplanationCandidate$$serializer).rt = typeParametersSerializers;
protoOf(BindingExplanationRequest$$serializer).rt = typeParametersSerializers;
protoOf(BindingExplanationContext$$serializer).rt = typeParametersSerializers;
protoOf(BindingDeclaration$$serializer).rt = typeParametersSerializers;
protoOf(BindingSourceLocation$$serializer).rt = typeParametersSerializers;
protoOf(FullAnalysisReport$$serializer).rt = typeParametersSerializers;
protoOf(GraphAnalysis$$serializer).rt = typeParametersSerializers;
protoOf(FanScore$$serializer).rt = typeParametersSerializers;
protoOf(FanAnalysisResult$$serializer).rt = typeParametersSerializers;
protoOf(CentralityScore$$serializer).rt = typeParametersSerializers;
protoOf(CentralityResult$$serializer).rt = typeParametersSerializers;
protoOf(DominatorNode$$serializer).rt = typeParametersSerializers;
protoOf(DominatorResult$$serializer).rt = typeParametersSerializers;
protoOf(PathsToRootResult$$serializer).rt = typeParametersSerializers;
protoOf(LongestPathResult$$serializer).rt = typeParametersSerializers;
protoOf(GraphStatistics$$serializer).rt = typeParametersSerializers;
protoOf(GraphMetadata$$serializer).rt = typeParametersSerializers;
protoOf(GraphStatsMetadata$$serializer).rt = typeParametersSerializers;
protoOf(BindingMetadata$$serializer).rt = typeParametersSerializers;
protoOf(IncludedGraphMetadata$$serializer).rt = typeParametersSerializers;
protoOf(GraphDependencyMetadata$$serializer).rt = typeParametersSerializers;
protoOf(DependencyMetadata$$serializer).rt = typeParametersSerializers;
protoOf(AccessorMetadata$$serializer).rt = typeParametersSerializers;
protoOf(RootsMetadata$$serializer).rt = typeParametersSerializers;
protoOf(DerivedFromMetadata$$serializer).rt = typeParametersSerializers;
protoOf(MultibindingMetadata$$serializer).rt = typeParametersSerializers;
protoOf(OptionalWrapperMetadata$$serializer).rt = typeParametersSerializers;
protoOf(LifecycleCallbackMetadata$$serializer).rt = typeParametersSerializers;
protoOf(AssistedTargetMetadata$$serializer).rt = typeParametersSerializers;
protoOf(InjectorMetadata$$serializer).rt = typeParametersSerializers;
protoOf(ExtensionAccessorMetadata$$serializer).rt = typeParametersSerializers;
protoOf(ExtensionsMetadata$$serializer).rt = typeParametersSerializers;
protoOf(ExtensionFactoryAccessorMetadata$$serializer).rt = typeParametersSerializers;
protoOf(LifecycleParameterMetadata$$serializer).rt = typeParametersSerializers;
protoOf(AssistedParameterMetadata$$serializer).rt = typeParametersSerializers;
protoOf(GraphOptimizationStatsMetadata$$serializer).rt = typeParametersSerializers;
//endregion
//region block: init
BindingExplanation$static_init_state = 1;
BindingExplanationCandidate$static_init_state = 1;
BindingExplanationOutcome$static_init_state = 1;
BindingCandidateStatus$static_init_state = 1;
BindingExplanationPhase$static_init_state = 1;
BindingReason$static_init_state = 1;
FullAnalysisReport$static_init_state = 1;
GraphAnalysis$static_init_state = 1;
FanScore$static_init_state = 1;
FanAnalysisResult$static_init_state = 1;
CentralityResult$static_init_state = 1;
DominatorNode$static_init_state = 1;
DominatorResult$static_init_state = 1;
PathsToRootResult$static_init_state = 1;
LongestPathResult$static_init_state = 1;
GraphStatistics$static_init_state = 1;
GraphMetadata$static_init_state = 1;
GraphStatsMetadata$Companion$instance = new GraphStatsMetadata$Companion();
BindingMetadata$static_init_state = 1;
GraphDependencyMetadata$Companion$instance = new GraphDependencyMetadata$Companion();
DependencyMetadata$Companion$instance = new DependencyMetadata$Companion();
AccessorMetadata$Companion$instance = new AccessorMetadata$Companion();
RootsMetadata$static_init_state = 1;
DerivedFromMetadata$static_init_state = 1;
MultibindingMetadata$static_init_state = 1;
OptionalWrapperMetadata$Companion$instance = new OptionalWrapperMetadata$Companion();
LifecycleCallbackMetadata$static_init_state = 1;
AssistedTargetMetadata$static_init_state = 1;
ExtensionsMetadata$static_init_state = 1;
LifecyclePhase$static_init_state = 1;
LifecycleParameterMetadata$Companion$instance = new LifecycleParameterMetadata$Companion();
GraphOptimizationStatsMetadata$static_init_state = 1;
//endregion
//region block: exports
export {
  BindingExplanation as BindingExplanationtrjyxewvnqvh,
  AccessorMetadata as AccessorMetadatabrzra2dayqyz,
  BindingMetadata as BindingMetadata2vqn7lk5kttug,
  DependencyMetadata as DependencyMetadata8rtjsv2z9kiq,
  DerivedFromMetadata as DerivedFromMetadata1r7wuyu00ri1q,
  FullAnalysisReport as FullAnalysisReport2xfl94zu4035r,
  GraphAnalysis as GraphAnalysis3tvx3nafb3xyc,
  GraphDependencyMetadata as GraphDependencyMetadata10z3tse19c59g,
  GraphMetadata as GraphMetadata374r61jzvfi7l,
  GraphStatsMetadata as GraphStatsMetadata2mb61swu85h8w,
  LifecycleParameterMetadata as LifecycleParameterMetadata2tcyrwfwut3hm,
  MultibindingMetadata as MultibindingMetadata29e72hjz84wjv,
  OptionalWrapperMetadata as OptionalWrapperMetadata325xthvr1c6hr,
  analysisEdges as analysisEdges21jont9fxzxmq,
  BindingCandidateStatus$SELECTED$getInstance as BindingCandidateStatus$SELECTED$getInstance2cfyov6j2a6z8,
  BindingExplanationOutcome$SELECTED$getInstance as BindingExplanationOutcome$SELECTED$getInstance2tfy6rsok1hmq,
};
//endregion

//# sourceMappingURL=metro-graphs.mjs.map
