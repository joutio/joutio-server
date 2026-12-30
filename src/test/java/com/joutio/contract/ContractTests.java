package com.joutio.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Chaque route et chaque record déjà réécrits sont identiques à ceux que les apps lisent. Le contrat de référence est
 * dans {@code contract/} ; le contrat produit est écrit dans {@code target/}, sous le même nom.
 */
@Import({TestcontainersConfiguration.class, OpenApiContract.class})
@SpringBootTest(properties = {"springdoc.api-docs.version=openapi_3_0", "springdoc.default-produces-media-type=application/json"})
@AutoConfigureMockMvc(addFilters = false)
class ContractTests {

    @Autowired MockMvcTester mvc;
    @Autowired JsonMapper json;

    @Test
    void everyRouteAndRecordKeepsTheContractReadByTheApps() throws Exception {
        MvcTestResult answer = mvc.get().uri("/v3/api-docs/openapi").exchange();
        assertThat(answer).hasStatusOk();
        String body = answer.getResponse().getContentAsString();
        Files.writeString(Path.of("target", "openapi.json"), body);
        JsonNode written = json.readTree(body);
        JsonNode read = json.readTree(new ClassPathResource("contract/openapi.json").getInputStream());

        assertThat(operations(written)).isEqualTo(operations(read));
        for (String name : names(written)) {
            JsonNode before = schema(read, name);
            JsonNode after = schema(written, name);
            assertThat(normalized(name.endsWith("Request") ? before : narrowed(before, after))).as(name).isEqualTo(normalized(after));
        }
    }

    /** « PUT /api/… » et ce qu'elle reçoit et répond, hors erreurs. */
    private Map<String, String> operations(JsonNode api) {
        Map<String, String> operations = new TreeMap<>();
        api.path("paths").forEachEntry((path, methods) -> methods.forEachEntry((method, operation) ->
                operations.put(method.toUpperCase() + " " + path, "%s %s %s".formatted(sorted(operation.path("parameters")),
                        operation.path("requestBody").path("content").toString(), success(operation).toString()))));
        return operations;
    }

    private static JsonNode success(JsonNode operation) {
        ObjectNode responses = ((ObjectNode) operation.path("responses")).deepCopy();
        responses.remove("default");
        return responses;
    }

    private static String sorted(JsonNode parameters) {
        return StreamSupport.stream(parameters.spliterator(), false).map(ContractTests::normalized).sorted().collect(Collectors.joining(","));
    }

    /** Les records atteints depuis une route ou poussés, par leur nom. */
    private static Collection<String> names(JsonNode api) {
        TreeSet<String> names = new TreeSet<>();
        ArrayDeque<String> toRead = new ArrayDeque<>(OpenApiContract.PUSHED.stream().map(Class::getSimpleName).toList());
        toRead.addAll(references(api.path("paths")));
        while (!toRead.isEmpty()) {
            String name = toRead.poll();
            if (names.add(name)) {
                toRead.addAll(references(api.path("components").path("schemas").path(name)));
            }
        }
        return names;
    }

    private static Collection<String> references(JsonNode node) {
        return node.findValuesAsString("$ref").stream().map(it -> it.substring(it.lastIndexOf('/') + 1)).toList();
    }

    private static JsonNode schema(JsonNode api, String name) {
        return api.path("components").path("schemas").path(name);
    }

    /** Une réponse peut perdre une valeur d'énumération que le serveur n'écrit plus, jamais en gagner une. */
    private static JsonNode narrowed(JsonNode read, JsonNode written) {
        if (!(read instanceof ObjectNode) || !(written instanceof ObjectNode)) {
            return read;
        }
        ObjectNode narrowed = (ObjectNode) read.deepCopy();
        read.forEachEntry((name, value) -> {
            boolean fewerValues = name.equals("enum") && value.valueStream().toList().containsAll(written.path(name).valueStream().toList());
            narrowed.set(name, fewerValues && written.has(name) ? written.path(name) : narrowed(value, written.path(name)));
        });
        return narrowed;
    }

    /** Deux précisions que les clients ne lisent pas : le format d'un identifiant et la valeur par défaut d'un paramètre. */
    private static String normalized(JsonNode schema) {
        JsonNode copy = schema.deepCopy();
        copy.findParents("format").stream().map(ObjectNode.class::cast).filter(it -> it.path("format").asString().equals("uuid")).forEach(it -> it.remove("format"));
        copy.findParents("default").stream().map(ObjectNode.class::cast).forEach(it -> it.remove("default"));
        return copy.toString();
    }
}
