// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NavEntryResolverTest {

    private static final List<String> NO_SUFFIX = List.of();
    private static final List<String> INTERNAL = List.of("example.com");

    @Test
    void parseRedirectUrisReturnsEmptyOnInvalidJson() {
        assertTrue(NavEntryResolver.parseRedirectUris(null).isEmpty());
        assertTrue(NavEntryResolver.parseRedirectUris("not-json").isEmpty());
        assertTrue(NavEntryResolver.parseRedirectUris("[]").isEmpty());
    }

    @Test
    void parseRedirectUrisReadsArray() {
        assertEquals(List.of("a", "b"),
                NavEntryResolver.parseRedirectUris("[\"a\",\"b\"]"));
    }

    @Test
    void deriveLoginEntryIsCaseInsensitive() {
        assertEquals("https://iam.example.com/iam/sso/login?redirect=/",
                NavEntryResolver.deriveLoginEntry("https://iam.example.com/iam/SSO/Callback"));
    }

    @Test
    void deriveLoginEntryRejectsNonHttpAndUnknownPath() {
        assertNull(NavEntryResolver.deriveLoginEntry("guardapp://sso/callback"));
        assertNull(NavEntryResolver.deriveLoginEntry("https://iam.example.com/oauth/callback"));
        assertNull(NavEntryResolver.deriveLoginEntry(null));
    }

    @Test
    void selectRedirectUriPrefersExactHost() {
        List<String> uris = List.of(
                "https://legacy.example.org:8649/iam/sso/callback",
                "https://iam.example.com/iam/sso/callback");
        assertEquals("https://iam.example.com/iam/sso/callback",
                NavEntryResolver.selectRedirectUri(uris, "iam.example.com", NO_SUFFIX));
    }

    @Test
    void selectRedirectUriFallsBackToFirstWhenNoHostMatch() {
        List<String> uris = List.of(
                "https://legacy.example.org:8649/iam/sso/callback",
                "https://iam.example.com/iam/sso/callback");
        assertEquals("https://legacy.example.org:8649/iam/sso/callback",
                NavEntryResolver.selectRedirectUri(uris, "sso.example.com", NO_SUFFIX));
    }

    @Test
    void selectRedirectUriPrefersSameSuffix() {
        List<String> uris = List.of(
                "https://legacy.example.org:8649/iam/sso/callback",
                "https://iam.example.com/iam/sso/callback");
        assertEquals("https://iam.example.com/iam/sso/callback",
                NavEntryResolver.selectRedirectUri(uris, "guard.example.com", INTERNAL));
    }

    @Test
    void sameDomainRequiresDotBoundary() {
        assertTrue(NavEntryResolver.sameDomain("iam.example.com", "guard.example.com", INTERNAL));
        assertFalse(NavEntryResolver.sameDomain("evil-internal.com", "guard.example.com", INTERNAL));
        assertFalse(NavEntryResolver.sameDomain("iam.example.com", "guard.example.com", NO_SUFFIX));
    }

    @Test
    void normalizeHostKeepsBareIpv6Intact() {
        assertEquals("::1", NavEntryResolver.normalizeHost("::1"));
        assertEquals("[::1]", NavEntryResolver.normalizeHost("[::1]:8688"));
    }

    @Test
    void normalizeHostTakesFirstValueOfForwardedChain() {
        assertEquals("iam.example.com", NavEntryResolver.normalizeHost("iam.example.com, proxy.example.com"));
        assertEquals("guard.example.com", NavEntryResolver.normalizeHost("guard.example.com:10001"));
    }
}
