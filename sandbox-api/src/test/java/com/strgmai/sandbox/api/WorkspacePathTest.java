package com.strgmai.sandbox.api;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;

import com.strgmai.sandbox.api.model.CommandRequest;
import jakarta.validation.Validation;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The generated models check a workspace path as the document's pattern does. OpenAPI Generator rewrites `*` followed
 * by `/` in a pattern, which once let {@code a/../../etc/passwd} through the generated check.
 */
class WorkspacePathTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "a/../../etc/passwd",
            "src/..",
            "a/b/../c",
            "..",
            "../x",
            "/etc/passwd"
    })
    void refusesAPathThatLeavesTheWorkspace(final String workingDirectory) {
        final var commandRequest = new CommandRequest(List.of("ls"))
                .workingDirectory(workingDirectory);

        assertThat(violatedProperties(commandRequest)).containsExactly("workingDirectory");
    }

    @ParameterizedTest
    @ValueSource(strings = {".", "...", "a/..b", "src/main/java/com/example/Ledger.java"})
    void acceptsAPathInsideTheWorkspace(final String workingDirectory) {
        final var commandRequest = new CommandRequest(List.of("ls"))
                .workingDirectory(workingDirectory);

        assertThat(violatedProperties(commandRequest)).isEmpty();
    }

    private static Set<String> violatedProperties(final CommandRequest commandRequest) {
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            return validatorFactory.getValidator()
                    .validate(commandRequest)
                    .stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(toSet());
        }
    }
}
