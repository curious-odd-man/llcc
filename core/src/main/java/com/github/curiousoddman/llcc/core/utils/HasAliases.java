package com.github.curiousoddman.llcc.core.utils;

import java.util.Map;

public interface HasAliases<T> {
    T aliases(Map<String, String> aliases);
}
