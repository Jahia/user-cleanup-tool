package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.junit.Test;

public class LookupCachesTest {

    private final JahiaUserManagerService users = mock(JahiaUserManagerService.class);
    private final JahiaGroupManagerService groups = mock(JahiaGroupManagerService.class);
    private final List<String> flushed = new ArrayList<>();
    private final LookupCaches caches = new LookupCaches(users, groups, flushed::add);

    @Test
    public void forgetsOnlyTheMissingUsersAndGroupsOfJahia() {
        caches.forgetMissing(false);

        verify(users).clearNonExistingUsersCache();
        verify(groups).clearNonExistingGroupsCache();
        assertEquals(Collections.emptyList(), flushed);
    }

    /** The names are those of the class LDAPCacheManager of the LDAP module. */
    @Test
    public void flushesTheCachesOfTheDirectoryWhenThereIsAnExternalProvider() {
        caches.forgetMissing(true);

        verify(users).clearNonExistingUsersCache();
        verify(groups).clearNonExistingGroupsCache();
        assertEquals(Arrays.asList("LDAPUsersCache", "LDAPGroupsCache"), flushed);
    }
}
