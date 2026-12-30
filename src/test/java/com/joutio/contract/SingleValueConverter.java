package com.joutio.contract;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Iterator;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Un identifiant ou un objet valeur à un seul champ est écrit comme ce champ : c'est ce que fait {@code jmolecules-jackson3}. */
final class SingleValueConverter implements ModelConverter {

    @Override
    public @Nullable Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        Class<?> raw = Json.mapper().constructType(type.getType()).getRawClass();
        boolean wrapper = ValueObject.class.isAssignableFrom(raw) || Identifier.class.isAssignableFrom(raw);
        if (wrapper && raw.isRecord() && raw.getRecordComponents().length == 1) {
            return context.resolve(new AnnotatedType(raw.getRecordComponents()[0].getGenericType())
                    .resolveAsRef(type.isResolveAsRef())
                    .schemaProperty(type.isSchemaProperty())
                    .skipSchemaName(type.isSkipSchemaName())
                    .propertyName(type.getPropertyName())
                    .parent(type.getParent())
                    .ctxAnnotations(type.getCtxAnnotations()));
        }
        return chain.hasNext() ? chain.next().resolve(type, context, chain) : null;
    }
}
