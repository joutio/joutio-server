package com.joutio.progression.valueobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Le catalogue de ce qu'un joueur peut posséder. Ce que Premium prête n'y est pas : il ne se possède pas. */
@Getter
@RequiredArgsConstructor
public enum Article {
    MICAH_AVATAR(ArticleType.AVATAR_STYLE);

    private final ArticleType type;
}
