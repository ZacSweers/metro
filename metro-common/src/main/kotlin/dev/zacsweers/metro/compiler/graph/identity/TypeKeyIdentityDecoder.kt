// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.identity

/**
 * Parses a [TypeKeyIdentity.encoded] string back into its model. Graph reports write each binding
 * key in this form, like `@dev/zacsweers/metro/Named("api") kotlin/String`. It's the inverse of the
 * encoders in `TypeKeyIdentity.kt`, so `decodeKey(key.encoded).encoded == key.encoded` holds for
 * every key they write.
 *
 * Names can contain `.`, so a name stops at `..`. That's the separator of a flexible type's bounds.
 * Class IDs never contain two dots in a row.
 *
 * Malformed input throws [TypeKeyIdentityDecodingException].
 */
public object TypeKeyIdentityDecoder {
  /** Decodes a binding key, with its optional qualifier prefix. */
  public fun decodeKey(encoded: String): TypeKeyIdentity {
    return Parser(encoded).parseFully { parseKey() }
  }
}

/** Thrown when an encoded identity doesn't follow the encoder's grammar. */
public class TypeKeyIdentityDecodingException(
  public val input: String,
  public val position: Int,
  problem: String,
) : IllegalArgumentException("$problem at position $position in '$input'")

private val constantKindsByName: Map<String, ConstantKind> =
  ConstantKind.entries
    // These two never carry a kind prefix. Strings are bare quotes and null is a literal.
    .filter { it != ConstantKind.String && it != ConstantKind.Null }
    .associateBy { it.name }

/** A recursive-descent parser over one encoded string. Each `parse` function mirrors an encoder. */
private class Parser(private val input: String) {
  private var position = 0

  fun <T> parseFully(parse: Parser.() -> T): T {
    val result = parse()
    if (position != input.length) {
      fail("Unexpected '${input[position]}'")
    }
    return result
  }

  fun parseKey(): TypeKeyIdentity {
    if (peek() != '@') {
      return TypeKeyIdentity(parseType(), qualifier = null)
    }

    val qualifier = parseAnnotation()
    expect(' ')
    return TypeKeyIdentity(parseType(), qualifier)
  }

  fun parseType(): TypeIdentity {
    return when {
      peek() == '#' -> parseTypeParameter()
      peek() == '(' -> parseFlexible()
      peek() == '{' -> parseIntersection()
      startsWith(ERROR_PREFIX) -> {
        position += ERROR_PREFIX.length
        TypeIdentity.Unresolved(readQuoted())
      }
      else -> parseClass()
    }
  }

  private fun parseClass(): TypeIdentity.Class {
    val classId = readRequiredName("class ID")

    val arguments = mutableListOf<TypeArgumentIdentity>()
    if (consume('<')) {
      do {
        arguments += parseTypeArgument()
      } while (consume(','))
      expect('>')
    }

    return TypeIdentity.Class(classId, arguments, readNullability())
  }

  private fun parseTypeParameter(): TypeIdentity.TypeParameter {
    expect('#')
    val ownerId = readRequiredName("type parameter owner")
    expect(':')
    val index = readIndex()
    expect(':')
    val name = readRequiredName("type parameter name")
    return TypeIdentity.TypeParameter(ownerId, index, name, readNullability())
  }

  private fun parseFlexible(): TypeIdentity.Flexible {
    expect('(')
    val lower = parseType()
    expect("..")
    val upper = parseType()
    expect(')')
    return TypeIdentity.Flexible(lower, upper)
  }

  private fun parseIntersection(): TypeIdentity.Intersection {
    expect('{')

    val types = mutableListOf<TypeIdentity>()
    if (!consume('}')) {
      do {
        types += parseType()
      } while (consume('&'))
      expect('}')
    }

    return TypeIdentity.Intersection(types)
  }

  private fun parseTypeArgument(): TypeArgumentIdentity {
    if (consume('*')) {
      return TypeArgumentIdentity.Star
    }

    // The trailing space keeps a class named `in` or `out` from reading as a variance.
    val variance =
      when {
        consume("in ") -> ProjectionVariance.In
        consume("out ") -> ProjectionVariance.Out
        else -> ProjectionVariance.Invariant
      }
    return TypeArgumentIdentity.Projection(variance, parseType())
  }

  private fun readNullability(): Nullability {
    return when {
      consume('?') -> Nullability.Nullable
      consume("!!") -> Nullability.DefinitelyNotNull
      else -> Nullability.NotNull
    }
  }

  fun parseAnnotation(): AnnotationIdentity {
    expect('@')
    val classId = readRequiredName("annotation class ID")

    val arguments = mutableListOf<AnnotationValueIdentity>()
    if (consume('(')) {
      do {
        arguments += parseValue()
      } while (consume(','))
      expect(')')
    }

    return AnnotationIdentity(classId, arguments)
  }

  private fun parseValue(): AnnotationValueIdentity {
    return when {
      consume('_') -> AnnotationValueIdentity.Absent
      peek() == '"' -> AnnotationValueIdentity.Constant(ConstantKind.String, readQuoted())
      peek() == '[' -> parseArray()
      peek() == '@' -> AnnotationValueIdentity.Nested(parseAnnotation())
      consume(ERROR_PREFIX) -> AnnotationValueIdentity.Unresolved(readQuoted())
      consume("enum(") -> parseEnumEntry()
      consume("class(") -> parseClassLiteral()
      else -> parseConstant()
    }
  }

  private fun parseArray(): AnnotationValueIdentity.Array {
    expect('[')

    val elements = mutableListOf<AnnotationValueIdentity>()
    if (!consume(']')) {
      do {
        elements += parseValue()
      } while (consume(','))
      expect(']')
    }

    return AnnotationValueIdentity.Array(elements)
  }

  private fun parseEnumEntry(): AnnotationValueIdentity.EnumEntry {
    val classId = readRequiredName("enum class ID")
    expect(',')
    val name = readRequiredName("enum entry name")
    expect(')')
    return AnnotationValueIdentity.EnumEntry(classId, name)
  }

  private fun parseClassLiteral(): AnnotationValueIdentity.ClassLiteral {
    val type = parseType()
    expect(')')
    return AnnotationValueIdentity.ClassLiteral(type)
  }

  private fun parseConstant(): AnnotationValueIdentity.Constant {
    val start = position
    while (position < input.length && input[position].isLetter()) {
      position++
    }
    val word = input.substring(start, position)

    // The encoder writes null as a bare literal and keeps no value for it.
    val isNullLiteral = word == "null" && peek() != '"'
    if (isNullLiteral) {
      return AnnotationValueIdentity.Constant(ConstantKind.Null, "null")
    }

    val kind = constantKindsByName[word]
    if (kind == null) {
      position = start
      fail("Expected an annotation value")
    }
    return AnnotationValueIdentity.Constant(kind, readQuoted())
  }

  /** Reads a name written by `appendName`. It can be empty. */
  private fun readName(): String {
    val builder = StringBuilder()
    while (position < input.length) {
      val char = input[position]
      val isRangeSeparator = char == '.' && input.startsWith("..", position)
      when {
        char == '\\' -> builder.append(readEscape())
        isRangeSeparator -> break
        char.isPlainNameChar() -> {
          builder.append(char)
          position++
        }
        else -> break
      }
    }
    return builder.toString()
  }

  private fun readRequiredName(description: String): String {
    val name = readName()
    if (name.isEmpty()) {
      fail("Expected a $description")
    }
    return name
  }

  private fun readEscape(): Char {
    val start = position
    expect("\\u")

    val hexEnd = position + 4
    val hasFourChars = hexEnd <= input.length
    val code =
      if (hasFourChars) {
        input.substring(position, hexEnd).toIntOrNull(16)
      } else {
        null
      }
    if (code == null) {
      position = start
      fail("Expected a \\uXXXX escape")
    }

    position = hexEnd
    return code.toChar()
  }

  private fun readIndex(): Int {
    val start = position
    while (position < input.length && input[position].isDigit()) {
      position++
    }

    val index = input.substring(start, position).toIntOrNull()
    if (index == null) {
      position = start
      fail("Expected a type parameter index")
    }
    return index
  }

  /** Reads a string written by `appendQuoted`. Only `"` and `\` are escaped there. */
  private fun readQuoted(): String {
    expect('"')

    val builder = StringBuilder()
    while (true) {
      if (position >= input.length) {
        fail("Unterminated string")
      }

      val char = input[position]
      when (char) {
        '"' -> {
          position++
          return builder.toString()
        }
        '\\' -> {
          val escaped = input.getOrNull(position + 1)
          val isKnownEscape = escaped == '"' || escaped == '\\'
          if (!isKnownEscape) {
            fail("Invalid string escape")
          }
          builder.append(escaped)
          position += 2
        }
        else -> {
          builder.append(char)
          position++
        }
      }
    }
  }

  private fun peek(): Char? = input.getOrNull(position)

  private fun startsWith(text: String): Boolean = input.startsWith(text, position)

  private fun consume(char: Char): Boolean {
    if (peek() != char) {
      return false
    }
    position++
    return true
  }

  private fun consume(text: String): Boolean {
    if (!startsWith(text)) {
      return false
    }
    position += text.length
    return true
  }

  private fun expect(char: Char) {
    if (!consume(char)) {
      fail("Expected '$char'")
    }
  }

  private fun expect(text: String) {
    if (!consume(text)) {
      fail("Expected '$text'")
    }
  }

  private fun fail(problem: String): Nothing {
    throw TypeKeyIdentityDecodingException(input, position, problem)
  }

  private companion object {
    const val ERROR_PREFIX = "!error"
  }
}
