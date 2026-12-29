package org.jahia.modules.usercleanuptool.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;

/**
 * The caches of the user and group lookups, on this cluster node only. Jahia keeps the result "missing" for ten minutes,
 * and the LDAP module keeps it for days while it is read, so an old answer must not decide of a deletion.
 */
class LookupCaches {

    /** From the class LDAPCacheManager of the LDAP module. They also keep the users that left the directory. */
    private static final List<String> DIRECTORY_CACHES = Collections.unmodifiableList(Arrays.asList("LDAPUsersCache", "LDAPGroupsCache"));

    private final JahiaUserManagerService users;
    private final JahiaGroupManagerService groups;
    private final Consumer<String> localFlush;

    /** @param localFlush empties the cache of the given name on this cluster node */
    LookupCaches(JahiaUserManagerService users, JahiaGroupManagerService groups, Consumer<String> localFlush) {
        this.users = users;
        this.groups = groups;
        this.localFlush = localFlush;
    }

    void forgetMissing(boolean hasExternalProviders) {
        users.clearNonExistingUsersCache();
        groups.clearNonExistingGroupsCache();
        if (hasExternalProviders) {
            DIRECTORY_CACHES.forEach(localFlush);
        }
    }
}
