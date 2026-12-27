# Agent sandbox

An isolated sandbox where a coding agent's commands run, usable by ACE, its coding agent and other products.

It's designed as part of ACE v2: see [ACE v2 Domain Model][design].

## The API

The sandbox's contract is an OpenAPI document, [`sandbox.yaml`][contract], at version 1.2.0. A client starts a
sandbox from an image with a network allowlist and limits. Then it uploads a workspace, runs commands, and reads and
writes files. Before taking the final workspace, it stops the sandbox. A key issued for one sandbox lets an agent run
commands and use files there, and nothing else. A client that asks for them may also place read-only files, which no
process in the sandbox can change. Each client has a key of its own, and sees only its own sandboxes.
[`docs/problems.md`](docs/problems.md) explains each error.

`./gradlew build` validates the document, and generates and compiles the Spring server and client interfaces from it.
It also runs the tests, and JaCoCo's coverage gate: 90% of lines and 80% of branches. Generated code doesn't count, so
the gate measures nothing until the first hand-written class. CI sends the coverage report to Codecov. Its
`codecov/patch` check needs 90% of each pull request's new and changed lines covered. Codecov refuses a report that
holds no class, so until the first hand-written class, CI posts `codecov/patch` as passing with Codecov's
`empty-upload` command.

The gate also runs for a module without tests, and counts each of its classes as missed.
So once a class is hand-written, `./gradlew build -x test` fails the gate.
`./gradlew assemble` is the build without tests. CI fails when a passing build wrote no coverage report.

A response may gain properties in a minor version. So a client's JSON mapper must accept properties that it doesn't
know. Jackson 3's mappers, Spring's included, accept them by default. Jackson 2's `ObjectMapper` refuses them, so a
Jackson 2 client turns its `FAIL_ON_UNKNOWN_PROPERTIES` off. `ResponseEvolutionTest` reads a sandbox with an unknown
property, and a problem with an unknown code, through Spring's converter.

A workspace travels as an `InputStreamResource`, both ways, so neither side holds a whole workspace in memory. A
Spring server streams an upload as it is. Spring's `RestClient` doesn't stream a download: its default converter
refuses with `HttpMessageNotReadableException`. So a client registers a converter that streams, and closes each
download's stream once it has read it:

```java
RestClient restClient = RestClient.builder()
        .baseUrl(sandboxServiceAddress)
        .configureMessageConverters(converters -> converters
                .addCustomConverter(new ResourceHttpMessageConverter(true)))
        .build();
WorkspaceApi workspaceApi = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
        .build()
        .createClient(WorkspaceApi.class);
try (InputStream archive = workspaceApi.getWorkspace(sandboxId).getBody().getInputStream()) {
    Files.copy(archive, workspaceFile);
}
```

A client's upload has no `Content-Length`, so it's sent in chunks. `ClientStreamingTest` drives the generated client
both ways against a local HTTP server. `ServerStreamingTest` shows that Spring's server converter hands over an
upload's own stream.

The `sandbox-api` jar holds the document, the problems page and the generated code, at the contract's version. The
build needs Java 21.

## License

The agent sandbox is source-available under [the Prosperity Public License 3.0.0](LICENSE.md). It isn't open source.

- **Free for noncommercial use:** personal research, study, hobby projects and amateur pursuits, and use by charities,
  educational institutions, public research organizations and government institutions, as the license lists them.
- **A thirty-day trial for commercial use:** one trial per company, for all its personnel.
- **After the trial, commercial use needs a commercial license:** see [strgm-ai.com](https://strgm-ai.com).

Third-party files keep their own licenses. Gradle's wrapper (`gradlew`, `gradlew.bat` and `gradle/wrapper/`) is
under the Apache License 2.0, and each dependency is under its own license.

[design]: https://github.com/StrGm-AI-Ltd/agentic-coding-evaluation/wiki/ACE-v2-Domain-Model
[contract]: sandbox-api/src/main/resources/static/openapi/sandbox.yaml
