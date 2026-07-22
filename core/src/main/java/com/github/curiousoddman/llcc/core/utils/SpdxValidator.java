package com.github.curiousoddman.llcc.core.utils;

import java.util.List;

public interface SpdxValidator {
    void validate(String expression, String context, List<String> errors);
}
