package com.strgmai.sandbox.api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;

import com.strgmai.sandbox.api.model.SandboxRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Each example of a request that starts a sandbox reads into the generated model without a violation. So the
 * document's constraints accept the requests that it shows, such as one that names no read-only places.
 */
class SandboxRequestExamplesTest {

    private static final String DOCUMENT = "/static/openapi/sandbox.yaml";
    private static final String START_REQUEST_EXAMPLES =
            "/paths/~1sandboxes/post/requestBody/content/application~1json/examples";
    private static final String EXAMPLES = "#/components/examples/";
    private static final YAMLMapper YAML_MAPPER = new YAMLMapper();

    static Stream<String> startRequestExampleNames() throws IOException {
        return document().at(START_REQUEST_EXAMPLES)
                .valueStream()
                .map(example -> example.get("$ref").asString().substring(EXAMPLES.length()));
    }

    @ParameterizedTest
    @MethodSource("startRequestExampleNames")
    void readsEachStartExampleWithoutAViolation(final String exampleName) throws IOException {
        final var exampleValue = document().at("/components/examples/" + exampleName + "/value");
        final var sandboxRequest = YAML_MAPPER.treeToValue(exampleValue, SandboxRequest.class);

        assertThat(violations(sandboxRequest)).isEmpty();
    }

    private static JsonNode document() throws IOException {
        try (var document = SandboxRequestExamplesTest.class.getResourceAsStream(DOCUMENT)) {
            return YAML_MAPPER.readTree(requireNonNull(document, DOCUMENT));
        }
    }

    private static Set<ConstraintViolation<SandboxRequest>> violations(
            final SandboxRequest sandboxRequest) {
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            return validatorFactory.getValidator().validate(sandboxRequest);
        }
    }
}
