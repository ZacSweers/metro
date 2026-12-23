/*
 * Copyright (C) 2015 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.NameAllocator.Mode
import kotlin.test.Test

class NameAllocatorTest {
  @Test
  fun usage() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("foo", 1)).isEqualTo("foo")
    assertThat(nameAllocator.newName("bar", 2)).isEqualTo("bar")
    assertThat(nameAllocator[1]).isEqualTo("foo")
    assertThat(nameAllocator[2]).isEqualTo("bar")
  }

  @Test
  fun nameCollision() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("foo")).isEqualTo("foo")
    assertThat(nameAllocator.newName("foo")).isEqualTo("foo_")
    assertThat(nameAllocator.newName("foo")).isEqualTo("foo__")
  }

  @Test
  fun `name collision with count`() {
    val nameAllocator = NameAllocator(mode = Mode.COUNT)
    assertThat(nameAllocator.newName("foo")).isEqualTo("foo")
    assertThat(nameAllocator.newName("foo")).isEqualTo("foo2")
    assertThat(nameAllocator.newName("foo")).isEqualTo("foo3")
  }

  @Test
  fun `generated names keep Unicode and skip reserved suffixes`() {
    val names = NameAllocator(mode = Mode.COUNT)
    val provider = "provideCafé".asName()
    assertThat(names.newGeneratedName(provider)).isEqualTo(provider)
    assertThat(names.newGeneratedName("provideCafé2".asName()).asString()).isEqualTo("provideCafé2")
    assertThat(names.newGeneratedName(provider)).isEqualTo("provideCafé3".asName())
  }

  @Test
  fun nameCollisionWithTag() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("foo", 1)).isEqualTo("foo")
    assertThat(nameAllocator.newName("foo", 2)).isEqualTo("foo_")
    assertThat(nameAllocator.newName("foo", 3)).isEqualTo("foo__")
    assertThat(nameAllocator[1]).isEqualTo("foo")
    assertThat(nameAllocator[2]).isEqualTo("foo_")
    assertThat(nameAllocator[3]).isEqualTo("foo__")
  }

  @Test
  fun `name collision with tag and count`() {
    val nameAllocator = NameAllocator(mode = Mode.COUNT)
    // Ensure we go double-digit to test the length trimming
    repeat(10) { i ->
      val index = i + 1
      val expected = if (index == 1) "foo" else "foo$index"
      assertThat(nameAllocator.newName("foo", index)).isEqualTo(expected)
      assertThat(nameAllocator[index]).isEqualTo(expected)
    }
  }

  @Test
  fun `counted suffixes skip reservations made between allocations`() {
    val names = NameAllocator(mode = Mode.COUNT)
    names.reserveName("provider4")
    assertThat(names.newName("provider")).isEqualTo("provider")
    assertThat(names.newName("provider")).isEqualTo("provider2")

    names.reserveName("provider3")
    assertThat(names.newName("provider")).isEqualTo("provider5")
    assertThat(names.newName("provider2")).isEqualTo("provider22")
    assertThat(names.newName("provider")).isEqualTo("provider6")
  }

  @Test
  fun characterMappingSubstituteWithCount() {
    val nameAllocator = NameAllocator(mode = Mode.COUNT)
    assertThat(nameAllocator.newName("a-b", 1)).isEqualTo("a_b")
    assertThat(nameAllocator.newName("a-b", 2)).isEqualTo("a_b2")
  }

  @Test
  fun angleBracketsAreSubstituted() {
    val nameAllocator = NameAllocator(mode = Mode.COUNT)
    assertThat(nameAllocator.newName("a<>b", 1)).isEqualTo("a__b")
    assertThat(nameAllocator.newName("a<>b", 2)).isEqualTo("a__b2")
  }

  @Test
  fun characterMappingSubstitute() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("a-b", 1)).isEqualTo("a_b")
  }

  @Test
  fun characterMappingSurrogate() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("a\uD83C\uDF7Ab", 1)).isEqualTo("a_b")
  }

  @Test
  fun characterMappingInvalidStartButValidPart() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("1ab", 1)).isEqualTo("_1ab")
  }

  @Test
  fun characterMappingInvalidStartIsInvalidPart() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("&ab", 1)).isEqualTo("_ab")
  }

  @Test
  fun kotlinKeyword() {
    val nameAllocator = NameAllocator()
    assertThat(nameAllocator.newName("when", 1)).isEqualTo("when_")
    assertThat(nameAllocator[1]).isEqualTo("when_")
  }

  @Test
  fun kotlinKeywordNotPreAllocated() {
    val nameAllocator = NameAllocator(preallocateKeywords = false)
    assertThat(nameAllocator.newName("when", 1)).isEqualTo("when")
    assertThat(nameAllocator[1]).isEqualTo("when")
  }

  @Test
  fun tagReuseForbidden() {
    val nameAllocator = NameAllocator()
    nameAllocator.reserveName("foo", 1)
    assertThrows<IllegalArgumentException> {
        val _ = nameAllocator.newName("bar", 1)
      }
      .hasMessageThat()
      .isEqualTo("tag 1 cannot be used for both 'foo' and 'bar'")
  }

  @Test
  fun useBeforeAllocateForbidden() {
    val nameAllocator = NameAllocator()
    assertThrows<IllegalArgumentException> { val _ = nameAllocator[1] }
      .hasMessageThat()
      .isEqualTo("unknown tag: 1")
  }

  @Test
  fun cloneUsage() {
    val outerAllocator = NameAllocator()
    outerAllocator.reserveName("foo", 1)

    val innerAllocator1 = outerAllocator.copy()
    assertThat(innerAllocator1.newName("bar", 2)).isEqualTo("bar")
    assertThat(innerAllocator1.newName("foo", 3)).isEqualTo("foo_")

    val innerAllocator2 = outerAllocator.copy()
    assertThat(innerAllocator2.newName("foo", 2)).isEqualTo("foo_")
    assertThat(innerAllocator2.newName("bar", 3)).isEqualTo("bar")
  }

  @Test
  fun copiesCountReservedKeywordsIndependently() {
    val names = NameAllocator(mode = Mode.COUNT)
    names.reserveName("when2")
    assertThat(names.newName("when", 1)).isEqualTo("when3")

    val copy = names.copy()
    assertThat(copy[1]).isEqualTo("when3")
    assertThat(copy.newName("when", 2)).isEqualTo("when4")
    assertThat(names.newName("when", 2)).isEqualTo("when4")
    assertThat(copy.newName("class")).isEqualTo("class2")
  }

  @Test
  fun reserveNameDoesNothingIfPresent() {
    val nameAllocator = NameAllocator(mode = Mode.COUNT)
    nameAllocator.reserveName("foo", 1)
    nameAllocator.reserveName("foo", 2)
    assertThat(nameAllocator[1]).isEqualTo("foo")
    assertThat(nameAllocator[2]).isEqualTo("foo")
    assertThat(nameAllocator.allocatedNames()).doesNotContain("foo1")
  }
}
