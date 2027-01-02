package com.strgmai.sandbox.api;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;

import com.strgmai.sandbox.api.model.NetworkPolicy;
import com.strgmai.sandbox.api.model.SandboxRequest;
import jakarta.validation.Validation;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The generated models check a read-only place's path as the document's pattern does. A place is one folder
 * directly under {@code /}, whose name isn't {@code workspace} or a system folder. The pattern spans two lines of the
 * document, so this test also proves that the generator joins them without a space.
 */
class ReadOnlyPlacePathTest {

    private static final int MAX_NAME_LENGTH = 100;
    private static final String IMAGE_REFERENCE =
            "registry.example.com/task@sha256:" + "0".repeat(64);

    @ParameterizedTest
    @ValueSource(strings = {
            "/",
            "//golden",
            "/golden/",
            "/result/held",
            "/.golden",
            "/..",
            "/a b",
            "golden",
            "/workspace",
            "/etc",
            "/sys",
            "/usr",
            "/var",
            "/lib64",
            "/libexec",
    })
    void refusesAPathThatIsNotOneFolderOutsideTheSystemFolders(final String path) {
        assertThat(violatedProperties(path))
                .isNotEmpty()
                .allMatch(property -> property.startsWith("readOnlyPlaces"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/golden",
            "/read-only",
            "/result",
            "/trajectory",
            "/a..b",
            "/etcetera",
            "/usr2",
            "/Lib",
    })
    void acceptsOneFolderDirectlyUnderTheRoot(final String path) {
        assertThat(violatedProperties(path)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {100, 101})
    void boundsTheNameAtOneHundredCharacters(final int nameLength) {
        final var path = "/" + "g".repeat(nameLength);

        assertThat(violatedProperties(path).isEmpty()).isEqualTo(nameLength == MAX_NAME_LENGTH);
    }

    private static Set<String> violatedProperties(final String path) {
        final var sandboxRequest = new SandboxRequest(IMAGE_REFERENCE, new NetworkPolicy(List.of()))
                .readOnlyPlaces(List.of(path));
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            return validatorFactory.getValidator()
                    .validate(sandboxRequest)
                    .stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(toSet());
        }
    }
}
