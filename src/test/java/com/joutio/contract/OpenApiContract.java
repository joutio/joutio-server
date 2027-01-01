package com.joutio.contract;

import com.joutio.screen.view.DuelState;
import com.joutio.screen.view.FeedSignal;
import com.joutio.screen.view.SearchesSignal;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.ResolvableType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Des schémas fidèles au JSON : un identifiant ou un objet valeur à un champ est décrit comme ce champ, tout champ est requis,
 * {@code nullable} s'il est {@code @Nullable}.
 */
@TestConfiguration
class OpenApiContract {

    /** Les records poussés par STOMP, qu'aucune route ne décrit. */
    static final List<Class<?>> PUSHED = List.of(FeedSignal.class, DuelState.class, SearchesSignal.class);

    /** Ce que lisent le web et le mobile, administration comprise. */
    @Bean
    GroupedOpenApi playersApi(ApplicationContext context) {
        return GroupedOpenApi.builder().group("openapi").pathsToExclude("/api/auth/**", "/sign-in/**", "/sign-in", "/go/**", "/.well-known/**")
                .addOpenApiCustomizer(openApi -> describe(openApi, context, PUSHED)).build();
    }

    @Bean
    ModelResolver nestedNames() {
        return new ModelResolver(Json.mapper(), new SchemaNames());
    }

    @Bean
    SingleValueConverter singleValueConverter() {
        return new SingleValueConverter();
    }

    @Bean
    EnumKeyMapConverter enumKeyMapConverter() {
        return new EnumKeyMapConverter();
    }

    private static void describe(OpenAPI openApi, ApplicationContext context, List<Class<?>> pushed) {
        Components components = openApi.getComponents();
        if (components.getSchemas() == null) {
            components.setSchemas(new TreeMap<>());
        }
        Map<String, Schema> schemas = components.getSchemas();
        pushed.forEach(type -> {
            schemas.putAll(ModelConverters.getInstance().readAll(type));
            RecordNullability.applyToResponse(schemas, type);
        });
        routes(context).flatMap(OpenApiContract::bodies).forEach(type -> RecordNullability.applyToBody(schemas, type));
        routes(context).map(OpenApiContract::response).forEach(type -> RecordNullability.applyToResponse(schemas, type));
        optionalParameters(openApi);
    }

    /** Un paramètre d'adresse facultatif est absent ou présent, jamais {@code null} : springdoc le marque sinon d'après {@code @Nullable}. */
    private static void optionalParameters(OpenAPI openApi) {
        openApi.getPaths().values().stream()
                .flatMap(path -> path.readOperations().stream())
                .filter(operation -> operation.getParameters() != null)
                .flatMap(operation -> operation.getParameters().stream())
                .forEach(parameter -> parameter.getSchema().setNullable(null));
    }

    private static Stream<Method> routes(ApplicationContext context) {
        return context.getBeansWithAnnotation(RestController.class).values().stream().map(ClassUtils::getUserClass)
                .filter(it -> it.getPackageName().startsWith("com.joutio.")).flatMap(it -> Arrays.stream(it.getDeclaredMethods()));
    }

    private static Stream<Type> bodies(Method route) {
        return Arrays.stream(route.getParameters()).filter(it -> it.isAnnotationPresent(RequestBody.class)).map(it -> it.getParameterizedType());
    }

    private static Type response(Method route) {
        ResolvableType returned = ResolvableType.forMethodReturnType(route);
        return returned.toClass() == ResponseEntity.class ? returned.getGeneric(0).getType() : returned.getType();
    }
}
