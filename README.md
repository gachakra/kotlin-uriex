# Kotlin UriEx

**One URI, multiple compositions.**

Kotlin UriEx explores immutable URI values, component-level operations, and structured composition on the JVM. It is an independent Kotlin implementation of the design ideas behind [PHP UriEx](https://github.com/gachakra/php-uriex).

The project is in its initial development phase. No public library release or URI API is available yet.

## Development

Requires JDK 25 or later. The build uses JDK 25 through a Gradle toolchain, Kotlin 2.5.0 and the Gradle Wrapper.

Install a JDK 25 distribution and set `JAVA_HOME` to that installation for the development build:

```shell
./gradlew build
```

On Windows, use `gradlew.bat build`.

Design decisions are recorded in [ADRs](docs/adr/).

## License

[MIT](LICENSE).
