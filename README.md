# Kotlin UriEx

**One URI, multiple compositions.**

Kotlin UriEx explores immutable URI values, component-level operations, and structured composition on the JVM. It is an independent Kotlin implementation of the design ideas behind [PHP UriEx](https://github.com/gachakra/php-uriex).

The project is in its initial development phase. No public library release or URI API is available yet.

## Development

Kotlin UriEx requires JDK 25 or later. The build uses the Gradle Wrapper, a JDK 25 toolchain and Kotlin 2.5.0.
Design decisions are recorded in [ADRs](docs/adr/).

Run the commands below from the repository root.

### With a local JDK

Install JDK 25 and set `JAVA_HOME` to its installation directory.

```shell
./gradlew build
```

On Windows, use `gradlew.bat build`.

### With Docker Compose

Start Docker with the Compose plugin installed. The [Gradle service](docker-compose.yml) uses Temurin JDK 25, so you can build without a local JDK.
The first run needs network access to download the image, Gradle and dependencies.

> **Use a trusted checkout.** The container can write to the entire checkout, including `.git`, with the configured user's permissions.
> Run only one build at a time in the same checkout. Gradle builds from the IDE, the host shell and the container share `build/` and `.kotlin/`.

On macOS or Linux, set your user and group IDs once per shell so generated files belong to you.
Then run the default `build` task, which includes the tests.

```shell
export LOCAL_UID="$(id -u)" LOCAL_GID="$(id -g)"
docker compose run --rm gradle
```

To run a single test class, pass the task and its options after `gradle`.

```shell
docker compose run --rm gradle test --tests 'dev.notonza.uriex.UriPathTest'
```

The container exits after each run. Gradle caches remain in `.gradle/docker/` and the test report is available at `build/reports/tests/test/index.html`.

## License

[MIT](LICENSE).
