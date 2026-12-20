# Component values

Path and query values can be used independently of a complete URI.

~~~kotlin
val path = UriPath.parse("/catalog//books/")
    .prepend("v2")
    .append("exports")
    .appendSegment("2026/12")
// /v2/catalog//books/exports/2026%2F12

val query = UriQuery.parse("tag=php&%74ag=uri&includeArchived&%70age=3")
    .only(listOf("tag", "includeArchived"), QueryKeyMatching.Decoded)
    .appendData("filename", "books & journals.csv")
// tag=php&%74ag=uri&includeArchived&filename=books%20%26%20journals.csv
~~~

Raw spelling and empty fields are significant. Use `decodedByteSegments()` and `decodedBytePairs()` for arbitrary URI octets, or strict UTF-8 text views when text is required. A standalone component does not guarantee that every complete URI can contain it; complete reference construction validates role boundaries separately.
