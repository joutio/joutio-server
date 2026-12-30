package com.joutio.media.valueobject;

import java.util.List;
import org.jmolecules.ddd.types.ValueObject;

public record AdminMediaUsagePage(List<AdminMediaUsage> content, int page, int size, long totalElements, int totalPages, boolean first,
                                  boolean last) implements ValueObject {}
