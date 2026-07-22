package com.github.curiousoddman.llcc.core.discovery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LicenseTextFingerprintsTest {

    @ParameterizedTest
    @CsvSource(delimiterString = "|", value = {
            "Apache License Version 2.0 January 2004|Apache-2.0",
            "GNU GENERAL PUBLIC LICENSE Version 3 29 June 2007|GPL-3.0-only",
            "GNU GENERAL PUBLIC LICENSE Version 2 June 1991|GPL-2.0-only",
            "GNU LESSER GENERAL PUBLIC LICENSE Version 3 29 June 2007|LGPL-3.0-only",
            "GNU LESSER GENERAL PUBLIC LICENSE Version 2.1 February 1999|LGPL-2.1-only",
            "Eclipse Public License - Version 2.0|EPL-2.0",
            "Eclipse Public License - Version 1.0|EPL-1.0",
            "Mozilla Public License Version 2.0|MPL-2.0",
            "Permission is hereby granted, free of charge, to any person|MIT",
            "Permission to use, copy, modify, and/or distribute this software for any purpose|ISC"
    })
    void matchesKnownLicenseTexts(String text, String expectedIdentifier) {
        assertThat(LicenseTextFingerprints.match(text)).contains(expectedIdentifier);
    }

    @Test
    void matchesBsd3ClauseWhenThirdClausePresent() {
        String text = "Redistribution and use in source and binary forms, with or without "
                + "modification, are permitted... Neither the name of the copyright holder "
                + "nor the names of its contributors may be used to endorse or promote products "
                + "derived from this software without specific prior written permission.";

        assertThat(LicenseTextFingerprints.match(text)).contains("BSD-3-Clause");
    }

    @Test
    void matchesBsd2ClauseWhenThirdClauseAbsent() {
        String text = "Redistribution and use in source and binary forms, with or without "
                + "modification, are permitted provided that the following conditions are met.";

        assertThat(LicenseTextFingerprints.match(text)).contains("BSD-2-Clause");
    }

    @Test
    void matchIsCaseInsensitive() {
        assertThat(LicenseTextFingerprints.match("apache license version 2.0")).contains("Apache-2.0");
    }

    @Test
    void unrecognizedTextYieldsEmpty() {
        assertThat(LicenseTextFingerprints.match("This is a completely made up license nobody has ever seen.")).isEmpty();
    }

    @Test
    void nullOrEmptyTextYieldsEmpty() {
        assertThat(LicenseTextFingerprints.match(null)).isEmpty();
        assertThat(LicenseTextFingerprints.match("")).isEmpty();
    }

    @Test
    void requiresAllMarkersNotJustOne() {
        // Only mentions "Apache" and "2.0" separately elsewhere, not the full required phrases together.
        assertThat(LicenseTextFingerprints.match("This mentions Apache the software foundation, version 2.0 of our internal tool."))
                .isEmpty();
    }
}
