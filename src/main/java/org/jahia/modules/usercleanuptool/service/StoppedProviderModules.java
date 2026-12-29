package org.jahia.modules.usercleanuptool.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

import org.osgi.framework.Bundle;

/**
 * The stopped modules that can give external users or groups, when a provider that this server used is not running.
 *
 * <p>A module needs the package of the external users to have a provider. A stopped one alone proves nothing, as it may
 * never have been used, so Jahia must also have recorded a provider that is not running. The LDAP module is left out:
 * its configurations tell whether its directory is still expected (see {@link LdapConfigurations}).
 */
class StoppedProviderModules {

    private static final String PROVIDER_PACKAGE = "org.jahia.modules.external.users";
    private static final String LDAP_MODULE = "ldap";

    private final Supplier<Bundle[]> bundles;
    private final Supplier<Set<String>> recordedKeys;

    /** @param recordedKeys gives the key of each external provider that this server ever used */
    StoppedProviderModules(Supplier<Bundle[]> bundles, Supplier<Set<String>> recordedKeys) {
        this.bundles = bundles;
        this.recordedKeys = recordedKeys;
    }

    /**
     * Returns the names of the modules.
     *
     * @param runningKeys the keys of the user and group providers that are running
     */
    List<String> find(Set<String> runningKeys) {
        final Set<String> stopped = new TreeSet<>();
        final Set<String> active = new TreeSet<>();
        for (Bundle bundle : bundles.get()) {
            if (canHaveProvider(bundle)) {
                (bundle.getState() == Bundle.ACTIVE ? active : stopped).add(bundle.getSymbolicName());
            }
        }
        stopped.removeAll(active); // the old versions of a module stay installed, stopped
        stopped.remove(LDAP_MODULE);
        return stopped.isEmpty() || recordedKeys.get().stream().filter(StoppedProviderModules::isUserOrGroupKey).allMatch(runningKeys::contains)
                ? Collections.emptyList()
                : new ArrayList<>(stopped);
    }

    private static boolean canHaveProvider(Bundle bundle) {
        return uses(bundle.getHeaders("").get("Import-Package")) || uses(bundle.getHeaders("").get("Export-Package"));
    }

    private static boolean uses(String packages) {
        return packages != null && packages.contains(PROVIDER_PACKAGE);
    }

    /** Other external providers, such as a mount point, have other keys (see ExternalUserGroupServiceImpl). */
    private static boolean isUserOrGroupKey(String key) {
        return key.endsWith(".users") || key.endsWith(".groups");
    }
}
