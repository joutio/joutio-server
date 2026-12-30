package com.joutio.contract;

import com.joutio.shared.valueobject.SearchResponse.SortResponse;
import io.swagger.v3.core.jackson.TypeNameResolver;
import org.springframework.web.bind.annotation.RestController;

/** Noms de schéma uniques pour les types imbriqués, sauf le corps d'une requête, déclaré dans son contrôleur, et le tri d'une page. */
final class SchemaNames extends TypeNameResolver {

    String name(Class<?> type) {
        return getNameOfClass(type);
    }

    @Override
    protected String getNameOfClass(Class<?> type) {
        return type.isMemberClass() && type != SortResponse.class && !type.getEnclosingClass().isAnnotationPresent(RestController.class)
                ? getNameOfClass(type.getEnclosingClass()) + type.getSimpleName()
                : type.getSimpleName();
    }
}
