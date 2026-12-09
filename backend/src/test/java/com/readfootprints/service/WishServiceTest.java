package com.readfootprints.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WishServiceTest {

    @Test
    void sameTitleIgnoresCaseAndSpaces() {
        assertTrue(WishService.same(WishService.normTitle(" 東方快車謀殺案 "), "", "東方快車謀殺案", null));
        assertTrue(WishService.same(WishService.normTitle("Dune"), "", "dune", "x"));
        assertFalse(WishService.same(WishService.normTitle("Dune"), "", "Dune Messiah", null));
    }

    @Test
    void sameIsbnIgnoresDashes() {
        assertEquals("9789573317241", WishService.normIsbn("978-957-33-1724-1"));
        assertTrue(WishService.same("", WishService.normIsbn("978-957-33-1724-1"), "別的書名", "9789573317241"));
        assertFalse(WishService.same("", "", "書", "9789573317241"), "沒有書名也沒有 ISBN 不算重複");
    }
}
