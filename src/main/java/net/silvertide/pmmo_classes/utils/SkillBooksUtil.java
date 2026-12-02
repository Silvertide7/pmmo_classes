package net.silvertide.pmmo_classes.utils;

import net.silvertide.pmmo_skill_books.data.Color;
import net.silvertide.pmmo_skill_books.data.TextureType;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Reads PMMO Skill Books values written as text in datapacks. Skill Books 1.20.1 keeps its own
 * parsing private, so this follows the same rules.
 */
public final class SkillBooksUtil {
    private SkillBooksUtil() {}

    /** The enum constant with this name, ignoring case. */
    public static <E extends Enum<E>> Optional<E> parseEnum(Class<E> enumClass, String name) {
        return Arrays.stream(enumClass.getEnumConstants()).filter(constant -> constant.name().equalsIgnoreCase(name)).findFirst();
    }

    /** The RGB of a Skill Books color name or a hex color like "#c77dff", if it is either. */
    public static Optional<Integer> parseColor(String value, TextureType textureType) {
        String hexDigits = value.startsWith("#") ? value.substring(1) : "";
        if (hexDigits.length() == 6 && hexDigits.chars().allMatch(HexFormat::isHexDigit)) {
            return Optional.of(HexFormat.fromHexDigits(hexDigits));
        }
        return parseEnum(Color.class, value).map(color -> color.rgb(textureType));
    }
}
