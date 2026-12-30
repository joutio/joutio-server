package com.joutio.contract;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Iterator;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JavaType;

/** Une table à clés d'énumération est décrite par ses clés possibles : {@code answers: { A?, B?, C?, D? }}. */
final class EnumKeyMapConverter implements ModelConverter {

    @Override
    public @Nullable Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        JavaType map = Json.mapper().constructType(type.getType());
        if (!map.isMapLikeType() || !map.getKeyType().isEnumType()) {
            return chain.hasNext() ? chain.next().resolve(type, context, chain) : null;
        }
        Schema<?> value = context.resolve(new AnnotatedType(map.getContentType()).resolveAsRef(true));
        ObjectSchema schema = new ObjectSchema();
        for (Object key : map.getKeyType().getRawClass().getEnumConstants()) {
            schema.addProperty(Json.mapper().valueToTree(Map.of(key, 0)).propertyNames().iterator().next(), value);
        }
        schema.additionalProperties(false);
        return schema;
    }
}
