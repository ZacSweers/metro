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
  return BindingExplanationPhase$Companion$getInstance().z15();
}
function BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_0() {
  return BindingExplanationOutcome$Companion$getInstance().z15();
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
  this.t1h_1 = [null, tmp_0, tmp_2, tmp_4, null, lazy(tmp_5, BindingExplanation$Companion$BindingExplanation$Companion$$childSerializers$_anonymous__vqxogi_2)];
}
function BindingExplanation$$serializer() {
  BindingExplanation$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanation', this, 6);
  tmp0_serialDesc.ct('context', false);
  tmp0_serialDesc.ct('phase', false);
  tmp0_serialDesc.ct('outcome', false);
  tmp0_serialDesc.ct('candidates', false);
  tmp0_serialDesc.ct('request', true);
  tmp0_serialDesc.ct('details', true);
  this.u1h_1 = tmp0_serialDesc;
}
protoOf(BindingExplanation$$serializer).v1h = function (encoder, value) {
  var tmp0_desc = this.u1h_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = BindingExplanation$Companion$getInstance().t1h_1;
  tmp1_output.bn(tmp0_desc, 0, BindingExplanationContext$$serializer$getInstance(), value.w1h_1);
  tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.x1h_1);
  tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.y1h_1);
  tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.z1h_1);
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.a1i_1 == null)) {
    tmp1_output.dn(tmp0_desc, 4, BindingExplanationRequest$$serializer$getInstance(), value.a1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 5) ? true : !equals(value.b1i_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 5, tmp2_cached[5].d2(), value.b1i_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingExplanation$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.v1h(encoder, tmp instanceof BindingExplanation ? tmp : THROW_CCE());
};
protoOf(BindingExplanation$$serializer).ki = function (decoder) {
  var tmp0_desc = this.u1h_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_local5 = null;
  var tmp10_input = decoder.kl(tmp0_desc);
  var tmp11_cached = BindingExplanation$Companion$getInstance().t1h_1;
  if (tmp10_input.am()) {
    tmp4_local0 = tmp10_input.wl(tmp0_desc, 0, BindingExplanationContext$$serializer$getInstance(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp10_input.wl(tmp0_desc, 1, tmp11_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp10_input.wl(tmp0_desc, 2, tmp11_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp10_input.wl(tmp0_desc, 3, tmp11_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp10_input.yl(tmp0_desc, 4, BindingExplanationRequest$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp10_input.wl(tmp0_desc, 5, tmp11_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp10_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp10_input.wl(tmp0_desc, 0, BindingExplanationContext$$serializer$getInstance(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp10_input.wl(tmp0_desc, 1, tmp11_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp10_input.wl(tmp0_desc, 2, tmp11_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp10_input.wl(tmp0_desc, 3, tmp11_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp10_input.yl(tmp0_desc, 4, BindingExplanationRequest$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp10_input.wl(tmp0_desc, 5, tmp11_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp10_input.ll(tmp0_desc);
  return BindingExplanation$BindingExplanation_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, null);
};
protoOf(BindingExplanation$$serializer).ii = function () {
  return this.u1h_1;
};
protoOf(BindingExplanation$$serializer).rt = function () {
  var tmp0_cached = BindingExplanation$Companion$getInstance().t1h_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [BindingExplanationContext$$serializer$getInstance(), tmp0_cached[1].d2(), tmp0_cached[2].d2(), tmp0_cached[3].d2(), get_nullable(BindingExplanationRequest$$serializer$getInstance()), tmp0_cached[5].d2()];
};
function BindingExplanation$BindingExplanation_init_$Init$(seen0, context, phase, outcome, candidates, request, details, serializationConstructorMarker, $this) {
  BindingExplanation$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, BindingExplanation$$serializer$getInstance().u1h_1);
  }
  $this.w1h_1 = context;
  $this.x1h_1 = phase;
  $this.y1h_1 = outcome;
  $this.z1h_1 = candidates;
  if (0 === (seen0 & 16))
    $this.a1i_1 = null;
  else
    $this.a1i_1 = request;
  if (0 === (seen0 & 32))
    $this.b1i_1 = emptyList();
  else
    $this.b1i_1 = details;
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
  this.w1h_1 = context;
  this.x1h_1 = phase;
  this.y1h_1 = outcome;
  this.z1h_1 = candidates;
  this.a1i_1 = request;
  this.b1i_1 = details;
}
protoOf(BindingExplanation).toString = function () {
  return 'BindingExplanation(' + 'context=' + this.w1h_1.toString() + ', ' + 'phase=' + this.x1h_1.toString() + ', ' + 'outcome=' + this.y1h_1.toString() + ', ' + 'candidates=' + toString(this.z1h_1) + ', ' + 'request=' + toString_0(this.a1i_1) + ', ' + 'details=' + toString(this.b1i_1) + ')';
};
protoOf(BindingExplanation).hashCode = function () {
  var result = this.w1h_1.hashCode();
  result = imul(result, 31) + this.x1h_1.hashCode() | 0;
  result = imul(result, 31) + this.y1h_1.hashCode() | 0;
  result = imul(result, 31) + hashCode(this.z1h_1) | 0;
  result = imul(result, 31) + (this.a1i_1 == null ? 0 : this.a1i_1.hashCode()) | 0;
  result = imul(result, 31) + hashCode(this.b1i_1) | 0;
  return result;
};
protoOf(BindingExplanation).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanation))
    return false;
  if (!this.w1h_1.equals(other.w1h_1))
    return false;
  if (!this.x1h_1.equals(other.x1h_1))
    return false;
  if (!this.y1h_1.equals(other.y1h_1))
    return false;
  if (!equals(this.z1h_1, other.z1h_1))
    return false;
  if (!equals(this.a1i_1, other.a1i_1))
    return false;
  if (!equals(this.b1i_1, other.b1i_1))
    return false;
  return true;
};
var BindingExplanationCandidate$Companion$instance;
function BindingExplanationCandidate$Companion$getInstance() {
  BindingExplanationCandidate$static_init();
  return BindingExplanationCandidate$Companion$instance;
}
function BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0() {
  return BindingCandidateStatus$Companion$getInstance().z15();
}
function BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_0() {
  return BindingReason$Companion$getInstance().z15();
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
  this.e1i_1 = [null, null, tmp_0, tmp_2, null, null, tmp_4, lazy(tmp_5, BindingExplanationCandidate$Companion$BindingExplanationCandidate$Companion$$childSerializers$_anonymous__omaia0_2), null];
}
function BindingExplanationCandidate$$serializer() {
  BindingExplanationCandidate$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.compiler.graph.explanation.BindingExplanationCandidate', this, 9);
  tmp0_serialDesc.ct('id', false);
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('status', false);
  tmp0_serialDesc.ct('reason', false);
  tmp0_serialDesc.ct('declaration', true);
  tmp0_serialDesc.ct('ownerGraphId', true);
  tmp0_serialDesc.ct('relatedDeclarations', true);
  tmp0_serialDesc.ct('details', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.f1i_1 = tmp0_serialDesc;
}
protoOf(BindingExplanationCandidate$$serializer).g1i = function (encoder, value) {
  var tmp0_desc = this.f1i_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = BindingExplanationCandidate$Companion$getInstance().e1i_1;
  tmp1_output.zm(tmp0_desc, 0, value.h1i_1);
  tmp1_output.zm(tmp0_desc, 1, value.i1i_1);
  tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.j1i_1);
  tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.k1i_1);
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.l1i_1 == null)) {
    tmp1_output.dn(tmp0_desc, 4, BindingDeclaration$$serializer$getInstance(), value.l1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 5) ? true : !(value.m1i_1 == null)) {
    tmp1_output.dn(tmp0_desc, 5, StringSerializer$getInstance(), value.m1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !equals(value.n1i_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 6, tmp2_cached[6].d2(), value.n1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !equals(value.o1i_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 7, tmp2_cached[7].d2(), value.o1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 8) ? true : !(value.p1i_1 === value.i1i_1)) {
    tmp1_output.zm(tmp0_desc, 8, value.p1i_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingExplanationCandidate$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.g1i(encoder, tmp instanceof BindingExplanationCandidate ? tmp : THROW_CCE());
};
protoOf(BindingExplanationCandidate$$serializer).ki = function (decoder) {
  var tmp0_desc = this.f1i_1;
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
  var tmp13_input = decoder.kl(tmp0_desc);
  var tmp14_cached = BindingExplanationCandidate$Companion$getInstance().e1i_1;
  if (tmp13_input.am()) {
    tmp4_local0 = tmp13_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp13_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp13_input.wl(tmp0_desc, 2, tmp14_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp13_input.wl(tmp0_desc, 3, tmp14_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp13_input.yl(tmp0_desc, 4, BindingDeclaration$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp13_input.yl(tmp0_desc, 5, StringSerializer$getInstance(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp13_input.wl(tmp0_desc, 6, tmp14_cached[6].d2(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp13_input.wl(tmp0_desc, 7, tmp14_cached[7].d2(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp13_input.ul(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp13_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp13_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp13_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp13_input.wl(tmp0_desc, 2, tmp14_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp13_input.wl(tmp0_desc, 3, tmp14_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp13_input.yl(tmp0_desc, 4, BindingDeclaration$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp13_input.yl(tmp0_desc, 5, StringSerializer$getInstance(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp13_input.wl(tmp0_desc, 6, tmp14_cached[6].d2(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp13_input.wl(tmp0_desc, 7, tmp14_cached[7].d2(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp13_input.ul(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp13_input.ll(tmp0_desc);
  return BindingExplanationCandidate$BindingExplanationCandidate_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, null);
};
protoOf(BindingExplanationCandidate$$serializer).ii = function () {
  return this.f1i_1;
};
protoOf(BindingExplanationCandidate$$serializer).rt = function () {
  var tmp0_cached = BindingExplanationCandidate$Companion$getInstance().e1i_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[2].d2(), tmp0_cached[3].d2(), get_nullable(BindingDeclaration$$serializer$getInstance()), get_nullable(StringSerializer$getInstance()), tmp0_cached[6].d2(), tmp0_cached[7].d2(), StringSerializer$getInstance()];
};
function BindingExplanationCandidate$BindingExplanationCandidate_init_$Init$(seen0, id, key, status, reason, declaration, ownerGraphId, relatedDeclarations, details, renderedKey, serializationConstructorMarker, $this) {
  BindingExplanationCandidate$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, BindingExplanationCandidate$$serializer$getInstance().f1i_1);
  }
  $this.h1i_1 = id;
  $this.i1i_1 = key;
  $this.j1i_1 = status;
  $this.k1i_1 = reason;
  if (0 === (seen0 & 16))
    $this.l1i_1 = null;
  else
    $this.l1i_1 = declaration;
  if (0 === (seen0 & 32))
    $this.m1i_1 = null;
  else
    $this.m1i_1 = ownerGraphId;
  if (0 === (seen0 & 64))
    $this.n1i_1 = emptyList();
  else
    $this.n1i_1 = relatedDeclarations;
  if (0 === (seen0 & 128))
    $this.o1i_1 = emptyList();
  else
    $this.o1i_1 = details;
  if (0 === (seen0 & 256))
    $this.p1i_1 = $this.i1i_1;
  else
    $this.p1i_1 = renderedKey;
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
  this.h1i_1 = id;
  this.i1i_1 = key;
  this.j1i_1 = status;
  this.k1i_1 = reason;
  this.l1i_1 = declaration;
  this.m1i_1 = ownerGraphId;
  this.n1i_1 = relatedDeclarations;
  this.o1i_1 = details;
  this.p1i_1 = renderedKey;
}
protoOf(BindingExplanationCandidate).toString = function () {
  return 'BindingExplanationCandidate(' + 'id=' + this.h1i_1 + ', ' + 'key=' + this.i1i_1 + ', ' + 'status=' + this.j1i_1.toString() + ', ' + 'reason=' + this.k1i_1.toString() + ', ' + 'declaration=' + toString_0(this.l1i_1) + ', ' + 'ownerGraphId=' + this.m1i_1 + ', ' + 'relatedDeclarations=' + toString(this.n1i_1) + ', ' + 'details=' + toString(this.o1i_1) + ', ' + 'renderedKey=' + this.p1i_1 + ')';
};
protoOf(BindingExplanationCandidate).hashCode = function () {
  var result = getStringHashCode(this.h1i_1);
  result = imul(result, 31) + getStringHashCode(this.i1i_1) | 0;
  result = imul(result, 31) + this.j1i_1.hashCode() | 0;
  result = imul(result, 31) + this.k1i_1.hashCode() | 0;
  result = imul(result, 31) + (this.l1i_1 == null ? 0 : this.l1i_1.hashCode()) | 0;
  result = imul(result, 31) + (this.m1i_1 == null ? 0 : getStringHashCode(this.m1i_1)) | 0;
  result = imul(result, 31) + hashCode(this.n1i_1) | 0;
  result = imul(result, 31) + hashCode(this.o1i_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.p1i_1) | 0;
  return result;
};
protoOf(BindingExplanationCandidate).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanationCandidate))
    return false;
  if (!(this.h1i_1 === other.h1i_1))
    return false;
  if (!(this.i1i_1 === other.i1i_1))
    return false;
  if (!this.j1i_1.equals(other.j1i_1))
    return false;
  if (!this.k1i_1.equals(other.k1i_1))
    return false;
  if (!equals(this.l1i_1, other.l1i_1))
    return false;
  if (!(this.m1i_1 == other.m1i_1))
    return false;
  if (!equals(this.n1i_1, other.n1i_1))
    return false;
  if (!equals(this.o1i_1, other.o1i_1))
    return false;
  if (!(this.p1i_1 === other.p1i_1))
    return false;
  return true;
};
var BindingExplanationOutcome$Companion$instance;
function BindingExplanationOutcome$Companion$getInstance() {
  BindingExplanationOutcome$static_init();
  return BindingExplanationOutcome$Companion$instance;
}
function BindingExplanationOutcome$Companion$_get_$cachedSerializer__62ffp7($this) {
  return $this.s1h_1.d2();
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
  this.s1h_1 = lazy(tmp, BindingExplanationOutcome$Companion$BindingExplanationOutcome$Companion$_anonymous__vfjlgx);
}
protoOf(BindingExplanationOutcome$Companion).z15 = function () {
  return BindingExplanationOutcome$Companion$_get_$cachedSerializer__62ffp7(this);
};
protoOf(BindingExplanationOutcome$Companion).cu = function (typeParamsSerializers) {
  return this.z15();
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('declaration', true);
  tmp0_serialDesc.ct('hasDefault', true);
  tmp0_serialDesc.ct('isOptional', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.q1i_1 = tmp0_serialDesc;
}
protoOf(BindingExplanationRequest$$serializer).r1i = function (encoder, value) {
  var tmp0_desc = this.q1i_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.s1i_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.t1i_1 == null)) {
    tmp1_output.dn(tmp0_desc, 1, BindingDeclaration$$serializer$getInstance(), value.t1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.u1i_1 === false)) {
    tmp1_output.rm(tmp0_desc, 2, value.u1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.v1i_1 === false)) {
    tmp1_output.rm(tmp0_desc, 3, value.v1i_1);
  }
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.w1i_1 === value.s1i_1)) {
    tmp1_output.zm(tmp0_desc, 4, value.w1i_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingExplanationRequest$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.r1i(encoder, tmp instanceof BindingExplanationRequest ? tmp : THROW_CCE());
};
protoOf(BindingExplanationRequest$$serializer).ki = function (decoder) {
  var tmp0_desc = this.q1i_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_local3 = false;
  var tmp8_local4 = null;
  var tmp9_input = decoder.kl(tmp0_desc);
  if (tmp9_input.am()) {
    tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.yl(tmp0_desc, 1, BindingDeclaration$$serializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.ml(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.ml(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.yl(tmp0_desc, 1, BindingDeclaration$$serializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.ml(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.ml(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.ll(tmp0_desc);
  return BindingExplanationRequest$BindingExplanationRequest_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(BindingExplanationRequest$$serializer).ii = function () {
  return this.q1i_1;
};
protoOf(BindingExplanationRequest$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(BindingDeclaration$$serializer$getInstance()), BooleanSerializer$getInstance(), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function BindingExplanationRequest$BindingExplanationRequest_init_$Init$(seen0, key, declaration, hasDefault, isOptional, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, BindingExplanationRequest$$serializer$getInstance().q1i_1);
  }
  $this.s1i_1 = key;
  if (0 === (seen0 & 2))
    $this.t1i_1 = null;
  else
    $this.t1i_1 = declaration;
  if (0 === (seen0 & 4))
    $this.u1i_1 = false;
  else
    $this.u1i_1 = hasDefault;
  if (0 === (seen0 & 8))
    $this.v1i_1 = false;
  else
    $this.v1i_1 = isOptional;
  if (0 === (seen0 & 16))
    $this.w1i_1 = $this.s1i_1;
  else
    $this.w1i_1 = renderedKey;
  return $this;
}
function BindingExplanationRequest$BindingExplanationRequest_init_$Create$(seen0, key, declaration, hasDefault, isOptional, renderedKey, serializationConstructorMarker) {
  return BindingExplanationRequest$BindingExplanationRequest_init_$Init$(seen0, key, declaration, hasDefault, isOptional, renderedKey, serializationConstructorMarker, objectCreate(protoOf(BindingExplanationRequest)));
}
function BindingExplanationRequest() {
}
protoOf(BindingExplanationRequest).toString = function () {
  return 'BindingExplanationRequest(' + 'key=' + this.s1i_1 + ', ' + 'declaration=' + toString_0(this.t1i_1) + ', ' + 'hasDefault=' + this.u1i_1 + ', ' + 'isOptional=' + this.v1i_1 + ', ' + 'renderedKey=' + this.w1i_1 + ')';
};
protoOf(BindingExplanationRequest).hashCode = function () {
  var result = getStringHashCode(this.s1i_1);
  result = imul(result, 31) + (this.t1i_1 == null ? 0 : this.t1i_1.hashCode()) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.u1i_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.v1i_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.w1i_1) | 0;
  return result;
};
protoOf(BindingExplanationRequest).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanationRequest))
    return false;
  if (!(this.s1i_1 === other.s1i_1))
    return false;
  if (!equals(this.t1i_1, other.t1i_1))
    return false;
  if (!(this.u1i_1 === other.u1i_1))
    return false;
  if (!(this.v1i_1 === other.v1i_1))
    return false;
  if (!(this.w1i_1 === other.w1i_1))
    return false;
  return true;
};
var BindingCandidateStatus$Companion$instance;
function BindingCandidateStatus$Companion$getInstance() {
  BindingCandidateStatus$static_init();
  return BindingCandidateStatus$Companion$instance;
}
function BindingCandidateStatus$Companion$_get_$cachedSerializer__avegml($this) {
  return $this.c1i_1.d2();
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
  this.c1i_1 = lazy(tmp, BindingCandidateStatus$Companion$BindingCandidateStatus$Companion$_anonymous__ptz8ib);
}
protoOf(BindingCandidateStatus$Companion).z15 = function () {
  return BindingCandidateStatus$Companion$_get_$cachedSerializer__avegml(this);
};
protoOf(BindingCandidateStatus$Companion).cu = function (typeParamsSerializers) {
  return this.z15();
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
  tmp0_serialDesc.ct('id', false);
  tmp0_serialDesc.ct('label', false);
  this.x1i_1 = tmp0_serialDesc;
}
protoOf(BindingExplanationContext$$serializer).y1i = function (encoder, value) {
  var tmp0_desc = this.x1i_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.z1i_1);
  tmp1_output.zm(tmp0_desc, 1, value.a1j_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingExplanationContext$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.y1i(encoder, tmp instanceof BindingExplanationContext ? tmp : THROW_CCE());
};
protoOf(BindingExplanationContext$$serializer).ki = function (decoder) {
  var tmp0_desc = this.x1i_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return BindingExplanationContext$BindingExplanationContext_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(BindingExplanationContext$$serializer).ii = function () {
  return this.x1i_1;
};
protoOf(BindingExplanationContext$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance()];
};
function BindingExplanationContext$BindingExplanationContext_init_$Init$(seen0, id, label, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, BindingExplanationContext$$serializer$getInstance().x1i_1);
  }
  $this.z1i_1 = id;
  $this.a1j_1 = label;
  return $this;
}
function BindingExplanationContext$BindingExplanationContext_init_$Create$(seen0, id, label, serializationConstructorMarker) {
  return BindingExplanationContext$BindingExplanationContext_init_$Init$(seen0, id, label, serializationConstructorMarker, objectCreate(protoOf(BindingExplanationContext)));
}
function BindingExplanationContext() {
}
protoOf(BindingExplanationContext).toString = function () {
  return 'BindingExplanationContext(' + 'id=' + this.z1i_1 + ', ' + 'label=' + this.a1j_1 + ')';
};
protoOf(BindingExplanationContext).hashCode = function () {
  var result = getStringHashCode(this.z1i_1);
  result = imul(result, 31) + getStringHashCode(this.a1j_1) | 0;
  return result;
};
protoOf(BindingExplanationContext).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingExplanationContext))
    return false;
  if (!(this.z1i_1 === other.z1i_1))
    return false;
  if (!(this.a1j_1 === other.a1j_1))
    return false;
  return true;
};
var BindingExplanationPhase$Companion$instance;
function BindingExplanationPhase$Companion$getInstance() {
  BindingExplanationPhase$static_init();
  return BindingExplanationPhase$Companion$instance;
}
function BindingExplanationPhase$Companion$_get_$cachedSerializer__h5vcis($this) {
  return $this.r1h_1.d2();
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
  this.r1h_1 = lazy(tmp, BindingExplanationPhase$Companion$BindingExplanationPhase$Companion$_anonymous__2szxx9);
}
protoOf(BindingExplanationPhase$Companion).z15 = function () {
  return BindingExplanationPhase$Companion$_get_$cachedSerializer__h5vcis(this);
};
protoOf(BindingExplanationPhase$Companion).cu = function (typeParamsSerializers) {
  return this.z15();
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
  tmp0_serialDesc.ct('id', false);
  tmp0_serialDesc.ct('label', false);
  tmp0_serialDesc.ct('source', true);
  this.b1j_1 = tmp0_serialDesc;
}
protoOf(BindingDeclaration$$serializer).c1j = function (encoder, value) {
  var tmp0_desc = this.b1j_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.d1j_1);
  tmp1_output.zm(tmp0_desc, 1, value.e1j_1);
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.f1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, BindingSourceLocation$$serializer$getInstance(), value.f1j_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingDeclaration$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.c1j(encoder, tmp instanceof BindingDeclaration ? tmp : THROW_CCE());
};
protoOf(BindingDeclaration$$serializer).ki = function (decoder) {
  var tmp0_desc = this.b1j_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.yl(tmp0_desc, 2, BindingSourceLocation$$serializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.yl(tmp0_desc, 2, BindingSourceLocation$$serializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return BindingDeclaration$BindingDeclaration_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(BindingDeclaration$$serializer).ii = function () {
  return this.b1j_1;
};
protoOf(BindingDeclaration$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), get_nullable(BindingSourceLocation$$serializer$getInstance())];
};
function BindingDeclaration$BindingDeclaration_init_$Init$(seen0, id, label, source, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, BindingDeclaration$$serializer$getInstance().b1j_1);
  }
  $this.d1j_1 = id;
  $this.e1j_1 = label;
  if (0 === (seen0 & 4))
    $this.f1j_1 = null;
  else
    $this.f1j_1 = source;
  return $this;
}
function BindingDeclaration$BindingDeclaration_init_$Create$(seen0, id, label, source, serializationConstructorMarker) {
  return BindingDeclaration$BindingDeclaration_init_$Init$(seen0, id, label, source, serializationConstructorMarker, objectCreate(protoOf(BindingDeclaration)));
}
function BindingDeclaration() {
}
protoOf(BindingDeclaration).toString = function () {
  return 'BindingDeclaration(' + 'id=' + this.d1j_1 + ', ' + 'label=' + this.e1j_1 + ', ' + 'source=' + toString_0(this.f1j_1) + ')';
};
protoOf(BindingDeclaration).hashCode = function () {
  var result = getStringHashCode(this.d1j_1);
  result = imul(result, 31) + getStringHashCode(this.e1j_1) | 0;
  result = imul(result, 31) + (this.f1j_1 == null ? 0 : this.f1j_1.hashCode()) | 0;
  return result;
};
protoOf(BindingDeclaration).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingDeclaration))
    return false;
  if (!(this.d1j_1 === other.d1j_1))
    return false;
  if (!(this.e1j_1 === other.e1j_1))
    return false;
  if (!equals(this.f1j_1, other.f1j_1))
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
  tmp0_serialDesc.ct('path', false);
  tmp0_serialDesc.ct('line', true);
  tmp0_serialDesc.ct('column', true);
  this.g1j_1 = tmp0_serialDesc;
}
protoOf(BindingSourceLocation$$serializer).h1j = function (encoder, value) {
  var tmp0_desc = this.g1j_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.i1j_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.j1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 1, IntSerializer$getInstance(), value.j1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.k1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, IntSerializer$getInstance(), value.k1j_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingSourceLocation$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.h1j(encoder, tmp instanceof BindingSourceLocation ? tmp : THROW_CCE());
};
protoOf(BindingSourceLocation$$serializer).ki = function (decoder) {
  var tmp0_desc = this.g1j_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.yl(tmp0_desc, 1, IntSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.yl(tmp0_desc, 2, IntSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.yl(tmp0_desc, 1, IntSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.yl(tmp0_desc, 2, IntSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return BindingSourceLocation$BindingSourceLocation_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(BindingSourceLocation$$serializer).ii = function () {
  return this.g1j_1;
};
protoOf(BindingSourceLocation$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(IntSerializer$getInstance()), get_nullable(IntSerializer$getInstance())];
};
function BindingSourceLocation$BindingSourceLocation_init_$Init$(seen0, path, line, column, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, BindingSourceLocation$$serializer$getInstance().g1j_1);
  }
  $this.i1j_1 = path;
  if (0 === (seen0 & 2))
    $this.j1j_1 = null;
  else
    $this.j1j_1 = line;
  if (0 === (seen0 & 4))
    $this.k1j_1 = null;
  else
    $this.k1j_1 = column;
  return $this;
}
function BindingSourceLocation$BindingSourceLocation_init_$Create$(seen0, path, line, column, serializationConstructorMarker) {
  return BindingSourceLocation$BindingSourceLocation_init_$Init$(seen0, path, line, column, serializationConstructorMarker, objectCreate(protoOf(BindingSourceLocation)));
}
function BindingSourceLocation() {
}
protoOf(BindingSourceLocation).toString = function () {
  return 'BindingSourceLocation(' + 'path=' + this.i1j_1 + ', ' + 'line=' + this.j1j_1 + ', ' + 'column=' + this.k1j_1 + ')';
};
protoOf(BindingSourceLocation).hashCode = function () {
  var result = getStringHashCode(this.i1j_1);
  result = imul(result, 31) + (this.j1j_1 == null ? 0 : this.j1j_1) | 0;
  result = imul(result, 31) + (this.k1j_1 == null ? 0 : this.k1j_1) | 0;
  return result;
};
protoOf(BindingSourceLocation).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingSourceLocation))
    return false;
  if (!(this.i1j_1 === other.i1j_1))
    return false;
  if (!(this.j1j_1 == other.j1j_1))
    return false;
  if (!(this.k1j_1 == other.k1j_1))
    return false;
  return true;
};
var BindingReason$Companion$instance;
function BindingReason$Companion$getInstance() {
  BindingReason$static_init();
  return BindingReason$Companion$instance;
}
function BindingReason$Companion$_get_$cachedSerializer__jzlvt2($this) {
  return $this.d1i_1.d2();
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
  this.d1i_1 = lazy(tmp, BindingReason$Companion$BindingReason$Companion$_anonymous__cj0arr);
}
protoOf(BindingReason$Companion).z15 = function () {
  return BindingReason$Companion$_get_$cachedSerializer__jzlvt2(this);
};
protoOf(BindingReason$Companion).cu = function (typeParamsSerializers) {
  return this.z15();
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
  this.l1j_1 = source;
  this.m1j_1 = target;
  this.n1j_1 = eager;
}
protoOf(AnalysisEdge).toString = function () {
  return 'AnalysisEdge(' + 'source=' + this.l1j_1 + ', ' + 'target=' + this.m1j_1 + ', ' + 'eager=' + this.n1j_1 + ')';
};
protoOf(AnalysisEdge).hashCode = function () {
  var result = getStringHashCode(this.l1j_1);
  result = imul(result, 31) + getStringHashCode(this.m1j_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.n1j_1) | 0;
  return result;
};
protoOf(AnalysisEdge).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AnalysisEdge))
    return false;
  if (!(this.l1j_1 === other.l1j_1))
    return false;
  if (!(this.m1j_1 === other.m1j_1))
    return false;
  if (!(this.n1j_1 === other.n1j_1))
    return false;
  return true;
};
function analysisEdges(_this__u8e3s4) {
  // Inline function 'kotlin.collections.buildList' call
  // Inline function 'kotlin.collections.buildListInternal' call
  // Inline function 'kotlin.apply' call
  var this_0 = ArrayList$ArrayList_init_$Create$();
  var tmp0 = _this__u8e3s4.w1j_1;
  // Inline function 'kotlin.collections.mutableSetOf' call
  // Inline function 'kotlin.collections.mapTo' call
  var destination = LinkedHashSet$LinkedHashSet_init_$Create$();
  var _iterator__ex2g4s = tmp0.t();
  while (_iterator__ex2g4s.u()) {
    var item = _iterator__ex2g4s.v();
    var tmp$ret$6 = item.b1k_1;
    destination.y(tmp$ret$6);
  }
  var bindingKeys = destination;
  var _iterator__ex2g4s_0 = _this__u8e3s4.w1j_1.t();
  while (_iterator__ex2g4s_0.u()) {
    var binding = _iterator__ex2g4s_0.v();
    var _iterator__ex2g4s_1 = binding.g1k_1.t();
    while (_iterator__ex2g4s_1.u()) {
      var dependency = _iterator__ex2g4s_1.v();
      if (bindingKeys.n1(dependency.t1k_1)) {
        this_0.y(new AnalysisEdge(binding.b1k_1, dependency.t1k_1, !dependency.x1k()));
      }
    }
  }
  var tmp0_safe_receiver = _this__u8e3s4.s1j_1;
  // Inline function 'kotlin.collections.orEmpty' call
  var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.a1l_1;
  var _iterator__ex2g4s_2 = (tmp0_elvis_lhs == null ? emptyList() : tmp0_elvis_lhs).t();
  while (_iterator__ex2g4s_2.u()) {
    var callback = _iterator__ex2g4s_2.v();
    var _iterator__ex2g4s_3 = callback.e1l_1.t();
    while (_iterator__ex2g4s_3.u()) {
      var parameter = _iterator__ex2g4s_3.v();
      var request = parameter.g1l_1;
      if (bindingKeys.n1(request.t1k_1)) {
        var eager = callback.b1l_1.equals(LifecyclePhase$INIT$getInstance()) && !request.x1k();
        this_0.y(new AnalysisEdge(_this__u8e3s4.p1j_1, request.t1k_1, eager));
      }
    }
  }
  var tmp1_safe_receiver = _this__u8e3s4.s1j_1;
  // Inline function 'kotlin.collections.orEmpty' call
  var tmp0_elvis_lhs_0 = tmp1_safe_receiver == null ? null : tmp1_safe_receiver.y1k_1;
  var _iterator__ex2g4s_4 = (tmp0_elvis_lhs_0 == null ? emptyList() : tmp0_elvis_lhs_0).t();
  while (_iterator__ex2g4s_4.u()) {
    var accessor = _iterator__ex2g4s_4.v();
    if (bindingKeys.n1(accessor.h1l_1)) {
      this_0.y(new AnalysisEdge(_this__u8e3s4.p1j_1, accessor.h1l_1, false));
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
  this.r1l_1 = [null, lazy(tmp, FullAnalysisReport$Companion$FullAnalysisReport$Companion$$childSerializers$_anonymous__2h5ype)];
}
function FullAnalysisReport$$serializer() {
  FullAnalysisReport$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.FullAnalysisReport', this, 2);
  tmp0_serialDesc.ct('projectPath', false);
  tmp0_serialDesc.ct('graphs', false);
  this.s1l_1 = tmp0_serialDesc;
}
protoOf(FullAnalysisReport$$serializer).t1l = function (encoder, value) {
  var tmp0_desc = this.s1l_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = FullAnalysisReport$Companion$getInstance().r1l_1;
  tmp1_output.zm(tmp0_desc, 0, value.u1l_1);
  tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.v1l_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(FullAnalysisReport$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.t1l(encoder, tmp instanceof FullAnalysisReport ? tmp : THROW_CCE());
};
protoOf(FullAnalysisReport$$serializer).ki = function (decoder) {
  var tmp0_desc = this.s1l_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  var tmp7_cached = FullAnalysisReport$Companion$getInstance().r1l_1;
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return FullAnalysisReport$FullAnalysisReport_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(FullAnalysisReport$$serializer).ii = function () {
  return this.s1l_1;
};
protoOf(FullAnalysisReport$$serializer).rt = function () {
  var tmp0_cached = FullAnalysisReport$Companion$getInstance().r1l_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), tmp0_cached[1].d2()];
};
function FullAnalysisReport$FullAnalysisReport_init_$Init$(seen0, projectPath, graphs, serializationConstructorMarker, $this) {
  FullAnalysisReport$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, FullAnalysisReport$$serializer$getInstance().s1l_1);
  }
  $this.u1l_1 = projectPath;
  $this.v1l_1 = graphs;
  return $this;
}
function FullAnalysisReport$FullAnalysisReport_init_$Create$(seen0, projectPath, graphs, serializationConstructorMarker) {
  return FullAnalysisReport$FullAnalysisReport_init_$Init$(seen0, projectPath, graphs, serializationConstructorMarker, objectCreate(protoOf(FullAnalysisReport)));
}
function FullAnalysisReport(projectPath, graphs) {
  FullAnalysisReport$Companion$getInstance();
  FullAnalysisReport$static_init();
  this.u1l_1 = projectPath;
  this.v1l_1 = graphs;
}
protoOf(FullAnalysisReport).toString = function () {
  return 'FullAnalysisReport(' + 'projectPath=' + this.u1l_1 + ', ' + 'graphs=' + toString(this.v1l_1) + ')';
};
protoOf(FullAnalysisReport).hashCode = function () {
  var result = getStringHashCode(this.u1l_1);
  result = imul(result, 31) + hashCode(this.v1l_1) | 0;
  return result;
};
protoOf(FullAnalysisReport).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof FullAnalysisReport))
    return false;
  if (!(this.u1l_1 === other.u1l_1))
    return false;
  if (!equals(this.v1l_1, other.v1l_1))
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
  this.w1l_1 = [null, null, null, null, null, null, null, lazy(tmp, GraphAnalysis$Companion$GraphAnalysis$Companion$$childSerializers$_anonymous__k61sxa)];
}
function GraphAnalysis$$serializer() {
  GraphAnalysis$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphAnalysis', this, 8);
  tmp0_serialDesc.ct('graphName', false);
  tmp0_serialDesc.ct('statistics', false);
  tmp0_serialDesc.ct('longestPath', false);
  tmp0_serialDesc.ct('dominator', false);
  tmp0_serialDesc.ct('centrality', false);
  tmp0_serialDesc.ct('fanAnalysis', false);
  tmp0_serialDesc.ct('pathsToRoot', true);
  tmp0_serialDesc.ct('bindingExplanations', true);
  this.x1l_1 = tmp0_serialDesc;
}
protoOf(GraphAnalysis$$serializer).y1l = function (encoder, value) {
  var tmp0_desc = this.x1l_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = GraphAnalysis$Companion$getInstance().w1l_1;
  tmp1_output.zm(tmp0_desc, 0, value.z1l_1);
  tmp1_output.bn(tmp0_desc, 1, GraphStatistics$$serializer$getInstance(), value.a1m_1);
  tmp1_output.bn(tmp0_desc, 2, LongestPathResult$$serializer$getInstance(), value.b1m_1);
  tmp1_output.bn(tmp0_desc, 3, DominatorResult$$serializer$getInstance(), value.c1m_1);
  tmp1_output.bn(tmp0_desc, 4, CentralityResult$$serializer$getInstance(), value.d1m_1);
  tmp1_output.bn(tmp0_desc, 5, FanAnalysisResult$$serializer$getInstance(), value.e1m_1);
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !value.f1m_1.equals(new PathsToRootResult('', emptyMap()))) {
    tmp1_output.bn(tmp0_desc, 6, PathsToRootResult$$serializer$getInstance(), value.f1m_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !equals(value.g1m_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 7, tmp2_cached[7].d2(), value.g1m_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(GraphAnalysis$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.y1l(encoder, tmp instanceof GraphAnalysis ? tmp : THROW_CCE());
};
protoOf(GraphAnalysis$$serializer).ki = function (decoder) {
  var tmp0_desc = this.x1l_1;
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
  var tmp12_input = decoder.kl(tmp0_desc);
  var tmp13_cached = GraphAnalysis$Companion$getInstance().w1l_1;
  if (tmp12_input.am()) {
    tmp4_local0 = tmp12_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp12_input.wl(tmp0_desc, 1, GraphStatistics$$serializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp12_input.wl(tmp0_desc, 2, LongestPathResult$$serializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp12_input.wl(tmp0_desc, 3, DominatorResult$$serializer$getInstance(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp12_input.wl(tmp0_desc, 4, CentralityResult$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp12_input.wl(tmp0_desc, 5, FanAnalysisResult$$serializer$getInstance(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp12_input.wl(tmp0_desc, 6, PathsToRootResult$$serializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp12_input.wl(tmp0_desc, 7, tmp13_cached[7].d2(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp12_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp12_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp12_input.wl(tmp0_desc, 1, GraphStatistics$$serializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp12_input.wl(tmp0_desc, 2, LongestPathResult$$serializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp12_input.wl(tmp0_desc, 3, DominatorResult$$serializer$getInstance(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp12_input.wl(tmp0_desc, 4, CentralityResult$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp12_input.wl(tmp0_desc, 5, FanAnalysisResult$$serializer$getInstance(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp12_input.wl(tmp0_desc, 6, PathsToRootResult$$serializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp12_input.wl(tmp0_desc, 7, tmp13_cached[7].d2(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp12_input.ll(tmp0_desc);
  return GraphAnalysis$GraphAnalysis_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, null);
};
protoOf(GraphAnalysis$$serializer).ii = function () {
  return this.x1l_1;
};
protoOf(GraphAnalysis$$serializer).rt = function () {
  var tmp0_cached = GraphAnalysis$Companion$getInstance().w1l_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), GraphStatistics$$serializer$getInstance(), LongestPathResult$$serializer$getInstance(), DominatorResult$$serializer$getInstance(), CentralityResult$$serializer$getInstance(), FanAnalysisResult$$serializer$getInstance(), PathsToRootResult$$serializer$getInstance(), tmp0_cached[7].d2()];
};
function GraphAnalysis$GraphAnalysis_init_$Init$(seen0, graphName, statistics, longestPath, dominator, centrality, fanAnalysis, pathsToRoot, bindingExplanations, serializationConstructorMarker, $this) {
  GraphAnalysis$static_init();
  if (!(63 === (63 & seen0))) {
    throwMissingFieldException(seen0, 63, GraphAnalysis$$serializer$getInstance().x1l_1);
  }
  $this.z1l_1 = graphName;
  $this.a1m_1 = statistics;
  $this.b1m_1 = longestPath;
  $this.c1m_1 = dominator;
  $this.d1m_1 = centrality;
  $this.e1m_1 = fanAnalysis;
  if (0 === (seen0 & 64))
    $this.f1m_1 = new PathsToRootResult('', emptyMap());
  else
    $this.f1m_1 = pathsToRoot;
  if (0 === (seen0 & 128))
    $this.g1m_1 = emptyList();
  else
    $this.g1m_1 = bindingExplanations;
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
  this.z1l_1 = graphName;
  this.a1m_1 = statistics;
  this.b1m_1 = longestPath;
  this.c1m_1 = dominator;
  this.d1m_1 = centrality;
  this.e1m_1 = fanAnalysis;
  this.f1m_1 = pathsToRoot;
  this.g1m_1 = bindingExplanations;
}
protoOf(GraphAnalysis).toString = function () {
  return 'GraphAnalysis(' + 'graphName=' + this.z1l_1 + ', ' + 'statistics=' + this.a1m_1.toString() + ', ' + 'longestPath=' + this.b1m_1.toString() + ', ' + 'dominator=' + this.c1m_1.toString() + ', ' + 'centrality=' + this.d1m_1.toString() + ', ' + 'fanAnalysis=' + this.e1m_1.toString() + ', ' + 'pathsToRoot=' + this.f1m_1.toString() + ', ' + 'bindingExplanations=' + toString(this.g1m_1) + ')';
};
protoOf(GraphAnalysis).hashCode = function () {
  var result = getStringHashCode(this.z1l_1);
  result = imul(result, 31) + this.a1m_1.hashCode() | 0;
  result = imul(result, 31) + this.b1m_1.hashCode() | 0;
  result = imul(result, 31) + this.c1m_1.hashCode() | 0;
  result = imul(result, 31) + this.d1m_1.hashCode() | 0;
  result = imul(result, 31) + this.e1m_1.hashCode() | 0;
  result = imul(result, 31) + this.f1m_1.hashCode() | 0;
  result = imul(result, 31) + hashCode(this.g1m_1) | 0;
  return result;
};
protoOf(GraphAnalysis).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphAnalysis))
    return false;
  if (!(this.z1l_1 === other.z1l_1))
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
  if (!this.f1m_1.equals(other.f1m_1))
    return false;
  if (!equals(this.g1m_1, other.g1m_1))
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
  this.h1m_1 = [null, null, null, null, tmp_0, lazy(tmp_1, FanScore$Companion$FanScore$Companion$$childSerializers$_anonymous__z7nmby_0), null];
}
function FanScore$$serializer() {
  FanScore$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.FanScore', this, 7);
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('bindingKind', false);
  tmp0_serialDesc.ct('fanIn', false);
  tmp0_serialDesc.ct('fanOut', false);
  tmp0_serialDesc.ct('dependents', false);
  tmp0_serialDesc.ct('dependencies', false);
  tmp0_serialDesc.ct('renderedKey', true);
  this.i1m_1 = tmp0_serialDesc;
}
protoOf(FanScore$$serializer).j1m = function (encoder, value) {
  var tmp0_desc = this.i1m_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = FanScore$Companion$getInstance().h1m_1;
  tmp1_output.zm(tmp0_desc, 0, value.k1m_1);
  tmp1_output.zm(tmp0_desc, 1, value.l1m_1);
  tmp1_output.um(tmp0_desc, 2, value.m1m_1);
  tmp1_output.um(tmp0_desc, 3, value.n1m_1);
  tmp1_output.bn(tmp0_desc, 4, tmp2_cached[4].d2(), value.o1m_1);
  tmp1_output.bn(tmp0_desc, 5, tmp2_cached[5].d2(), value.p1m_1);
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.q1m_1 === value.k1m_1)) {
    tmp1_output.zm(tmp0_desc, 6, value.q1m_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(FanScore$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.j1m(encoder, tmp instanceof FanScore ? tmp : THROW_CCE());
};
protoOf(FanScore$$serializer).ki = function (decoder) {
  var tmp0_desc = this.i1m_1;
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
  var tmp11_input = decoder.kl(tmp0_desc);
  var tmp12_cached = FanScore$Companion$getInstance().h1m_1;
  if (tmp11_input.am()) {
    tmp4_local0 = tmp11_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp11_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp11_input.pl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp11_input.pl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp11_input.wl(tmp0_desc, 4, tmp12_cached[4].d2(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp11_input.wl(tmp0_desc, 5, tmp12_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp11_input.ul(tmp0_desc, 6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp11_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp11_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp11_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp11_input.pl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp11_input.pl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp11_input.wl(tmp0_desc, 4, tmp12_cached[4].d2(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp11_input.wl(tmp0_desc, 5, tmp12_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp11_input.ul(tmp0_desc, 6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp11_input.ll(tmp0_desc);
  return FanScore$FanScore_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, null);
};
protoOf(FanScore$$serializer).ii = function () {
  return this.i1m_1;
};
protoOf(FanScore$$serializer).rt = function () {
  var tmp0_cached = FanScore$Companion$getInstance().h1m_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[4].d2(), tmp0_cached[5].d2(), StringSerializer$getInstance()];
};
function FanScore$FanScore_init_$Init$(seen0, key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey, serializationConstructorMarker, $this) {
  FanScore$static_init();
  if (!(63 === (63 & seen0))) {
    throwMissingFieldException(seen0, 63, FanScore$$serializer$getInstance().i1m_1);
  }
  $this.k1m_1 = key;
  $this.l1m_1 = bindingKind;
  $this.m1m_1 = fanIn;
  $this.n1m_1 = fanOut;
  $this.o1m_1 = dependents;
  $this.p1m_1 = dependencies;
  if (0 === (seen0 & 64))
    $this.q1m_1 = $this.k1m_1;
  else
    $this.q1m_1 = renderedKey;
  return $this;
}
function FanScore$FanScore_init_$Create$(seen0, key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey, serializationConstructorMarker) {
  return FanScore$FanScore_init_$Init$(seen0, key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey, serializationConstructorMarker, objectCreate(protoOf(FanScore)));
}
function FanScore(key, bindingKind, fanIn, fanOut, dependents, dependencies, renderedKey) {
  FanScore$Companion$getInstance();
  renderedKey = renderedKey === VOID ? key : renderedKey;
  FanScore$static_init();
  this.k1m_1 = key;
  this.l1m_1 = bindingKind;
  this.m1m_1 = fanIn;
  this.n1m_1 = fanOut;
  this.o1m_1 = dependents;
  this.p1m_1 = dependencies;
  this.q1m_1 = renderedKey;
}
protoOf(FanScore).toString = function () {
  return 'FanScore(' + 'key=' + this.k1m_1 + ', ' + 'bindingKind=' + this.l1m_1 + ', ' + 'fanIn=' + this.m1m_1 + ', ' + 'fanOut=' + this.n1m_1 + ', ' + 'dependents=' + toString(this.o1m_1) + ', ' + 'dependencies=' + toString(this.p1m_1) + ', ' + 'renderedKey=' + this.q1m_1 + ')';
};
protoOf(FanScore).hashCode = function () {
  var result = getStringHashCode(this.k1m_1);
  result = imul(result, 31) + getStringHashCode(this.l1m_1) | 0;
  result = imul(result, 31) + this.m1m_1 | 0;
  result = imul(result, 31) + this.n1m_1 | 0;
  result = imul(result, 31) + hashCode(this.o1m_1) | 0;
  result = imul(result, 31) + hashCode(this.p1m_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.q1m_1) | 0;
  return result;
};
protoOf(FanScore).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof FanScore))
    return false;
  if (!(this.k1m_1 === other.k1m_1))
    return false;
  if (!(this.l1m_1 === other.l1m_1))
    return false;
  if (!(this.m1m_1 === other.m1m_1))
    return false;
  if (!(this.n1m_1 === other.n1m_1))
    return false;
  if (!equals(this.o1m_1, other.o1m_1))
    return false;
  if (!equals(this.p1m_1, other.p1m_1))
    return false;
  if (!(this.q1m_1 === other.q1m_1))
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
  this.r1m_1 = [tmp_0, tmp_2, lazy(tmp_3, FanAnalysisResult$Companion$FanAnalysisResult$Companion$$childSerializers$_anonymous__sbrlce_1), null, null];
}
function FanAnalysisResult$$serializer() {
  FanAnalysisResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.FanAnalysisResult', this, 5);
  tmp0_serialDesc.ct('bindings', false);
  tmp0_serialDesc.ct('highFanIn', false);
  tmp0_serialDesc.ct('highFanOut', false);
  tmp0_serialDesc.ct('averageFanIn', false);
  tmp0_serialDesc.ct('averageFanOut', false);
  this.s1m_1 = tmp0_serialDesc;
}
protoOf(FanAnalysisResult$$serializer).t1m = function (encoder, value) {
  var tmp0_desc = this.s1m_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = FanAnalysisResult$Companion$getInstance().r1m_1;
  tmp1_output.bn(tmp0_desc, 0, tmp2_cached[0].d2(), value.u1m_1);
  tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.v1m_1);
  tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.w1m_1);
  tmp1_output.xm(tmp0_desc, 3, value.x1m_1);
  tmp1_output.xm(tmp0_desc, 4, value.y1m_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(FanAnalysisResult$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.t1m(encoder, tmp instanceof FanAnalysisResult ? tmp : THROW_CCE());
};
protoOf(FanAnalysisResult$$serializer).ki = function (decoder) {
  var tmp0_desc = this.s1m_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_local3 = 0.0;
  var tmp8_local4 = 0.0;
  var tmp9_input = decoder.kl(tmp0_desc);
  var tmp10_cached = FanAnalysisResult$Companion$getInstance().r1m_1;
  if (tmp9_input.am()) {
    tmp4_local0 = tmp9_input.wl(tmp0_desc, 0, tmp10_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.wl(tmp0_desc, 1, tmp10_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.wl(tmp0_desc, 2, tmp10_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.sl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.sl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.wl(tmp0_desc, 0, tmp10_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.wl(tmp0_desc, 1, tmp10_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.wl(tmp0_desc, 2, tmp10_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.sl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.sl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.ll(tmp0_desc);
  return FanAnalysisResult$FanAnalysisResult_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(FanAnalysisResult$$serializer).ii = function () {
  return this.s1m_1;
};
protoOf(FanAnalysisResult$$serializer).rt = function () {
  var tmp0_cached = FanAnalysisResult$Companion$getInstance().r1m_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), tmp0_cached[1].d2(), tmp0_cached[2].d2(), DoubleSerializer$getInstance(), DoubleSerializer$getInstance()];
};
function FanAnalysisResult$FanAnalysisResult_init_$Init$(seen0, bindings, highFanIn, highFanOut, averageFanIn, averageFanOut, serializationConstructorMarker, $this) {
  FanAnalysisResult$static_init();
  if (!(31 === (31 & seen0))) {
    throwMissingFieldException(seen0, 31, FanAnalysisResult$$serializer$getInstance().s1m_1);
  }
  $this.u1m_1 = bindings;
  $this.v1m_1 = highFanIn;
  $this.w1m_1 = highFanOut;
  $this.x1m_1 = averageFanIn;
  $this.y1m_1 = averageFanOut;
  return $this;
}
function FanAnalysisResult$FanAnalysisResult_init_$Create$(seen0, bindings, highFanIn, highFanOut, averageFanIn, averageFanOut, serializationConstructorMarker) {
  return FanAnalysisResult$FanAnalysisResult_init_$Init$(seen0, bindings, highFanIn, highFanOut, averageFanIn, averageFanOut, serializationConstructorMarker, objectCreate(protoOf(FanAnalysisResult)));
}
function FanAnalysisResult(bindings, highFanIn, highFanOut, averageFanIn, averageFanOut) {
  FanAnalysisResult$Companion$getInstance();
  FanAnalysisResult$static_init();
  this.u1m_1 = bindings;
  this.v1m_1 = highFanIn;
  this.w1m_1 = highFanOut;
  this.x1m_1 = averageFanIn;
  this.y1m_1 = averageFanOut;
}
protoOf(FanAnalysisResult).toString = function () {
  return 'FanAnalysisResult(' + 'bindings=' + toString(this.u1m_1) + ', ' + 'highFanIn=' + toString(this.v1m_1) + ', ' + 'highFanOut=' + toString(this.w1m_1) + ', ' + 'averageFanIn=' + this.x1m_1 + ', ' + 'averageFanOut=' + this.y1m_1 + ')';
};
protoOf(FanAnalysisResult).hashCode = function () {
  var result = hashCode(this.u1m_1);
  result = imul(result, 31) + hashCode(this.v1m_1) | 0;
  result = imul(result, 31) + hashCode(this.w1m_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.x1m_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.y1m_1) | 0;
  return result;
};
protoOf(FanAnalysisResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof FanAnalysisResult))
    return false;
  if (!equals(this.u1m_1, other.u1m_1))
    return false;
  if (!equals(this.v1m_1, other.v1m_1))
    return false;
  if (!equals(this.w1m_1, other.w1m_1))
    return false;
  if (!equals(this.x1m_1, other.x1m_1))
    return false;
  if (!equals(this.y1m_1, other.y1m_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('bindingKind', false);
  tmp0_serialDesc.ct('betweennessCentrality', false);
  tmp0_serialDesc.ct('normalizedCentrality', false);
  tmp0_serialDesc.ct('renderedKey', true);
  this.z1m_1 = tmp0_serialDesc;
}
protoOf(CentralityScore$$serializer).a1n = function (encoder, value) {
  var tmp0_desc = this.z1m_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.b1n_1);
  tmp1_output.zm(tmp0_desc, 1, value.c1n_1);
  tmp1_output.xm(tmp0_desc, 2, value.d1n_1);
  tmp1_output.xm(tmp0_desc, 3, value.e1n_1);
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.f1n_1 === value.b1n_1)) {
    tmp1_output.zm(tmp0_desc, 4, value.f1n_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(CentralityScore$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.a1n(encoder, tmp instanceof CentralityScore ? tmp : THROW_CCE());
};
protoOf(CentralityScore$$serializer).ki = function (decoder) {
  var tmp0_desc = this.z1m_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = 0.0;
  var tmp7_local3 = 0.0;
  var tmp8_local4 = null;
  var tmp9_input = decoder.kl(tmp0_desc);
  if (tmp9_input.am()) {
    tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.sl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.sl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.sl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.sl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.ll(tmp0_desc);
  return CentralityScore$CentralityScore_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(CentralityScore$$serializer).ii = function () {
  return this.z1m_1;
};
protoOf(CentralityScore$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), DoubleSerializer$getInstance(), DoubleSerializer$getInstance(), StringSerializer$getInstance()];
};
function CentralityScore$CentralityScore_init_$Init$(seen0, key, bindingKind, betweennessCentrality, normalizedCentrality, renderedKey, serializationConstructorMarker, $this) {
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, CentralityScore$$serializer$getInstance().z1m_1);
  }
  $this.b1n_1 = key;
  $this.c1n_1 = bindingKind;
  $this.d1n_1 = betweennessCentrality;
  $this.e1n_1 = normalizedCentrality;
  if (0 === (seen0 & 16))
    $this.f1n_1 = $this.b1n_1;
  else
    $this.f1n_1 = renderedKey;
  return $this;
}
function CentralityScore$CentralityScore_init_$Create$(seen0, key, bindingKind, betweennessCentrality, normalizedCentrality, renderedKey, serializationConstructorMarker) {
  return CentralityScore$CentralityScore_init_$Init$(seen0, key, bindingKind, betweennessCentrality, normalizedCentrality, renderedKey, serializationConstructorMarker, objectCreate(protoOf(CentralityScore)));
}
function CentralityScore() {
}
protoOf(CentralityScore).toString = function () {
  return 'CentralityScore(' + 'key=' + this.b1n_1 + ', ' + 'bindingKind=' + this.c1n_1 + ', ' + 'betweennessCentrality=' + this.d1n_1 + ', ' + 'normalizedCentrality=' + this.e1n_1 + ', ' + 'renderedKey=' + this.f1n_1 + ')';
};
protoOf(CentralityScore).hashCode = function () {
  var result = getStringHashCode(this.b1n_1);
  result = imul(result, 31) + getStringHashCode(this.c1n_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.d1n_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.e1n_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.f1n_1) | 0;
  return result;
};
protoOf(CentralityScore).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof CentralityScore))
    return false;
  if (!(this.b1n_1 === other.b1n_1))
    return false;
  if (!(this.c1n_1 === other.c1n_1))
    return false;
  if (!equals(this.d1n_1, other.d1n_1))
    return false;
  if (!equals(this.e1n_1, other.e1n_1))
    return false;
  if (!(this.f1n_1 === other.f1n_1))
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
  this.g1n_1 = [lazy(tmp, CentralityResult$Companion$CentralityResult$Companion$$childSerializers$_anonymous__rfb6j6)];
}
function CentralityResult$$serializer() {
  CentralityResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.CentralityResult', this, 1);
  tmp0_serialDesc.ct('centralityScores', false);
  this.h1n_1 = tmp0_serialDesc;
}
protoOf(CentralityResult$$serializer).i1n = function (encoder, value) {
  var tmp0_desc = this.h1n_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = CentralityResult$Companion$getInstance().g1n_1;
  tmp1_output.bn(tmp0_desc, 0, tmp2_cached[0].d2(), value.j1n_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(CentralityResult$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.i1n(encoder, tmp instanceof CentralityResult ? tmp : THROW_CCE());
};
protoOf(CentralityResult$$serializer).ki = function (decoder) {
  var tmp0_desc = this.h1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_input = decoder.kl(tmp0_desc);
  var tmp6_cached = CentralityResult$Companion$getInstance().g1n_1;
  if (tmp5_input.am()) {
    tmp4_local0 = tmp5_input.wl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp5_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp5_input.wl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp5_input.ll(tmp0_desc);
  return CentralityResult$CentralityResult_init_$Create$(tmp3_bitMask0, tmp4_local0, null);
};
protoOf(CentralityResult$$serializer).ii = function () {
  return this.h1n_1;
};
protoOf(CentralityResult$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [CentralityResult$Companion$getInstance().g1n_1[0].d2()];
};
function CentralityResult$CentralityResult_init_$Init$(seen0, centralityScores, serializationConstructorMarker, $this) {
  CentralityResult$static_init();
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, CentralityResult$$serializer$getInstance().h1n_1);
  }
  $this.j1n_1 = centralityScores;
  return $this;
}
function CentralityResult$CentralityResult_init_$Create$(seen0, centralityScores, serializationConstructorMarker) {
  return CentralityResult$CentralityResult_init_$Init$(seen0, centralityScores, serializationConstructorMarker, objectCreate(protoOf(CentralityResult)));
}
function CentralityResult(centralityScores) {
  CentralityResult$Companion$getInstance();
  CentralityResult$static_init();
  this.j1n_1 = centralityScores;
}
protoOf(CentralityResult).toString = function () {
  return 'CentralityResult(' + 'centralityScores=' + toString(this.j1n_1) + ')';
};
protoOf(CentralityResult).hashCode = function () {
  return hashCode(this.j1n_1);
};
protoOf(CentralityResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof CentralityResult))
    return false;
  if (!equals(this.j1n_1, other.j1n_1))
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
  this.k1n_1 = [null, null, null, lazy(tmp, DominatorNode$Companion$DominatorNode$Companion$$childSerializers$_anonymous__ainnbs), null];
}
function DominatorNode$$serializer() {
  DominatorNode$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DominatorNode', this, 5);
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('bindingKind', false);
  tmp0_serialDesc.ct('dominatedCount', false);
  tmp0_serialDesc.ct('dominatedKeys', false);
  tmp0_serialDesc.ct('renderedKey', true);
  this.l1n_1 = tmp0_serialDesc;
}
protoOf(DominatorNode$$serializer).m1n = function (encoder, value) {
  var tmp0_desc = this.l1n_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = DominatorNode$Companion$getInstance().k1n_1;
  tmp1_output.zm(tmp0_desc, 0, value.n1n_1);
  tmp1_output.zm(tmp0_desc, 1, value.o1n_1);
  tmp1_output.um(tmp0_desc, 2, value.p1n_1);
  tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.q1n_1);
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.r1n_1 === value.n1n_1)) {
    tmp1_output.zm(tmp0_desc, 4, value.r1n_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(DominatorNode$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.m1n(encoder, tmp instanceof DominatorNode ? tmp : THROW_CCE());
};
protoOf(DominatorNode$$serializer).ki = function (decoder) {
  var tmp0_desc = this.l1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = 0;
  var tmp7_local3 = null;
  var tmp8_local4 = null;
  var tmp9_input = decoder.kl(tmp0_desc);
  var tmp10_cached = DominatorNode$Companion$getInstance().k1n_1;
  if (tmp9_input.am()) {
    tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.pl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.wl(tmp0_desc, 3, tmp10_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.pl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.wl(tmp0_desc, 3, tmp10_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.ll(tmp0_desc);
  return DominatorNode$DominatorNode_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(DominatorNode$$serializer).ii = function () {
  return this.l1n_1;
};
protoOf(DominatorNode$$serializer).rt = function () {
  var tmp0_cached = DominatorNode$Companion$getInstance().k1n_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[3].d2(), StringSerializer$getInstance()];
};
function DominatorNode$DominatorNode_init_$Init$(seen0, key, bindingKind, dominatedCount, dominatedKeys, renderedKey, serializationConstructorMarker, $this) {
  DominatorNode$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, DominatorNode$$serializer$getInstance().l1n_1);
  }
  $this.n1n_1 = key;
  $this.o1n_1 = bindingKind;
  $this.p1n_1 = dominatedCount;
  $this.q1n_1 = dominatedKeys;
  if (0 === (seen0 & 16))
    $this.r1n_1 = $this.n1n_1;
  else
    $this.r1n_1 = renderedKey;
  return $this;
}
function DominatorNode$DominatorNode_init_$Create$(seen0, key, bindingKind, dominatedCount, dominatedKeys, renderedKey, serializationConstructorMarker) {
  return DominatorNode$DominatorNode_init_$Init$(seen0, key, bindingKind, dominatedCount, dominatedKeys, renderedKey, serializationConstructorMarker, objectCreate(protoOf(DominatorNode)));
}
function DominatorNode(key, bindingKind, dominatedCount, dominatedKeys, renderedKey) {
  DominatorNode$Companion$getInstance();
  renderedKey = renderedKey === VOID ? key : renderedKey;
  DominatorNode$static_init();
  this.n1n_1 = key;
  this.o1n_1 = bindingKind;
  this.p1n_1 = dominatedCount;
  this.q1n_1 = dominatedKeys;
  this.r1n_1 = renderedKey;
}
protoOf(DominatorNode).toString = function () {
  return 'DominatorNode(' + 'key=' + this.n1n_1 + ', ' + 'bindingKind=' + this.o1n_1 + ', ' + 'dominatedCount=' + this.p1n_1 + ', ' + 'dominatedKeys=' + toString(this.q1n_1) + ', ' + 'renderedKey=' + this.r1n_1 + ')';
};
protoOf(DominatorNode).hashCode = function () {
  var result = getStringHashCode(this.n1n_1);
  result = imul(result, 31) + getStringHashCode(this.o1n_1) | 0;
  result = imul(result, 31) + this.p1n_1 | 0;
  result = imul(result, 31) + hashCode(this.q1n_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.r1n_1) | 0;
  return result;
};
protoOf(DominatorNode).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DominatorNode))
    return false;
  if (!(this.n1n_1 === other.n1n_1))
    return false;
  if (!(this.o1n_1 === other.o1n_1))
    return false;
  if (!(this.p1n_1 === other.p1n_1))
    return false;
  if (!equals(this.q1n_1, other.q1n_1))
    return false;
  if (!(this.r1n_1 === other.r1n_1))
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
  this.s1n_1 = [lazy(tmp, DominatorResult$Companion$DominatorResult$Companion$$childSerializers$_anonymous__gtq1hq)];
}
function DominatorResult$$serializer() {
  DominatorResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DominatorResult', this, 1);
  tmp0_serialDesc.ct('dominators', false);
  this.t1n_1 = tmp0_serialDesc;
}
protoOf(DominatorResult$$serializer).u1n = function (encoder, value) {
  var tmp0_desc = this.t1n_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = DominatorResult$Companion$getInstance().s1n_1;
  tmp1_output.bn(tmp0_desc, 0, tmp2_cached[0].d2(), value.v1n_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(DominatorResult$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.u1n(encoder, tmp instanceof DominatorResult ? tmp : THROW_CCE());
};
protoOf(DominatorResult$$serializer).ki = function (decoder) {
  var tmp0_desc = this.t1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_input = decoder.kl(tmp0_desc);
  var tmp6_cached = DominatorResult$Companion$getInstance().s1n_1;
  if (tmp5_input.am()) {
    tmp4_local0 = tmp5_input.wl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp5_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp5_input.wl(tmp0_desc, 0, tmp6_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp5_input.ll(tmp0_desc);
  return DominatorResult$DominatorResult_init_$Create$(tmp3_bitMask0, tmp4_local0, null);
};
protoOf(DominatorResult$$serializer).ii = function () {
  return this.t1n_1;
};
protoOf(DominatorResult$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [DominatorResult$Companion$getInstance().s1n_1[0].d2()];
};
function DominatorResult$DominatorResult_init_$Init$(seen0, dominators, serializationConstructorMarker, $this) {
  DominatorResult$static_init();
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, DominatorResult$$serializer$getInstance().t1n_1);
  }
  $this.v1n_1 = dominators;
  return $this;
}
function DominatorResult$DominatorResult_init_$Create$(seen0, dominators, serializationConstructorMarker) {
  return DominatorResult$DominatorResult_init_$Init$(seen0, dominators, serializationConstructorMarker, objectCreate(protoOf(DominatorResult)));
}
function DominatorResult(dominators) {
  DominatorResult$Companion$getInstance();
  DominatorResult$static_init();
  this.v1n_1 = dominators;
}
protoOf(DominatorResult).toString = function () {
  return 'DominatorResult(' + 'dominators=' + toString(this.v1n_1) + ')';
};
protoOf(DominatorResult).hashCode = function () {
  return hashCode(this.v1n_1);
};
protoOf(DominatorResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DominatorResult))
    return false;
  if (!equals(this.v1n_1, other.v1n_1))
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
  this.w1n_1 = [null, lazy(tmp, PathsToRootResult$Companion$PathsToRootResult$Companion$$childSerializers$_anonymous__t1nro6)];
}
function PathsToRootResult$$serializer() {
  PathsToRootResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.PathsToRootResult', this, 2);
  tmp0_serialDesc.ct('rootKey', false);
  tmp0_serialDesc.ct('paths', false);
  this.x1n_1 = tmp0_serialDesc;
}
protoOf(PathsToRootResult$$serializer).y1n = function (encoder, value) {
  var tmp0_desc = this.x1n_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = PathsToRootResult$Companion$getInstance().w1n_1;
  tmp1_output.zm(tmp0_desc, 0, value.z1n_1);
  tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.a1o_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(PathsToRootResult$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.y1n(encoder, tmp instanceof PathsToRootResult ? tmp : THROW_CCE());
};
protoOf(PathsToRootResult$$serializer).ki = function (decoder) {
  var tmp0_desc = this.x1n_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  var tmp7_cached = PathsToRootResult$Companion$getInstance().w1n_1;
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return PathsToRootResult$PathsToRootResult_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(PathsToRootResult$$serializer).ii = function () {
  return this.x1n_1;
};
protoOf(PathsToRootResult$$serializer).rt = function () {
  var tmp0_cached = PathsToRootResult$Companion$getInstance().w1n_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), tmp0_cached[1].d2()];
};
function PathsToRootResult$PathsToRootResult_init_$Init$(seen0, rootKey, paths, serializationConstructorMarker, $this) {
  PathsToRootResult$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, PathsToRootResult$$serializer$getInstance().x1n_1);
  }
  $this.z1n_1 = rootKey;
  $this.a1o_1 = paths;
  return $this;
}
function PathsToRootResult$PathsToRootResult_init_$Create$(seen0, rootKey, paths, serializationConstructorMarker) {
  return PathsToRootResult$PathsToRootResult_init_$Init$(seen0, rootKey, paths, serializationConstructorMarker, objectCreate(protoOf(PathsToRootResult)));
}
function PathsToRootResult(rootKey, paths) {
  PathsToRootResult$Companion$getInstance();
  PathsToRootResult$static_init();
  this.z1n_1 = rootKey;
  this.a1o_1 = paths;
}
protoOf(PathsToRootResult).toString = function () {
  return 'PathsToRootResult(' + 'rootKey=' + this.z1n_1 + ', ' + 'paths=' + toString(this.a1o_1) + ')';
};
protoOf(PathsToRootResult).hashCode = function () {
  var result = getStringHashCode(this.z1n_1);
  result = imul(result, 31) + hashCode(this.a1o_1) | 0;
  return result;
};
protoOf(PathsToRootResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof PathsToRootResult))
    return false;
  if (!(this.z1n_1 === other.z1n_1))
    return false;
  if (!equals(this.a1o_1, other.a1o_1))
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
  this.b1o_1 = [null, tmp_0, null, lazy(tmp_1, LongestPathResult$Companion$LongestPathResult$Companion$$childSerializers$_anonymous__gge0tu_0)];
}
function LongestPathResult$$serializer() {
  LongestPathResult$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.LongestPathResult', this, 4);
  tmp0_serialDesc.ct('longestPathLength', false);
  tmp0_serialDesc.ct('longestPaths', false);
  tmp0_serialDesc.ct('averagePathLength', false);
  tmp0_serialDesc.ct('pathLengthDistribution', false);
  this.c1o_1 = tmp0_serialDesc;
}
protoOf(LongestPathResult$$serializer).d1o = function (encoder, value) {
  var tmp0_desc = this.c1o_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = LongestPathResult$Companion$getInstance().b1o_1;
  tmp1_output.um(tmp0_desc, 0, value.e1o_1);
  tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.f1o_1);
  tmp1_output.xm(tmp0_desc, 2, value.g1o_1);
  tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.h1o_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(LongestPathResult$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.d1o(encoder, tmp instanceof LongestPathResult ? tmp : THROW_CCE());
};
protoOf(LongestPathResult$$serializer).ki = function (decoder) {
  var tmp0_desc = this.c1o_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = 0;
  var tmp5_local1 = null;
  var tmp6_local2 = 0.0;
  var tmp7_local3 = null;
  var tmp8_input = decoder.kl(tmp0_desc);
  var tmp9_cached = LongestPathResult$Companion$getInstance().b1o_1;
  if (tmp8_input.am()) {
    tmp4_local0 = tmp8_input.pl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.wl(tmp0_desc, 1, tmp9_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.sl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.wl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.pl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.wl(tmp0_desc, 1, tmp9_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.sl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.wl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.ll(tmp0_desc);
  return LongestPathResult$LongestPathResult_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(LongestPathResult$$serializer).ii = function () {
  return this.c1o_1;
};
protoOf(LongestPathResult$$serializer).rt = function () {
  var tmp0_cached = LongestPathResult$Companion$getInstance().b1o_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), tmp0_cached[1].d2(), DoubleSerializer$getInstance(), tmp0_cached[3].d2()];
};
function LongestPathResult$LongestPathResult_init_$Init$(seen0, longestPathLength, longestPaths, averagePathLength, pathLengthDistribution, serializationConstructorMarker, $this) {
  LongestPathResult$static_init();
  if (!(15 === (15 & seen0))) {
    throwMissingFieldException(seen0, 15, LongestPathResult$$serializer$getInstance().c1o_1);
  }
  $this.e1o_1 = longestPathLength;
  $this.f1o_1 = longestPaths;
  $this.g1o_1 = averagePathLength;
  $this.h1o_1 = pathLengthDistribution;
  return $this;
}
function LongestPathResult$LongestPathResult_init_$Create$(seen0, longestPathLength, longestPaths, averagePathLength, pathLengthDistribution, serializationConstructorMarker) {
  return LongestPathResult$LongestPathResult_init_$Init$(seen0, longestPathLength, longestPaths, averagePathLength, pathLengthDistribution, serializationConstructorMarker, objectCreate(protoOf(LongestPathResult)));
}
function LongestPathResult(longestPathLength, longestPaths, averagePathLength, pathLengthDistribution) {
  LongestPathResult$Companion$getInstance();
  LongestPathResult$static_init();
  this.e1o_1 = longestPathLength;
  this.f1o_1 = longestPaths;
  this.g1o_1 = averagePathLength;
  this.h1o_1 = pathLengthDistribution;
}
protoOf(LongestPathResult).toString = function () {
  return 'LongestPathResult(' + 'longestPathLength=' + this.e1o_1 + ', ' + 'longestPaths=' + toString(this.f1o_1) + ', ' + 'averagePathLength=' + this.g1o_1 + ', ' + 'pathLengthDistribution=' + toString(this.h1o_1) + ')';
};
protoOf(LongestPathResult).hashCode = function () {
  var result = this.e1o_1;
  result = imul(result, 31) + hashCode(this.f1o_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.g1o_1) | 0;
  result = imul(result, 31) + hashCode(this.h1o_1) | 0;
  return result;
};
protoOf(LongestPathResult).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof LongestPathResult))
    return false;
  if (!(this.e1o_1 === other.e1o_1))
    return false;
  if (!equals(this.f1o_1, other.f1o_1))
    return false;
  if (!equals(this.g1o_1, other.g1o_1))
    return false;
  if (!equals(this.h1o_1, other.h1o_1))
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
  this.i1o_1 = [null, null, null, lazy(tmp, GraphStatistics$Companion$GraphStatistics$Companion$$childSerializers$_anonymous__mn435w), null, null, null, null, null, null, null];
}
function GraphStatistics$$serializer() {
  GraphStatistics$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphStatistics', this, 11);
  tmp0_serialDesc.ct('totalBindings', false);
  tmp0_serialDesc.ct('scopedBindings', false);
  tmp0_serialDesc.ct('unscopedBindings', false);
  tmp0_serialDesc.ct('bindingsByKind', false);
  tmp0_serialDesc.ct('averageDependencies', false);
  tmp0_serialDesc.ct('maxDependencies', false);
  tmp0_serialDesc.ct('maxDependenciesBinding', false);
  tmp0_serialDesc.ct('rootBindings', false);
  tmp0_serialDesc.ct('leafBindings', false);
  tmp0_serialDesc.ct('multibindingCount', false);
  tmp0_serialDesc.ct('aliasCount', false);
  this.j1o_1 = tmp0_serialDesc;
}
protoOf(GraphStatistics$$serializer).k1o = function (encoder, value) {
  var tmp0_desc = this.j1o_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = GraphStatistics$Companion$getInstance().i1o_1;
  tmp1_output.um(tmp0_desc, 0, value.l1o_1);
  tmp1_output.um(tmp0_desc, 1, value.m1o_1);
  tmp1_output.um(tmp0_desc, 2, value.n1o_1);
  tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.o1o_1);
  tmp1_output.xm(tmp0_desc, 4, value.p1o_1);
  tmp1_output.um(tmp0_desc, 5, value.q1o_1);
  tmp1_output.dn(tmp0_desc, 6, StringSerializer$getInstance(), value.r1o_1);
  tmp1_output.um(tmp0_desc, 7, value.s1o_1);
  tmp1_output.um(tmp0_desc, 8, value.t1o_1);
  tmp1_output.um(tmp0_desc, 9, value.u1o_1);
  tmp1_output.um(tmp0_desc, 10, value.v1o_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(GraphStatistics$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.k1o(encoder, tmp instanceof GraphStatistics ? tmp : THROW_CCE());
};
protoOf(GraphStatistics$$serializer).ki = function (decoder) {
  var tmp0_desc = this.j1o_1;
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
  var tmp15_input = decoder.kl(tmp0_desc);
  var tmp16_cached = GraphStatistics$Companion$getInstance().i1o_1;
  if (tmp15_input.am()) {
    tmp4_local0 = tmp15_input.pl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp15_input.pl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp15_input.pl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp15_input.wl(tmp0_desc, 3, tmp16_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp15_input.sl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp15_input.pl(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp15_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp15_input.pl(tmp0_desc, 7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp15_input.pl(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp15_input.pl(tmp0_desc, 9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp15_input.pl(tmp0_desc, 10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp15_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp15_input.pl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp15_input.pl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp15_input.pl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp15_input.wl(tmp0_desc, 3, tmp16_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp15_input.sl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp15_input.pl(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp15_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp15_input.pl(tmp0_desc, 7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp15_input.pl(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp15_input.pl(tmp0_desc, 9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp15_input.pl(tmp0_desc, 10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp15_input.ll(tmp0_desc);
  return GraphStatistics$GraphStatistics_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, null);
};
protoOf(GraphStatistics$$serializer).ii = function () {
  return this.j1o_1;
};
protoOf(GraphStatistics$$serializer).rt = function () {
  var tmp0_cached = GraphStatistics$Companion$getInstance().i1o_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[3].d2(), DoubleSerializer$getInstance(), IntSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance()];
};
function GraphStatistics$GraphStatistics_init_$Init$(seen0, totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount, serializationConstructorMarker, $this) {
  GraphStatistics$static_init();
  if (!(2047 === (2047 & seen0))) {
    throwMissingFieldException(seen0, 2047, GraphStatistics$$serializer$getInstance().j1o_1);
  }
  $this.l1o_1 = totalBindings;
  $this.m1o_1 = scopedBindings;
  $this.n1o_1 = unscopedBindings;
  $this.o1o_1 = bindingsByKind;
  $this.p1o_1 = averageDependencies;
  $this.q1o_1 = maxDependencies;
  $this.r1o_1 = maxDependenciesBinding;
  $this.s1o_1 = rootBindings;
  $this.t1o_1 = leafBindings;
  $this.u1o_1 = multibindingCount;
  $this.v1o_1 = aliasCount;
  return $this;
}
function GraphStatistics$GraphStatistics_init_$Create$(seen0, totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount, serializationConstructorMarker) {
  return GraphStatistics$GraphStatistics_init_$Init$(seen0, totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount, serializationConstructorMarker, objectCreate(protoOf(GraphStatistics)));
}
function GraphStatistics(totalBindings, scopedBindings, unscopedBindings, bindingsByKind, averageDependencies, maxDependencies, maxDependenciesBinding, rootBindings, leafBindings, multibindingCount, aliasCount) {
  GraphStatistics$Companion$getInstance();
  GraphStatistics$static_init();
  this.l1o_1 = totalBindings;
  this.m1o_1 = scopedBindings;
  this.n1o_1 = unscopedBindings;
  this.o1o_1 = bindingsByKind;
  this.p1o_1 = averageDependencies;
  this.q1o_1 = maxDependencies;
  this.r1o_1 = maxDependenciesBinding;
  this.s1o_1 = rootBindings;
  this.t1o_1 = leafBindings;
  this.u1o_1 = multibindingCount;
  this.v1o_1 = aliasCount;
}
protoOf(GraphStatistics).toString = function () {
  return 'GraphStatistics(' + 'totalBindings=' + this.l1o_1 + ', ' + 'scopedBindings=' + this.m1o_1 + ', ' + 'unscopedBindings=' + this.n1o_1 + ', ' + 'bindingsByKind=' + toString(this.o1o_1) + ', ' + 'averageDependencies=' + this.p1o_1 + ', ' + 'maxDependencies=' + this.q1o_1 + ', ' + 'maxDependenciesBinding=' + this.r1o_1 + ', ' + 'rootBindings=' + this.s1o_1 + ', ' + 'leafBindings=' + this.t1o_1 + ', ' + 'multibindingCount=' + this.u1o_1 + ', ' + 'aliasCount=' + this.v1o_1 + ')';
};
protoOf(GraphStatistics).hashCode = function () {
  var result = this.l1o_1;
  result = imul(result, 31) + this.m1o_1 | 0;
  result = imul(result, 31) + this.n1o_1 | 0;
  result = imul(result, 31) + hashCode(this.o1o_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.p1o_1) | 0;
  result = imul(result, 31) + this.q1o_1 | 0;
  result = imul(result, 31) + (this.r1o_1 == null ? 0 : getStringHashCode(this.r1o_1)) | 0;
  result = imul(result, 31) + this.s1o_1 | 0;
  result = imul(result, 31) + this.t1o_1 | 0;
  result = imul(result, 31) + this.u1o_1 | 0;
  result = imul(result, 31) + this.v1o_1 | 0;
  return result;
};
protoOf(GraphStatistics).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphStatistics))
    return false;
  if (!(this.l1o_1 === other.l1o_1))
    return false;
  if (!(this.m1o_1 === other.m1o_1))
    return false;
  if (!(this.n1o_1 === other.n1o_1))
    return false;
  if (!equals(this.o1o_1, other.o1o_1))
    return false;
  if (!equals(this.p1o_1, other.p1o_1))
    return false;
  if (!(this.q1o_1 === other.q1o_1))
    return false;
  if (!(this.r1o_1 == other.r1o_1))
    return false;
  if (!(this.s1o_1 === other.s1o_1))
    return false;
  if (!(this.t1o_1 === other.t1o_1))
    return false;
  if (!(this.u1o_1 === other.u1o_1))
    return false;
  if (!(this.v1o_1 === other.v1o_1))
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
  this.w1o_1 = [null, null, tmp_0, tmp_2, null, null, null, null, tmp_4, tmp_6, null, null, lazy(tmp_7, GraphMetadata$Companion$GraphMetadata$Companion$$childSerializers$_anonymous__6dwod0_3)];
}
function GraphMetadata$$serializer() {
  GraphMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphMetadata', this, 13);
  tmp0_serialDesc.ct('graph', false);
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('scopes', false);
  tmp0_serialDesc.ct('aggregationScopes', false);
  tmp0_serialDesc.ct('roots', true);
  tmp0_serialDesc.ct('extensions', true);
  tmp0_serialDesc.ct('config', true);
  tmp0_serialDesc.ct('stats', true);
  tmp0_serialDesc.ct('bindings', false);
  tmp0_serialDesc.ct('bindingExplanations', true);
  tmp0_serialDesc.ct('graphType', true);
  tmp0_serialDesc.ct('parentGraph', true);
  tmp0_serialDesc.ct('includedGraphs', true);
  this.x1o_1 = tmp0_serialDesc;
}
protoOf(GraphMetadata$$serializer).y1o = function (encoder, value) {
  var tmp0_desc = this.x1o_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = GraphMetadata$Companion$getInstance().w1o_1;
  tmp1_output.zm(tmp0_desc, 0, value.o1j_1);
  tmp1_output.zm(tmp0_desc, 1, value.p1j_1);
  tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.q1j_1);
  tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.r1j_1);
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.s1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 4, RootsMetadata$$serializer$getInstance(), value.s1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 5) ? true : !(value.t1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 5, ExtensionsMetadata$$serializer$getInstance(), value.t1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.u1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 6, JsonObjectSerializer$getInstance(), value.u1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !(value.v1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 7, GraphStatsMetadata$$serializer$getInstance(), value.v1j_1);
  }
  tmp1_output.bn(tmp0_desc, 8, tmp2_cached[8].d2(), value.w1j_1);
  if (tmp1_output.hn(tmp0_desc, 9) ? true : !equals(value.x1j_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 9, tmp2_cached[9].d2(), value.x1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 10) ? true : !(value.y1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 10, StringSerializer$getInstance(), value.y1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 11) ? true : !(value.z1j_1 == null)) {
    tmp1_output.dn(tmp0_desc, 11, StringSerializer$getInstance(), value.z1j_1);
  }
  if (tmp1_output.hn(tmp0_desc, 12) ? true : !equals(value.a1k_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 12, tmp2_cached[12].d2(), value.a1k_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(GraphMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.y1o(encoder, tmp instanceof GraphMetadata ? tmp : THROW_CCE());
};
protoOf(GraphMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.x1o_1;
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
  var tmp17_input = decoder.kl(tmp0_desc);
  var tmp18_cached = GraphMetadata$Companion$getInstance().w1o_1;
  if (tmp17_input.am()) {
    tmp4_local0 = tmp17_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp17_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp17_input.wl(tmp0_desc, 2, tmp18_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp17_input.wl(tmp0_desc, 3, tmp18_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp17_input.yl(tmp0_desc, 4, RootsMetadata$$serializer$getInstance(), tmp8_local4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp17_input.yl(tmp0_desc, 5, ExtensionsMetadata$$serializer$getInstance(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp17_input.yl(tmp0_desc, 6, JsonObjectSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp17_input.yl(tmp0_desc, 7, GraphStatsMetadata$$serializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp17_input.wl(tmp0_desc, 8, tmp18_cached[8].d2(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp17_input.wl(tmp0_desc, 9, tmp18_cached[9].d2(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp17_input.yl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp17_input.yl(tmp0_desc, 11, StringSerializer$getInstance(), tmp15_local11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp17_input.wl(tmp0_desc, 12, tmp18_cached[12].d2(), tmp16_local12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp17_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp17_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp17_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp17_input.wl(tmp0_desc, 2, tmp18_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp17_input.wl(tmp0_desc, 3, tmp18_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp17_input.yl(tmp0_desc, 4, RootsMetadata$$serializer$getInstance(), tmp8_local4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp17_input.yl(tmp0_desc, 5, ExtensionsMetadata$$serializer$getInstance(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp17_input.yl(tmp0_desc, 6, JsonObjectSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp17_input.yl(tmp0_desc, 7, GraphStatsMetadata$$serializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp17_input.wl(tmp0_desc, 8, tmp18_cached[8].d2(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp17_input.wl(tmp0_desc, 9, tmp18_cached[9].d2(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp17_input.yl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp17_input.yl(tmp0_desc, 11, StringSerializer$getInstance(), tmp15_local11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp17_input.wl(tmp0_desc, 12, tmp18_cached[12].d2(), tmp16_local12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp17_input.ll(tmp0_desc);
  return GraphMetadata$GraphMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, null);
};
protoOf(GraphMetadata$$serializer).ii = function () {
  return this.x1o_1;
};
protoOf(GraphMetadata$$serializer).rt = function () {
  var tmp0_cached = GraphMetadata$Companion$getInstance().w1o_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[2].d2(), tmp0_cached[3].d2(), get_nullable(RootsMetadata$$serializer$getInstance()), get_nullable(ExtensionsMetadata$$serializer$getInstance()), get_nullable(JsonObjectSerializer$getInstance()), get_nullable(GraphStatsMetadata$$serializer$getInstance()), tmp0_cached[8].d2(), tmp0_cached[9].d2(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), tmp0_cached[12].d2()];
};
function GraphMetadata$GraphMetadata_init_$Init$(seen0, graph, key, scopes, aggregationScopes, roots, extensions, config, stats, bindings, bindingExplanations, graphType, parentGraph, includedGraphs, serializationConstructorMarker, $this) {
  GraphMetadata$static_init();
  if (!(271 === (271 & seen0))) {
    throwMissingFieldException(seen0, 271, GraphMetadata$$serializer$getInstance().x1o_1);
  }
  $this.o1j_1 = graph;
  $this.p1j_1 = key;
  $this.q1j_1 = scopes;
  $this.r1j_1 = aggregationScopes;
  if (0 === (seen0 & 16))
    $this.s1j_1 = null;
  else
    $this.s1j_1 = roots;
  if (0 === (seen0 & 32))
    $this.t1j_1 = null;
  else
    $this.t1j_1 = extensions;
  if (0 === (seen0 & 64))
    $this.u1j_1 = null;
  else
    $this.u1j_1 = config;
  if (0 === (seen0 & 128))
    $this.v1j_1 = null;
  else
    $this.v1j_1 = stats;
  $this.w1j_1 = bindings;
  if (0 === (seen0 & 512))
    $this.x1j_1 = emptyList();
  else
    $this.x1j_1 = bindingExplanations;
  if (0 === (seen0 & 1024))
    $this.y1j_1 = null;
  else
    $this.y1j_1 = graphType;
  if (0 === (seen0 & 2048))
    $this.z1j_1 = null;
  else
    $this.z1j_1 = parentGraph;
  if (0 === (seen0 & 4096))
    $this.a1k_1 = emptyList();
  else
    $this.a1k_1 = includedGraphs;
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
  this.o1j_1 = graph;
  this.p1j_1 = key;
  this.q1j_1 = scopes;
  this.r1j_1 = aggregationScopes;
  this.s1j_1 = roots;
  this.t1j_1 = extensions;
  this.u1j_1 = config;
  this.v1j_1 = stats;
  this.w1j_1 = bindings;
  this.x1j_1 = bindingExplanations;
  this.y1j_1 = graphType;
  this.z1j_1 = parentGraph;
  this.a1k_1 = includedGraphs;
}
protoOf(GraphMetadata).toString = function () {
  return 'GraphMetadata(' + 'graph=' + this.o1j_1 + ', ' + 'key=' + this.p1j_1 + ', ' + 'scopes=' + toString(this.q1j_1) + ', ' + 'aggregationScopes=' + toString(this.r1j_1) + ', ' + 'roots=' + toString_0(this.s1j_1) + ', ' + 'extensions=' + toString_0(this.t1j_1) + ', ' + 'config=' + toString_0(this.u1j_1) + ', ' + 'stats=' + toString_0(this.v1j_1) + ', ' + 'bindings=' + toString(this.w1j_1) + ', ' + 'bindingExplanations=' + toString(this.x1j_1) + ', ' + 'graphType=' + this.y1j_1 + ', ' + 'parentGraph=' + this.z1j_1 + ', ' + 'includedGraphs=' + toString(this.a1k_1) + ')';
};
protoOf(GraphMetadata).hashCode = function () {
  var result = getStringHashCode(this.o1j_1);
  result = imul(result, 31) + getStringHashCode(this.p1j_1) | 0;
  result = imul(result, 31) + hashCode(this.q1j_1) | 0;
  result = imul(result, 31) + hashCode(this.r1j_1) | 0;
  result = imul(result, 31) + (this.s1j_1 == null ? 0 : this.s1j_1.hashCode()) | 0;
  result = imul(result, 31) + (this.t1j_1 == null ? 0 : this.t1j_1.hashCode()) | 0;
  result = imul(result, 31) + (this.u1j_1 == null ? 0 : this.u1j_1.hashCode()) | 0;
  result = imul(result, 31) + (this.v1j_1 == null ? 0 : this.v1j_1.hashCode()) | 0;
  result = imul(result, 31) + hashCode(this.w1j_1) | 0;
  result = imul(result, 31) + hashCode(this.x1j_1) | 0;
  result = imul(result, 31) + (this.y1j_1 == null ? 0 : getStringHashCode(this.y1j_1)) | 0;
  result = imul(result, 31) + (this.z1j_1 == null ? 0 : getStringHashCode(this.z1j_1)) | 0;
  result = imul(result, 31) + hashCode(this.a1k_1) | 0;
  return result;
};
protoOf(GraphMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphMetadata))
    return false;
  if (!(this.o1j_1 === other.o1j_1))
    return false;
  if (!(this.p1j_1 === other.p1j_1))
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
  if (!equals(this.x1j_1, other.x1j_1))
    return false;
  if (!(this.y1j_1 == other.y1j_1))
    return false;
  if (!(this.z1j_1 == other.z1j_1))
    return false;
  if (!equals(this.a1k_1, other.a1k_1))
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
  tmp0_serialDesc.ct('providerFactories', true);
  tmp0_serialDesc.ct('bindsCallables', true);
  tmp0_serialDesc.ct('multibindsCallables', true);
  tmp0_serialDesc.ct('optionalBindings', true);
  tmp0_serialDesc.ct('accessors', true);
  tmp0_serialDesc.ct('injectors', true);
  tmp0_serialDesc.ct('graphExtensionAccessors', true);
  tmp0_serialDesc.ct('graphExtensionFactories', true);
  tmp0_serialDesc.ct('includedGraphs', true);
  tmp0_serialDesc.ct('bindingContainers', true);
  tmp0_serialDesc.ct('dynamicBindings', true);
  tmp0_serialDesc.ct('graphPrivateKeys', true);
  tmp0_serialDesc.ct('publishedBindsKeys', true);
  tmp0_serialDesc.ct('populatedKeys', true);
  tmp0_serialDesc.ct('validatedKeys', true);
  tmp0_serialDesc.ct('reachableKeys', true);
  tmp0_serialDesc.ct('deferredKeys', true);
  tmp0_serialDesc.ct('unusedInputs', true);
  tmp0_serialDesc.ct('providerProperties', true);
  tmp0_serialDesc.ct('scopedProviderProperties', true);
  tmp0_serialDesc.ct('shards', true);
  tmp0_serialDesc.ct('optimizations', true);
  this.z1o_1 = tmp0_serialDesc;
}
protoOf(GraphStatsMetadata$$serializer).a1p = function (encoder, value) {
  var tmp0_desc = this.z1o_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  if (tmp1_output.hn(tmp0_desc, 0) ? true : !(value.b1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 0, value.b1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.c1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 1, value.c1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.d1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 2, value.d1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.e1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 3, value.e1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.f1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 4, value.f1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 5) ? true : !(value.g1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 5, value.g1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.h1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 6, value.h1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !(value.i1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 7, value.i1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 8) ? true : !(value.j1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 8, value.j1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 9) ? true : !(value.k1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 9, value.k1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 10) ? true : !(value.l1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 10, value.l1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 11) ? true : !(value.m1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 11, value.m1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 12) ? true : !(value.n1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 12, value.n1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 13) ? true : !(value.o1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 13, value.o1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 14) ? true : !(value.p1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 14, value.p1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 15) ? true : !(value.q1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 15, value.q1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 16) ? true : !(value.r1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 16, value.r1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 17) ? true : !(value.s1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 17, value.s1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 18) ? true : !(value.t1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 18, value.t1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 19) ? true : !(value.u1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 19, value.u1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 20) ? true : !(value.v1p_1 === 0)) {
    tmp1_output.um(tmp0_desc, 20, value.v1p_1);
  }
  if (tmp1_output.hn(tmp0_desc, 21) ? true : !value.w1p_1.equals(new GraphOptimizationStatsMetadata())) {
    tmp1_output.bn(tmp0_desc, 21, GraphOptimizationStatsMetadata$$serializer$getInstance(), value.w1p_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(GraphStatsMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.a1p(encoder, tmp instanceof GraphStatsMetadata ? tmp : THROW_CCE());
};
protoOf(GraphStatsMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.z1o_1;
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
  var tmp26_input = decoder.kl(tmp0_desc);
  if (tmp26_input.am()) {
    tmp4_local0 = tmp26_input.pl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp26_input.pl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp26_input.pl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp26_input.pl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp26_input.pl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp26_input.pl(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp26_input.pl(tmp0_desc, 6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp26_input.pl(tmp0_desc, 7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp26_input.pl(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp26_input.pl(tmp0_desc, 9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp26_input.pl(tmp0_desc, 10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp26_input.pl(tmp0_desc, 11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp26_input.pl(tmp0_desc, 12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
    tmp17_local13 = tmp26_input.pl(tmp0_desc, 13);
    tmp3_bitMask0 = tmp3_bitMask0 | 8192;
    tmp18_local14 = tmp26_input.pl(tmp0_desc, 14);
    tmp3_bitMask0 = tmp3_bitMask0 | 16384;
    tmp19_local15 = tmp26_input.pl(tmp0_desc, 15);
    tmp3_bitMask0 = tmp3_bitMask0 | 32768;
    tmp20_local16 = tmp26_input.pl(tmp0_desc, 16);
    tmp3_bitMask0 = tmp3_bitMask0 | 65536;
    tmp21_local17 = tmp26_input.pl(tmp0_desc, 17);
    tmp3_bitMask0 = tmp3_bitMask0 | 131072;
    tmp22_local18 = tmp26_input.pl(tmp0_desc, 18);
    tmp3_bitMask0 = tmp3_bitMask0 | 262144;
    tmp23_local19 = tmp26_input.pl(tmp0_desc, 19);
    tmp3_bitMask0 = tmp3_bitMask0 | 524288;
    tmp24_local20 = tmp26_input.pl(tmp0_desc, 20);
    tmp3_bitMask0 = tmp3_bitMask0 | 1048576;
    tmp25_local21 = tmp26_input.wl(tmp0_desc, 21, GraphOptimizationStatsMetadata$$serializer$getInstance(), tmp25_local21);
    tmp3_bitMask0 = tmp3_bitMask0 | 2097152;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp26_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp26_input.pl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp26_input.pl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp26_input.pl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp26_input.pl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp26_input.pl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp26_input.pl(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp26_input.pl(tmp0_desc, 6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp26_input.pl(tmp0_desc, 7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp26_input.pl(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp26_input.pl(tmp0_desc, 9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp26_input.pl(tmp0_desc, 10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp26_input.pl(tmp0_desc, 11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp26_input.pl(tmp0_desc, 12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        case 13:
          tmp17_local13 = tmp26_input.pl(tmp0_desc, 13);
          tmp3_bitMask0 = tmp3_bitMask0 | 8192;
          break;
        case 14:
          tmp18_local14 = tmp26_input.pl(tmp0_desc, 14);
          tmp3_bitMask0 = tmp3_bitMask0 | 16384;
          break;
        case 15:
          tmp19_local15 = tmp26_input.pl(tmp0_desc, 15);
          tmp3_bitMask0 = tmp3_bitMask0 | 32768;
          break;
        case 16:
          tmp20_local16 = tmp26_input.pl(tmp0_desc, 16);
          tmp3_bitMask0 = tmp3_bitMask0 | 65536;
          break;
        case 17:
          tmp21_local17 = tmp26_input.pl(tmp0_desc, 17);
          tmp3_bitMask0 = tmp3_bitMask0 | 131072;
          break;
        case 18:
          tmp22_local18 = tmp26_input.pl(tmp0_desc, 18);
          tmp3_bitMask0 = tmp3_bitMask0 | 262144;
          break;
        case 19:
          tmp23_local19 = tmp26_input.pl(tmp0_desc, 19);
          tmp3_bitMask0 = tmp3_bitMask0 | 524288;
          break;
        case 20:
          tmp24_local20 = tmp26_input.pl(tmp0_desc, 20);
          tmp3_bitMask0 = tmp3_bitMask0 | 1048576;
          break;
        case 21:
          tmp25_local21 = tmp26_input.wl(tmp0_desc, 21, GraphOptimizationStatsMetadata$$serializer$getInstance(), tmp25_local21);
          tmp3_bitMask0 = tmp3_bitMask0 | 2097152;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp26_input.ll(tmp0_desc);
  return GraphStatsMetadata$GraphStatsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, tmp17_local13, tmp18_local14, tmp19_local15, tmp20_local16, tmp21_local17, tmp22_local18, tmp23_local19, tmp24_local20, tmp25_local21, null);
};
protoOf(GraphStatsMetadata$$serializer).ii = function () {
  return this.z1o_1;
};
protoOf(GraphStatsMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), GraphOptimizationStatsMetadata$$serializer$getInstance()];
};
function GraphStatsMetadata$GraphStatsMetadata_init_$Init$(seen0, providerFactories, bindsCallables, multibindsCallables, optionalBindings, accessors, injectors, graphExtensionAccessors, graphExtensionFactories, includedGraphs, bindingContainers, dynamicBindings, graphPrivateKeys, publishedBindsKeys, populatedKeys, validatedKeys, reachableKeys, deferredKeys, unusedInputs, providerProperties, scopedProviderProperties, shards, optimizations, serializationConstructorMarker, $this) {
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, GraphStatsMetadata$$serializer$getInstance().z1o_1);
  }
  if (0 === (seen0 & 1))
    $this.b1p_1 = 0;
  else
    $this.b1p_1 = providerFactories;
  if (0 === (seen0 & 2))
    $this.c1p_1 = 0;
  else
    $this.c1p_1 = bindsCallables;
  if (0 === (seen0 & 4))
    $this.d1p_1 = 0;
  else
    $this.d1p_1 = multibindsCallables;
  if (0 === (seen0 & 8))
    $this.e1p_1 = 0;
  else
    $this.e1p_1 = optionalBindings;
  if (0 === (seen0 & 16))
    $this.f1p_1 = 0;
  else
    $this.f1p_1 = accessors;
  if (0 === (seen0 & 32))
    $this.g1p_1 = 0;
  else
    $this.g1p_1 = injectors;
  if (0 === (seen0 & 64))
    $this.h1p_1 = 0;
  else
    $this.h1p_1 = graphExtensionAccessors;
  if (0 === (seen0 & 128))
    $this.i1p_1 = 0;
  else
    $this.i1p_1 = graphExtensionFactories;
  if (0 === (seen0 & 256))
    $this.j1p_1 = 0;
  else
    $this.j1p_1 = includedGraphs;
  if (0 === (seen0 & 512))
    $this.k1p_1 = 0;
  else
    $this.k1p_1 = bindingContainers;
  if (0 === (seen0 & 1024))
    $this.l1p_1 = 0;
  else
    $this.l1p_1 = dynamicBindings;
  if (0 === (seen0 & 2048))
    $this.m1p_1 = 0;
  else
    $this.m1p_1 = graphPrivateKeys;
  if (0 === (seen0 & 4096))
    $this.n1p_1 = 0;
  else
    $this.n1p_1 = publishedBindsKeys;
  if (0 === (seen0 & 8192))
    $this.o1p_1 = 0;
  else
    $this.o1p_1 = populatedKeys;
  if (0 === (seen0 & 16384))
    $this.p1p_1 = 0;
  else
    $this.p1p_1 = validatedKeys;
  if (0 === (seen0 & 32768))
    $this.q1p_1 = 0;
  else
    $this.q1p_1 = reachableKeys;
  if (0 === (seen0 & 65536))
    $this.r1p_1 = 0;
  else
    $this.r1p_1 = deferredKeys;
  if (0 === (seen0 & 131072))
    $this.s1p_1 = 0;
  else
    $this.s1p_1 = unusedInputs;
  if (0 === (seen0 & 262144))
    $this.t1p_1 = 0;
  else
    $this.t1p_1 = providerProperties;
  if (0 === (seen0 & 524288))
    $this.u1p_1 = 0;
  else
    $this.u1p_1 = scopedProviderProperties;
  if (0 === (seen0 & 1048576))
    $this.v1p_1 = 0;
  else
    $this.v1p_1 = shards;
  if (0 === (seen0 & 2097152))
    $this.w1p_1 = new GraphOptimizationStatsMetadata();
  else
    $this.w1p_1 = optimizations;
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
  this.b1p_1 = providerFactories;
  this.c1p_1 = bindsCallables;
  this.d1p_1 = multibindsCallables;
  this.e1p_1 = optionalBindings;
  this.f1p_1 = accessors;
  this.g1p_1 = injectors;
  this.h1p_1 = graphExtensionAccessors;
  this.i1p_1 = graphExtensionFactories;
  this.j1p_1 = includedGraphs;
  this.k1p_1 = bindingContainers;
  this.l1p_1 = dynamicBindings;
  this.m1p_1 = graphPrivateKeys;
  this.n1p_1 = publishedBindsKeys;
  this.o1p_1 = populatedKeys;
  this.p1p_1 = validatedKeys;
  this.q1p_1 = reachableKeys;
  this.r1p_1 = deferredKeys;
  this.s1p_1 = unusedInputs;
  this.t1p_1 = providerProperties;
  this.u1p_1 = scopedProviderProperties;
  this.v1p_1 = shards;
  this.w1p_1 = optimizations;
}
protoOf(GraphStatsMetadata).toString = function () {
  return 'GraphStatsMetadata(' + 'providerFactories=' + this.b1p_1 + ', ' + 'bindsCallables=' + this.c1p_1 + ', ' + 'multibindsCallables=' + this.d1p_1 + ', ' + 'optionalBindings=' + this.e1p_1 + ', ' + 'accessors=' + this.f1p_1 + ', ' + 'injectors=' + this.g1p_1 + ', ' + 'graphExtensionAccessors=' + this.h1p_1 + ', ' + 'graphExtensionFactories=' + this.i1p_1 + ', ' + 'includedGraphs=' + this.j1p_1 + ', ' + 'bindingContainers=' + this.k1p_1 + ', ' + 'dynamicBindings=' + this.l1p_1 + ', ' + 'graphPrivateKeys=' + this.m1p_1 + ', ' + 'publishedBindsKeys=' + this.n1p_1 + ', ' + 'populatedKeys=' + this.o1p_1 + ', ' + 'validatedKeys=' + this.p1p_1 + ', ' + 'reachableKeys=' + this.q1p_1 + ', ' + 'deferredKeys=' + this.r1p_1 + ', ' + 'unusedInputs=' + this.s1p_1 + ', ' + 'providerProperties=' + this.t1p_1 + ', ' + 'scopedProviderProperties=' + this.u1p_1 + ', ' + 'shards=' + this.v1p_1 + ', ' + 'optimizations=' + this.w1p_1.toString() + ')';
};
protoOf(GraphStatsMetadata).hashCode = function () {
  var result = this.b1p_1;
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
  result = imul(result, 31) + this.v1p_1 | 0;
  result = imul(result, 31) + this.w1p_1.hashCode() | 0;
  return result;
};
protoOf(GraphStatsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphStatsMetadata))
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
  if (!(this.v1p_1 === other.v1p_1))
    return false;
  if (!this.w1p_1.equals(other.w1p_1))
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
  this.x1p_1 = [null, null, null, null, null, lazy(tmp, BindingMetadata$Companion$BindingMetadata$Companion$$childSerializers$_anonymous__e7n2ny), null, null, null, null, null, null, null, null, null, null, null, null];
}
function BindingMetadata$$serializer() {
  BindingMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.BindingMetadata', this, 18);
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('bindingKind', false);
  tmp0_serialDesc.ct('scope', true);
  tmp0_serialDesc.ct('isScoped', false);
  tmp0_serialDesc.ct('nameHint', false);
  tmp0_serialDesc.ct('dependencies', false);
  tmp0_serialDesc.ct('origin', true);
  tmp0_serialDesc.ct('declaration', true);
  tmp0_serialDesc.ct('multibinding', true);
  tmp0_serialDesc.ct('optionalWrapper', true);
  tmp0_serialDesc.ct('aliasTarget', true);
  tmp0_serialDesc.ct('isSynthetic', true);
  tmp0_serialDesc.ct('assistedTarget', true);
  tmp0_serialDesc.ct('isGraphInput', true);
  tmp0_serialDesc.ct('extensionType', true);
  tmp0_serialDesc.ct('graphDependency', true);
  tmp0_serialDesc.ct('renderedKey', true);
  tmp0_serialDesc.ct('derivedFrom', true);
  this.y1p_1 = tmp0_serialDesc;
}
protoOf(BindingMetadata$$serializer).z1p = function (encoder, value) {
  var tmp0_desc = this.y1p_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = BindingMetadata$Companion$getInstance().x1p_1;
  tmp1_output.zm(tmp0_desc, 0, value.b1k_1);
  tmp1_output.zm(tmp0_desc, 1, value.c1k_1);
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.d1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, StringSerializer$getInstance(), value.d1k_1);
  }
  tmp1_output.rm(tmp0_desc, 3, value.e1k_1);
  tmp1_output.zm(tmp0_desc, 4, value.f1k_1);
  tmp1_output.bn(tmp0_desc, 5, tmp2_cached[5].d2(), value.g1k_1);
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.h1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 6, StringSerializer$getInstance(), value.h1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !(value.i1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 7, StringSerializer$getInstance(), value.i1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 8) ? true : !(value.j1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), value.j1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 9) ? true : !(value.k1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), value.k1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 10) ? true : !(value.l1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 10, StringSerializer$getInstance(), value.l1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 11) ? true : !(value.m1k_1 === false)) {
    tmp1_output.rm(tmp0_desc, 11, value.m1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 12) ? true : !(value.n1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 12, AssistedTargetMetadata$$serializer$getInstance(), value.n1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 13) ? true : !(value.o1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 13, BooleanSerializer$getInstance(), value.o1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 14) ? true : !(value.p1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 14, StringSerializer$getInstance(), value.p1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 15) ? true : !(value.q1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 15, GraphDependencyMetadata$$serializer$getInstance(), value.q1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 16) ? true : !(value.r1k_1 === value.b1k_1)) {
    tmp1_output.zm(tmp0_desc, 16, value.r1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 17) ? true : !(value.s1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 17, DerivedFromMetadata$$serializer$getInstance(), value.s1k_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(BindingMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.z1p(encoder, tmp instanceof BindingMetadata ? tmp : THROW_CCE());
};
protoOf(BindingMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.y1p_1;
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
  var tmp22_input = decoder.kl(tmp0_desc);
  var tmp23_cached = BindingMetadata$Companion$getInstance().x1p_1;
  if (tmp22_input.am()) {
    tmp4_local0 = tmp22_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp22_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp22_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp22_input.ml(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp22_input.ul(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp22_input.wl(tmp0_desc, 5, tmp23_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp22_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp22_input.yl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp22_input.yl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp22_input.yl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp22_input.yl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp22_input.ml(tmp0_desc, 11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp22_input.yl(tmp0_desc, 12, AssistedTargetMetadata$$serializer$getInstance(), tmp16_local12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
    tmp17_local13 = tmp22_input.yl(tmp0_desc, 13, BooleanSerializer$getInstance(), tmp17_local13);
    tmp3_bitMask0 = tmp3_bitMask0 | 8192;
    tmp18_local14 = tmp22_input.yl(tmp0_desc, 14, StringSerializer$getInstance(), tmp18_local14);
    tmp3_bitMask0 = tmp3_bitMask0 | 16384;
    tmp19_local15 = tmp22_input.yl(tmp0_desc, 15, GraphDependencyMetadata$$serializer$getInstance(), tmp19_local15);
    tmp3_bitMask0 = tmp3_bitMask0 | 32768;
    tmp20_local16 = tmp22_input.ul(tmp0_desc, 16);
    tmp3_bitMask0 = tmp3_bitMask0 | 65536;
    tmp21_local17 = tmp22_input.yl(tmp0_desc, 17, DerivedFromMetadata$$serializer$getInstance(), tmp21_local17);
    tmp3_bitMask0 = tmp3_bitMask0 | 131072;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp22_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp22_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp22_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp22_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp22_input.ml(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp22_input.ul(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp22_input.wl(tmp0_desc, 5, tmp23_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp22_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp22_input.yl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp22_input.yl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp22_input.yl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp22_input.yl(tmp0_desc, 10, StringSerializer$getInstance(), tmp14_local10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp22_input.ml(tmp0_desc, 11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp22_input.yl(tmp0_desc, 12, AssistedTargetMetadata$$serializer$getInstance(), tmp16_local12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        case 13:
          tmp17_local13 = tmp22_input.yl(tmp0_desc, 13, BooleanSerializer$getInstance(), tmp17_local13);
          tmp3_bitMask0 = tmp3_bitMask0 | 8192;
          break;
        case 14:
          tmp18_local14 = tmp22_input.yl(tmp0_desc, 14, StringSerializer$getInstance(), tmp18_local14);
          tmp3_bitMask0 = tmp3_bitMask0 | 16384;
          break;
        case 15:
          tmp19_local15 = tmp22_input.yl(tmp0_desc, 15, GraphDependencyMetadata$$serializer$getInstance(), tmp19_local15);
          tmp3_bitMask0 = tmp3_bitMask0 | 32768;
          break;
        case 16:
          tmp20_local16 = tmp22_input.ul(tmp0_desc, 16);
          tmp3_bitMask0 = tmp3_bitMask0 | 65536;
          break;
        case 17:
          tmp21_local17 = tmp22_input.yl(tmp0_desc, 17, DerivedFromMetadata$$serializer$getInstance(), tmp21_local17);
          tmp3_bitMask0 = tmp3_bitMask0 | 131072;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp22_input.ll(tmp0_desc);
  return BindingMetadata$BindingMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, tmp17_local13, tmp18_local14, tmp19_local15, tmp20_local16, tmp21_local17, null);
};
protoOf(BindingMetadata$$serializer).ii = function () {
  return this.y1p_1;
};
protoOf(BindingMetadata$$serializer).rt = function () {
  var tmp0_cached = BindingMetadata$Companion$getInstance().x1p_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[5].d2(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(MultibindingMetadata$$serializer$getInstance()), get_nullable(OptionalWrapperMetadata$$serializer$getInstance()), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), get_nullable(AssistedTargetMetadata$$serializer$getInstance()), get_nullable(BooleanSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(GraphDependencyMetadata$$serializer$getInstance()), StringSerializer$getInstance(), get_nullable(DerivedFromMetadata$$serializer$getInstance())];
};
function BindingMetadata$BindingMetadata_init_$Init$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, aliasTarget, isSynthetic, assistedTarget, isGraphInput, extensionType, graphDependency, renderedKey, derivedFrom, serializationConstructorMarker, $this) {
  BindingMetadata$static_init();
  if (!(59 === (59 & seen0))) {
    throwMissingFieldException(seen0, 59, BindingMetadata$$serializer$getInstance().y1p_1);
  }
  $this.b1k_1 = key;
  $this.c1k_1 = bindingKind;
  if (0 === (seen0 & 4))
    $this.d1k_1 = null;
  else
    $this.d1k_1 = scope;
  $this.e1k_1 = isScoped;
  $this.f1k_1 = nameHint;
  $this.g1k_1 = dependencies;
  if (0 === (seen0 & 64))
    $this.h1k_1 = null;
  else
    $this.h1k_1 = origin;
  if (0 === (seen0 & 128))
    $this.i1k_1 = null;
  else
    $this.i1k_1 = declaration;
  if (0 === (seen0 & 256))
    $this.j1k_1 = null;
  else
    $this.j1k_1 = multibinding;
  if (0 === (seen0 & 512))
    $this.k1k_1 = null;
  else
    $this.k1k_1 = optionalWrapper;
  if (0 === (seen0 & 1024))
    $this.l1k_1 = null;
  else
    $this.l1k_1 = aliasTarget;
  if (0 === (seen0 & 2048))
    $this.m1k_1 = false;
  else
    $this.m1k_1 = isSynthetic;
  if (0 === (seen0 & 4096))
    $this.n1k_1 = null;
  else
    $this.n1k_1 = assistedTarget;
  if (0 === (seen0 & 8192))
    $this.o1k_1 = null;
  else
    $this.o1k_1 = isGraphInput;
  if (0 === (seen0 & 16384))
    $this.p1k_1 = null;
  else
    $this.p1k_1 = extensionType;
  if (0 === (seen0 & 32768))
    $this.q1k_1 = null;
  else
    $this.q1k_1 = graphDependency;
  if (0 === (seen0 & 65536))
    $this.r1k_1 = $this.b1k_1;
  else
    $this.r1k_1 = renderedKey;
  if (0 === (seen0 & 131072))
    $this.s1k_1 = null;
  else
    $this.s1k_1 = derivedFrom;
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
  this.b1k_1 = key;
  this.c1k_1 = bindingKind;
  this.d1k_1 = scope;
  this.e1k_1 = isScoped;
  this.f1k_1 = nameHint;
  this.g1k_1 = dependencies;
  this.h1k_1 = origin;
  this.i1k_1 = declaration;
  this.j1k_1 = multibinding;
  this.k1k_1 = optionalWrapper;
  this.l1k_1 = aliasTarget;
  this.m1k_1 = isSynthetic;
  this.n1k_1 = assistedTarget;
  this.o1k_1 = isGraphInput;
  this.p1k_1 = extensionType;
  this.q1k_1 = graphDependency;
  this.r1k_1 = renderedKey;
  this.s1k_1 = derivedFrom;
}
protoOf(BindingMetadata).toString = function () {
  return 'BindingMetadata(' + 'key=' + this.b1k_1 + ', ' + 'bindingKind=' + this.c1k_1 + ', ' + 'scope=' + this.d1k_1 + ', ' + 'isScoped=' + this.e1k_1 + ', ' + 'nameHint=' + this.f1k_1 + ', ' + 'dependencies=' + toString(this.g1k_1) + ', ' + 'origin=' + this.h1k_1 + ', ' + 'declaration=' + this.i1k_1 + ', ' + 'multibinding=' + toString_0(this.j1k_1) + ', ' + 'optionalWrapper=' + toString_0(this.k1k_1) + ', ' + 'aliasTarget=' + this.l1k_1 + ', ' + 'isSynthetic=' + this.m1k_1 + ', ' + 'assistedTarget=' + toString_0(this.n1k_1) + ', ' + 'isGraphInput=' + this.o1k_1 + ', ' + 'extensionType=' + this.p1k_1 + ', ' + 'graphDependency=' + toString_0(this.q1k_1) + ', ' + 'renderedKey=' + this.r1k_1 + ', ' + 'derivedFrom=' + toString_0(this.s1k_1) + ')';
};
protoOf(BindingMetadata).hashCode = function () {
  var result = getStringHashCode(this.b1k_1);
  result = imul(result, 31) + getStringHashCode(this.c1k_1) | 0;
  result = imul(result, 31) + (this.d1k_1 == null ? 0 : getStringHashCode(this.d1k_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.e1k_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.f1k_1) | 0;
  result = imul(result, 31) + hashCode(this.g1k_1) | 0;
  result = imul(result, 31) + (this.h1k_1 == null ? 0 : getStringHashCode(this.h1k_1)) | 0;
  result = imul(result, 31) + (this.i1k_1 == null ? 0 : getStringHashCode(this.i1k_1)) | 0;
  result = imul(result, 31) + (this.j1k_1 == null ? 0 : this.j1k_1.hashCode()) | 0;
  result = imul(result, 31) + (this.k1k_1 == null ? 0 : this.k1k_1.hashCode()) | 0;
  result = imul(result, 31) + (this.l1k_1 == null ? 0 : getStringHashCode(this.l1k_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.m1k_1) | 0;
  result = imul(result, 31) + (this.n1k_1 == null ? 0 : this.n1k_1.hashCode()) | 0;
  result = imul(result, 31) + (this.o1k_1 == null ? 0 : getBooleanHashCode(this.o1k_1)) | 0;
  result = imul(result, 31) + (this.p1k_1 == null ? 0 : getStringHashCode(this.p1k_1)) | 0;
  result = imul(result, 31) + (this.q1k_1 == null ? 0 : this.q1k_1.hashCode()) | 0;
  result = imul(result, 31) + getStringHashCode(this.r1k_1) | 0;
  result = imul(result, 31) + (this.s1k_1 == null ? 0 : this.s1k_1.hashCode()) | 0;
  return result;
};
protoOf(BindingMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof BindingMetadata))
    return false;
  if (!(this.b1k_1 === other.b1k_1))
    return false;
  if (!(this.c1k_1 === other.c1k_1))
    return false;
  if (!(this.d1k_1 == other.d1k_1))
    return false;
  if (!(this.e1k_1 === other.e1k_1))
    return false;
  if (!(this.f1k_1 === other.f1k_1))
    return false;
  if (!equals(this.g1k_1, other.g1k_1))
    return false;
  if (!(this.h1k_1 == other.h1k_1))
    return false;
  if (!(this.i1k_1 == other.i1k_1))
    return false;
  if (!equals(this.j1k_1, other.j1k_1))
    return false;
  if (!equals(this.k1k_1, other.k1k_1))
    return false;
  if (!(this.l1k_1 == other.l1k_1))
    return false;
  if (!(this.m1k_1 === other.m1k_1))
    return false;
  if (!equals(this.n1k_1, other.n1k_1))
    return false;
  if (!(this.o1k_1 == other.o1k_1))
    return false;
  if (!(this.p1k_1 == other.p1k_1))
    return false;
  if (!equals(this.q1k_1, other.q1k_1))
    return false;
  if (!(this.r1k_1 === other.r1k_1))
    return false;
  if (!equals(this.s1k_1, other.s1k_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('graph', false);
  this.a1q_1 = tmp0_serialDesc;
}
protoOf(IncludedGraphMetadata$$serializer).b1q = function (encoder, value) {
  var tmp0_desc = this.a1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.c1q_1);
  tmp1_output.zm(tmp0_desc, 1, value.d1q_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(IncludedGraphMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.b1q(encoder, tmp instanceof IncludedGraphMetadata ? tmp : THROW_CCE());
};
protoOf(IncludedGraphMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.a1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return IncludedGraphMetadata$IncludedGraphMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(IncludedGraphMetadata$$serializer).ii = function () {
  return this.a1q_1;
};
protoOf(IncludedGraphMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance()];
};
function IncludedGraphMetadata$IncludedGraphMetadata_init_$Init$(seen0, key, graph, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, IncludedGraphMetadata$$serializer$getInstance().a1q_1);
  }
  $this.c1q_1 = key;
  $this.d1q_1 = graph;
  return $this;
}
function IncludedGraphMetadata$IncludedGraphMetadata_init_$Create$(seen0, key, graph, serializationConstructorMarker) {
  return IncludedGraphMetadata$IncludedGraphMetadata_init_$Init$(seen0, key, graph, serializationConstructorMarker, objectCreate(protoOf(IncludedGraphMetadata)));
}
function IncludedGraphMetadata() {
}
protoOf(IncludedGraphMetadata).toString = function () {
  return 'IncludedGraphMetadata(' + 'key=' + this.c1q_1 + ', ' + 'graph=' + this.d1q_1 + ')';
};
protoOf(IncludedGraphMetadata).hashCode = function () {
  var result = getStringHashCode(this.c1q_1);
  result = imul(result, 31) + getStringHashCode(this.d1q_1) | 0;
  return result;
};
protoOf(IncludedGraphMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof IncludedGraphMetadata))
    return false;
  if (!(this.c1q_1 === other.c1q_1))
    return false;
  if (!(this.d1q_1 === other.d1q_1))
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
  tmp0_serialDesc.ct('ownerKey', false);
  tmp0_serialDesc.ct('ownerGraph', true);
  tmp0_serialDesc.ct('fromParent', true);
  this.e1q_1 = tmp0_serialDesc;
}
protoOf(GraphDependencyMetadata$$serializer).f1q = function (encoder, value) {
  var tmp0_desc = this.e1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.g1q_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.h1q_1 == null)) {
    tmp1_output.dn(tmp0_desc, 1, StringSerializer$getInstance(), value.h1q_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.i1q_1 === false)) {
    tmp1_output.rm(tmp0_desc, 2, value.i1q_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(GraphDependencyMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.f1q(encoder, tmp instanceof GraphDependencyMetadata ? tmp : THROW_CCE());
};
protoOf(GraphDependencyMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.e1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_input = decoder.kl(tmp0_desc);
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.yl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.ml(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.yl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.ml(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return GraphDependencyMetadata$GraphDependencyMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(GraphDependencyMetadata$$serializer).ii = function () {
  return this.e1q_1;
};
protoOf(GraphDependencyMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance()];
};
function GraphDependencyMetadata$GraphDependencyMetadata_init_$Init$(seen0, ownerKey, ownerGraph, fromParent, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, GraphDependencyMetadata$$serializer$getInstance().e1q_1);
  }
  $this.g1q_1 = ownerKey;
  if (0 === (seen0 & 2))
    $this.h1q_1 = null;
  else
    $this.h1q_1 = ownerGraph;
  if (0 === (seen0 & 4))
    $this.i1q_1 = false;
  else
    $this.i1q_1 = fromParent;
  return $this;
}
function GraphDependencyMetadata$GraphDependencyMetadata_init_$Create$(seen0, ownerKey, ownerGraph, fromParent, serializationConstructorMarker) {
  return GraphDependencyMetadata$GraphDependencyMetadata_init_$Init$(seen0, ownerKey, ownerGraph, fromParent, serializationConstructorMarker, objectCreate(protoOf(GraphDependencyMetadata)));
}
function GraphDependencyMetadata(ownerKey, ownerGraph, fromParent) {
  ownerGraph = ownerGraph === VOID ? null : ownerGraph;
  fromParent = fromParent === VOID ? false : fromParent;
  this.g1q_1 = ownerKey;
  this.h1q_1 = ownerGraph;
  this.i1q_1 = fromParent;
}
protoOf(GraphDependencyMetadata).toString = function () {
  return 'GraphDependencyMetadata(' + 'ownerKey=' + this.g1q_1 + ', ' + 'ownerGraph=' + this.h1q_1 + ', ' + 'fromParent=' + this.i1q_1 + ')';
};
protoOf(GraphDependencyMetadata).hashCode = function () {
  var result = getStringHashCode(this.g1q_1);
  result = imul(result, 31) + (this.h1q_1 == null ? 0 : getStringHashCode(this.h1q_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.i1q_1) | 0;
  return result;
};
protoOf(GraphDependencyMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphDependencyMetadata))
    return false;
  if (!(this.g1q_1 === other.g1q_1))
    return false;
  if (!(this.h1q_1 == other.h1q_1))
    return false;
  if (!(this.i1q_1 === other.i1q_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('hasDefault', false);
  tmp0_serialDesc.ct('wrapperType', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.j1q_1 = tmp0_serialDesc;
}
protoOf(DependencyMetadata$$serializer).k1q = function (encoder, value) {
  var tmp0_desc = this.j1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.t1k_1);
  tmp1_output.rm(tmp0_desc, 1, value.u1k_1);
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.v1k_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, StringSerializer$getInstance(), value.v1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.w1k_1 === value.t1k_1)) {
    tmp1_output.zm(tmp0_desc, 3, value.w1k_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(DependencyMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.k1q(encoder, tmp instanceof DependencyMetadata ? tmp : THROW_CCE());
};
protoOf(DependencyMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.j1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_local3 = null;
  var tmp8_input = decoder.kl(tmp0_desc);
  if (tmp8_input.am()) {
    tmp4_local0 = tmp8_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.ml(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.ul(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.ml(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.ul(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.ll(tmp0_desc);
  return DependencyMetadata$DependencyMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(DependencyMetadata$$serializer).ii = function () {
  return this.j1q_1;
};
protoOf(DependencyMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), StringSerializer$getInstance()];
};
function DependencyMetadata$DependencyMetadata_init_$Init$(seen0, key, hasDefault, wrapperType, renderedKey, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, DependencyMetadata$$serializer$getInstance().j1q_1);
  }
  $this.t1k_1 = key;
  $this.u1k_1 = hasDefault;
  if (0 === (seen0 & 4))
    $this.v1k_1 = null;
  else
    $this.v1k_1 = wrapperType;
  if (0 === (seen0 & 8))
    $this.w1k_1 = $this.t1k_1;
  else
    $this.w1k_1 = renderedKey;
  return $this;
}
function DependencyMetadata$DependencyMetadata_init_$Create$(seen0, key, hasDefault, wrapperType, renderedKey, serializationConstructorMarker) {
  return DependencyMetadata$DependencyMetadata_init_$Init$(seen0, key, hasDefault, wrapperType, renderedKey, serializationConstructorMarker, objectCreate(protoOf(DependencyMetadata)));
}
function DependencyMetadata(key, hasDefault, wrapperType, renderedKey) {
  wrapperType = wrapperType === VOID ? null : wrapperType;
  renderedKey = renderedKey === VOID ? key : renderedKey;
  this.t1k_1 = key;
  this.u1k_1 = hasDefault;
  this.v1k_1 = wrapperType;
  this.w1k_1 = renderedKey;
}
protoOf(DependencyMetadata).x1k = function () {
  return !(this.v1k_1 == null);
};
protoOf(DependencyMetadata).toString = function () {
  return 'DependencyMetadata(' + 'key=' + this.t1k_1 + ', ' + 'hasDefault=' + this.u1k_1 + ', ' + 'wrapperType=' + this.v1k_1 + ', ' + 'renderedKey=' + this.w1k_1 + ')';
};
protoOf(DependencyMetadata).hashCode = function () {
  var result = getStringHashCode(this.t1k_1);
  result = imul(result, 31) + getBooleanHashCode(this.u1k_1) | 0;
  result = imul(result, 31) + (this.v1k_1 == null ? 0 : getStringHashCode(this.v1k_1)) | 0;
  result = imul(result, 31) + getStringHashCode(this.w1k_1) | 0;
  return result;
};
protoOf(DependencyMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DependencyMetadata))
    return false;
  if (!(this.t1k_1 === other.t1k_1))
    return false;
  if (!(this.u1k_1 === other.u1k_1))
    return false;
  if (!(this.v1k_1 == other.v1k_1))
    return false;
  if (!(this.w1k_1 === other.w1k_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('isDeferrable', true);
  tmp0_serialDesc.ct('wrapperType', true);
  tmp0_serialDesc.ct('name', true);
  tmp0_serialDesc.ct('isProperty', true);
  tmp0_serialDesc.ct('isInherited', true);
  tmp0_serialDesc.ct('declaringGraph', true);
  tmp0_serialDesc.ct('declaringType', true);
  tmp0_serialDesc.ct('origin', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.l1q_1 = tmp0_serialDesc;
}
protoOf(AccessorMetadata$$serializer).m1q = function (encoder, value) {
  var tmp0_desc = this.l1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.h1l_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.i1l_1 === false)) {
    tmp1_output.rm(tmp0_desc, 1, value.i1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.j1l_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, StringSerializer$getInstance(), value.j1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.k1l_1 == null)) {
    tmp1_output.dn(tmp0_desc, 3, StringSerializer$getInstance(), value.k1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.l1l_1 === false)) {
    tmp1_output.rm(tmp0_desc, 4, value.l1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 5) ? true : !(value.m1l_1 === false)) {
    tmp1_output.rm(tmp0_desc, 5, value.m1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.n1l_1 == null)) {
    tmp1_output.dn(tmp0_desc, 6, StringSerializer$getInstance(), value.n1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !(value.o1l_1 == null)) {
    tmp1_output.dn(tmp0_desc, 7, StringSerializer$getInstance(), value.o1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 8) ? true : !(value.p1l_1 == null)) {
    tmp1_output.dn(tmp0_desc, 8, StringSerializer$getInstance(), value.p1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 9) ? true : !(value.q1l_1 === value.h1l_1)) {
    tmp1_output.zm(tmp0_desc, 9, value.q1l_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(AccessorMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.m1q(encoder, tmp instanceof AccessorMetadata ? tmp : THROW_CCE());
};
protoOf(AccessorMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.l1q_1;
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
  var tmp14_input = decoder.kl(tmp0_desc);
  if (tmp14_input.am()) {
    tmp4_local0 = tmp14_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp14_input.ml(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp14_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp14_input.yl(tmp0_desc, 3, StringSerializer$getInstance(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp14_input.ml(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp14_input.ml(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp14_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp14_input.yl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp14_input.yl(tmp0_desc, 8, StringSerializer$getInstance(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp14_input.ul(tmp0_desc, 9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp14_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp14_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp14_input.ml(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp14_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp14_input.yl(tmp0_desc, 3, StringSerializer$getInstance(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp14_input.ml(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp14_input.ml(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp14_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp14_input.yl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp14_input.yl(tmp0_desc, 8, StringSerializer$getInstance(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp14_input.ul(tmp0_desc, 9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp14_input.ll(tmp0_desc);
  return AccessorMetadata$AccessorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, null);
};
protoOf(AccessorMetadata$$serializer).ii = function () {
  return this.l1q_1;
};
protoOf(AccessorMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), StringSerializer$getInstance()];
};
function AccessorMetadata$AccessorMetadata_init_$Init$(seen0, key, isDeferrable, wrapperType, name, isProperty, isInherited, declaringGraph, declaringType, origin, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, AccessorMetadata$$serializer$getInstance().l1q_1);
  }
  $this.h1l_1 = key;
  if (0 === (seen0 & 2))
    $this.i1l_1 = false;
  else
    $this.i1l_1 = isDeferrable;
  if (0 === (seen0 & 4))
    $this.j1l_1 = null;
  else
    $this.j1l_1 = wrapperType;
  if (0 === (seen0 & 8))
    $this.k1l_1 = null;
  else
    $this.k1l_1 = name;
  if (0 === (seen0 & 16))
    $this.l1l_1 = false;
  else
    $this.l1l_1 = isProperty;
  if (0 === (seen0 & 32))
    $this.m1l_1 = false;
  else
    $this.m1l_1 = isInherited;
  if (0 === (seen0 & 64))
    $this.n1l_1 = null;
  else
    $this.n1l_1 = declaringGraph;
  if (0 === (seen0 & 128))
    $this.o1l_1 = null;
  else
    $this.o1l_1 = declaringType;
  if (0 === (seen0 & 256))
    $this.p1l_1 = null;
  else
    $this.p1l_1 = origin;
  if (0 === (seen0 & 512))
    $this.q1l_1 = $this.h1l_1;
  else
    $this.q1l_1 = renderedKey;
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
  this.h1l_1 = key;
  this.i1l_1 = isDeferrable;
  this.j1l_1 = wrapperType;
  this.k1l_1 = name;
  this.l1l_1 = isProperty;
  this.m1l_1 = isInherited;
  this.n1l_1 = declaringGraph;
  this.o1l_1 = declaringType;
  this.p1l_1 = origin;
  this.q1l_1 = renderedKey;
}
protoOf(AccessorMetadata).toString = function () {
  return 'AccessorMetadata(' + 'key=' + this.h1l_1 + ', ' + 'isDeferrable=' + this.i1l_1 + ', ' + 'wrapperType=' + this.j1l_1 + ', ' + 'name=' + this.k1l_1 + ', ' + 'isProperty=' + this.l1l_1 + ', ' + 'isInherited=' + this.m1l_1 + ', ' + 'declaringGraph=' + this.n1l_1 + ', ' + 'declaringType=' + this.o1l_1 + ', ' + 'origin=' + this.p1l_1 + ', ' + 'renderedKey=' + this.q1l_1 + ')';
};
protoOf(AccessorMetadata).hashCode = function () {
  var result = getStringHashCode(this.h1l_1);
  result = imul(result, 31) + getBooleanHashCode(this.i1l_1) | 0;
  result = imul(result, 31) + (this.j1l_1 == null ? 0 : getStringHashCode(this.j1l_1)) | 0;
  result = imul(result, 31) + (this.k1l_1 == null ? 0 : getStringHashCode(this.k1l_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.l1l_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.m1l_1) | 0;
  result = imul(result, 31) + (this.n1l_1 == null ? 0 : getStringHashCode(this.n1l_1)) | 0;
  result = imul(result, 31) + (this.o1l_1 == null ? 0 : getStringHashCode(this.o1l_1)) | 0;
  result = imul(result, 31) + (this.p1l_1 == null ? 0 : getStringHashCode(this.p1l_1)) | 0;
  result = imul(result, 31) + getStringHashCode(this.q1l_1) | 0;
  return result;
};
protoOf(AccessorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AccessorMetadata))
    return false;
  if (!(this.h1l_1 === other.h1l_1))
    return false;
  if (!(this.i1l_1 === other.i1l_1))
    return false;
  if (!(this.j1l_1 == other.j1l_1))
    return false;
  if (!(this.k1l_1 == other.k1l_1))
    return false;
  if (!(this.l1l_1 === other.l1l_1))
    return false;
  if (!(this.m1l_1 === other.m1l_1))
    return false;
  if (!(this.n1l_1 == other.n1l_1))
    return false;
  if (!(this.o1l_1 == other.o1l_1))
    return false;
  if (!(this.p1l_1 == other.p1l_1))
    return false;
  if (!(this.q1l_1 === other.q1l_1))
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
  this.n1q_1 = [tmp_0, tmp_2, lazy(tmp_3, RootsMetadata$Companion$RootsMetadata$Companion$$childSerializers$_anonymous__8rdwey_1)];
}
function RootsMetadata$$serializer() {
  RootsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.RootsMetadata', this, 3);
  tmp0_serialDesc.ct('accessors', true);
  tmp0_serialDesc.ct('injectors', true);
  tmp0_serialDesc.ct('lifecycleCallbacks', true);
  this.o1q_1 = tmp0_serialDesc;
}
protoOf(RootsMetadata$$serializer).p1q = function (encoder, value) {
  var tmp0_desc = this.o1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = RootsMetadata$Companion$getInstance().n1q_1;
  if (tmp1_output.hn(tmp0_desc, 0) ? true : !equals(value.y1k_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 0, tmp2_cached[0].d2(), value.y1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !equals(value.z1k_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.z1k_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !equals(value.a1l_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.a1l_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(RootsMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.p1q(encoder, tmp instanceof RootsMetadata ? tmp : THROW_CCE());
};
protoOf(RootsMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.o1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  var tmp8_cached = RootsMetadata$Companion$getInstance().n1q_1;
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.wl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.wl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.wl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.wl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.wl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.wl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return RootsMetadata$RootsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(RootsMetadata$$serializer).ii = function () {
  return this.o1q_1;
};
protoOf(RootsMetadata$$serializer).rt = function () {
  var tmp0_cached = RootsMetadata$Companion$getInstance().n1q_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), tmp0_cached[1].d2(), tmp0_cached[2].d2()];
};
function RootsMetadata$RootsMetadata_init_$Init$(seen0, accessors, injectors, lifecycleCallbacks, serializationConstructorMarker, $this) {
  RootsMetadata$static_init();
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, RootsMetadata$$serializer$getInstance().o1q_1);
  }
  if (0 === (seen0 & 1))
    $this.y1k_1 = emptyList();
  else
    $this.y1k_1 = accessors;
  if (0 === (seen0 & 2))
    $this.z1k_1 = emptyList();
  else
    $this.z1k_1 = injectors;
  if (0 === (seen0 & 4))
    $this.a1l_1 = emptyList();
  else
    $this.a1l_1 = lifecycleCallbacks;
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
  this.y1k_1 = accessors;
  this.z1k_1 = injectors;
  this.a1l_1 = lifecycleCallbacks;
}
protoOf(RootsMetadata).toString = function () {
  return 'RootsMetadata(' + 'accessors=' + toString(this.y1k_1) + ', ' + 'injectors=' + toString(this.z1k_1) + ', ' + 'lifecycleCallbacks=' + toString(this.a1l_1) + ')';
};
protoOf(RootsMetadata).hashCode = function () {
  var result = hashCode(this.y1k_1);
  result = imul(result, 31) + hashCode(this.z1k_1) | 0;
  result = imul(result, 31) + hashCode(this.a1l_1) | 0;
  return result;
};
protoOf(RootsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof RootsMetadata))
    return false;
  if (!equals(this.y1k_1, other.y1k_1))
    return false;
  if (!equals(this.z1k_1, other.z1k_1))
    return false;
  if (!equals(this.a1l_1, other.a1l_1))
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
  this.q1q_1 = [null, lazy(tmp, DerivedFromMetadata$Companion$DerivedFromMetadata$Companion$$childSerializers$_anonymous__7gjunu)];
}
function DerivedFromMetadata$$serializer() {
  DerivedFromMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.DerivedFromMetadata', this, 2);
  tmp0_serialDesc.ct('provider', false);
  tmp0_serialDesc.ct('typeArguments', false);
  this.r1q_1 = tmp0_serialDesc;
}
protoOf(DerivedFromMetadata$$serializer).s1q = function (encoder, value) {
  var tmp0_desc = this.r1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = DerivedFromMetadata$Companion$getInstance().q1q_1;
  tmp1_output.zm(tmp0_desc, 0, value.t1q_1);
  tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.u1q_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(DerivedFromMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.s1q(encoder, tmp instanceof DerivedFromMetadata ? tmp : THROW_CCE());
};
protoOf(DerivedFromMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.r1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  var tmp7_cached = DerivedFromMetadata$Companion$getInstance().q1q_1;
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, tmp7_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return DerivedFromMetadata$DerivedFromMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(DerivedFromMetadata$$serializer).ii = function () {
  return this.r1q_1;
};
protoOf(DerivedFromMetadata$$serializer).rt = function () {
  var tmp0_cached = DerivedFromMetadata$Companion$getInstance().q1q_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), tmp0_cached[1].d2()];
};
function DerivedFromMetadata$DerivedFromMetadata_init_$Init$(seen0, provider, typeArguments, serializationConstructorMarker, $this) {
  DerivedFromMetadata$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, DerivedFromMetadata$$serializer$getInstance().r1q_1);
  }
  $this.t1q_1 = provider;
  $this.u1q_1 = typeArguments;
  return $this;
}
function DerivedFromMetadata$DerivedFromMetadata_init_$Create$(seen0, provider, typeArguments, serializationConstructorMarker) {
  return DerivedFromMetadata$DerivedFromMetadata_init_$Init$(seen0, provider, typeArguments, serializationConstructorMarker, objectCreate(protoOf(DerivedFromMetadata)));
}
function DerivedFromMetadata(provider, typeArguments) {
  DerivedFromMetadata$Companion$getInstance();
  DerivedFromMetadata$static_init();
  this.t1q_1 = provider;
  this.u1q_1 = typeArguments;
}
protoOf(DerivedFromMetadata).toString = function () {
  return 'DerivedFromMetadata(' + 'provider=' + this.t1q_1 + ', ' + 'typeArguments=' + toString(this.u1q_1) + ')';
};
protoOf(DerivedFromMetadata).hashCode = function () {
  var result = getStringHashCode(this.t1q_1);
  result = imul(result, 31) + hashCode(this.u1q_1) | 0;
  return result;
};
protoOf(DerivedFromMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof DerivedFromMetadata))
    return false;
  if (!(this.t1q_1 === other.t1q_1))
    return false;
  if (!equals(this.u1q_1, other.u1q_1))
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
  this.v1q_1 = [null, null, lazy(tmp, MultibindingMetadata$Companion$MultibindingMetadata$Companion$$childSerializers$_anonymous__k2cz4e)];
}
function MultibindingMetadata$$serializer() {
  MultibindingMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.MultibindingMetadata', this, 3);
  tmp0_serialDesc.ct('type', false);
  tmp0_serialDesc.ct('allowEmpty', false);
  tmp0_serialDesc.ct('sources', false);
  this.w1q_1 = tmp0_serialDesc;
}
protoOf(MultibindingMetadata$$serializer).x1q = function (encoder, value) {
  var tmp0_desc = this.w1q_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = MultibindingMetadata$Companion$getInstance().v1q_1;
  tmp1_output.zm(tmp0_desc, 0, value.y1q_1);
  tmp1_output.rm(tmp0_desc, 1, value.z1q_1);
  tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.a1r_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(MultibindingMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.x1q(encoder, tmp instanceof MultibindingMetadata ? tmp : THROW_CCE());
};
protoOf(MultibindingMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.w1q_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  var tmp8_cached = MultibindingMetadata$Companion$getInstance().v1q_1;
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.ml(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.wl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.ml(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.wl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return MultibindingMetadata$MultibindingMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(MultibindingMetadata$$serializer).ii = function () {
  return this.w1q_1;
};
protoOf(MultibindingMetadata$$serializer).rt = function () {
  var tmp0_cached = MultibindingMetadata$Companion$getInstance().v1q_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), tmp0_cached[2].d2()];
};
function MultibindingMetadata$MultibindingMetadata_init_$Init$(seen0, type, allowEmpty, sources, serializationConstructorMarker, $this) {
  MultibindingMetadata$static_init();
  if (!(7 === (7 & seen0))) {
    throwMissingFieldException(seen0, 7, MultibindingMetadata$$serializer$getInstance().w1q_1);
  }
  $this.y1q_1 = type;
  $this.z1q_1 = allowEmpty;
  $this.a1r_1 = sources;
  return $this;
}
function MultibindingMetadata$MultibindingMetadata_init_$Create$(seen0, type, allowEmpty, sources, serializationConstructorMarker) {
  return MultibindingMetadata$MultibindingMetadata_init_$Init$(seen0, type, allowEmpty, sources, serializationConstructorMarker, objectCreate(protoOf(MultibindingMetadata)));
}
function MultibindingMetadata(type, allowEmpty, sources) {
  MultibindingMetadata$Companion$getInstance();
  MultibindingMetadata$static_init();
  this.y1q_1 = type;
  this.z1q_1 = allowEmpty;
  this.a1r_1 = sources;
}
protoOf(MultibindingMetadata).toString = function () {
  return 'MultibindingMetadata(' + 'type=' + this.y1q_1 + ', ' + 'allowEmpty=' + this.z1q_1 + ', ' + 'sources=' + toString(this.a1r_1) + ')';
};
protoOf(MultibindingMetadata).hashCode = function () {
  var result = getStringHashCode(this.y1q_1);
  result = imul(result, 31) + getBooleanHashCode(this.z1q_1) | 0;
  result = imul(result, 31) + hashCode(this.a1r_1) | 0;
  return result;
};
protoOf(MultibindingMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof MultibindingMetadata))
    return false;
  if (!(this.y1q_1 === other.y1q_1))
    return false;
  if (!(this.z1q_1 === other.z1q_1))
    return false;
  if (!equals(this.a1r_1, other.a1r_1))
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
  tmp0_serialDesc.ct('wrappedType', false);
  tmp0_serialDesc.ct('allowsAbsent', false);
  tmp0_serialDesc.ct('wrapperKey', false);
  this.b1r_1 = tmp0_serialDesc;
}
protoOf(OptionalWrapperMetadata$$serializer).c1r = function (encoder, value) {
  var tmp0_desc = this.b1r_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.d1r_1);
  tmp1_output.rm(tmp0_desc, 1, value.e1r_1);
  tmp1_output.zm(tmp0_desc, 2, value.f1r_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(OptionalWrapperMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.c1r(encoder, tmp instanceof OptionalWrapperMetadata ? tmp : THROW_CCE());
};
protoOf(OptionalWrapperMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.b1r_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.ml(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.ul(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.ml(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.ul(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(OptionalWrapperMetadata$$serializer).ii = function () {
  return this.b1r_1;
};
protoOf(OptionalWrapperMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Init$(seen0, wrappedType, allowsAbsent, wrapperKey, serializationConstructorMarker, $this) {
  if (!(7 === (7 & seen0))) {
    throwMissingFieldException(seen0, 7, OptionalWrapperMetadata$$serializer$getInstance().b1r_1);
  }
  $this.d1r_1 = wrappedType;
  $this.e1r_1 = allowsAbsent;
  $this.f1r_1 = wrapperKey;
  return $this;
}
function OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Create$(seen0, wrappedType, allowsAbsent, wrapperKey, serializationConstructorMarker) {
  return OptionalWrapperMetadata$OptionalWrapperMetadata_init_$Init$(seen0, wrappedType, allowsAbsent, wrapperKey, serializationConstructorMarker, objectCreate(protoOf(OptionalWrapperMetadata)));
}
function OptionalWrapperMetadata(wrappedType, allowsAbsent, wrapperKey) {
  this.d1r_1 = wrappedType;
  this.e1r_1 = allowsAbsent;
  this.f1r_1 = wrapperKey;
}
protoOf(OptionalWrapperMetadata).toString = function () {
  return 'OptionalWrapperMetadata(' + 'wrappedType=' + this.d1r_1 + ', ' + 'allowsAbsent=' + this.e1r_1 + ', ' + 'wrapperKey=' + this.f1r_1 + ')';
};
protoOf(OptionalWrapperMetadata).hashCode = function () {
  var result = getStringHashCode(this.d1r_1);
  result = imul(result, 31) + getBooleanHashCode(this.e1r_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.f1r_1) | 0;
  return result;
};
protoOf(OptionalWrapperMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof OptionalWrapperMetadata))
    return false;
  if (!(this.d1r_1 === other.d1r_1))
    return false;
  if (!(this.e1r_1 === other.e1r_1))
    return false;
  if (!(this.f1r_1 === other.f1r_1))
    return false;
  return true;
};
var LifecycleCallbackMetadata$Companion$instance;
function LifecycleCallbackMetadata$Companion$getInstance() {
  LifecycleCallbackMetadata$static_init();
  return LifecycleCallbackMetadata$Companion$instance;
}
function LifecycleCallbackMetadata$Companion$LifecycleCallbackMetadata$Companion$$childSerializers$_anonymous__3dmzze() {
  return LifecyclePhase$Companion$getInstance().z15();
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
  this.h1r_1 = [tmp_0, null, null, lazy(tmp_1, LifecycleCallbackMetadata$Companion$LifecycleCallbackMetadata$Companion$$childSerializers$_anonymous__3dmzze_0)];
}
function LifecycleCallbackMetadata$$serializer() {
  LifecycleCallbackMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.LifecycleCallbackMetadata', this, 4);
  tmp0_serialDesc.ct('phase', false);
  tmp0_serialDesc.ct('declaration', false);
  tmp0_serialDesc.ct('isSuspend', true);
  tmp0_serialDesc.ct('parameters', true);
  this.i1r_1 = tmp0_serialDesc;
}
protoOf(LifecycleCallbackMetadata$$serializer).j1r = function (encoder, value) {
  var tmp0_desc = this.i1r_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = LifecycleCallbackMetadata$Companion$getInstance().h1r_1;
  tmp1_output.bn(tmp0_desc, 0, tmp2_cached[0].d2(), value.b1l_1);
  tmp1_output.zm(tmp0_desc, 1, value.c1l_1);
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.d1l_1 === false)) {
    tmp1_output.rm(tmp0_desc, 2, value.d1l_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !equals(value.e1l_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 3, tmp2_cached[3].d2(), value.e1l_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(LifecycleCallbackMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.j1r(encoder, tmp instanceof LifecycleCallbackMetadata ? tmp : THROW_CCE());
};
protoOf(LifecycleCallbackMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.i1r_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_local3 = null;
  var tmp8_input = decoder.kl(tmp0_desc);
  var tmp9_cached = LifecycleCallbackMetadata$Companion$getInstance().h1r_1;
  if (tmp8_input.am()) {
    tmp4_local0 = tmp8_input.wl(tmp0_desc, 0, tmp9_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.ml(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.wl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.wl(tmp0_desc, 0, tmp9_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.ml(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.wl(tmp0_desc, 3, tmp9_cached[3].d2(), tmp7_local3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.ll(tmp0_desc);
  return LifecycleCallbackMetadata$LifecycleCallbackMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(LifecycleCallbackMetadata$$serializer).ii = function () {
  return this.i1r_1;
};
protoOf(LifecycleCallbackMetadata$$serializer).rt = function () {
  var tmp0_cached = LifecycleCallbackMetadata$Companion$getInstance().h1r_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), StringSerializer$getInstance(), BooleanSerializer$getInstance(), tmp0_cached[3].d2()];
};
function LifecycleCallbackMetadata$LifecycleCallbackMetadata_init_$Init$(seen0, phase, declaration, isSuspend, parameters, serializationConstructorMarker, $this) {
  LifecycleCallbackMetadata$static_init();
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, LifecycleCallbackMetadata$$serializer$getInstance().i1r_1);
  }
  $this.b1l_1 = phase;
  $this.c1l_1 = declaration;
  if (0 === (seen0 & 4))
    $this.d1l_1 = false;
  else
    $this.d1l_1 = isSuspend;
  if (0 === (seen0 & 8))
    $this.e1l_1 = emptyList();
  else
    $this.e1l_1 = parameters;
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
  this.b1l_1 = phase;
  this.c1l_1 = declaration;
  this.d1l_1 = isSuspend;
  this.e1l_1 = parameters;
}
protoOf(LifecycleCallbackMetadata).toString = function () {
  return 'LifecycleCallbackMetadata(' + 'phase=' + this.b1l_1.toString() + ', ' + 'declaration=' + this.c1l_1 + ', ' + 'isSuspend=' + this.d1l_1 + ', ' + 'parameters=' + toString(this.e1l_1) + ')';
};
protoOf(LifecycleCallbackMetadata).hashCode = function () {
  var result = this.b1l_1.hashCode();
  result = imul(result, 31) + getStringHashCode(this.c1l_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.d1l_1) | 0;
  result = imul(result, 31) + hashCode(this.e1l_1) | 0;
  return result;
};
protoOf(LifecycleCallbackMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof LifecycleCallbackMetadata))
    return false;
  if (!this.b1l_1.equals(other.b1l_1))
    return false;
  if (!(this.c1l_1 === other.c1l_1))
    return false;
  if (!(this.d1l_1 === other.d1l_1))
    return false;
  if (!equals(this.e1l_1, other.e1l_1))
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
  this.k1r_1 = [null, null, null, null, null, tmp_0, null, null, null, null, null, lazy(tmp_1, AssistedTargetMetadata$Companion$AssistedTargetMetadata$Companion$$childSerializers$_anonymous__ipit7y_0), null];
}
function AssistedTargetMetadata$$serializer() {
  AssistedTargetMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.AssistedTargetMetadata', this, 13);
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('bindingKind', false);
  tmp0_serialDesc.ct('scope', true);
  tmp0_serialDesc.ct('isScoped', true);
  tmp0_serialDesc.ct('nameHint', false);
  tmp0_serialDesc.ct('dependencies', false);
  tmp0_serialDesc.ct('origin', true);
  tmp0_serialDesc.ct('declaration', true);
  tmp0_serialDesc.ct('multibinding', true);
  tmp0_serialDesc.ct('optionalWrapper', true);
  tmp0_serialDesc.ct('isSynthetic', true);
  tmp0_serialDesc.ct('assistedParameters', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.l1r_1 = tmp0_serialDesc;
}
protoOf(AssistedTargetMetadata$$serializer).m1r = function (encoder, value) {
  var tmp0_desc = this.l1r_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = AssistedTargetMetadata$Companion$getInstance().k1r_1;
  tmp1_output.zm(tmp0_desc, 0, value.n1r_1);
  tmp1_output.zm(tmp0_desc, 1, value.o1r_1);
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.p1r_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, StringSerializer$getInstance(), value.p1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.q1r_1 === false)) {
    tmp1_output.rm(tmp0_desc, 3, value.q1r_1);
  }
  tmp1_output.zm(tmp0_desc, 4, value.r1r_1);
  tmp1_output.bn(tmp0_desc, 5, tmp2_cached[5].d2(), value.s1r_1);
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.t1r_1 == null)) {
    tmp1_output.dn(tmp0_desc, 6, StringSerializer$getInstance(), value.t1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !(value.u1r_1 == null)) {
    tmp1_output.dn(tmp0_desc, 7, StringSerializer$getInstance(), value.u1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 8) ? true : !(value.v1r_1 == null)) {
    tmp1_output.dn(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), value.v1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 9) ? true : !(value.w1r_1 == null)) {
    tmp1_output.dn(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), value.w1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 10) ? true : !(value.x1r_1 === false)) {
    tmp1_output.rm(tmp0_desc, 10, value.x1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 11) ? true : !equals(value.y1r_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 11, tmp2_cached[11].d2(), value.y1r_1);
  }
  if (tmp1_output.hn(tmp0_desc, 12) ? true : !(value.z1r_1 === value.n1r_1)) {
    tmp1_output.zm(tmp0_desc, 12, value.z1r_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(AssistedTargetMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.m1r(encoder, tmp instanceof AssistedTargetMetadata ? tmp : THROW_CCE());
};
protoOf(AssistedTargetMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.l1r_1;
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
  var tmp17_input = decoder.kl(tmp0_desc);
  var tmp18_cached = AssistedTargetMetadata$Companion$getInstance().k1r_1;
  if (tmp17_input.am()) {
    tmp4_local0 = tmp17_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp17_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp17_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp17_input.ml(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp17_input.ul(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp17_input.wl(tmp0_desc, 5, tmp18_cached[5].d2(), tmp9_local5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp17_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp17_input.yl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp17_input.yl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp17_input.yl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
    tmp14_local10 = tmp17_input.ml(tmp0_desc, 10);
    tmp3_bitMask0 = tmp3_bitMask0 | 1024;
    tmp15_local11 = tmp17_input.wl(tmp0_desc, 11, tmp18_cached[11].d2(), tmp15_local11);
    tmp3_bitMask0 = tmp3_bitMask0 | 2048;
    tmp16_local12 = tmp17_input.ul(tmp0_desc, 12);
    tmp3_bitMask0 = tmp3_bitMask0 | 4096;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp17_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp17_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp17_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp17_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp17_input.ml(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp17_input.ul(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp17_input.wl(tmp0_desc, 5, tmp18_cached[5].d2(), tmp9_local5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp17_input.yl(tmp0_desc, 6, StringSerializer$getInstance(), tmp10_local6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp17_input.yl(tmp0_desc, 7, StringSerializer$getInstance(), tmp11_local7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp17_input.yl(tmp0_desc, 8, MultibindingMetadata$$serializer$getInstance(), tmp12_local8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp17_input.yl(tmp0_desc, 9, OptionalWrapperMetadata$$serializer$getInstance(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        case 10:
          tmp14_local10 = tmp17_input.ml(tmp0_desc, 10);
          tmp3_bitMask0 = tmp3_bitMask0 | 1024;
          break;
        case 11:
          tmp15_local11 = tmp17_input.wl(tmp0_desc, 11, tmp18_cached[11].d2(), tmp15_local11);
          tmp3_bitMask0 = tmp3_bitMask0 | 2048;
          break;
        case 12:
          tmp16_local12 = tmp17_input.ul(tmp0_desc, 12);
          tmp3_bitMask0 = tmp3_bitMask0 | 4096;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp17_input.ll(tmp0_desc);
  return AssistedTargetMetadata$AssistedTargetMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, tmp14_local10, tmp15_local11, tmp16_local12, null);
};
protoOf(AssistedTargetMetadata$$serializer).ii = function () {
  return this.l1r_1;
};
protoOf(AssistedTargetMetadata$$serializer).rt = function () {
  var tmp0_cached = AssistedTargetMetadata$Companion$getInstance().k1r_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance(), tmp0_cached[5].d2(), get_nullable(StringSerializer$getInstance()), get_nullable(StringSerializer$getInstance()), get_nullable(MultibindingMetadata$$serializer$getInstance()), get_nullable(OptionalWrapperMetadata$$serializer$getInstance()), BooleanSerializer$getInstance(), tmp0_cached[11].d2(), StringSerializer$getInstance()];
};
function AssistedTargetMetadata$AssistedTargetMetadata_init_$Init$(seen0, key, bindingKind, scope, isScoped, nameHint, dependencies, origin, declaration, multibinding, optionalWrapper, isSynthetic, assistedParameters, renderedKey, serializationConstructorMarker, $this) {
  AssistedTargetMetadata$static_init();
  if (!(51 === (51 & seen0))) {
    throwMissingFieldException(seen0, 51, AssistedTargetMetadata$$serializer$getInstance().l1r_1);
  }
  $this.n1r_1 = key;
  $this.o1r_1 = bindingKind;
  if (0 === (seen0 & 4))
    $this.p1r_1 = null;
  else
    $this.p1r_1 = scope;
  if (0 === (seen0 & 8))
    $this.q1r_1 = false;
  else
    $this.q1r_1 = isScoped;
  $this.r1r_1 = nameHint;
  $this.s1r_1 = dependencies;
  if (0 === (seen0 & 64))
    $this.t1r_1 = null;
  else
    $this.t1r_1 = origin;
  if (0 === (seen0 & 128))
    $this.u1r_1 = null;
  else
    $this.u1r_1 = declaration;
  if (0 === (seen0 & 256))
    $this.v1r_1 = null;
  else
    $this.v1r_1 = multibinding;
  if (0 === (seen0 & 512))
    $this.w1r_1 = null;
  else
    $this.w1r_1 = optionalWrapper;
  if (0 === (seen0 & 1024))
    $this.x1r_1 = false;
  else
    $this.x1r_1 = isSynthetic;
  if (0 === (seen0 & 2048))
    $this.y1r_1 = emptyList();
  else
    $this.y1r_1 = assistedParameters;
  if (0 === (seen0 & 4096))
    $this.z1r_1 = $this.n1r_1;
  else
    $this.z1r_1 = renderedKey;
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
  this.n1r_1 = key;
  this.o1r_1 = bindingKind;
  this.p1r_1 = scope;
  this.q1r_1 = isScoped;
  this.r1r_1 = nameHint;
  this.s1r_1 = dependencies;
  this.t1r_1 = origin;
  this.u1r_1 = declaration;
  this.v1r_1 = multibinding;
  this.w1r_1 = optionalWrapper;
  this.x1r_1 = isSynthetic;
  this.y1r_1 = assistedParameters;
  this.z1r_1 = renderedKey;
}
protoOf(AssistedTargetMetadata).toString = function () {
  return 'AssistedTargetMetadata(' + 'key=' + this.n1r_1 + ', ' + 'bindingKind=' + this.o1r_1 + ', ' + 'scope=' + this.p1r_1 + ', ' + 'isScoped=' + this.q1r_1 + ', ' + 'nameHint=' + this.r1r_1 + ', ' + 'dependencies=' + toString(this.s1r_1) + ', ' + 'origin=' + this.t1r_1 + ', ' + 'declaration=' + this.u1r_1 + ', ' + 'multibinding=' + toString_0(this.v1r_1) + ', ' + 'optionalWrapper=' + toString_0(this.w1r_1) + ', ' + 'isSynthetic=' + this.x1r_1 + ', ' + 'assistedParameters=' + toString(this.y1r_1) + ', ' + 'renderedKey=' + this.z1r_1 + ')';
};
protoOf(AssistedTargetMetadata).hashCode = function () {
  var result = getStringHashCode(this.n1r_1);
  result = imul(result, 31) + getStringHashCode(this.o1r_1) | 0;
  result = imul(result, 31) + (this.p1r_1 == null ? 0 : getStringHashCode(this.p1r_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.q1r_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.r1r_1) | 0;
  result = imul(result, 31) + hashCode(this.s1r_1) | 0;
  result = imul(result, 31) + (this.t1r_1 == null ? 0 : getStringHashCode(this.t1r_1)) | 0;
  result = imul(result, 31) + (this.u1r_1 == null ? 0 : getStringHashCode(this.u1r_1)) | 0;
  result = imul(result, 31) + (this.v1r_1 == null ? 0 : this.v1r_1.hashCode()) | 0;
  result = imul(result, 31) + (this.w1r_1 == null ? 0 : this.w1r_1.hashCode()) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.x1r_1) | 0;
  result = imul(result, 31) + hashCode(this.y1r_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.z1r_1) | 0;
  return result;
};
protoOf(AssistedTargetMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AssistedTargetMetadata))
    return false;
  if (!(this.n1r_1 === other.n1r_1))
    return false;
  if (!(this.o1r_1 === other.o1r_1))
    return false;
  if (!(this.p1r_1 == other.p1r_1))
    return false;
  if (!(this.q1r_1 === other.q1r_1))
    return false;
  if (!(this.r1r_1 === other.r1r_1))
    return false;
  if (!equals(this.s1r_1, other.s1r_1))
    return false;
  if (!(this.t1r_1 == other.t1r_1))
    return false;
  if (!(this.u1r_1 == other.u1r_1))
    return false;
  if (!equals(this.v1r_1, other.v1r_1))
    return false;
  if (!equals(this.w1r_1, other.w1r_1))
    return false;
  if (!(this.x1r_1 === other.x1r_1))
    return false;
  if (!equals(this.y1r_1, other.y1r_1))
    return false;
  if (!(this.z1r_1 === other.z1r_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('name', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.a1s_1 = tmp0_serialDesc;
}
protoOf(InjectorMetadata$$serializer).b1s = function (encoder, value) {
  var tmp0_desc = this.a1s_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.c1s_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.d1s_1 == null)) {
    tmp1_output.dn(tmp0_desc, 1, StringSerializer$getInstance(), value.d1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.e1s_1 === value.c1s_1)) {
    tmp1_output.zm(tmp0_desc, 2, value.e1s_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(InjectorMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.b1s(encoder, tmp instanceof InjectorMetadata ? tmp : THROW_CCE());
};
protoOf(InjectorMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.a1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.yl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.ul(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.yl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.ul(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return InjectorMetadata$InjectorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(InjectorMetadata$$serializer).ii = function () {
  return this.a1s_1;
};
protoOf(InjectorMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), StringSerializer$getInstance()];
};
function InjectorMetadata$InjectorMetadata_init_$Init$(seen0, key, name, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, InjectorMetadata$$serializer$getInstance().a1s_1);
  }
  $this.c1s_1 = key;
  if (0 === (seen0 & 2))
    $this.d1s_1 = null;
  else
    $this.d1s_1 = name;
  if (0 === (seen0 & 4))
    $this.e1s_1 = $this.c1s_1;
  else
    $this.e1s_1 = renderedKey;
  return $this;
}
function InjectorMetadata$InjectorMetadata_init_$Create$(seen0, key, name, renderedKey, serializationConstructorMarker) {
  return InjectorMetadata$InjectorMetadata_init_$Init$(seen0, key, name, renderedKey, serializationConstructorMarker, objectCreate(protoOf(InjectorMetadata)));
}
function InjectorMetadata() {
}
protoOf(InjectorMetadata).toString = function () {
  return 'InjectorMetadata(' + 'key=' + this.c1s_1 + ', ' + 'name=' + this.d1s_1 + ', ' + 'renderedKey=' + this.e1s_1 + ')';
};
protoOf(InjectorMetadata).hashCode = function () {
  var result = getStringHashCode(this.c1s_1);
  result = imul(result, 31) + (this.d1s_1 == null ? 0 : getStringHashCode(this.d1s_1)) | 0;
  result = imul(result, 31) + getStringHashCode(this.e1s_1) | 0;
  return result;
};
protoOf(InjectorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof InjectorMetadata))
    return false;
  if (!(this.c1s_1 === other.c1s_1))
    return false;
  if (!(this.d1s_1 == other.d1s_1))
    return false;
  if (!(this.e1s_1 === other.e1s_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('name', true);
  tmp0_serialDesc.ct('isProperty', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.f1s_1 = tmp0_serialDesc;
}
protoOf(ExtensionAccessorMetadata$$serializer).g1s = function (encoder, value) {
  var tmp0_desc = this.f1s_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.h1s_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.i1s_1 == null)) {
    tmp1_output.dn(tmp0_desc, 1, StringSerializer$getInstance(), value.i1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.j1s_1 === false)) {
    tmp1_output.rm(tmp0_desc, 2, value.j1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.k1s_1 === value.h1s_1)) {
    tmp1_output.zm(tmp0_desc, 3, value.k1s_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(ExtensionAccessorMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.g1s(encoder, tmp instanceof ExtensionAccessorMetadata ? tmp : THROW_CCE());
};
protoOf(ExtensionAccessorMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.f1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = false;
  var tmp7_local3 = null;
  var tmp8_input = decoder.kl(tmp0_desc);
  if (tmp8_input.am()) {
    tmp4_local0 = tmp8_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp8_input.yl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp8_input.ml(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp8_input.ul(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp8_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp8_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp8_input.yl(tmp0_desc, 1, StringSerializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp8_input.ml(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp8_input.ul(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp8_input.ll(tmp0_desc);
  return ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, null);
};
protoOf(ExtensionAccessorMetadata$$serializer).ii = function () {
  return this.f1s_1;
};
protoOf(ExtensionAccessorMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Init$(seen0, key, name, isProperty, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, ExtensionAccessorMetadata$$serializer$getInstance().f1s_1);
  }
  $this.h1s_1 = key;
  if (0 === (seen0 & 2))
    $this.i1s_1 = null;
  else
    $this.i1s_1 = name;
  if (0 === (seen0 & 4))
    $this.j1s_1 = false;
  else
    $this.j1s_1 = isProperty;
  if (0 === (seen0 & 8))
    $this.k1s_1 = $this.h1s_1;
  else
    $this.k1s_1 = renderedKey;
  return $this;
}
function ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Create$(seen0, key, name, isProperty, renderedKey, serializationConstructorMarker) {
  return ExtensionAccessorMetadata$ExtensionAccessorMetadata_init_$Init$(seen0, key, name, isProperty, renderedKey, serializationConstructorMarker, objectCreate(protoOf(ExtensionAccessorMetadata)));
}
function ExtensionAccessorMetadata() {
}
protoOf(ExtensionAccessorMetadata).toString = function () {
  return 'ExtensionAccessorMetadata(' + 'key=' + this.h1s_1 + ', ' + 'name=' + this.i1s_1 + ', ' + 'isProperty=' + this.j1s_1 + ', ' + 'renderedKey=' + this.k1s_1 + ')';
};
protoOf(ExtensionAccessorMetadata).hashCode = function () {
  var result = getStringHashCode(this.h1s_1);
  result = imul(result, 31) + (this.i1s_1 == null ? 0 : getStringHashCode(this.i1s_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.j1s_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.k1s_1) | 0;
  return result;
};
protoOf(ExtensionAccessorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof ExtensionAccessorMetadata))
    return false;
  if (!(this.h1s_1 === other.h1s_1))
    return false;
  if (!(this.i1s_1 == other.i1s_1))
    return false;
  if (!(this.j1s_1 === other.j1s_1))
    return false;
  if (!(this.k1s_1 === other.k1s_1))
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
  this.l1s_1 = [tmp_0, tmp_2, lazy(tmp_3, ExtensionsMetadata$Companion$ExtensionsMetadata$Companion$$childSerializers$_anonymous__7m08s2_1)];
}
function ExtensionsMetadata$$serializer() {
  ExtensionsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.ExtensionsMetadata', this, 3);
  tmp0_serialDesc.ct('accessors', true);
  tmp0_serialDesc.ct('factoryAccessors', true);
  tmp0_serialDesc.ct('factoriesImplemented', true);
  this.m1s_1 = tmp0_serialDesc;
}
protoOf(ExtensionsMetadata$$serializer).n1s = function (encoder, value) {
  var tmp0_desc = this.m1s_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = ExtensionsMetadata$Companion$getInstance().l1s_1;
  if (tmp1_output.hn(tmp0_desc, 0) ? true : !equals(value.o1s_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 0, tmp2_cached[0].d2(), value.o1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !equals(value.p1s_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 1, tmp2_cached[1].d2(), value.p1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !equals(value.q1s_1, emptyList())) {
    tmp1_output.bn(tmp0_desc, 2, tmp2_cached[2].d2(), value.q1s_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(ExtensionsMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.n1s(encoder, tmp instanceof ExtensionsMetadata ? tmp : THROW_CCE());
};
protoOf(ExtensionsMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.m1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_local2 = null;
  var tmp7_input = decoder.kl(tmp0_desc);
  var tmp8_cached = ExtensionsMetadata$Companion$getInstance().l1s_1;
  if (tmp7_input.am()) {
    tmp4_local0 = tmp7_input.wl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp7_input.wl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp7_input.wl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp7_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp7_input.wl(tmp0_desc, 0, tmp8_cached[0].d2(), tmp4_local0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp7_input.wl(tmp0_desc, 1, tmp8_cached[1].d2(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp7_input.wl(tmp0_desc, 2, tmp8_cached[2].d2(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp7_input.ll(tmp0_desc);
  return ExtensionsMetadata$ExtensionsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, null);
};
protoOf(ExtensionsMetadata$$serializer).ii = function () {
  return this.m1s_1;
};
protoOf(ExtensionsMetadata$$serializer).rt = function () {
  var tmp0_cached = ExtensionsMetadata$Companion$getInstance().l1s_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [tmp0_cached[0].d2(), tmp0_cached[1].d2(), tmp0_cached[2].d2()];
};
function ExtensionsMetadata$ExtensionsMetadata_init_$Init$(seen0, accessors, factoryAccessors, factoriesImplemented, serializationConstructorMarker, $this) {
  ExtensionsMetadata$static_init();
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, ExtensionsMetadata$$serializer$getInstance().m1s_1);
  }
  if (0 === (seen0 & 1))
    $this.o1s_1 = emptyList();
  else
    $this.o1s_1 = accessors;
  if (0 === (seen0 & 2))
    $this.p1s_1 = emptyList();
  else
    $this.p1s_1 = factoryAccessors;
  if (0 === (seen0 & 4))
    $this.q1s_1 = emptyList();
  else
    $this.q1s_1 = factoriesImplemented;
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
  this.o1s_1 = accessors;
  this.p1s_1 = factoryAccessors;
  this.q1s_1 = factoriesImplemented;
}
protoOf(ExtensionsMetadata).toString = function () {
  return 'ExtensionsMetadata(' + 'accessors=' + toString(this.o1s_1) + ', ' + 'factoryAccessors=' + toString(this.p1s_1) + ', ' + 'factoriesImplemented=' + toString(this.q1s_1) + ')';
};
protoOf(ExtensionsMetadata).hashCode = function () {
  var result = hashCode(this.o1s_1);
  result = imul(result, 31) + hashCode(this.p1s_1) | 0;
  result = imul(result, 31) + hashCode(this.q1s_1) | 0;
  return result;
};
protoOf(ExtensionsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof ExtensionsMetadata))
    return false;
  if (!equals(this.o1s_1, other.o1s_1))
    return false;
  if (!equals(this.p1s_1, other.p1s_1))
    return false;
  if (!equals(this.q1s_1, other.q1s_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('isSAM', true);
  tmp0_serialDesc.ct('name', true);
  tmp0_serialDesc.ct('isProperty', true);
  tmp0_serialDesc.ct('renderedKey', true);
  this.r1s_1 = tmp0_serialDesc;
}
protoOf(ExtensionFactoryAccessorMetadata$$serializer).s1s = function (encoder, value) {
  var tmp0_desc = this.r1s_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.t1s_1);
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.u1s_1 === false)) {
    tmp1_output.rm(tmp0_desc, 1, value.u1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.v1s_1 == null)) {
    tmp1_output.dn(tmp0_desc, 2, StringSerializer$getInstance(), value.v1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.w1s_1 === false)) {
    tmp1_output.rm(tmp0_desc, 3, value.w1s_1);
  }
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.x1s_1 === value.t1s_1)) {
    tmp1_output.zm(tmp0_desc, 4, value.x1s_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.s1s(encoder, tmp instanceof ExtensionFactoryAccessorMetadata ? tmp : THROW_CCE());
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.r1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = false;
  var tmp6_local2 = null;
  var tmp7_local3 = false;
  var tmp8_local4 = null;
  var tmp9_input = decoder.kl(tmp0_desc);
  if (tmp9_input.am()) {
    tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp9_input.ml(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp9_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp9_input.ml(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp9_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp9_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp9_input.ml(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp9_input.yl(tmp0_desc, 2, StringSerializer$getInstance(), tmp6_local2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp9_input.ml(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp9_input.ul(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp9_input.ll(tmp0_desc);
  return ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, null);
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).ii = function () {
  return this.r1s_1;
};
protoOf(ExtensionFactoryAccessorMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), BooleanSerializer$getInstance(), get_nullable(StringSerializer$getInstance()), BooleanSerializer$getInstance(), StringSerializer$getInstance()];
};
function ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Init$(seen0, key, isSAM, name, isProperty, renderedKey, serializationConstructorMarker, $this) {
  if (!(1 === (1 & seen0))) {
    throwMissingFieldException(seen0, 1, ExtensionFactoryAccessorMetadata$$serializer$getInstance().r1s_1);
  }
  $this.t1s_1 = key;
  if (0 === (seen0 & 2))
    $this.u1s_1 = false;
  else
    $this.u1s_1 = isSAM;
  if (0 === (seen0 & 4))
    $this.v1s_1 = null;
  else
    $this.v1s_1 = name;
  if (0 === (seen0 & 8))
    $this.w1s_1 = false;
  else
    $this.w1s_1 = isProperty;
  if (0 === (seen0 & 16))
    $this.x1s_1 = $this.t1s_1;
  else
    $this.x1s_1 = renderedKey;
  return $this;
}
function ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Create$(seen0, key, isSAM, name, isProperty, renderedKey, serializationConstructorMarker) {
  return ExtensionFactoryAccessorMetadata$ExtensionFactoryAccessorMetadata_init_$Init$(seen0, key, isSAM, name, isProperty, renderedKey, serializationConstructorMarker, objectCreate(protoOf(ExtensionFactoryAccessorMetadata)));
}
function ExtensionFactoryAccessorMetadata() {
}
protoOf(ExtensionFactoryAccessorMetadata).toString = function () {
  return 'ExtensionFactoryAccessorMetadata(' + 'key=' + this.t1s_1 + ', ' + 'isSAM=' + this.u1s_1 + ', ' + 'name=' + this.v1s_1 + ', ' + 'isProperty=' + this.w1s_1 + ', ' + 'renderedKey=' + this.x1s_1 + ')';
};
protoOf(ExtensionFactoryAccessorMetadata).hashCode = function () {
  var result = getStringHashCode(this.t1s_1);
  result = imul(result, 31) + getBooleanHashCode(this.u1s_1) | 0;
  result = imul(result, 31) + (this.v1s_1 == null ? 0 : getStringHashCode(this.v1s_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.w1s_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.x1s_1) | 0;
  return result;
};
protoOf(ExtensionFactoryAccessorMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof ExtensionFactoryAccessorMetadata))
    return false;
  if (!(this.t1s_1 === other.t1s_1))
    return false;
  if (!(this.u1s_1 === other.u1s_1))
    return false;
  if (!(this.v1s_1 == other.v1s_1))
    return false;
  if (!(this.w1s_1 === other.w1s_1))
    return false;
  if (!(this.x1s_1 === other.x1s_1))
    return false;
  return true;
};
var LifecyclePhase$Companion$instance;
function LifecyclePhase$Companion$getInstance() {
  LifecyclePhase$static_init();
  return LifecyclePhase$Companion$instance;
}
function LifecyclePhase$Companion$_get_$cachedSerializer__co6fm6($this) {
  return $this.g1r_1.d2();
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
  this.g1r_1 = lazy(tmp, LifecyclePhase$Companion$LifecyclePhase$Companion$_anonymous__53meur);
}
protoOf(LifecyclePhase$Companion).z15 = function () {
  return LifecyclePhase$Companion$_get_$cachedSerializer__co6fm6(this);
};
protoOf(LifecyclePhase$Companion).cu = function (typeParamsSerializers) {
  return this.z15();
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
  tmp0_serialDesc.ct('name', false);
  tmp0_serialDesc.ct('request', false);
  this.y1s_1 = tmp0_serialDesc;
}
protoOf(LifecycleParameterMetadata$$serializer).z1s = function (encoder, value) {
  var tmp0_desc = this.y1s_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.f1l_1);
  tmp1_output.bn(tmp0_desc, 1, DependencyMetadata$$serializer$getInstance(), value.g1l_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(LifecycleParameterMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.z1s(encoder, tmp instanceof LifecycleParameterMetadata ? tmp : THROW_CCE());
};
protoOf(LifecycleParameterMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.y1s_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, DependencyMetadata$$serializer$getInstance(), tmp5_local1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.wl(tmp0_desc, 1, DependencyMetadata$$serializer$getInstance(), tmp5_local1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(LifecycleParameterMetadata$$serializer).ii = function () {
  return this.y1s_1;
};
protoOf(LifecycleParameterMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), DependencyMetadata$$serializer$getInstance()];
};
function LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Init$(seen0, name, request, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, LifecycleParameterMetadata$$serializer$getInstance().y1s_1);
  }
  $this.f1l_1 = name;
  $this.g1l_1 = request;
  return $this;
}
function LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Create$(seen0, name, request, serializationConstructorMarker) {
  return LifecycleParameterMetadata$LifecycleParameterMetadata_init_$Init$(seen0, name, request, serializationConstructorMarker, objectCreate(protoOf(LifecycleParameterMetadata)));
}
function LifecycleParameterMetadata(name, request) {
  this.f1l_1 = name;
  this.g1l_1 = request;
}
protoOf(LifecycleParameterMetadata).toString = function () {
  return 'LifecycleParameterMetadata(' + 'name=' + this.f1l_1 + ', ' + 'request=' + this.g1l_1.toString() + ')';
};
protoOf(LifecycleParameterMetadata).hashCode = function () {
  var result = getStringHashCode(this.f1l_1);
  result = imul(result, 31) + this.g1l_1.hashCode() | 0;
  return result;
};
protoOf(LifecycleParameterMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof LifecycleParameterMetadata))
    return false;
  if (!(this.f1l_1 === other.f1l_1))
    return false;
  if (!this.g1l_1.equals(other.g1l_1))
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
  tmp0_serialDesc.ct('key', false);
  tmp0_serialDesc.ct('name', false);
  this.a1t_1 = tmp0_serialDesc;
}
protoOf(AssistedParameterMetadata$$serializer).b1t = function (encoder, value) {
  var tmp0_desc = this.a1t_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  tmp1_output.zm(tmp0_desc, 0, value.c1t_1);
  tmp1_output.zm(tmp0_desc, 1, value.d1t_1);
  tmp1_output.ll(tmp0_desc);
};
protoOf(AssistedParameterMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.b1t(encoder, tmp instanceof AssistedParameterMetadata ? tmp : THROW_CCE());
};
protoOf(AssistedParameterMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.a1t_1;
  var tmp1_flag = true;
  var tmp2_index = 0;
  var tmp3_bitMask0 = 0;
  var tmp4_local0 = null;
  var tmp5_local1 = null;
  var tmp6_input = decoder.kl(tmp0_desc);
  if (tmp6_input.am()) {
    tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp6_input.ul(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp6_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp6_input.ul(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp6_input.ul(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp6_input.ll(tmp0_desc);
  return AssistedParameterMetadata$AssistedParameterMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, null);
};
protoOf(AssistedParameterMetadata$$serializer).ii = function () {
  return this.a1t_1;
};
protoOf(AssistedParameterMetadata$$serializer).rt = function () {
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [StringSerializer$getInstance(), StringSerializer$getInstance()];
};
function AssistedParameterMetadata$AssistedParameterMetadata_init_$Init$(seen0, key, name, serializationConstructorMarker, $this) {
  if (!(3 === (3 & seen0))) {
    throwMissingFieldException(seen0, 3, AssistedParameterMetadata$$serializer$getInstance().a1t_1);
  }
  $this.c1t_1 = key;
  $this.d1t_1 = name;
  return $this;
}
function AssistedParameterMetadata$AssistedParameterMetadata_init_$Create$(seen0, key, name, serializationConstructorMarker) {
  return AssistedParameterMetadata$AssistedParameterMetadata_init_$Init$(seen0, key, name, serializationConstructorMarker, objectCreate(protoOf(AssistedParameterMetadata)));
}
function AssistedParameterMetadata() {
}
protoOf(AssistedParameterMetadata).toString = function () {
  return 'AssistedParameterMetadata(' + 'key=' + this.c1t_1 + ', ' + 'name=' + this.d1t_1 + ')';
};
protoOf(AssistedParameterMetadata).hashCode = function () {
  var result = getStringHashCode(this.c1t_1);
  result = imul(result, 31) + getStringHashCode(this.d1t_1) | 0;
  return result;
};
protoOf(AssistedParameterMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof AssistedParameterMetadata))
    return false;
  if (!(this.c1t_1 === other.c1t_1))
    return false;
  if (!(this.d1t_1 === other.d1t_1))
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
  this.e1t_1 = [null, null, null, null, null, null, null, null, null, lazy(tmp, GraphOptimizationStatsMetadata$Companion$GraphOptimizationStatsMetadata$Companion$$childSerializers$_anonymous__hbnd3i)];
}
function GraphOptimizationStatsMetadata$$serializer() {
  GraphOptimizationStatsMetadata$$serializer$instance = this;
  var tmp0_serialDesc = new PluginGeneratedSerialDescriptor('dev.zacsweers.metro.gradle.analysis.GraphOptimizationStatsMetadata', this, 10);
  tmp0_serialDesc.ct('bindingsPrunedByShrinking', true);
  tmp0_serialDesc.ct('classConstructorDirectInvocations', true);
  tmp0_serialDesc.ct('classConstructorNewInstanceCalls', true);
  tmp0_serialDesc.ct('providerDirectInvocations', true);
  tmp0_serialDesc.ct('providerNewInstanceCalls', true);
  tmp0_serialDesc.ct('shardsGenerated', true);
  tmp0_serialDesc.ct('shardedSupertypes', true);
  tmp0_serialDesc.ct('shardedInitFunctions', true);
  tmp0_serialDesc.ct('providerInlines', true);
  tmp0_serialDesc.ct('providerInlineFallbacks', true);
  this.f1t_1 = tmp0_serialDesc;
}
protoOf(GraphOptimizationStatsMetadata$$serializer).g1t = function (encoder, value) {
  var tmp0_desc = this.f1t_1;
  var tmp1_output = encoder.kl(tmp0_desc);
  var tmp2_cached = GraphOptimizationStatsMetadata$Companion$getInstance().e1t_1;
  if (tmp1_output.hn(tmp0_desc, 0) ? true : !(value.h1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 0, value.h1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 1) ? true : !(value.i1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 1, value.i1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 2) ? true : !(value.j1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 2, value.j1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 3) ? true : !(value.k1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 3, value.k1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 4) ? true : !(value.l1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 4, value.l1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 5) ? true : !(value.m1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 5, value.m1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 6) ? true : !(value.n1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 6, value.n1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 7) ? true : !(value.o1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 7, value.o1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 8) ? true : !(value.p1t_1 === 0)) {
    tmp1_output.um(tmp0_desc, 8, value.p1t_1);
  }
  if (tmp1_output.hn(tmp0_desc, 9) ? true : !equals(value.q1t_1, emptyMap())) {
    tmp1_output.bn(tmp0_desc, 9, tmp2_cached[9].d2(), value.q1t_1);
  }
  tmp1_output.ll(tmp0_desc);
};
protoOf(GraphOptimizationStatsMetadata$$serializer).ji = function (encoder, value) {
  var tmp = ensureNotNull(value);
  return this.g1t(encoder, tmp instanceof GraphOptimizationStatsMetadata ? tmp : THROW_CCE());
};
protoOf(GraphOptimizationStatsMetadata$$serializer).ki = function (decoder) {
  var tmp0_desc = this.f1t_1;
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
  var tmp14_input = decoder.kl(tmp0_desc);
  var tmp15_cached = GraphOptimizationStatsMetadata$Companion$getInstance().e1t_1;
  if (tmp14_input.am()) {
    tmp4_local0 = tmp14_input.pl(tmp0_desc, 0);
    tmp3_bitMask0 = tmp3_bitMask0 | 1;
    tmp5_local1 = tmp14_input.pl(tmp0_desc, 1);
    tmp3_bitMask0 = tmp3_bitMask0 | 2;
    tmp6_local2 = tmp14_input.pl(tmp0_desc, 2);
    tmp3_bitMask0 = tmp3_bitMask0 | 4;
    tmp7_local3 = tmp14_input.pl(tmp0_desc, 3);
    tmp3_bitMask0 = tmp3_bitMask0 | 8;
    tmp8_local4 = tmp14_input.pl(tmp0_desc, 4);
    tmp3_bitMask0 = tmp3_bitMask0 | 16;
    tmp9_local5 = tmp14_input.pl(tmp0_desc, 5);
    tmp3_bitMask0 = tmp3_bitMask0 | 32;
    tmp10_local6 = tmp14_input.pl(tmp0_desc, 6);
    tmp3_bitMask0 = tmp3_bitMask0 | 64;
    tmp11_local7 = tmp14_input.pl(tmp0_desc, 7);
    tmp3_bitMask0 = tmp3_bitMask0 | 128;
    tmp12_local8 = tmp14_input.pl(tmp0_desc, 8);
    tmp3_bitMask0 = tmp3_bitMask0 | 256;
    tmp13_local9 = tmp14_input.wl(tmp0_desc, 9, tmp15_cached[9].d2(), tmp13_local9);
    tmp3_bitMask0 = tmp3_bitMask0 | 512;
  } else
    while (tmp1_flag) {
      tmp2_index = tmp14_input.bm(tmp0_desc);
      switch (tmp2_index) {
        case -1:
          tmp1_flag = false;
          break;
        case 0:
          tmp4_local0 = tmp14_input.pl(tmp0_desc, 0);
          tmp3_bitMask0 = tmp3_bitMask0 | 1;
          break;
        case 1:
          tmp5_local1 = tmp14_input.pl(tmp0_desc, 1);
          tmp3_bitMask0 = tmp3_bitMask0 | 2;
          break;
        case 2:
          tmp6_local2 = tmp14_input.pl(tmp0_desc, 2);
          tmp3_bitMask0 = tmp3_bitMask0 | 4;
          break;
        case 3:
          tmp7_local3 = tmp14_input.pl(tmp0_desc, 3);
          tmp3_bitMask0 = tmp3_bitMask0 | 8;
          break;
        case 4:
          tmp8_local4 = tmp14_input.pl(tmp0_desc, 4);
          tmp3_bitMask0 = tmp3_bitMask0 | 16;
          break;
        case 5:
          tmp9_local5 = tmp14_input.pl(tmp0_desc, 5);
          tmp3_bitMask0 = tmp3_bitMask0 | 32;
          break;
        case 6:
          tmp10_local6 = tmp14_input.pl(tmp0_desc, 6);
          tmp3_bitMask0 = tmp3_bitMask0 | 64;
          break;
        case 7:
          tmp11_local7 = tmp14_input.pl(tmp0_desc, 7);
          tmp3_bitMask0 = tmp3_bitMask0 | 128;
          break;
        case 8:
          tmp12_local8 = tmp14_input.pl(tmp0_desc, 8);
          tmp3_bitMask0 = tmp3_bitMask0 | 256;
          break;
        case 9:
          tmp13_local9 = tmp14_input.wl(tmp0_desc, 9, tmp15_cached[9].d2(), tmp13_local9);
          tmp3_bitMask0 = tmp3_bitMask0 | 512;
          break;
        default:
          throw UnknownFieldException$UnknownFieldException_init_$Create$(tmp2_index);
      }
    }
  tmp14_input.ll(tmp0_desc);
  return GraphOptimizationStatsMetadata$GraphOptimizationStatsMetadata_init_$Create$(tmp3_bitMask0, tmp4_local0, tmp5_local1, tmp6_local2, tmp7_local3, tmp8_local4, tmp9_local5, tmp10_local6, tmp11_local7, tmp12_local8, tmp13_local9, null);
};
protoOf(GraphOptimizationStatsMetadata$$serializer).ii = function () {
  return this.f1t_1;
};
protoOf(GraphOptimizationStatsMetadata$$serializer).rt = function () {
  var tmp0_cached = GraphOptimizationStatsMetadata$Companion$getInstance().e1t_1;
  // Inline function 'kotlin.arrayOf' call
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return [IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), IntSerializer$getInstance(), tmp0_cached[9].d2()];
};
function GraphOptimizationStatsMetadata$GraphOptimizationStatsMetadata_init_$Init$(seen0, bindingsPrunedByShrinking, classConstructorDirectInvocations, classConstructorNewInstanceCalls, providerDirectInvocations, providerNewInstanceCalls, shardsGenerated, shardedSupertypes, shardedInitFunctions, providerInlines, providerInlineFallbacks, serializationConstructorMarker, $this) {
  GraphOptimizationStatsMetadata$static_init();
  if (!(0 === (0 & seen0))) {
    throwMissingFieldException(seen0, 0, GraphOptimizationStatsMetadata$$serializer$getInstance().f1t_1);
  }
  if (0 === (seen0 & 1))
    $this.h1t_1 = 0;
  else
    $this.h1t_1 = bindingsPrunedByShrinking;
  if (0 === (seen0 & 2))
    $this.i1t_1 = 0;
  else
    $this.i1t_1 = classConstructorDirectInvocations;
  if (0 === (seen0 & 4))
    $this.j1t_1 = 0;
  else
    $this.j1t_1 = classConstructorNewInstanceCalls;
  if (0 === (seen0 & 8))
    $this.k1t_1 = 0;
  else
    $this.k1t_1 = providerDirectInvocations;
  if (0 === (seen0 & 16))
    $this.l1t_1 = 0;
  else
    $this.l1t_1 = providerNewInstanceCalls;
  if (0 === (seen0 & 32))
    $this.m1t_1 = 0;
  else
    $this.m1t_1 = shardsGenerated;
  if (0 === (seen0 & 64))
    $this.n1t_1 = 0;
  else
    $this.n1t_1 = shardedSupertypes;
  if (0 === (seen0 & 128))
    $this.o1t_1 = 0;
  else
    $this.o1t_1 = shardedInitFunctions;
  if (0 === (seen0 & 256))
    $this.p1t_1 = 0;
  else
    $this.p1t_1 = providerInlines;
  if (0 === (seen0 & 512))
    $this.q1t_1 = emptyMap();
  else
    $this.q1t_1 = providerInlineFallbacks;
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
  this.h1t_1 = bindingsPrunedByShrinking;
  this.i1t_1 = classConstructorDirectInvocations;
  this.j1t_1 = classConstructorNewInstanceCalls;
  this.k1t_1 = providerDirectInvocations;
  this.l1t_1 = providerNewInstanceCalls;
  this.m1t_1 = shardsGenerated;
  this.n1t_1 = shardedSupertypes;
  this.o1t_1 = shardedInitFunctions;
  this.p1t_1 = providerInlines;
  this.q1t_1 = providerInlineFallbacks;
}
protoOf(GraphOptimizationStatsMetadata).toString = function () {
  return 'GraphOptimizationStatsMetadata(' + 'bindingsPrunedByShrinking=' + this.h1t_1 + ', ' + 'classConstructorDirectInvocations=' + this.i1t_1 + ', ' + 'classConstructorNewInstanceCalls=' + this.j1t_1 + ', ' + 'providerDirectInvocations=' + this.k1t_1 + ', ' + 'providerNewInstanceCalls=' + this.l1t_1 + ', ' + 'shardsGenerated=' + this.m1t_1 + ', ' + 'shardedSupertypes=' + this.n1t_1 + ', ' + 'shardedInitFunctions=' + this.o1t_1 + ', ' + 'providerInlines=' + this.p1t_1 + ', ' + 'providerInlineFallbacks=' + toString(this.q1t_1) + ')';
};
protoOf(GraphOptimizationStatsMetadata).hashCode = function () {
  var result = this.h1t_1;
  result = imul(result, 31) + this.i1t_1 | 0;
  result = imul(result, 31) + this.j1t_1 | 0;
  result = imul(result, 31) + this.k1t_1 | 0;
  result = imul(result, 31) + this.l1t_1 | 0;
  result = imul(result, 31) + this.m1t_1 | 0;
  result = imul(result, 31) + this.n1t_1 | 0;
  result = imul(result, 31) + this.o1t_1 | 0;
  result = imul(result, 31) + this.p1t_1 | 0;
  result = imul(result, 31) + hashCode(this.q1t_1) | 0;
  return result;
};
protoOf(GraphOptimizationStatsMetadata).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GraphOptimizationStatsMetadata))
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
  if (!(this.p1t_1 === other.p1t_1))
    return false;
  if (!equals(this.q1t_1, other.q1t_1))
    return false;
  return true;
};
//region block: post-declaration
protoOf(BindingExplanation$$serializer).st = typeParametersSerializers;
protoOf(BindingExplanationCandidate$$serializer).st = typeParametersSerializers;
protoOf(BindingExplanationRequest$$serializer).st = typeParametersSerializers;
protoOf(BindingExplanationContext$$serializer).st = typeParametersSerializers;
protoOf(BindingDeclaration$$serializer).st = typeParametersSerializers;
protoOf(BindingSourceLocation$$serializer).st = typeParametersSerializers;
protoOf(FullAnalysisReport$$serializer).st = typeParametersSerializers;
protoOf(GraphAnalysis$$serializer).st = typeParametersSerializers;
protoOf(FanScore$$serializer).st = typeParametersSerializers;
protoOf(FanAnalysisResult$$serializer).st = typeParametersSerializers;
protoOf(CentralityScore$$serializer).st = typeParametersSerializers;
protoOf(CentralityResult$$serializer).st = typeParametersSerializers;
protoOf(DominatorNode$$serializer).st = typeParametersSerializers;
protoOf(DominatorResult$$serializer).st = typeParametersSerializers;
protoOf(PathsToRootResult$$serializer).st = typeParametersSerializers;
protoOf(LongestPathResult$$serializer).st = typeParametersSerializers;
protoOf(GraphStatistics$$serializer).st = typeParametersSerializers;
protoOf(GraphMetadata$$serializer).st = typeParametersSerializers;
protoOf(GraphStatsMetadata$$serializer).st = typeParametersSerializers;
protoOf(BindingMetadata$$serializer).st = typeParametersSerializers;
protoOf(IncludedGraphMetadata$$serializer).st = typeParametersSerializers;
protoOf(GraphDependencyMetadata$$serializer).st = typeParametersSerializers;
protoOf(DependencyMetadata$$serializer).st = typeParametersSerializers;
protoOf(AccessorMetadata$$serializer).st = typeParametersSerializers;
protoOf(RootsMetadata$$serializer).st = typeParametersSerializers;
protoOf(DerivedFromMetadata$$serializer).st = typeParametersSerializers;
protoOf(MultibindingMetadata$$serializer).st = typeParametersSerializers;
protoOf(OptionalWrapperMetadata$$serializer).st = typeParametersSerializers;
protoOf(LifecycleCallbackMetadata$$serializer).st = typeParametersSerializers;
protoOf(AssistedTargetMetadata$$serializer).st = typeParametersSerializers;
protoOf(InjectorMetadata$$serializer).st = typeParametersSerializers;
protoOf(ExtensionAccessorMetadata$$serializer).st = typeParametersSerializers;
protoOf(ExtensionsMetadata$$serializer).st = typeParametersSerializers;
protoOf(ExtensionFactoryAccessorMetadata$$serializer).st = typeParametersSerializers;
protoOf(LifecycleParameterMetadata$$serializer).st = typeParametersSerializers;
protoOf(AssistedParameterMetadata$$serializer).st = typeParametersSerializers;
protoOf(GraphOptimizationStatsMetadata$$serializer).st = typeParametersSerializers;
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
