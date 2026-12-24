# Kotlin UriEx coding style

Use whitespace to show which declarations belong together. Apply these conventions to Kotlin source, tests and new examples. Preserve the order of declarations, initialization and evaluation when formatting code.

## Class and object bodies

Leave one blank line after the opening brace of a class or interface with several distinct members or groups. If the primary constructor spans multiple lines, place the blank line after `) {`. Keep the first member's KDoc and annotations attached to it.

```kotlin
public class UriPath private constructor(public val value: String) {

    public val isEmpty:    Boolean get() = value.isEmpty()
    public val isRoot:     Boolean get() = value == "/"
    public val isAbsolute: Boolean get() = value.startsWith('/')
    public val isRelative: Boolean get() = !isEmpty && !isAbsolute

    public val hasLeadingSlash:  Boolean get() = isAbsolute
    public val hasTrailingSlash: Boolean get() = value.endsWith('/')
}
```

Use the same spacing for an `object` or `companion object` that groups distinct operations. A single small member or a compact group of related declarations can start on the next line. Judge the structure of the body without a fixed line count.

Start enum entries and groups of constants directly below the opening brace. Keep a data class that only declares constructor properties free of empty braces.

```kotlin
public enum class UriSlash {
    AuthorityPrefix,
    Leading,
    Trailing,
}
```

## Functions and logical groups

- Keep overloads and paired operations together. Separate independent operations and processing steps with a blank line. Keep related short getters and simple forwarding functions together.
- In a function with several phases, a blank line after the signature can help separate the declaration from the work. Keep short guards, callbacks and single expressions compact.
- In builder setters, put the mutation on its own line inside `apply`. Leave no extra blank line before the assignment. Keep simple delegation as an expression.

```kotlin
public fun policies(policies: HttpUriPolicies): HttpUriBuilder = apply {
    settings = policies
}
```

## Indentation and alignment

Use four spaces per level. Keep opening braces on the declaration line. When splitting a parameter or argument list, use one entry per line with a trailing comma.

Align related property types after the colon, and align getters, default values or named arguments where the columns make the group easier to read. Align `when` arrows within each related group, including `else`. Start fresh after a blank line or at a different nesting level.

```kotlin
return when {
    boundary < 0  -> null
    boundary == 0 -> parse("/")
    else          -> parse(value.substring(0, boundary))
}
```

## Public API documentation

Write KDoc in English for each public function, including factories, overloads and explicit overrides. Start with the behavior a caller needs to know. Explain what the function accepts, what it returns or changes, and when it can fail. Use `@throws` for meaningful failure conditions and link related operations with KDoc references such as `[append]`.

Give each overload a short Kotlin example that calls it and shows the expected result in a `//` comment. Include the setup needed to understand the example. Choose inputs that show why the operation matters, such as a slash inside one segment, a repeated key, or the difference between `null` and `""`. Check the result against the implementation and tests when the contract changes.

~~~kotlin
/**
 * Appends [segment] as one segment of UTF-8 text, escaping slashes and percent signs as data.
 *
 * ```kotlin
 * UriPath.parse("/orders").appendSegment("a/b").value // "/orders/a%2Fb"
 * ```
 *
 * @throws IllegalArgumentException if [segment] is empty or contains an unpaired surrogate.
 */
public fun appendSegment(segment: String): UriPath = appendSegment(UriBytes.fromUtf8(segment))
~~~

Keep KDoc attached to its declaration. Use class-level `@property` entries for compact groups of related getters. Document a property directly when its behavior deserves a separate explanation. Private helpers need an example only when it clarifies a non-obvious rule.

## Internal implementation notes

Write concise English KDoc for internal types and functions, including members of internal types. Tell a reviewer what the caller has already checked, what this step preserves or changes, and which checks still belong to the caller. Explain any ordering constraint that would be easy to break during a refactor.

For example, `RawSyntax.decode` assumes valid percent triplets. Splitting query fields before decoding keeps `%26` inside a value. A note about this precondition is more useful than a description of the loop.

For private helpers, explain non-obvious invariants close to the code. Use a short input and result when useful. Internal helpers do not need the full public example format.

## Editor support

[.editorconfig](../.editorconfig) supplies indentation, line endings and selected IntelliJ Kotlin settings. The choice of an opening blank line depends on the body. Check that choice and hand-aligned columns in the diff after reformatting. Limit formatting to the intended changes.
