package org.jahia.modules.usercleanuptool.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.jcr.RepositoryException;
import javax.jcr.query.Query;

import org.jahia.modules.usercleanuptool.service.ExternalProvider.State;
import org.jahia.modules.usercleanuptool.service.ExternalProvider.Type;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRStoreProvider;
import org.jahia.services.content.JCRTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks the external user and group providers, of the server and of each site.
 *
 * <p>A provider hides its errors: during the first ones it says that it is available and its searches find nobody, then
 * Jahia unmounts it. So the providers to expect are the registered ones and the mounted ones together, and each of
 * them must be mounted, be available and give at least one user or group.
 *
 * <p>Jahia forgets the provider of a module that stops, so an LDAP configuration or a stopped module that lacks its
 * provider is also returned, as one that is not available.
 */
class ExternalProviderRegistry {

    private static final Logger logger = LoggerFactory.getLogger(ExternalProviderRegistry.class);
    private static final Pattern MOUNT_POINT = Pattern.compile("(?:/sites/[^/]+)?/(users|groups)/providers/[^/]+");
    /** What Jahia adds to the key of a directory, for its users and for its groups. */
    private static final Pattern SUFFIX = Pattern.compile("\\.(?:users|groups)$");

    private final JCRTemplate template;
    private final Supplier<List<JCRStoreProvider>> mounted;
    private final Supplier<List<JCRStoreProvider>> registered;
    private final Function<Set<String>, List<String>> configurationsWithoutProvider;
    private final Function<Set<String>, List<String>> stoppedModules;

    /**
     * @param configurationsWithoutProvider gives the LDAP configurations that lack a provider, from the keys of the
     *            registered directories
     * @param stoppedModules gives the stopped modules that lack a provider, from the keys of the running providers
     */
    ExternalProviderRegistry(JCRTemplate template, Supplier<List<JCRStoreProvider>> mounted, Supplier<List<JCRStoreProvider>> registered,
            Function<Set<String>, List<String>> configurationsWithoutProvider, Function<Set<String>, List<String>> stoppedModules) {
        this.template = template;
        this.mounted = mounted;
        this.registered = registered;
        this.configurationsWithoutProvider = configurationsWithoutProvider;
        this.stoppedModules = stoppedModules;
    }

    /** Reads the providers and checks each of them now. */
    List<ExternalProvider> getProviders() throws RepositoryException {
        final Map<String, JCRStoreProvider> mountedProviders = byMountPoint(mounted.get());
        final Map<String, JCRStoreProvider> expected = byMountPoint(registered.get());
        expected.putAll(mountedProviders);
        final List<ExternalProvider> providers = template.doExecuteWithSystemSession(session -> expected.values().stream()
                .map(provider -> check(provider, mountedProviders.containsKey(provider.getMountPoint()), session))
                .sorted(Comparator.comparing(ExternalProvider::getType))
                .collect(Collectors.toCollection(ArrayList::new)));
        // From the same reading of the providers, so that one that stops meanwhile is not missed by both
        final Set<String> keys = expected.values().stream().map(JCRStoreProvider::getKey).collect(Collectors.toSet());
        final Set<String> directories = keys.stream().map(key -> SUFFIX.matcher(key).replaceFirst("")).collect(Collectors.toSet());
        configurationsWithoutProvider.apply(directories).forEach(name -> providers.add(notRunning(name, State.CONFIGURATION_WITHOUT_PROVIDER)));
        stoppedModules.apply(keys).forEach(name -> providers.add(notRunning(name, State.MODULE_STOPPED)));
        return providers;
    }

    private static ExternalProvider notRunning(String name, State state) {
        return new ExternalProvider(Type.USER_OR_GROUP, name, null, state);
    }

    /**
     * Checks every provider.
     *
     * @return the mount point of each provider, empty when the server has none
     * @throws ProviderUnavailableException if one of them, or their list, does not prove that it can be read
     */
    // Whatever the failure is, it means that the providers cannot be trusted.
    @SuppressWarnings("java:S2221")
    Set<String> checkAll() throws ProviderUnavailableException {
        final List<ExternalProvider> providers;
        try {
            providers = getProviders();
        } catch (Exception e) {
            logger.error("Cannot read the external user and group providers", e);
            throw new ProviderUnavailableException();
        }
        final List<String> unavailable = providers.stream().filter(provider -> !provider.isAvailable())
                .map(provider -> LogText.of(provider.getKey()) + " " + provider.getState()).collect(Collectors.toList());
        if (!unavailable.isEmpty()) {
            logger.warn("The missing users and groups cannot be told: {}", unavailable);
            throw new ProviderUnavailableException();
        }
        return providers.stream().map(ExternalProvider::getMountPoint).collect(Collectors.toSet());
    }

    /** Checks every provider again, and that they are the same as before. */
    void checkStill(Set<String> before) throws ProviderUnavailableException {
        if (!checkAll().equals(before)) {
            throw new ProviderUnavailableException();
        }
    }

    private static Map<String, JCRStoreProvider> byMountPoint(Collection<JCRStoreProvider> providers) {
        final Map<String, JCRStoreProvider> found = new TreeMap<>();
        for (JCRStoreProvider provider : providers) {
            if (provider.getMountPoint() != null && MOUNT_POINT.matcher(provider.getMountPoint()).matches()) {
                found.put(provider.getMountPoint(), provider);
            }
        }
        return found;
    }

    private static ExternalProvider check(JCRStoreProvider provider, boolean isMounted, JCRSessionWrapper session) {
        final Matcher mountPoint = MOUNT_POINT.matcher(provider.getMountPoint());
        final Type type = mountPoint.matches() && "users".equals(mountPoint.group(1)) ? Type.USER : Type.GROUP;
        return new ExternalProvider(type, provider.getKey(), provider.getMountPoint(), readState(provider, type, isMounted, session));
    }

    @SuppressWarnings("java:S2221")
    private static State readState(JCRStoreProvider provider, Type type, boolean isMounted, JCRSessionWrapper session) {
        if (!isMounted || !provider.isInitialized()) {
            return State.NOT_MOUNTED;
        }
        try {
            if (!provider.isAvailable()) {
                return State.NOT_AVAILABLE;
            }
            return hasEntry(provider, type, session) ? State.AVAILABLE : State.NO_ENTRY;
        } catch (Exception e) {
            logger.error("Cannot check the provider {}", provider.getMountPoint(), e);
            return State.NOT_AVAILABLE;
        }
    }

    /**
     * Asks the provider itself, without any condition: this search goes to the directory each time. A query of the whole
     * repository, or one with a path, can find users that are only in a cache.
     */
    private static boolean hasEntry(JCRStoreProvider provider, Type type, JCRSessionWrapper session) throws RepositoryException {
        final String statement = "select * from [" + (type == Type.USER ? "jnt:user" : "jnt:group") + "]";
        final Query query = provider.getQueryManager(session).createQuery(statement, Query.JCR_SQL2);
        query.setLimit(1);
        return query.execute().getNodes().hasNext();
    }
}
