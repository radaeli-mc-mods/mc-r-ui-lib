package com.radaeli.ruilib.compat.create;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class CreateCompatTest {
    @After public void resetOverride() {
        CreateCompat.overrideForTests(null);
    }

    @Test public void reportsCreateMissingWithoutTheLoaderModList() {
        assertFalse(CreateCompat.isLoaded());
    }

    @Test public void refusesCreateComponentsWithoutCreate() {
        CreateCompat.overrideForTests(false);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> CreateCompat.requireLoaded("RedstoneLinkFrequencySlots"));
        assertTrue(error.getMessage().contains("CreateCompat.isLoaded()"));
    }

    @Test public void allowsCreateComponentsWithCreate() {
        CreateCompat.overrideForTests(true);
        assertTrue(CreateCompat.isLoaded());
        CreateCompat.requireLoaded("RedstoneLinkFrequencySlots");
    }
}
