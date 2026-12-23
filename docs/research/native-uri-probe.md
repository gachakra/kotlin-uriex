# Native URI behavior probe

Run with JDK 25:

~~~shell
java tools/NativeUriProbe.java
~~~

The [captured result](native-uri-probe-jdk25.txt) is from Eclipse Temurin 25.0.5.1+2-LTS. The input is synthetic; no DNS lookup or network access is performed.

## Observations (not UriEx contracts)

| Case | Observed JDK behavior |
| --- | --- |
| Scheme/host case, leading zeros and empty port | Original spelling is retained by toString and rawAuthority; numeric port conflates absent and empty and omits zero padding. |
| Port beyond signed Int | A valid authority spelling can be classified as registry-based, leaving host null and port -1. |
| Percent-escaped reg-name or underscore | rawAuthority is present but host can be null. |
| IPv6 vs IPvFuture | Bracketed IPv6 is accepted; IPvFuture is rejected. |
| Empty authority | Some spellings such as http:///a parse with no authority; toString does not expose the role mismatch. |
| Non-ASCII and unpaired surrogate | Native URI accepts some Unicode and even unpaired surrogates. |
| Encoded slash/invalid UTF-8 | Raw accessors retain escapes; decoded text can replace distinct invalid octets with the same replacement character. |
| Multiple-argument constructor | Percent signs in raw fields are quoted again. |
| Equality | Scheme/host and percent hex case can be treated as equal despite different raw spelling. |
| Normalize | /a//../b becomes /b, losing an empty segment before parent traversal. |
| Resolve | Query-only and empty references alter the base path in ways not desired for RFC 3986 reference resolution. |

RFC 3986 syntax, application-specific HTTP URI structure, and network destination suitability are distinct. These observations argue against relying on getters, native equality, normalize, or resolve alone for lossless component operations. A storage/parse decision is separate from this probe. The JDK implementation remains useful where its contract matches the task.

References: [JDK 25 URI](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/URI.html), [RFC 3986](https://www.rfc-editor.org/rfc/rfc3986).
