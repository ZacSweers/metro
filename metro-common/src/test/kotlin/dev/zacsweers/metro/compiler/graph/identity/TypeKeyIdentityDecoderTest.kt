// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.identity

import com.google.common.truth.Truth.assertThat
import kotlin.test.assertFailsWith
import org.junit.Test

class TypeKeyIdentityDecoderTest {
  @Test
  fun `a qualifier decodes into its parts`() {
    val key = TypeKeyIdentityDecoder.decodeKey("@Tags(\"main\",[\"a\",\"b\"]) kotlin/Int")

    assertThat(key.type).isEqualTo(TypeIdentity.Class("kotlin/Int"))
    assertThat(key.qualifier)
      .isEqualTo(
        AnnotationIdentity(
          "Tags",
          listOf(string("main"), AnnotationValueIdentity.Array(listOf(string("a"), string("b")))),
        ),
      )
  }

  @Test
  fun `class types round trip`() {
    assertRoundTrips(TypeIdentity.Class("Cache"))
    assertRoundTrips(TypeIdentity.Class("com/example/Outer.Inner.Leaf"))
    assertRoundTrips(TypeIdentity.Class("kotlin/String", nullability = Nullability.Nullable))
    assertRoundTrips(TypeIdentity.Class("a/B", nullability = Nullability.DefinitelyNotNull))
    assertRoundTrips(TypeIdentity.Class("a/\$Gen_1.\$Inner"))
  }

  @Test
  fun `type arguments with every projection round trip`() {
    val type =
      TypeIdentity.Class(
        "kotlin/collections/Map",
        listOf(
          projection(TypeIdentity.Class("kotlin/String"), ProjectionVariance.In),
          projection(
            TypeIdentity.Class(
              "kotlin/collections/List",
              listOf(TypeArgumentIdentity.Star),
              Nullability.Nullable,
            ),
            ProjectionVariance.Out,
          ),
        ),
      )

    assertRoundTrips(type)
    assertThat(type.encoded)
      .isEqualTo("kotlin/collections/Map<in kotlin/String,out kotlin/collections/List<*>?>")
  }

  @Test
  fun `classes named like variances stay classes`() {
    val type =
      TypeIdentity.Class(
        "test/Box",
        listOf(
          projection(TypeIdentity.Class("in")),
          projection(TypeIdentity.Class("out"), ProjectionVariance.In),
          projection(TypeIdentity.Class("inner/Type"), ProjectionVariance.Out),
        ),
      )

    assertRoundTrips(type)
  }

  @Test
  fun `type parameters round trip`() {
    assertRoundTrips(TypeIdentity.TypeParameter("test/Holder", 0, "T"))
    assertRoundTrips(
      TypeIdentity.TypeParameter("test/provide(kotlin/Int)", 2, "R", Nullability.Nullable),
    )
    assertRoundTrips(TypeIdentity.TypeParameter("a/B", 1, "T", Nullability.DefinitelyNotNull))
  }

  @Test
  fun `flexible types round trip and split at the range separator`() {
    val flexible =
      TypeIdentity.Flexible(
        TypeIdentity.Class("java/util/List.Entry"),
        TypeIdentity.Class("java/util/List.Entry", nullability = Nullability.Nullable),
      )
    val nested =
      TypeIdentity.Class(
        "kotlin/collections/List",
        listOf(projection(flexible, ProjectionVariance.Out)),
      )

    assertRoundTrips(flexible)
    assertRoundTrips(nested)
    assertRoundTrips(TypeIdentity.Flexible(flexible, TypeIdentity.TypeParameter("a/B", 0, "T")))
  }

  @Test
  fun `intersections round trip`() {
    assertRoundTrips(
      TypeIdentity.Intersection(listOf(TypeIdentity.Class("a/A"), TypeIdentity.Class("b/B"))),
    )
    assertRoundTrips(TypeIdentity.Intersection(emptyList()))
  }

  @Test
  fun `unresolved types keep quotes and backslashes`() {
    assertRoundTrips(TypeIdentity.Unresolved("Unresolved \"Foo\" at C:\\path, <T>"))
    assertRoundTrips(TypeIdentity.Unresolved(""))
  }

  @Test
  fun `escaped names round trip`() {
    assertRoundTrips(TypeIdentity.Class("test/Outer<A>"))
    assertRoundTrips(TypeIdentity.Class("test/With space,and:colon"))
    assertRoundTrips(TypeIdentity.Class("test/Back\\slash\"quote"))
    assertRoundTrips(TypeIdentity.Class("test/Café"))
    assertRoundTrips(TypeIdentity.Class("test/Emoji\uD83D\uDE00"))
    assertRoundTrips(TypeIdentity.TypeParameter("test/f(a:b)", 0, "T@1"))
  }

  @Test
  fun `every constant kind round trips`() {
    val values =
      listOf(
        AnnotationValueIdentity.Constant(ConstantKind.Null, "null"),
        AnnotationValueIdentity.Constant(ConstantKind.Boolean, "true"),
        AnnotationValueIdentity.Constant(ConstantKind.Char, "\""),
        AnnotationValueIdentity.Constant(ConstantKind.Byte, "-1"),
        AnnotationValueIdentity.Constant(ConstantKind.Short, "2"),
        AnnotationValueIdentity.Constant(ConstantKind.Int, "3"),
        AnnotationValueIdentity.Constant(ConstantKind.Long, "4"),
        AnnotationValueIdentity.Constant(ConstantKind.Float, "5.0"),
        AnnotationValueIdentity.Constant(ConstantKind.Double, "6.5E10"),
        AnnotationValueIdentity.Constant(ConstantKind.UByte, "7"),
        AnnotationValueIdentity.Constant(ConstantKind.UShort, "8"),
        AnnotationValueIdentity.Constant(ConstantKind.UInt, "9"),
        AnnotationValueIdentity.Constant(ConstantKind.ULong, "10"),
        string("plain"),
        string("with \"quotes\", commas) and \\ backslashes"),
        string(""),
        string("null"),
      )

    assertRoundTrips(key(AnnotationIdentity("test/Every", values)))
  }

  @Test
  fun `structured qualifier values round trip`() {
    val values =
      listOf(
        AnnotationValueIdentity.Absent,
        AnnotationValueIdentity.EnumEntry("test/Mode.Kind", "FAST_1"),
        AnnotationValueIdentity.ClassLiteral(TypeIdentity.Class("kotlin/String")),
        AnnotationValueIdentity.ClassLiteral(
          TypeIdentity.Class("kotlin/Array", listOf(projection(TypeIdentity.Class("kotlin/Int")))),
        ),
        AnnotationValueIdentity.Array(emptyList()),
        AnnotationValueIdentity.Array(
          listOf(
            AnnotationValueIdentity.Array(listOf(string("a"))),
            AnnotationValueIdentity.Absent,
          ),
        ),
        AnnotationValueIdentity.Nested(
          AnnotationIdentity("test/Inner", listOf(AnnotationValueIdentity.Absent)),
        ),
        AnnotationValueIdentity.Nested(AnnotationIdentity("test/Marker")),
        AnnotationValueIdentity.Unresolved("bad \"value\""),
      )

    assertRoundTrips(key(AnnotationIdentity("test/Structured", values)))
  }

  @Test
  fun `qualifiers without arguments round trip`() {
    assertRoundTrips(key(AnnotationIdentity("test/ForScope")))
    assertRoundTrips(
      TypeKeyIdentity(
        TypeIdentity.Class("kotlin/collections/Set", listOf(TypeArgumentIdentity.Star)),
        AnnotationIdentity("test/Named", listOf(string("a b"))),
      ),
    )
  }

  @Test
  fun `malformed input reports the position and the input`() {
    val cases =
      mapOf(
        "" to 0,
        "kotlin/List<" to 12,
        "kotlin/List<kotlin/String" to 25,
        "kotlin/String extra" to 13,
        "@test/Q(" to 8,
        "@test/Q(Bogus\"1\") kotlin/Int" to 8,
        "@test/Q(String\"1\") kotlin/Int" to 8,
        "@test/Q kotlin/Int " to 18,
        "@test/Q(\"open) kotlin/Int" to 25,
        "@test/Q(\"bad\\escape\") kotlin/Int" to 12,
        "test/Bad\\u00zz" to 8,
        "#test/Owner:x:T" to 12,
        "(a/A..)" to 6,
        "{a/A&}" to 5,
        "!error" to 6,
      )

    for ((input, position) in cases) {
      val error =
        assertFailsWith<TypeKeyIdentityDecodingException>(input) {
          TypeKeyIdentityDecoder.decodeKey(input)
        }
      assertThat(error.input).isEqualTo(input)
      assertThat(error.position).isEqualTo(position)
      assertThat(error.message).contains("position $position")
      assertThat(error.message).contains("'$input'")
    }
  }

  private fun assertRoundTrips(type: TypeIdentity) {
    assertRoundTrips(TypeKeyIdentity(type, qualifier = null))
    assertRoundTrips(TypeKeyIdentity(type, AnnotationIdentity("test/Q", listOf(string("q")))))
  }

  private fun assertRoundTrips(key: TypeKeyIdentity) {
    val decoded = TypeKeyIdentityDecoder.decodeKey(key.encoded)
    assertThat(decoded).isEqualTo(key)
    assertThat(decoded.encoded).isEqualTo(key.encoded)
  }

  private fun key(qualifier: AnnotationIdentity) =
    TypeKeyIdentity(TypeIdentity.Class("kotlin/String"), qualifier)

  private fun string(value: String) = AnnotationValueIdentity.Constant(ConstantKind.String, value)

  private fun projection(
    type: TypeIdentity,
    variance: ProjectionVariance = ProjectionVariance.Invariant,
  ) = TypeArgumentIdentity.Projection(variance, type)
}
