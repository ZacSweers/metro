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

import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.renderer.KeywordStringsGenerated.KEYWORDS

/**
 * Cross-platform reserved keywords that must be avoided in generated identifiers.
 *
 * This set contains reserved keywords from JavaScript (ES5/ES6), C99, and Objective-C that are NOT
 * already included in Kotlin's KEYWORDS constant. By reserving these keywords, we ensure
 * generated code compiles successfully on all Kotlin multiplatform targets (JVM, JS, Native).
 *
 * Sources:
 * - JavaScript: ECMAScript 5.1 spec (https://262.ecma-international.org/5.1/#sec-7.6)
 * - C99: ISO/IEC 9899:1999 C Standard
 * - Objective-C: Apple Objective-C Documentation + Clang keywords
 *
 * Many keywords overlap across platforms (e.g., `break`, `case`, `for`), so this set only contains
 * platform-specific keywords not already blocked by Kotlin.
 */
private val CROSS_PLATFORM_RESERVED_KEYWORDS =
  setOf(
    // JavaScript-specific keywords and special identifiers
    // (not already in Kotlin KEYWORDS)
    "arguments",
    "await",
    "debugger",
    "delete",
    "eval",
    "function",
    "in",
    "instanceof",
    "let",
    "typeof",
    "var",
    "void",
    "with",
    "yield",

    // C99-specific keywords (not already in Kotlin KEYWORDS)
    "auto",
    "char",
    "double",
    "extern",
    "float",
    "goto",
    "inline",
    "int",
    "long",
    "register",
    "restrict",
    "short",
    "signed",
    "sizeof",
    "struct",
    "typedef",
    "union",
    "unsigned",
    "volatile",
    "_Bool",
    "_Complex",
    "_Imaginary",

    // Objective-C-specific keywords (not already in Kotlin KEYWORDS)
    "id",
    "nil",
    "Nil",
    "YES",
    "NO",
    "SEL",
    "IMP",
    "BOOL",
    "instancetype",
    "required",
    "optional",
    "synthesize",
    "dynamic",
    "readonly",
    "readwrite",
    "assign",
    "retain",
    "copy",
    "nonatomic",
    "atomic",
    "strong",
    "weak",
  )

private const val SAFE_CODE = '_'.code
private const val FIRST_SUFFIX = 2
private val RESERVED_NAMES = (KEYWORDS + CROSS_PLATFORM_RESERVED_KEYWORDS).associateWith { FIRST_SUFFIX }

/**
 * Assigns Kotlin identifier names to avoid collisions, keywords, and invalid characters. To use,
 * first create an instance and allocate all of the names that you need. Typically this is a mix of
 * user-supplied names and constants:
 * ```kotlin
 * val nameAllocator = NameAllocator()
 * for (property in properties) {
 *   nameAllocator.newName(property.name, property)
 * }
 * nameAllocator.newName("sb", "string builder")
 * ```
 *
 * You can pass a unique tag object to an allocation. The tag lets you look up the allocated name
 * later with [get]. Typically the tag is the object that is being named. In the above example we use
 * `property` for the user-supplied property names, and `"string builder"` for our constant string
 * builder. Untagged allocations only reserve the name, and you can't look them up later.
 *
 * A KotlinPoet builder can use the allocated names when generating code.
 * ```kotlin
 * val builder = FunSpec.builder("toString")
 *     .addModifiers(KModifier.OVERRIDE)
 *     .returns(String::class)
 *
 * builder.addStatement("val %N = %T()",
 *     nameAllocator.get("string builder"), StringBuilder::class)
 *
 * for (property in properties) {
 *   builder.addStatement("%N.append(%N)",
 *       nameAllocator.get("string builder"), nameAllocator.get(property))
 * }
 * builder.addStatement("return %N.toString()", nameAllocator.get("string builder"))
 * return builder.build()
 * ```
 *
 * The above code generates unique names if presented with conflicts. Given user-supplied properties
 * with names `ab` and `sb` this generates the following:
 * ```kotlin
 * override fun toString(): kotlin.String {
 *   val sb_ = java.lang.StringBuilder()
 *   sb_.append(ab)
 *   sb_.append(sb)
 *   return sb_.toString()
 * }
 * ```
 *
 * The underscore is appended to `sb` to avoid conflicting with the user-supplied `sb` property.
 * Underscores are also prefixed for names that start with a digit, and used to replace name-unsafe
 * characters like space or dash.
 *
 * When dealing with multiple independent inner scopes, use a [copy][NameAllocator.copy] of the
 * NameAllocator used for the outer scope to further refine name allocation for a specific inner
 * scope.
 *
 * Metro adds [Mode.COUNT] to KotlinPoet's allocator for names such as member injection helpers.
 * Tags are optional, and untagged allocations skip the tag map.
 */
// TODO change to Name?
internal class NameAllocator
private constructor(
  private val reservedNames: Map<String, Int>,
  // Each value is the first numeric suffix still worth checking for its name.
  private val allocatedNames: HashMap<String, Int>,
  private var tagToName: HashMap<Any, String>?,
  private val mode: Mode,
) {
  /**
   * @param preallocateKeywords If true, reserve Kotlin and cross-platform keywords. The default
   *   mode appends underscores when a name collides with a keyword.
   * ```kotlin
   * val nameAllocator = NameAllocator(preallocateKeywords = true)
   * println(nameAllocator.newName("when")) // prints "when_"
   * ```
   *
   * If false, keywords will not get any special treatment:
   * ```kotlin
   * val nameAllocator = NameAllocator(preallocateKeywords = false)
   * println(nameAllocator.newName("when")) // prints "when"
   * ```
   *
   * KotlinPoet's `%N` placeholder escapes a name for use as an identifier.
   * ```kotlin
   * val nameAllocator = NameAllocator(preallocateKeywords = false)
   * println(CodeBlock.of("%N", nameAllocator.newName("when"))) // prints "`when`"
   * ```
   *
   * The default behaviour of [NameAllocator] is to preallocate keywords - this is the behaviour
   * you'll get when using the no-arg constructor.
   */
  constructor(
    preallocateKeywords: Boolean = true,
    mode: Mode = Mode.UNDERSCORE,
  ) : this(
    reservedNames =
      if (preallocateKeywords) {
        RESERVED_NAMES
      } else {
        emptyMap()
      },
    allocatedNames = HashMap(),
    tagToName = null,
    mode = mode,
  )

  fun allocatedNames(): Set<String> = reservedNames.keys + allocatedNames.keys

  fun reserveName(suggestedName: String, tag: Any? = null) {
    @Suppress("RETURN_VALUE_NOT_USED")
    newNameImpl(suggestedName, tag, generateNewIfExisting = false)
  }

  /**
   * Sanitizes [suggestion] and claims a unique name. Each [tag] can name one allocation. Pass the
   * tag to [get] to retrieve the name as often as needed.
   */
  fun newName(suggestion: String, tag: Any? = null): String {
    return newNameImpl(suggestion, tag, generateNewIfExisting = true)
  }

  /** Keep Unicode in generated identifiers so existing factory names stay stable. */
  fun newGeneratedName(suggestion: Name): Name =
    allocate(suggestion.asString(), generateNewIfExisting = true).asName()

  /** Only tagged allocations are recorded in [tagToName]. */
  private fun newNameImpl(suggestion: String, tag: Any?, generateNewIfExisting: Boolean): String {
    val cleanedSuggestion = toSafeIdentifier(suggestion)
    if (tag == null) {
      return allocate(cleanedSuggestion, generateNewIfExisting)
    }

    var tags = tagToName
    if (tags == null) {
      tags = HashMap()
      tagToName = tags
    }

    val existing = tags[tag]
    require(existing == null) { "tag $tag cannot be used for both '$existing' and '$suggestion'" }

    val allocated = allocate(cleanedSuggestion, generateNewIfExisting)
    tags[tag] = allocated
    return allocated
  }

  /** Only names used in this scope need a local suffix counter. */
  private fun claim(name: String): Int? =
    allocatedNames.putIfAbsent(name, FIRST_SUFFIX) ?: reservedNames[name]

  /**
   * Claims a name based on [cleanedSuggestion] in [allocatedNames]. If the name is taken and
   * [generateNewIfExisting] is false, this returns the taken name without claiming a new one.
   */
  private fun allocate(cleanedSuggestion: String, generateNewIfExisting: Boolean): String {
    val first = claim(cleanedSuggestion)
    if (first == null || !generateNewIfExisting) {
      return cleanedSuggestion
    }

    var suffix = first
    var candidate = cleanedSuggestion
    do {
      candidate = when (mode) {
        Mode.UNDERSCORE -> candidate + "_"
        Mode.COUNT -> cleanedSuggestion + suffix++
      }
    } while (claim(candidate) != null)

    if (mode == Mode.COUNT) {
      allocatedNames[cleanedSuggestion] = suffix
    }

    return candidate
  }

  /** Retrieve a name created with [NameAllocator.newName]. */
  operator fun get(tag: Any): String = requireNotNull(tagToName?.get(tag)) { "unknown tag: $tag" }

  /**
   * Create a deep copy of this NameAllocator. Useful to create multiple independent refinements of
   * a NameAllocator to be used in the respective definition of multiples, independently-scoped,
   * inner code blocks.
   *
   * @return A deep copy of this NameAllocator.
   */
  fun copy(): NameAllocator {
    return NameAllocator(reservedNames, HashMap(allocatedNames), tagToName?.let { HashMap(it) }, mode)
  }

  internal enum class Mode {
    UNDERSCORE,
    COUNT,
  }
}

/**
 * Sanitizes a suggestion string to be a valid cross-platform identifier.
 *
 * Sanitization rules (applied in order):
 * 1. Replaces dangerous characters (`.`, `;`, `/`, `<`, `>`, `[`, `]`) with `_`
 * 2. Replaces non-ASCII characters (codePoint > 127) with `_` for cross-platform safety
 * 3. Replaces other invalid identifier characters with `_`
 * 4. Prepends `_` if the identifier starts with a digit or other invalid start character
 *
 * Examples:
 * - `foo.bar` → `foo_bar` (dangerous character)
 * - `café` → `caf_` (non-ASCII)
 * - `123abc` → `_123abc` (starts with digit)
 * - `foo<T>` → `foo_T_` (dangerous characters)
 */
// TODO would be nice to handle `foo<*>` -> `foo_star_`
internal fun toSafeIdentifier(suggestion: String) = buildString {
  var i = 0
  while (i < suggestion.length) {
    val codePoint = suggestion.codePointAt(i)

    // Check if we need to prepend underscore at the start
    if (
      i == 0 &&
        !Character.isJavaIdentifierStart(codePoint) &&
        Character.isJavaIdentifierPart(codePoint)
    ) {
      append("_")
    }

    // Determine the valid code point to use
    val validCodePoint: Int =
      when {
        // Block non-ASCII for cross-platform compatibility (code point > 127)
        codePoint > 127 -> SAFE_CODE
        // Explicitly block dangerous characters before checking java identifier allowances
        else ->
          when (codePoint) {
            46, // .
            59, // ;
            47, // /
            60, // <
            62, // >
            91, // [
            93 // ]
            -> SAFE_CODE
            else ->
              if (Character.isJavaIdentifierPart(codePoint)) {
                codePoint
              } else {
                SAFE_CODE
              }
          }
      }

    appendCodePoint(validCodePoint)
    i += Character.charCount(codePoint)
  }
}

internal fun NameAllocator.newName(suggestion: Name, tag: Any? = null): Name {
  return newName(suggestion.asString(), tag).asName()
}

internal fun NameAllocator.reserveName(suggestion: Name, tag: Any? = null) {
  return reserveName(suggestion.asString(), tag)
}
