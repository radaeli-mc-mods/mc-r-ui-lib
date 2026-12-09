package com.radaeli.ruilib.compat.create;

import com.radaeli.ruilib.platform.UiPlatform;

/**
 * Gate for R-Ui Lib's optional Create components.
 *
 * <p>Nothing in this package references Create classes, so loading it never fails without Create.
 * The components refuse to be constructed unless Create is installed; check {@link #isLoaded()}
 * before building them so the same screen works with and without Create.
 */
public final class CreateCompat {
    /** Create's mod ID. */
    public static final String MOD_ID = "create";

    private static Boolean override;

    private CreateCompat() {
    }

    /** True when Create is installed in the running game. */
    public static boolean isLoaded() {
        return override != null ? override : UiPlatform.isModLoaded(MOD_ID);
    }

    /** Throws a clear error for consumers that build a Create component without checking first. */
    static void requireLoaded(String component) {
        if (!isLoaded()) {
            throw new IllegalStateException(component + " requires Create (mod ID \"" + MOD_ID
                    + "\"). Check CreateCompat.isLoaded() before creating it.");
        }
    }

    /** Test hook: forces the answer of {@link #isLoaded()}; null returns to the loader's mod list. */
    static void overrideForTests(Boolean loaded) {
        override = loaded;
    }
}
