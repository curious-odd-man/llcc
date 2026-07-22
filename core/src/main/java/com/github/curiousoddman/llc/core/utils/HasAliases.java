package com.github.curiousoddman.llc.core.utils;

import java.util.Map;

public interface HasAliases<T> {
    T aliases(Map<String, String> aliases);
}
